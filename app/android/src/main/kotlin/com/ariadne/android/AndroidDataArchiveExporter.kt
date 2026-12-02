package com.ariadne.android

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.ariadne.app.DataArchiveCodec
import com.ariadne.app.DataArchiveExporter
import kotlinx.coroutines.CompletableDeferred
import java.io.ByteArrayOutputStream

@Composable
fun rememberAndroidDataArchiveExporter(context: Context): DataArchiveExporter {
    val pendingExport = remember { mutableStateOf<PendingDataArchiveExport?>(null) }
    val pendingImport = remember { mutableStateOf<CompletableDeferred<ByteArray?>?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(
        object : ActivityResultContracts.CreateDocument("*/*") {
            override fun createIntent(context: Context, input: String): android.content.Intent =
                super.createIntent(context, input).setType(when (input.substringAfterLast('.')) {
                    "csv" -> "text/csv"
                    "txt" -> "text/plain"
                    "pdf" -> "application/pdf"
                    else -> "application/zip"
                })
        },
    ) { uri: Uri? ->
        val request = pendingExport.value
        pendingExport.value = null
        if (request != null) {
            if (uri == null) {
                request.completion.complete(false)
            } else {
                Thread(
                    {
                        try {
                            val output = context.contentResolver.openOutputStream(uri)
                                ?: error("The selected document could not be opened for writing.")
                            output.use { it.write(request.bytes) }
                            request.completion.complete(true)
                        } catch (failure: Exception) {
                            request.completion.completeExceptionally(failure)
                        }
                    },
                    "ariadne-data-export",
                ).start()
            }
        }
    }

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val deferred = pendingImport.value
        pendingImport.value = null
        if (deferred != null) {
            if (uri == null) {
                deferred.complete(null)
            } else {
                Thread(
                    {
                        try {
                            val input = context.contentResolver.openInputStream(uri)
                                ?: error("The selected archive could not be opened.")
                            val bytes = input.use { stream ->
                                val out = ByteArrayOutputStream()
                                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                var total = 0L
                                while (true) {
                                    val count = stream.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    check(total <= DataArchiveCodec.MAX_ARCHIVE_BYTES.toLong()) {
                                        "The selected archive exceeds the 128 MB safety limit."
                                    }
                                    out.write(buffer, 0, count)
                                }
                                out.toByteArray()
                            }
                            deferred.complete(bytes)
                        } catch (failure: Exception) {
                            deferred.completeExceptionally(failure)
                        }
                    },
                    "ariadne-data-import",
                ).start()
            }
        }
    }

    return remember(context, saveLauncher, openLauncher) {
        object : DataArchiveExporter {
            override val canImportZip: Boolean = true
            override val canExportBusinessPdf: Boolean = true
            override suspend fun prepareBusinessPdfReceipt(bytes: ByteArray): ByteArray =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    compressBusinessPdfReceipt(bytes)
                }
            override suspend fun saveBusinessPdf(fileName: String, tripName: String, entries: List<com.ariadne.app.BusinessPdfEntry>): Boolean {
                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    createBusinessReportPdf(tripName, entries)
                }
                return saveZip(fileName, bytes)
            }
            override suspend fun saveText(fileName: String, text: String, mime: String): Boolean = saveZip(fileName, text.encodeToByteArray())
            override suspend fun saveZip(fileName: String, bytes: ByteArray): Boolean {
                check(pendingExport.value == null && pendingImport.value == null) { "A data archive action is already in progress." }
                val request = PendingDataArchiveExport(bytes, CompletableDeferred())
                pendingExport.value = request
                saveLauncher.launch(fileName)
                return request.completion.await()
            }

            override suspend fun pickZip(): ByteArray? {
                check(pendingExport.value == null && pendingImport.value == null) { "A data archive action is already in progress." }
                val completion = CompletableDeferred<ByteArray?>()
                pendingImport.value = completion
                openLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                return completion.await()
            }
        }
    }
}

private data class PendingDataArchiveExport(
    val bytes: ByteArray,
    val completion: CompletableDeferred<Boolean>,
)
