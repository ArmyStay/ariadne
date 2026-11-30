package com.ariadne.audit

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.*

class ArtifactAdversarialTest {
    @Test fun dock_enters_capture_even_before_camera_permission_instead_of_launching_import() {
        // Wiring regression: model tests alone cannot catch the shell bypassing openCapture.
        val shell = File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/AriadneApp.kt").readText()
        assertTrue(Regex("onCapture\\s*=\\s*\\{\\s*model\\.openCapture\\(\\)\\s*}").containsMatchIn(shell),
            "The centre dock action must always open the existing capture surface")
        assertFalse(shell.contains("rememberPhotoImport"), "Library must not be launched by the shell")
        assertFalse(shell.contains("cameraAvailable"), "Permission cannot gate entry to its own request screen")
        val overlay = File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/pages/CaptureOverlay.kt").readText()
        assertTrue(overlay.contains("live = true"), "Enter the platform preview even before permission")
        assertTrue(overlay.contains("rememberPhotoImportMany("), "Keep Library as a separate overlay action")
        assertTrue(overlay.contains("LocalWearableCapture.current"), "Keep the existing Meta controls")
    }

    @Test fun capture_surface_exposes_manual_and_date_and_never_fakes_a_failed_glasses_photo() {
        val overlay = File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/pages/CaptureOverlay.kt").readText()
        assertTrue(overlay.contains("model::skipPhotoAndEnterManually"))
        assertTrue(overlay.contains("model.chooseShutterDay(day)"))
        assertTrue(overlay.contains("model.capturePhoto(frame)"))
        assertTrue(overlay.contains("model.photoCaptureUnavailable("))
        assertFalse(overlay.contains("capturePlaceholder("))
        val entry = File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/pages/CapturePage.kt").readText()
        assertTrue(entry.contains("CaptureOverlay("), "Direct capture must use the same connected surface")
        val camera = File("app/android/src/main/kotlin/com/ariadne/android/AndroidCamera.kt").readText()
        assertTrue(camera.contains("ActivityResultContracts.RequestPermission()"))
        assertTrue(camera.contains("ACTION_APPLICATION_DETAILS_SETTINGS"))
        assertTrue(camera.contains("Lifecycle.Event.ON_RESUME"))
        assertFalse(camera.contains(".background(paper.bg)"), "Never draw a white paper card inside the dark camera viewfinder")
        assertTrue(camera.contains("promptPending"), "Suppress fallback buttons while the system permission prompt is open")
        assertTrue(camera.contains("if (!session.active) return@addListener"), "Late CameraX startup must not reopen a dismissed camera")
        val activity = File("app/android/src/main/kotlin/com/ariadne/android/MainActivity.kt").readText()
        assertTrue(activity.contains("Wearables.RequestPermissionContract()"))
        assertTrue(activity.contains("wearable.onBluetoothPermissionResult(granted)"))
        assertTrue(activity.contains("wearable.close()"))
        val glasses = File("app/android/src/main/kotlin/com/ariadne/android/AndroidWearableCapture.kt").readText()
        assertTrue(glasses.contains("connected = state == StreamState.STREAMING"),
            "A stream-start request is not proof of a connected camera")
        assertTrue(glasses.contains("Wearables.checkPermissionStatus(Permission.CAMERA)"))
        assertTrue(glasses.contains("sessionJob?.cancel()") && glasses.contains("streamJob?.cancel()"))
    }

