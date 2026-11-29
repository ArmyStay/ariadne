package com.ariadne.audit

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.*

class ArtifactAdversarialTest {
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

}
