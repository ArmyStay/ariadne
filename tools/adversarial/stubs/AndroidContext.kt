package android.content

import java.io.File

/** Compile-only host boundary: tests exercise AndroidFiles' real Java I/O, not Android permissions. */
open class Context(val filesDir: File) {
    fun getSystemService(name: String): Any = ClipboardManager()
    companion object { const val CLIPBOARD_SERVICE = "clipboard" }
}
class ClipData { companion object { fun newPlainText(label: String, text: String) = ClipData() } }
class ClipboardManager { fun setPrimaryClip(data: ClipData) {} }