    @Test fun iphone_host_installs_real_media_providers_and_builds_the_swift_app() {
        val host = File("app/ios/src/iosMain/kotlin/com/ariadne/ios/MainViewController.kt").readText()
        for (provider in listOf("LocalCamera", "LocalPhotoPicker", "LocalWearableCapture", "LocalPhotoImageRenderer"))
            assertTrue(host.contains("$provider provides"), "Missing iPhone provider: $provider")
        assertTrue(host.contains("IosPhotoFiles(media)"))
        val media = File("app/iosHost/Sources/IphoneMedia.swift").readText()
        for (contract in listOf("AVCaptureDevice.requestAccess", "PHPickerViewController", "cameraPhoto(data:", "photosSelected(photos:", "CGImageSourceCreateThumbnailAtIndex"))
            assertTrue(media.contains(contract), "Missing iPhone media path: $contract")
        val glasses = File("app/iosHost/Sources/IphoneGlasses.swift").readText()
        for (contract in listOf("import MWDATCamera", "requestPermission(.camera)", "photoDataPublisher", "state == .streaming", "handleUrl(url)"))
            assertTrue(glasses.contains(contract), "Missing iOS Meta path: $contract")
        val plist = File("app/iosHost/Info.plist").readText()
        assertTrue(plist.contains("NSCameraUsageDescription"))
        assertTrue(plist.contains("NSBluetoothAlwaysUsageDescription"))
        assertTrue(plist.contains("<key>OptOut</key><true/>"))
        assertTrue(plist.contains("<key>CADisableMinimumFrameDurationOnPhone</key><true/>"),
            "Compose UIKit PlistSanityCheck requires CADisableMinimumFrameDurationOnPhone on ProMotion iPhones")
        assertFalse(plist.contains("NSPhotoLibraryUsageDescription"), "PHPicker needs no blanket library access")
        val ci = File(".github/workflows/ci.yml").readText()
        assertTrue(ci.contains("xcodebuild -project app/iosHost/Ariadne.xcodeproj"))
        assertTrue(ci.contains("build-for-testing"), "Framework compilation alone does not build the native host")
    }

    @Test fun ios_verification_harness_handles_boot_failures_and_does_not_fake_launch_evidence() {
        val log = Files.createTempFile("ariadne-ios-harness-", ".log").toFile()
        val child = ProcessBuilder("python3", "-m", "unittest", "discover", "-s", "tools", "-p", "ios_verify_test.py")
            .redirectErrorStream(true).redirectOutput(log).start()
        try {
            assertTrue(child.waitFor(30, TimeUnit.SECONDS), "iOS harness tests timed out")
            assertEquals(0, child.exitValue(), log.readText())
        } finally { child.destroyForcibly(); log.delete() }
        val ci = File(".github/workflows/ci.yml").readText()
        assertTrue(ci.contains(":app:ios:linkDebugFrameworkIosSimulatorArm64"))
        assertTrue(ci.contains("run: bash tools/ios-verify.sh"))
        assertTrue(ci.contains("name: Upload iOS screenshots and verification logs even on failure\n        if: always()"))
    }

    @Test fun platform_sources_have_no_committed_merge_markers_and_android_mock_is_explicit() {
        val marker = Regex("(?m)^(<{7}|={7}|>{7})(?: |$)")
        for (root in listOf("app", "ui", "core", "tools")) {
            File(root).walkTopDown().onEnter { it.name !in setOf("build", "node_modules", ".gradle", "__pycache__") }
                .filter { it.extension in setOf("kt", "kts", "swift", "py", "sh") }.forEach { file ->
                    assertFalse(marker.containsMatchIn(file.readText()), "Committed merge marker in ${file.path}")
                }
        }
        val wearable = File("app/android/src/main/kotlin/com/ariadne/android/AndroidWearableCapture.kt").readText()
        assertTrue(wearable.contains("if (_mockConnected && BuildConfig.DEBUG)"))
        assertTrue(wearable.contains("Mock connected — debug only"))
        assertTrue(wearable.contains("stream.capturePhoto().fold("), "Real capture must use the typed DAT result")
        val activity = File("app/android/src/main/kotlin/com/ariadne/android/MainActivity.kt").readText()
        assertTrue(activity.contains("mwdat_ui_testing"), "Keep main's explicit debug intent")
    }

