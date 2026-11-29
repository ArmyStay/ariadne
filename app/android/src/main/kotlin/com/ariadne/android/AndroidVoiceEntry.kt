package com.ariadne.android

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ProgressBar
import androidx.core.content.ContextCompat
import com.ariadne.app.ui.pages.VoiceEntry
import com.ariadne.app.ui.pages.VoiceEntryPhase
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.util.concurrent.Executors

/** English dictation with a bundled model. Audio stays in memory and never leaves this process. */
public class AndroidVoiceEntry(private val activity: Activity) : VoiceEntry {
    public var requestPermission: (() -> Unit)? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private var destroyed = false
    private var pending: ((String?) -> Unit)? = null
    private var phaseChanged: ((VoiceEntryPhase) -> Unit)? = null
    private var dialog: AlertDialog? = null
    private var modelProgress: ProgressBar? = null
    private var service: SpeechService? = null
    private var recognizer: Recognizer? = null
    private var model: Model? = null
    private val words = mutableListOf<String>()
    override val available: Boolean get() = !destroyed && requestPermission != null

    override fun listen(onHeard: (String?) -> Unit) = listen({}, onHeard)

    override fun listen(onPhaseChanged: (VoiceEntryPhase) -> Unit, onHeard: (String?) -> Unit) {
        if (!available) { onHeard(null); return }
        cancel()
        pending = onHeard
        phaseChanged = onPhaseChanged
        onPhaseChanged(VoiceEntryPhase.PREPARING)
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermission?.invoke()
        } else prepare()
    }

    public fun onPermissionResult(granted: Boolean) {
        if (pending == null || destroyed) return
        if (granted) prepare() else fail("Microphone permission was denied. You can still type your note.")
    }

    private fun prepare() {
        val token = ++generation
        words.clear()
        val progress = ProgressBar(activity).apply { isIndeterminate = true }
        modelProgress = progress
        dialog = AlertDialog.Builder(activity)
            .setTitle("Offline voice · English")
            .setMessage("Warming the bundled model on this device. First use may take a moment; no audio is uploaded.")
            .setView(progress)
            .setNegativeButton("Cancel") { _, _ -> cancel() }
            .setPositiveButton("Finish", null)
            .setOnCancelListener { cancel() }
            .create().also { alert ->
                alert.show()
                alert.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                alert.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    alert.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                    val active = service
                    if (active != null) worker.execute { active.stop() }
                }
            }
        worker.execute {
            var loaded: Model? = null
            try {
                val folder = OfflineVoiceModel.install(activity.noBackupFilesDir) { activity.assets.open(OfflineVoiceModel.Asset) }
                val ready = Model(folder.absolutePath)
                loaded = ready
                main.post {
                    if (token != generation || destroyed) ready.close()
                    else begin(token, ready)
                }
            } catch (_: Throwable) {
                runCatching { loaded?.close() }
                main.post { if (token == generation && !destroyed) fail("Offline voice could not start. Check free storage and microphone access, or type your note. No online service was used.") }
            }
        }
    }

    private fun begin(token: Int, ready: Model) {
        model = ready
        phaseChanged?.invoke(VoiceEntryPhase.LISTENING)
        modelProgress?.visibility = View.GONE
        dialog?.setMessage("Listening locally. Speak an amount, then tap Finish. Your words stay on this device.")
        try {
            val recognizer = Recognizer(ready, 16000f).also { this.recognizer = it }
            val speech = SpeechService(recognizer, 16000f).also { service = it }
            dialog?.setMessage("Listening locally. Speak an amount or a short note, then tap Finish. Stops after 60 seconds; review before saving.")
            dialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = true
            check(speech.startListening(object : RecognitionListener {
                override fun onPartialResult(hypothesis: String) {
                    if (token == generation) {
                        val partial = text(hypothesis, "partial")
                        dialog?.setMessage((words + partial).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Listening locally…" })
                    }
                }
                override fun onResult(hypothesis: String) { if (token == generation) append(hypothesis) }
                override fun onFinalResult(hypothesis: String) {
                    if (token == generation) { append(hypothesis); finish(words.joinToString(" ").ifBlank { null }) }
                }
                override fun onError(exception: Exception) {
                    if (token == generation) fail("The microphone could not be read. Try again or type your note. No online service was used.")
                }
                override fun onTimeout() {
                    if (token == generation) {
                        append(recognizer.finalResult)
                        finish(words.joinToString(" ").ifBlank { null })
                    }
                }
            }, 60_000))
        } catch (_: Throwable) { fail("Offline voice is unavailable on this device. You can type instead; there is no cloud fallback.") }
    }

    private fun text(json: String, key: String): String = runCatching { JSONObject(json).optString(key).trim() }.getOrDefault("")
    private fun append(json: String) { text(json, "text").takeIf { it.isNotBlank() }?.let(words::add) }
    private fun fail(message: String) {
        finish(null)
        if (!activity.isFinishing && !destroyed) AlertDialog.Builder(activity).setTitle("Voice note unavailable")
            .setMessage(message).setPositiveButton("OK", null).show()
    }
    private fun finish(text: String?) {
        ++generation
        val callback = pending; pending = null
        phaseChanged = null
        modelProgress = null
        dialog?.dismiss(); dialog = null
        val oldService = service; service = null
        val oldRecognizer = recognizer; recognizer = null
        val oldModel = model; model = null
        worker.execute {
            runCatching { oldService?.cancel() }
            runCatching { oldService?.shutdown() }
            runCatching { oldRecognizer?.close() }
            runCatching { oldModel?.close() }
        }
        words.clear()
        callback?.invoke(text)
    }
    override fun cancel() { if (!destroyed) finish(null) }
    public fun close() {
        cancel(); destroyed = true; requestPermission = null
        worker.shutdown() // queued cleanup runs; any in-flight load closes at its main-thread handoff.
    }
}
