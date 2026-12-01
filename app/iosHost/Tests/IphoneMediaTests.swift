import XCTest
import UIKit
import ImageIO
@testable import AriadneHost

final class IphoneMediaTests: XCTestCase {
    func testPrivatePhotoRoundTripAndTraversalRefusal() throws {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: root) }
        let files = IphonePhotoFiles(root: root)
        let bytes = Data([1, 2, 3, 4])
        let path = try XCTUnwrap(files.write("trip/2026-11-28/photo.jpg", data: bytes))
        XCTAssertEqual(files.read(path), bytes)
        XCTAssertNil(files.write("trip/2026-11-28/photo.jpg", data: Data([9])))
        XCTAssertNil(files.write("../../escaped.jpg", data: bytes))
        XCTAssertNil(files.read(root.deletingLastPathComponent().appendingPathComponent("escaped.jpg").path))
        XCTAssertEqual(files.remove(path), "")
        XCTAssertNil(files.read(path))
        XCTAssertEqual(files.remove(path), "", "Deleting an absent photo is idempotent")
        let values = try root.resourceValues(forKeys: [.isExcludedFromBackupKey])
        XCTAssertEqual(values.isExcludedFromBackup, true)
    }

    func testPhotoStorageRefusesSymlinkEscape() throws {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        let outside = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        try FileManager.default.createDirectory(at: outside, withIntermediateDirectories: true)
        defer {
            try? FileManager.default.removeItem(at: root)
            try? FileManager.default.removeItem(at: outside)
        }
        try FileManager.default.createSymbolicLink(at: root.appendingPathComponent("trip"), withDestinationURL: outside)
        XCTAssertNil(IphonePhotoFiles(root: root).write("trip/2026-11-28/photo.jpg", data: Data([1])))
    }

    @MainActor
    func testImageConversionBoundsOutputAndRejectsInvalidInput() throws {
        XCTAssertNil(IphoneMedia.boundedJPEG(Data()))
        XCTAssertNil(IphoneMedia.boundedJPEG(Data([1, 2, 3])))
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let image = UIGraphicsImageRenderer(size: CGSize(width: 2000, height: 1000), format: format).image { ctx in
            UIColor.red.setFill()
            ctx.fill(CGRect(x: 0, y: 0, width: 2000, height: 1000))
        }
        let encoded = try XCTUnwrap(IphoneMedia.boundedJPEG(try XCTUnwrap(image.pngData())))
        let decoded = try XCTUnwrap(UIImage(data: encoded))
        XCTAssertEqual(decoded.size.width, 1600)
        XCTAssertEqual(decoded.size.height, 800)
    }

    func testFrankfurterURLAllowlistRefusesUntrustedHostsAndSchemes() {
        XCTAssertNotNil(IphoneMedia.isAllowedFrankfurterURL("https://api.frankfurter.dev/v2/rates?base=EUR&quotes=INR,JPY"))
        XCTAssertNotNil(IphoneMedia.isAllowedFrankfurterURL("https://api.frankfurter.dev/v2/rates?base=JPY&quotes=INR&date=2026-11-28"))
        XCTAssertNil(IphoneMedia.isAllowedFrankfurterURL("http://api.frankfurter.dev/v2/rates?base=EUR&quotes=INR"))
        XCTAssertNil(IphoneMedia.isAllowedFrankfurterURL("https://evil.example/v2/rates?base=EUR&quotes=INR"))
        XCTAssertNil(IphoneMedia.isAllowedFrankfurterURL("https://api.frankfurter.dev/v2/rates?base=EUR&quotes=INR#frag"))
        // The old v1 host is gone from the allowlist: it prices only thirty currencies
        // and answers a request for the rest with a 200 that omits them.
        XCTAssertNil(IphoneMedia.isAllowedFrankfurterURL("https://api.frankfurter.app/latest?from=EUR&to=INR"))
    }
}