    @Test fun emulator_runner_uses_bash_and_preserves_gradle_failure_through_tee() {
        val ci = File(".github/workflows/ci.yml").readText()
        assertTrue(ci.contains("script: bash tools/android-migration-test.sh"))
        val log = Files.createTempFile("ariadne-migration-shell-", ".log").toFile()
        val process = ProcessBuilder("python3", "tools/android_migration_test.py")
            .redirectErrorStream(true).redirectOutput(log).start()
        try {
            assertTrue(process.waitFor(15, TimeUnit.SECONDS))
            assertEquals(0, process.exitValue(), log.readText())
        } finally { process.destroyForcibly(); log.delete() }
    }

    @Test fun android_migration_fixture_is_loaded_from_the_test_apk_not_the_target_apk() {
        val test = File("app/android/src/androidTest/kotlin/com/ariadne/android/AndroidDatabaseMigrationTest.kt").readText()
        assertTrue(test.contains("InstrumentationRegistry.getInstrumentation().context.assets"))
        assertTrue(test.contains("ApplicationProvider.getApplicationContext<Context>()"),
            "Database operations still belong to the target app")
        val packaged = File("app/android/src/androidTest/assets/migration/baseline-v1.sql")
        assertEquals(File("tools/storecheck/baseline-v1.sql").readText(), packaged.readText())
        assertFalse(File("app/android/src/main/assets/migration/baseline-v1.sql").exists())
    }

    @Test fun readme_doorway_is_seeded_and_checked_without_a_route_override() {
        val readme = File("README.md").readText()
        assertTrue(readme.contains("[**Open the app in your browser**](https://armystay.github.io/ariadne/?seed=demo)"))
        val browser = File("tools/demo-browser/doorway.mjs").readText()
        assertTrue(browser.contains("browser.newContext("))
        assertTrue(browser.contains("page.goto(url,"))
        assertTrue(browser.contains("initial.cookies.length || initial.origins.length"))
        assertTrue(browser.contains("headline.searchParams.has('page')"))
        assertTrue(browser.contains("ariadneReminderOpen !== 'false'"))
        assertTrue(File("tools/demo-browser/check.mjs").readText().contains("await checkDoorways(browser,"))
        assertTrue(File(".github/workflows/pages.yml").readText().contains("node tools/demo-browser/doorway.mjs"))
    }

