package android.content

class ContentResolver {
    /** The bytes behind a content:// Uri, as the photo picker returns them. */
    fun openInputStream(uri: android.net.Uri): java.io.InputStream? = null
    fun openOutputStream(uri: android.net.Uri): java.io.OutputStream? = null
}
