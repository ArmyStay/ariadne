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
        bridge.connectGlasses = { [weak self] in self?.connect(); return KotlinUnit() }
        bridge.disconnectGlasses = { [weak self] in self?.disconnect(); return KotlinUnit() }
        bridge.takeGlassesPhoto = { [weak self] in self?.capture(); return KotlinUnit() }
    }

    private func connect() {
        guard connectionTask == nil, session == nil else { return }
        disconnect()
        let attempt = generation
        bridge.glassesChanged(state: "connecting", message: "Connecting through Meta AI")
        timeoutTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 90_000_000_000)
            guard !Task.isCancelled, let self, generation == attempt, !streaming else { return }
            fail("No glasses answered. Check Meta AI and try again.")
        }
        connectionTask = Task { [weak self] in
            guard let self else { return }
            do {
                if !configured { try Wearables.configure(); configured = true }
                let wearables = Wearables.shared
                if wearables.registrationState != .registered {
                    try await wearables.startRegistration()
                    for await state in wearables.registrationStateStream() {
                        if Task.isCancelled || generation != attempt { return }
                        if state == .registered { break }
                    }
                }
                guard !Task.isCancelled, generation == attempt else { return }
                let session = try wearables.createSession(deviceSelector: AutoDeviceSelector(wearables: wearables))
                self.session = session
                session.statePublisher.listen { [weak self] state in
                    Task { @MainActor in
                        guard let self, generation == attempt else { return }
                        if state == .started { authorizeAndStart(attempt) }
                        if state == .stopped { fail("Glasses disconnected. Connect again or use the phone.") }
                    }
                }.store(in: tokens)
                session.errorPublisher.listen { [weak self] error in
                    Task { @MainActor in
                        guard let self, generation == attempt else { return }
                        fail("Glasses connection failed: \(error.description)")
                    }
                }.store(in: tokens)
                try session.start()
            } catch {
                if generation == attempt && !Task.isCancelled { fail("Could not connect through Meta AI: \(error.localizedDescription)") }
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
                    bridge.glassesChanged(state: "connecting", message: "Allow glasses camera access in Meta AI")
                    guard try await wearables.requestPermission(.camera) == .granted else {
                        if generation == attempt { fail("Glasses camera access declined. Phone, Library and manual entry still work.") }
                        return
                    }
                }
                guard generation == attempt, !Task.isCancelled, let session else { return }
                let config = StreamConfiguration(videoCodec: VideoCodec.hvc1,
                                                 resolution: StreamingResolution.low, frameRate: 24)
                guard let camera = try session.addCamera(config: config) else {
                    fail("Glasses camera was unavailable. Try connecting again."); return
                }
                self.camera = camera
                var wasActive = false
                camera.stream.statePublisher.listen { [weak self] state in
                    Task { @MainActor in
                        guard let self, generation == attempt else { return }
                        if state != .stopped { wasActive = true }
                        streaming = state == .streaming
                        if streaming {
                            timeoutTask?.cancel()
                            bridge.glassesChanged(state: "ready", message: "Connected")
                        } else if state == .stopped && wasActive {
                            fail("Glasses stream stopped. Connect again or use the phone.")
                        } else {
                            bridge.glassesChanged(state: "connecting", message: "Glasses stream paused or starting")
                        }
                    }
                }.store(in: tokens)
                camera.stream.errorPublisher.listen { [weak self] error in
                    Task { @MainActor in
                        guard let self, generation == attempt else { return }
                        fail("Glasses camera error: \(error.localizedDescription)")
                    }
                }.store(in: tokens)
                camera.stream.photoDataPublisher.listen { [weak self] photo in
                    let data = photo.data
                    DispatchQueue.global(qos: .userInitiated).async {
                        let jpeg = IphoneMedia.boundedJPEG(data)
                        DispatchQueue.main.async {
                            guard let self, generation == attempt, photoPending else { return }
                            photoPending = false
                            photoTimeout?.cancel()
                            bridge.glassesPhoto(data: jpeg)
                        }
                    }
                }.store(in: tokens)
                camera.stream.start()
            } catch {
                if generation == attempt && !Task.isCancelled { fail("Glasses camera could not start: \(error.localizedDescription)") }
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
        photoTimeout = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 25_000_000_000)
            guard !Task.isCancelled, let self, generation == attempt, photoPending else { return }
            // Tear down on timeout so a late photo cannot satisfy a subsequent request.
            fail("No photograph arrived from the glasses. Reconnect and try again.")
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
            catch { fail("Meta AI could not complete the request: \(error.localizedDescription)") }
        }
        return true
    }
}