    @Test fun offline_worker_and_release_metadata_have_executable_regression_tests() {
        for (command in listOf(listOf("node", "--test", "tools/pwa_test.mjs"),
            listOf("python3", "tools/release_metadata_test.py"))) {
            val log = Files.createTempFile("ariadne-product-gate-", ".log").toFile()
            val child = ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log).start()
            try {
                assertTrue(child.waitFor(20, TimeUnit.SECONDS))
                assertEquals(0, child.exitValue(), log.readText())
            } finally { child.destroyForcibly(); log.delete() }
        }
        val browser = File("tools/demo-browser/check.mjs").readText()
        assertTrue(browser.contains("await checkOfflineLaunch(browser,"))
        val offline = File("tools/demo-browser/offline.mjs").readText()
        assertTrue(offline.contains("context.setOffline(true)"))
        assertTrue(offline.contains("page.reload("))
    }

    @Test fun release_identity_is_private_and_apk_is_verified_without_debug_fallback() {
        val log = Files.createTempFile("ariadne-signing-ignore-", ".log").toFile()
        val child = ProcessBuilder("git", "check-ignore", "keystore.properties", "ariadne-release.jks", "private.keystore")
            .redirectErrorStream(true).redirectOutput(log).start()
        try {
            assertTrue(child.waitFor(5, TimeUnit.SECONDS))
            assertEquals(0, child.exitValue(), log.readText())
            assertEquals(3, log.readLines().size)
        } finally { child.destroyForcibly(); log.delete() }
        val gradle = File("app/android/build.gradle.kts").readText()
        assertTrue(gradle.contains("dependsOn(validateReleaseSigning)"))
        assertTrue(gradle.contains("isDebuggable = false"))
        assertTrue(gradle.contains("isMinifyEnabled = false"))
        assertFalse(gradle.contains("signingConfigs.getByName(\"debug\")"))
        val release = File(".github/workflows/release.yml").readText()
        assertTrue(release.contains("tools/verify-release-apk.sh"))
        assertTrue(release.contains("--draft --verify-tag"))
        assertFalse(release.contains("--clobber"))
        assertTrue(File(".github/workflows/ci.yml").readText().contains("bash tools/release-smoke.sh"))
    }

    @Test fun android_widget_imports_resolve_content_and_compose_units() {
        val widget = File("app/android/src/main/kotlin/com/ariadne/android/AriadneWidget.kt").readText()
        assertTrue(widget.contains("import androidx.glance.appwidget.provideContent"))
        assertTrue(widget.contains("import androidx.compose.ui.unit.dp"))
        assertTrue(widget.contains("import androidx.compose.ui.unit.sp"))
        assertTrue(widget.contains("Bone.Paper") && widget.contains("Bone.Ink") && widget.contains("Bone.Blue"),
            "Homescreen widget must use Ariadne's shared Bone Ink palette")
        assertFalse(widget.contains("0xFFF6F2E8"), "Legacy sepia hex must not reappear in widget")
        assertFalse(widget.contains("import androidx.glance.appwidget provideContent"))
        assertFalse(widget.contains("import androidx.glance.unit.dp"))
    }

    @Test fun responsive_policy_follows_window_width_not_device_name() {
        for (width in listOf(320f, 390f, 600f, 820f, 900f)) {
            assertFalse(com.ariadne.app.ViewportPolicy.useWide(width))
        }
        for (width in listOf(901f, 1024f, 1366f, 1920f, 2560f)) {
            assertTrue(com.ariadne.app.ViewportPolicy.useWide(width))
        }
    }

    @Test fun real_sqlite_queries_survive_kill_boundaries() {
        val log = Files.createTempFile("ariadne-sqlite-probe-", ".log").toFile()
        val child = ProcessBuilder("python3", "tools/adversarial/sqlite_probe.py")
            .redirectErrorStream(true).redirectOutput(log).start()
        try {
            assertTrue(child.waitFor(20, TimeUnit.SECONDS), "SQLite probe timed out")
            assertEquals(0, child.exitValue(), log.readText())
        } finally { child.destroyForcibly(); log.delete() }
    }

    @Test fun manifest_gate_rejects_the_reported_missing_flag() {
        val text = File("app/android/src/main/AndroidManifest.xml").readText()
        for (hasFlag in listOf(true, false)) {
            val xml = Files.createTempFile("ariadne-manifest-", ".xml").toFile()
            val log = Files.createTempFile("ariadne-manifest-", ".log").toFile()
            xml.writeText(if (hasFlag) text else text.replace("android:usesPermissionFlags=\"neverForLocation\"", ""))
            val process = ProcessBuilder("python3", "tools/adversarial/check_manifest.py", xml.path)
                .redirectErrorStream(true).redirectOutput(log).start()
            try {
                assertTrue(process.waitFor(5, TimeUnit.SECONDS))
                assertEquals(hasFlag, process.exitValue() == 0, log.readText())
            } finally { process.destroyForcibly(); xml.delete(); log.delete() }
        }
    }
    @Test fun trips_stock_pack_is_ten_distinct_local_decodable_credited_images() {
        val root = File("core/design/src/commonMain/composeResources")
        val images = File(root, "drawable").listFiles()!!.filter { it.name.startsWith("trip_stock_") }.sortedBy { it.name }
        assertEquals(10, images.size)
        val credits = File(root, "files/trip-stock-credits.json").readText()
        val hashes = images.mapIndexed { index, file ->
            assertEquals("trip_stock_${index.toString().padStart(2, '0')}.jpg", file.name)
            val image = javax.imageio.ImageIO.read(file)
            assertNotNull(image, file.name)
            assertTrue(image.width >= 300 && image.height >= 300, file.name)
            val hash = java.security.MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                .joinToString("") { "%02x".format(it) }
            assertTrue(credits.contains(file.name) && credits.contains(hash), "Missing credit/checksum for ${file.name}")
            hash
        }
        assertEquals(10, hashes.distinct().size)
        assertTrue(images.sumOf { it.length() } < 1_000_000, "Stock pack should stay below 1 MB")
        assertTrue(credits.contains("https://www.pexels.com/license/"))
        val renderer = File("core/design/src/commonMain/kotlin/com/ariadne/design/TripStockPhoto.kt").readText()
        images.forEach { assertTrue(renderer.contains("Res.drawable.${it.nameWithoutExtension}")) }
        assertFalse(renderer.contains("http"), "Stock covers must render without a network request")
    }

    @Test fun manifest_gate_requires_optional_local_microphone_and_no_external_speech_service() {
        val text = File("app/android/src/main/AndroidManifest.xml").readText()
        val mutations = listOf(
            text.replace("<uses-permission android:name=\"android.permission.RECORD_AUDIO\" />", ""),
            text.replace("android.hardware.microphone\" android:required=\"false", "android.hardware.microphone\" android:required=\"true"),
            text.replace("</manifest>", "<queries><intent><action android:name=\"android.speech.RecognitionService\" /></intent></queries></manifest>"),
        )
        for (mutation in mutations) {
            val xml = Files.createTempFile("ariadne-mic-manifest-", ".xml").toFile()
            val log = Files.createTempFile("ariadne-mic-log-", ".txt").toFile()
            xml.writeText(mutation)
            val child = ProcessBuilder("python3", "tools/adversarial/check_manifest.py", xml.path)
                .redirectErrorStream(true).redirectOutput(log).start()
            try {
                assertTrue(child.waitFor(5, TimeUnit.SECONDS))
                assertNotEquals(0, child.exitValue(), "The mutated microphone contract should fail")
            } finally { child.destroyForcibly(); xml.delete(); log.delete() }
        }
    }

    @Test fun shared_ui_imports_are_unique_and_stats_avoids_jvm_sorted_map() {
        for (root in listOf("ui/app/src/commonMain", "core/design/src/commonMain")) {
            File(root).walkTopDown().filter { it.extension == "kt" }.forEach { file ->
                val imports = file.readLines().filter { it.startsWith("import ") }
                assertEquals(imports.distinct().size, imports.size, "Duplicate import in ${file.path}")
            }
        }
        assertFalse(File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/pages/StatsPage.kt")
            .readText().contains(".toSortedMap("), "Stats must compile on Wasm, not only JVM")
    }

    @Test fun rounded_containers_propagate_concentric_nested_corner_radii() {
        val leaves = File("core/design/src/commonMain/kotlin/com/ariadne/design/Leaves.kt").readText()
        val components = File("core/design/src/commonMain/kotlin/com/ariadne/design/Components.kt").readText()
        val capture = File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/pages/CaptureOverlay.kt").readText()
        val trips = File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/pages/TripsPage.kt").readText()
        val frame = File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/pages/FramePage.kt").readText()
        val indexHtml = File("app/wasm/src/wasmJsMain/resources/index.html").readText()

        assertTrue(leaves.contains("public fun nestedCornerRadius("))
        assertTrue(leaves.contains("LocalContainerInnerRadius provides childRadius"))
        assertTrue(components.contains("corner: Dp = LocalContainerInnerRadius.current ?: 2.dp"))
        assertEquals(
            2,
            Regex("corner: Dp = LocalContainerInnerRadius\\.current \\?: 2\\.dp").findAll(components).count(),
            "Both Action and OutlineAction must default to LocalContainerInnerRadius ?: 2.dp",
        )
        assertTrue(capture.contains("nestedCornerRadius(sheetRadius, sheetInset)"))
        assertTrue(capture.contains("nestedCornerRadius(cardRadius, cardInset)"))
        assertTrue(trips.contains("nestedCornerRadius(cardRadius, cardInset)"))
        assertTrue(trips.contains("nestedCornerRadius(imageRadius, badgeInset)"))
        assertTrue(frame.contains("nestedCornerRadius(outerRadius, inset)"))
        assertTrue(indexHtml.contains("calc(var(--card-radius) - var(--card-padding))"))
    }

}
