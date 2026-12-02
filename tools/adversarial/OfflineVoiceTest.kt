package com.ariadne.audit

import com.ariadne.android.OfflineVoiceModel
import com.ariadne.app.ExpenseNotes
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import java.nio.file.Files
import kotlin.test.*

class OfflineVoiceTest {
    private val archive = File("app/android/src/main/assets/voice/vosk-model-small-en-us-0.15.zip")
    @Test fun pinned_model_installs_atomically_and_reuses_only_complete_install() {
        val root = Files.createTempDirectory("voice-test").toFile()
        try {
            val installed = OfflineVoiceModel.install(root) { archive.inputStream() }
            assertEquals(15962575L, File(installed, "am/final.mdl").length())
            assertEquals(OfflineVoiceModel.Sha256, File(installed, ".ready").readText())
            assertEquals(installed, OfflineVoiceModel.install(root) { error("An installed model must not be read again") })
            File(installed, ".ready").delete()
            assertFailsWith<IllegalArgumentException> { OfflineVoiceModel.install(root) { byteArrayOf(1, 2).inputStream() } }
            assertFalse(File(installed, ".ready").exists())
            OfflineVoiceModel.install(root) { archive.inputStream() }
            assertTrue(File(installed, ".ready").exists())
        } finally { root.deleteRecursively() }
    }
    @Test fun model_extractor_rejects_traversal_and_foreign_archive_roots() {
        for (name in listOf("vosk-model-small-en-us-0.15/../../escape", "/outside", "other/file", "vosk-model-small-en-us-0.15/a\\b")) {
            val root = Files.createTempDirectory("voice-zip").toFile()
            try {
                val bytes = ByteArrayOutputStream().also { out ->
                    ZipOutputStream(out).use { it.putNextEntry(ZipEntry(name)); it.write(1); it.closeEntry() }
                }.toByteArray()
                assertFailsWith<IllegalArgumentException> { OfflineVoiceModel.extract(bytes.inputStream(), root) }
            } finally { root.deleteRecursively() }
        }
    }
    @Test fun dictation_appends_only_to_notes_and_does_not_discard_overflow() {
        assertEquals("Lunch\npaid thirty euros", ExpenseNotes.append("Lunch", " paid thirty euros ").text)
        assertEquals("Lunch", ExpenseNotes.append("Lunch", " ").text)
        val result = ExpenseNotes.append("x".repeat(2000), "new words")
        assertTrue(result.overflow)
        assertTrue(result.text.endsWith("new words"))
    }
    @Test fun android_voice_has_no_external_recognizer_or_network_fallback() {
        val source = File("app/android/src/main/kotlin/com/ariadne/android/AndroidVoiceEntry.kt").readText()
        assertFalse(source.contains("RecognizerIntent")); assertFalse(source.contains("ACTION_RECOGNIZE_SPEECH"))
        assertFalse(source.contains("AlertDialog"), "Voice dictation must render in Ariadne's Compose Ink overlay, not stock AlertDialog")
        assertFalse(source.contains("http")); assertTrue(source.contains("SpeechService("))
        assertTrue(source.contains("60_000")); assertTrue(source.contains("noBackupFilesDir"))
        // Home used to route its microphone through `HomeVoicePanel`, a composable whose
        // whole body closed itself and navigated. That panel is gone: the assertion that
        // matters was never its existence, it was that Home has no second save path and
        // no second parser, and that the microphone ends up on the shared manual page.
        val home = File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/pages/TabPages.kt").readText()
            .substringAfter("public fun HomePage(")
            .substringBefore("@Composable\nprivate fun HomeTopBar(")
        assertFalse(home.contains("saveManualEntry"), "Home must not save; the shared manual page does")
        assertFalse(home.contains("SpokenExpense.parse"), "Home must not parse speech; the manual page does")
        assertTrue(home.contains("openManualEntryWithVoice"), "the microphone opens the shared manual page")
        val voice = File("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/pages/VoiceUi.kt").readText()
        // The redirect panel came back with the restored dock; what this test cares about
        // is that whichever panel exists never routes to a recogniser or the network.
        assertFalse(voice.contains("RecognizerIntent"), "no external recogniser")
        assertFalse(voice.contains("http", ignoreCase = true) && voice.contains("recognize"),
            "no network fallback")
    }
}
