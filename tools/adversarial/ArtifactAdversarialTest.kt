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
}
