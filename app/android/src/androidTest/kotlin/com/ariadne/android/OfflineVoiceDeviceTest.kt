package com.ariadne.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.vosk.Model
import org.vosk.Recognizer

/** Native Android ABI smoke test, not a microphone or speech-accuracy test. */
@RunWith(AndroidJUnit4::class)
class OfflineVoiceDeviceTest {
    @Test fun bundled_model_loads_from_private_storage_and_decodes_silent_pcm() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val folder = OfflineVoiceModel.install(context.noBackupFilesDir) { context.assets.open(OfflineVoiceModel.Asset) }
        val model = Model(folder.absolutePath)
        try {
            val recognizer = Recognizer(model, 16000f)
            try {
                val silence = ByteArray(32000)
                recognizer.acceptWaveForm(silence, silence.size)
                assertEquals("", JSONObject(recognizer.finalResult).optString("text"))
            } finally { recognizer.close() }
        } finally { model.close() }
    }
}
