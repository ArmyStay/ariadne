/* Cache application assets only. This does NOT persist trips, receipt photos or rates. */
const VERSION = '__ARIADNE_OFFLINE_VERSION__';
const scopeURL = new URL(self.registration.scope);
const PREFIX = 'ariadne-assets-' + scopeURL.pathname + '-';
const CACHE = PREFIX + VERSION;

self.addEventListener('install', event => {
  event.waitUntil((async () => {
    const response = await fetch(new URL('offline-assets.json', scopeURL), {cache:'no-store'});
    if (!response.ok) throw Error('Offline asset inventory unavailable');
    const manifest = await response.json();
    if (manifest.version !== VERSION) throw Error('Offline asset inventory is stale');
    const cache = await caches.open(CACHE);
    try {
      // Validate all bytes before a worker may activate. A missing font/wasm must
      // fail installation, not produce an apparently installed but broken app.
      for (const [name, expected] of Object.entries(manifest.assets)) {
        const url = new URL(name, scopeURL);
        if (url.origin !== scopeURL.origin || !url.pathname.startsWith(scopeURL.pathname))
          throw Error('Asset escaped the application scope');
        const item = await fetch(url, {cache:'no-store'});
        if (!item.ok) throw Error('Offline asset missing: ' + name);
        const bytes = await item.clone().arrayBuffer();
        const hash = Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256', bytes)))
          .map(b => b.toString(16).padStart(2, '0')).join('');
        if (hash !== expected) throw Error('Offline asset checksum mismatch: ' + name);
        await cache.put(url, item);
      }
    } catch (error) {
      await caches.delete(CACHE);
      throw error;
    }
    // Do not skipWaiting: keep an open app on one coherent asset version.
  })());
});

self.addEventListener('activate', event => {
  event.waitUntil((async () => {
    for (const name of await caches.keys()) {
      if (name.startsWith(PREFIX) && name !== CACHE) await caches.delete(name);
    }
    await self.clients.claim();
  })());
});

self.addEventListener('fetch', event => {
  const url = new URL(event.request.url);
  if (event.request.method !== 'GET' || url.origin !== scopeURL.origin || !url.pathname.startsWith(scopeURL.pathname)) return;
  // Never intercept deployment provenance or the updater itself.
  if (/\/(?:build-info\.json|offline-assets\.json|service-worker\.js)$/.test(url.pathname)) return;
  event.respondWith((async () => {
    const cache = await caches.open(CACHE);
    if (event.request.mode === 'navigate') {
      const index = await cache.match(new URL('index.html', scopeURL));
      if (index) return index;
    }
    const cached = await cache.match(url, {ignoreSearch:true});
    // Unknown requests are not cached: no receipt data, downloads or API replies.
    return cached || fetch(event.request);
  })());
});
