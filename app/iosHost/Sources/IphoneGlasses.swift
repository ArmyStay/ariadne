import Ariadne
import Foundation
import MWDATCore
import MWDATCamera

/// DAT 1.1.0's native iOS registration, permissions and camera stream. Not an Android shim.
@MainActor
final class IphoneGlasses {
    private let bridge: IosMediaBridge
    private var configured = false
    private var session: DeviceSession?
    private var camera: Camera?
    private let tokens = ListenerTokenBag()
    private var connectionTask: Task<Void, Never>?
    private var permissionTask: Task<Void, Never>?
    private var timeoutTask: Task<Void, Never>?
    private var photoTimeout: Task<Void, Never>?
    private var generation = UUID()
    private var streaming = false
    private var photoPending = false

    init(bridge: IosMediaBridge) {
        self.bridge = bridge
        bridge.connectGlasses = { [weak self] in self?.connect() }
        bridge.disconnectGlasses = { [weak self] in self?.disconnect() }
        bridge.takeGlassesPhoto = { [weak self] in self?.capture() }
    }

    private func connect() {
        guard connectionTask == nil, session == nil else { return }
        disconnect()
        let attempt = generation
        bridge.glassesChanged(state: "connecting", message: "Connecting through Meta AI")
        self.timeoutTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 90_000_000_000)
            guard !Task.isCancelled, let self, self.generation == attempt, !self.streaming else { return }
            self.fail("No glasses answered. Check Meta AI and try again.")
        }
        connectionTask = Task { [weak self] in
            guard let self else { return }
            do {
                if !self.configured { try Wearables.configure(); self.configured = true }
                let wearables = Wearables.shared
                if wearables.registrationState != .registered {
                    try await wearables.startRegistration()
                    for await state in wearables.registrationStateStream() {
                        if Task.isCancelled || self.generation != attempt { return }
                        if state == .registered { break }
                    }
                }
                guard !Task.isCancelled, self.generation == attempt else { return }
                let session = try wearables.createSession(deviceSelector: AutoDeviceSelector(wearables: wearables))
                self.session = session
                session.statePublisher.listen { [weak self] state in
                    Task { @MainActor in
                        guard let self, self.generation == attempt else { return }
                        if state == .started { self.authorizeAndStart(attempt) }
                        if state == .stopped { self.fail("Glasses disconnected. Connect again or use the phone.") }
                    }
                }.store(in: self.tokens)
                session.errorPublisher.listen { [weak self] error in
                    Task { @MainActor in
                        guard let self, self.generation == attempt else { return }
                        self.fail("Glasses connection failed: \(error.description)")
                    }
                }.store(in: self.tokens)
                try session.start()
            } catch {
                if self.generation == attempt && !Task.isCancelled { self.fail("Could not connect through Meta AI: \(error.localizedDescription)") }
            }
        }
    }

    private func authorizeAndStart(_ attempt: UUID) {
        guard permissionTask == nil, camera == nil else { return }
        permissionTask = Task { [weak self] in
            guard let self else { return }
            do {
                let wearables = Wearables.shared
                if try await wearables.checkPermissionStatus(.camera) != .granted {
                    self.bridge.glassesChanged(state: "connecting", message: "Allow glasses camera access in Meta AI")
                    guard try await wearables.requestPermission(.camera) == .granted else {
                        if self.generation == attempt { self.fail("Glasses camera access declined. Phone, Library and manual entry still work.") }
                        return
                    }
                }
                guard self.generation == attempt, !Task.isCancelled, let session = self.session else { return }
                let config = StreamConfiguration(videoCodec: VideoCodec.hvc1,
                                                 resolution: StreamingResolution.low, frameRate: 24)
                guard let camera = try session.addCamera(config: config) else {
                    self.fail("Glasses camera was unavailable. Try connecting again."); return
                }
                self.camera = camera
                var wasActive = false
                camera.stream.statePublisher.listen { [weak self] state in
                    Task { @MainActor in
                        guard let self, self.generation == attempt else { return }
                        if state != .stopped { wasActive = true }
                        self.streaming = state == .streaming
                        if self.streaming {
                            self.timeoutTask?.cancel()
                            self.bridge.glassesChanged(state: "ready", message: "Connected")
                        } else if state == .stopped && wasActive {
                            self.fail("Glasses stream stopped. Connect again or use the phone.")
                        } else {
                            self.bridge.glassesChanged(state: "connecting", message: "Glasses stream paused or starting")
                        }
                    }
                }.store(in: self.tokens)
                camera.stream.errorPublisher.listen { [weak self] error in
                    Task { @MainActor in
                        guard let self, self.generation == attempt else { return }
                        self.fail("Glasses camera error: \(error.localizedDescription)")
                    }
                }.store(in: self.tokens)
                camera.stream.photoDataPublisher.listen { [weak self] photo in
                    let data = photo.data
                    DispatchQueue.global(qos: .userInitiated).async {
                        let jpeg = IphoneMedia.boundedJPEG(data)
                        DispatchQueue.main.async {
                            guard let self, self.generation == attempt, self.photoPending else { return }
                            self.photoPending = false
                            self.photoTimeout?.cancel()
                            self.bridge.glassesPhoto(data: jpeg)
                        }
                    }
                }.store(in: self.tokens)
                camera.stream.start()
            } catch {
                if self.generation == attempt && !Task.isCancelled { self.fail("Glasses camera could not start: \(error.localizedDescription)") }
            }
        }
    }

    private func capture() {
        guard streaming, !photoPending, let camera else { bridge.glassesPhoto(data: nil); return }
        photoPending = true
        let attempt = generation
        guard camera.stream.capturePhoto(format: .jpeg) else {
            photoPending = false; bridge.glassesPhoto(data: nil); return
        }
        self.photoTimeout = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 25_000_000_000)
            guard !Task.isCancelled, let self, self.generation == attempt, self.photoPending else { return }
            // Tear down on timeout so a late photo cannot satisfy a subsequent request.
            self.fail("No photograph arrived from the glasses. Reconnect and try again.")
        }
    }

    private func fail(_ message: String) {
        disconnect()
        bridge.glassesChanged(state: "error", message: message)
    }
    private func disconnect() {
        generation = UUID()
        connectionTask?.cancel(); connectionTask = nil
        permissionTask?.cancel(); permissionTask = nil
        timeoutTask?.cancel(); photoTimeout?.cancel()
        tokens.clear()
        camera?.stop(); camera = nil
        session?.stop(); session = nil
        streaming = false
        if photoPending { bridge.glassesPhoto(data: nil) }
        photoPending = false
        bridge.glassesChanged(state: "stopped", message: "Not paired")
    }
    func pauseForBackground() {
        // Do not interrupt the Meta AI registration/permission round trip. Active
        // streams are stopped rather than silently using a camera in the background.
        if streaming { disconnect() }
    }
    func handleURL(_ url: URL) -> Bool {
        guard configured, url.scheme == "ariadne",
              URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems?
                .contains(where: { $0.name == "metaWearablesAction" }) == true else { return false }
        Task {
            do { _ = try await Wearables.shared.handleUrl(url) }
            catch { self.fail("Meta AI could not complete the request: \(error.localizedDescription)") }
        }
        return true
    }
}
