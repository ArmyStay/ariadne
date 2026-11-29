import Ariadne
import Foundation

/// Private, durable photos with the same trip/day/id layout and deletion journal
/// as the desktop/Android stores. Never writes to the user's Photos library.
final class IphonePhotoFiles {
    private let root: URL
    private let manager = FileManager.default
    private let lock = NSRecursiveLock()

    init(root: URL? = nil) {
        let support = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        self.root = (root ?? support.appendingPathComponent("AriadnePhotos", isDirectory: true)).standardizedFileURL.resolvingSymlinksInPath()
    }

    func install(on bridge: IosMediaBridge) {
        bridge.writeFile = { [self] relative, data in write(relative, data: data as Data) ?? "" }
        bridge.readFile = { [self] path in read(path) }
        bridge.removeFile = { [self] path in remove(path) }
        bridge.deletionMarker = { [self] path, action in marker(path, action: action) }
        bridge.inventory = { [self] in inventory() }
    }

    private func safe(_ path: String) -> URL? {
        let candidate = URL(fileURLWithPath: path).standardizedFileURL
        guard candidate.path.hasPrefix(root.path + "/"),
              candidate.resolvingSymlinksInPath().path == candidate.path,
              root.resolvingSymlinksInPath().path == root.path else { return nil }
        return candidate
    }
    private func prepare() throws {
        try manager.createDirectory(at: root, withIntermediateDirectories: true)
        var location = root
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try location.setResourceValues(values)
    }

    func write(_ relative: String, data: Data) -> String? {
        lock.lock(); defer { lock.unlock() }
        do {
            try prepare()
            guard !relative.hasPrefix("/"), !relative.split(separator: "/").contains(".."),
                  !data.isEmpty, data.count <= 25 * 1024 * 1024,
                  let final = safe(root.appendingPathComponent(relative).path),
                  !manager.fileExists(atPath: final.path) else { return nil }
            try manager.createDirectory(at: final.deletingLastPathComponent(), withIntermediateDirectories: true)
            guard let part = safe(final.appendingPathExtension("part").path) else { return nil }
            try data.write(to: part, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
            let handle = try FileHandle(forWritingTo: part)
            try handle.synchronize()
            try handle.close()
            try manager.moveItem(at: part, to: final)
            return final.path
        } catch { return nil }
    }
    func read(_ path: String) -> Data? {
        lock.lock(); defer { lock.unlock() }
        guard let file = safe(path),
              let size = try? file.resourceValues(forKeys: [.fileSizeKey]).fileSize,
              size <= 25 * 1024 * 1024 else { return nil }
        return try? Data(contentsOf: file)
    }
    func remove(_ path: String) -> String {
        lock.lock(); defer { lock.unlock() }
        guard let file = safe(path) else { return "Photo path is outside private storage" }
        do {
            if manager.fileExists(atPath: file.path) { try manager.removeItem(at: file) }
            return ""
        } catch { return error.localizedDescription }
    }
    private func marker(_ path: String, action: String) -> String {
        lock.lock(); defer { lock.unlock() }
        guard let photo = safe(path), let marker = safe(photo.path + ".delete") else { return "Unsafe photo path" }
        do {
            if action == "mark" {
                try prepare()
                try manager.createDirectory(at: marker.deletingLastPathComponent(), withIntermediateDirectories: true)
                try Data().write(to: marker, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
                let handle = try FileHandle(forWritingTo: marker)
                try handle.synchronize(); try handle.close()
            } else if action == "finish" {
                if manager.fileExists(atPath: marker.path) { try manager.removeItem(at: marker) }
            } else { return "Unknown deletion action" }
            return ""
        } catch { return error.localizedDescription }
    }
    private func inventory() -> [String] {
        lock.lock(); defer { lock.unlock() }
        guard let entries = manager.enumerator(at: root,
            includingPropertiesForKeys: [.isRegularFileKey, .isSymbolicLinkKey, .fileSizeKey, .contentModificationDateKey]) else { return [] }
        var result: [String] = []
        for case let url as URL in entries {
            guard let file = safe(url.path),
                  let info = try? file.resourceValues(forKeys: [.isRegularFileKey, .isSymbolicLinkKey, .fileSizeKey, .contentModificationDateKey]),
                  info.isSymbolicLink != true else { entries.skipDescendants(); continue }
            guard info.isRegularFile == true else { continue }
            if file.pathExtension == "part" { try? manager.removeItem(at: file); continue }
            let millis = Int64((info.contentModificationDate ?? Date()).timeIntervalSince1970 * 1000)
            result.append("\(file.path)\t\(millis)\t\(info.fileSize ?? 0)")
        }
        return result
    }
}
