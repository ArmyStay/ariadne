import Ariadne
import AVFoundation
import PhotosUI
import ImageIO
import UniformTypeIdentifiers
import UIKit

/// Native iPhone media only. The shared Kotlin model owns dates, review and expenses.
@MainActor
final class IphoneMedia: NSObject, AVCapturePhotoCaptureDelegate, PHPickerViewControllerDelegate, UIAdaptivePresentationControllerDelegate {
    let bridge = IosMediaBridge()
    weak var host: UIViewController?
    private let sessionQueue = DispatchQueue(label: "com.ariadne.camera")
    private let preview = CameraPreview()
    private var session: AVCaptureSession?
    private var output: AVCapturePhotoOutput?
    private var cameraActive = false
    private var cameraReady = false
    private var takingPhoto = false
    private var generation = UUID()
    private var photoGenerations: [Int64: UUID] = [:]
    private var pickerID: UUID?
    private weak var picker: PHPickerViewController?
    private var observers: [NSObjectProtocol] = []
    private let files: IphonePhotoFiles
    private var glasses: IphoneGlasses?

    override init() {
        files = IphonePhotoFiles()
        super.init()
        bridge.makeCameraView = { [weak self] in self?.preview ?? UIView() }
        bridge.startCamera = { [weak self] in self?.startCamera(); return KotlinUnit() }
        bridge.stopCamera = { [weak self] in self?.stopCamera(); return KotlinUnit() }
        bridge.takePhoto = { [weak self] in self?.takePhoto(); return KotlinUnit() }
        bridge.requestCameraAccess = { [weak self] in self?.startCamera(); return KotlinUnit() }
        bridge.openSettings = {
            if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
            return KotlinUnit()
        }
        bridge.pickPhotos = { [weak self] limit in self?.pickPhotos(Int(limit.intValue)); return KotlinUnit() }
        bridge.cancelPicker = { [weak self] in
            DispatchQueue.main.async { self?.cancelPicker() }
            return KotlinUnit()
        }
        files.install(on: bridge)
        bridge.makePhotoView = { [weak self] path in
            let view = UIImageView()
            view.contentMode = .scaleAspectFit
            view.clipsToBounds = true
            if let data = self?.files.read(path), let image = UIImage(data: data) { view.image = image }
            view.accessibilityLabel = "Receipt photograph"
            return view
        }
        glasses = IphoneGlasses(bridge: bridge)
        observers.append(NotificationCenter.default.addObserver(forName: UIApplication.didBecomeActiveNotification,
                                                                object: nil, queue: .main) { [weak self] _ in
            if self?.cameraActive == true { self?.startCamera() }
        })
        observers.append(NotificationCenter.default.addObserver(forName: UIApplication.didEnterBackgroundNotification,
                                                                object: nil, queue: .main) { [weak self] _ in
            self?.pauseCamera()
            self?.glasses?.pauseForBackground()
        })
    }

    deinit { observers.forEach(NotificationCenter.default.removeObserver) }

    func handleURL(_ url: URL) -> Bool { glasses?.handleURL(url) ?? false }

