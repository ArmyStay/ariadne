package com.ariadne.wasm

import com.ariadne.fx.Frankfurter
import com.ariadne.fx.RateSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Opt-in exchange-rate fetch in the browser.
 *
 * Enforces the shared [Frankfurter.isAllowedUrl] allowlist before calling `fetch`,
 * aborts after 5 seconds, refuses redirects and non-JSON content types, and caps the
 * response body at 64 KB.
 */
internal object BrowserRateSource : RateSource {
    override suspend fun get(url: String): String? {
        if (!Frankfurter.isAllowedUrl(url)) return null
        return suspendCancellableCoroutine { continuation ->
            fetchFrankfurterJson(url) { body ->
                if (continuation.isActive) {
                    continuation.resume(body.takeIf { it.isNotEmpty() })
                }
            }
        }
    }
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun(
    """(url, onDone) => {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 5000);
  let settled = false;
  const finish = (text) => {
    if (settled) return;
    settled = true;
    clearTimeout(timer);
    onDone(text || '');
  };
  fetch(url, {
    method: 'GET',
    headers: { 'Accept': 'application/json' },
    cache: 'no-store',
    credentials: 'omit',
    redirect: 'error',
    signal: controller.signal
  }).then(async (response) => {
    if (!response.ok) { finish(''); return; }
    const contentType = (response.headers.get('content-type') || '').split(';')[0].trim().toLowerCase();
    if (contentType && contentType !== 'application/json') { finish(''); return; }
    const text = await response.text();
    if (text.length > 65536) { finish(''); return; }
    finish(text);
  }).catch(() => finish(''));
}""",
)
private external fun fetchFrankfurterJson(url: String, onDone: (String) -> Unit)
