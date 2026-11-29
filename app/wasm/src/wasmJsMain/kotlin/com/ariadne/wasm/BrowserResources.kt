@file:OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class, kotlin.js.ExperimentalWasmJsInterop::class)

package com.ariadne.wasm

import kotlinx.coroutines.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.ResourceReader
import kotlin.io.encoding.Base64
import kotlin.js.JsString
import kotlin.js.Promise

/**
 * Same-origin bundled assets, cached only for this page's lifetime.
 * Compose's CacheStorage reader fails with Cache.put network errors when resource
 * loads are cancelled across page transitions. HTTP fetching stays independent of
 * that optional persistence layer. Errors still propagate: no missing-art fallback.
 */
internal object BrowserResources : ResourceReader {
    private val lock = Mutex()
    private val bytes = mutableMapOf<String, ByteArray>()
    override suspend fun read(path: String): ByteArray = lock.withLock {
        val uri = getUri(path)
        bytes[uri] ?: Base64.decode(fetchAsset(uri).await().toString()).also { bytes[uri] = it }
    }
    override suspend fun readPart(path: String, offset: Long, size: Long): ByteArray {
        val content = read(path)
        require(offset >= 0 && size >= 0 && offset <= content.size && size <= content.size - offset)
        return content.copyOfRange(offset.toInt(), (offset + size).toInt())
    }
    override fun getUri(path: String): String = assetUri(path)
}

private fun assetUri(path: String): String = js("""(() => {
    const url = new URL(path, document.baseURI);
    if (url.origin !== location.origin) throw new Error('Bundled assets must be same-origin');
    const build = document.querySelector('meta[name="ariadne-build"]');
    if (build) url.searchParams.set('v', build.content);
    return url.href;
})()""")

private fun fetchAsset(url: String): Promise<JsString> = js("""(async () => {
    const response = await fetch(url, {cache: 'no-cache'});
    if (!response.ok) throw new Error('Missing bundled asset: ' + response.status + ' ' + url);
    const bytes = new Uint8Array(await response.arrayBuffer());
    let binary = '';
    for (let offset = 0; offset < bytes.length; offset += 8192)
        binary += String.fromCharCode(...bytes.subarray(offset, offset + 8192));
    return btoa(binary);
})()""")