    private func startCamera() {
        // Always called on main. Each preview owns a generation; old permission,
        // startup and still-photo callbacks cannot revive a dismissed preview.
        stopCamera()
        cameraActive = true
        let token = generation
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized: configureCamera(token)
        case .notDetermined:
            bridge.cameraChanged(state: "permission", message: "Allow camera access to photograph a receipt")
            AVCaptureDevice.requestAccess(for: .video) { [weak self] granted in
                DispatchQueue.main.async {
                    guard let self, self.cameraActive, self.generation == token else { return }
                    if granted { self.configureCamera(token) }
                    else { self.bridge.cameraChanged(state: "denied", message: "Camera access declined. Use Library or enter manually.") }
                }
            }
        default:
            bridge.cameraChanged(state: "denied", message: "Camera access is off. Enable it in Settings, use Library, or enter manually.")
        }
    }

    private func configureCamera(_ token: UUID) {
        guard cameraActive, token == generation else { return }
        guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back)
                ?? AVCaptureDevice.default(for: .video) else {
            bridge.cameraChanged(state: "unavailable", message: "No camera here. Use Library or enter manually.")
            return
        }
        let current = AVCaptureSession()
        let photos = AVCapturePhotoOutput()
        session = current
        output = photos
        preview.previewLayer.session = current
        bridge.cameraChanged(state: "starting", message: "Starting camera…")
        sessionQueue.async { [weak self] in
            do {
                let input = try AVCaptureDeviceInput(device: device)
                current.beginConfiguration()
                if current.canSetSessionPreset(.hd1920x1080) { current.sessionPreset = .hd1920x1080 }
                guard current.canAddInput(input), current.canAddOutput(photos) else {
                    current.commitConfiguration()
                    throw MediaFailure.unavailable
                }
                current.addInput(input)
                current.addOutput(photos)
                current.commitConfiguration()
                current.startRunning()
                DispatchQueue.main.async {
                    guard let self, self.cameraActive, self.generation == token else {
                        self?.sessionQueue.async { current.stopRunning() }
                        return
                    }
                    self.cameraReady = current.isRunning
                    self.bridge.cameraChanged(state: current.isRunning ? "ready" : "error",
                                              message: current.isRunning ? "Camera ready" : "Camera did not start. Retry or use Library.")
                }
            } catch {
                DispatchQueue.main.async {
                    guard let self, self.generation == token else { return }
                    self.bridge.cameraChanged(state: "error", message: "Camera unavailable. Retry or use Library.")
                }
            }
        }
    }

    private func pauseCamera() {
        let resume = cameraActive
        stopCamera()
        cameraActive = resume
    }
    private func stopCamera() {
        cameraActive = false
        cameraReady = false
        takingPhoto = false
        photoGenerations.removeAll()
        generation = UUID()
        let old = session
        session = nil
        output = nil
        preview.previewLayer.session = nil
        sessionQueue.async { old?.stopRunning() }
        bridge.cameraChanged(state: "stopped", message: "Camera stopped")
    }

    private func takePhoto() {
        guard cameraReady, !takingPhoto, let output else { return }
        takingPhoto = true
        bridge.cameraChanged(state: "capturing", message: "Taking photo…")
        let settings = AVCapturePhotoSettings(format: [AVVideoCodecKey: AVVideoCodecType.jpeg])
        if let connection = output.connection(with: .video), connection.isVideoOrientationSupported {
            switch host?.view.window?.windowScene?.interfaceOrientation {
            case .landscapeLeft: connection.videoOrientation = .landscapeLeft
            case .landscapeRight: connection.videoOrientation = .landscapeRight
            case .portraitUpsideDown: connection.videoOrientation = .portraitUpsideDown
            default: connection.videoOrientation = .portrait
            }
        }
        let token = generation
        let id = settings.uniqueID
        photoGenerations[id] = token
        output.capturePhoto(with: settings, delegate: self)
        DispatchQueue.main.asyncAfter(deadline: .now() + 25) { [weak self] in
            guard let self, generation == token, photoGenerations.removeValue(forKey: id) != nil else { return }
            takingPhoto = false
            bridge.cameraChanged(state: "ready", message: "No photo arrived — try again or use Library")
        }
    }

    nonisolated func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        let id = photo.resolvedSettings.uniqueID
        DispatchQueue.main.async { [weak self] in
            guard let self, let token = photoGenerations.removeValue(forKey: id) else { return }
            DispatchQueue.global(qos: .userInitiated).async { [weak self] in
                let jpeg = error == nil ? photo.fileDataRepresentation().flatMap(Self.boundedJPEG) : nil
                DispatchQueue.main.async {
                    guard let self, cameraActive, generation == token else { return }
                    takingPhoto = false
                    bridge.cameraChanged(state: "ready", message: jpeg == nil ? "Photo failed — try again" : "Camera ready")
                    if let jpeg { bridge.cameraPhoto(data: jpeg) }
                }
            }
        }
    }

    private func pickPhotos(_ limit: Int) {
        guard pickerID == nil, let host, host.presentedViewController == nil else {
            bridge.photosSelected(photos: [], error: "Close the current dialog and try Library again.")
            return
        }
        var configuration = PHPickerConfiguration(photoLibrary: .shared())
        configuration.filter = .images
        configuration.selectionLimit = max(1, min(12, limit))
        let controller = PHPickerViewController(configuration: configuration)
        controller.delegate = self
        pickerID = UUID()
        picker = controller
        host.present(controller, animated: true) { [weak self, weak controller] in
            controller?.presentationController?.delegate = self
        }
    }
    func presentationControllerDidDismiss(_ presentationController: UIPresentationController) {
        guard pickerID != nil, presentationController.presentedViewController is PHPickerViewController else { return }
        pickerID = nil
        picker = nil
        bridge.photosSelected(photos: [], error: nil)
    }
    private func cancelPicker() {
        pickerID = nil
        picker?.dismiss(animated: true)
        picker = nil
    }
    func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
        guard let token = pickerID else { return }
        picker.dismiss(animated: true)
        self.picker = nil
        if results.isEmpty {
            pickerID = nil
            bridge.photosSelected(photos: [], error: nil)
            return
        }
        let group = DispatchGroup()
        let lock = NSLock()
        var photos = [Data?](repeating: nil, count: results.count)
        for (index, result) in results.enumerated() {
            group.enter()
            result.itemProvider.loadFileRepresentation(forTypeIdentifier: UTType.image.identifier) { url, _ in
                defer { group.leave() }
                // Provider URLs are temporary: consume inside this callback, not after it.
                guard let url, let values = try? url.resourceValues(forKeys: [.fileSizeKey]),
                      let size = values.fileSize, size <= 25 * 1024 * 1024,
                      let data = try? Data(contentsOf: url), let jpeg = Self.boundedJPEG(data) else { return }
                lock.lock(); photos[index] = jpeg; lock.unlock()
            }
        }
        group.notify(queue: .main) { [weak self] in
            guard let self, self.pickerID == token else { return }
            self.pickerID = nil
            if photos.contains(where: { $0 == nil }) {
                self.bridge.photosSelected(photos: [], error: "A selected image could not be read. Try another photograph.")
            } else {
                self.bridge.photosSelected(photos: photos.compactMap { $0 }, error: nil)
            }
        }
    }

    /// ImageIO downsamples before decoding; honours orientation without loading a huge bitmap.
    nonisolated static func boundedJPEG(_ data: Data) -> Data? {
        guard !data.isEmpty, data.count <= 25 * 1024 * 1024,
              let source = CGImageSourceCreateWithData(data as CFData, nil),
              let props = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any],
              let width = props[kCGImagePropertyPixelWidth] as? Int,
              let height = props[kCGImagePropertyPixelHeight] as? Int,
              width > 0, height > 0, width <= 24000, height <= 24000,
              Int64(width) * Int64(height) <= 48_000_000,
              let image = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                kCGImageSourceCreateThumbnailFromImageAlways: true,
                kCGImageSourceCreateThumbnailWithTransform: true,
                kCGImageSourceThumbnailMaxPixelSize: 1600,
                kCGImageSourceShouldCacheImmediately: true
              ] as CFDictionary) else { return nil }
        return UIImage(cgImage: image).jpegData(compressionQuality: 0.88)
    }
}

private enum MediaFailure: Error { case unavailable }
private final class CameraPreview: UIView {
    override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
    var previewLayer: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
    override init(frame: CGRect) { super.init(frame: frame); previewLayer.videoGravity = .resizeAspectFill }
    required init?(coder: NSCoder) { super.init(coder: coder); previewLayer.videoGravity = .resizeAspectFill }
    override func layoutSubviews() {
        super.layoutSubviews()
        guard let connection = previewLayer.connection, connection.isVideoOrientationSupported else { return }
        switch window?.windowScene?.interfaceOrientation {
        case .landscapeLeft: connection.videoOrientation = .landscapeLeft
        case .landscapeRight: connection.videoOrientation = .landscapeRight
        case .portraitUpsideDown: connection.videoOrientation = .portraitUpsideDown
        default: connection.videoOrientation = .portrait
        }
    }
}
