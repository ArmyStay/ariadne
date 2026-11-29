// Execute the actual worker under a small Cache/Fetch harness. Browser CI also goes offline.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import vm from 'node:vm';
import {createHash, webcrypto} from 'node:crypto';
const source = await fs.readFile('app/wasm/src/wasmJsMain/resources/service-worker.js', 'utf8');
const scope = 'https://example.test/ariadne/';
const prefix = 'ariadne-assets-/ariadne/-';
const version = '__ARIADNE_OFFLINE_VERSION__';

function harness(corrupt = false) {
  const listeners = new Map(), stores = new Map();
  const assets = {'index.html':'real shell fixture', 'ariadne.js':'entry', 'app.wasm':'wasm fixture', 'composeResources/font.ttf':'font'};
  const manifest = {version, assets:Object.fromEntries(Object.entries(assets).map(([k,v]) => [k,createHash('sha256').update(v).digest('hex')]))};
  let claimed = false;
  const cache = () => {
    const entries = new Map();
    return {
      async put(url, response) { entries.set(String(url), response.clone()); },
      async match(url, options = {}) {
        const wanted = new URL(String(url));
        for (const [key,value] of entries) {
          const candidate = new URL(key);
          if (options.ignoreSearch) { wanted.search = ''; candidate.search = ''; }
          if (wanted.href === candidate.href) return value.clone();
        }
      },
    };
  };
  const caches = {
    async open(name) { if (!stores.has(name)) stores.set(name,cache()); return stores.get(name); },
    async keys() { return [...stores.keys()]; },
    async delete(name) { return stores.delete(name); },
  };
  const fetch = async value => {
    const url = new URL(value.url || String(value));
    const name = url.pathname.slice('/ariadne/'.length);
    if (name === 'offline-assets.json') return new Response(JSON.stringify(manifest));
    if (name in assets) return new Response(corrupt && name === 'app.wasm' ? 'wrong bytes' : assets[name]);
    return new Response('network-only', {status:404});
  };
  vm.runInNewContext(source, {URL, Response, Uint8Array, crypto:webcrypto, caches, fetch,
    self:{registration:{scope}, clients:{async claim() { claimed = true; }}, addEventListener(name,fn) {listeners.set(name,fn);}}});
  const run = name => { let promise; listeners.get(name)({waitUntil(value) { promise=value; }}); return promise; };
  const request = (url, method='GET', mode='cors') => {
    let response; listeners.get('fetch')({request:{url,method,mode}, respondWith(p) { response=p; }}); return response;
  };
  return {run,request,caches,stores,get claimed() { return claimed; }};
}

test('complete integrity-checked install serves a queried navigation and bundle', async () => {
  const h=harness(); await h.run('install'); await h.run('activate');
  assert.equal(h.claimed,true);
  assert.equal(await (await h.request(scope+'?seed=demo','GET','navigate')).text(),'real shell fixture');
  assert.equal(await (await h.request(scope+'ariadne.js?v=build')).text(),'entry');
});
test('missing/corrupted resource fails installation and discards partial cache', async () => {
  const h=harness(true);
  await assert.rejects(h.run('install'), /checksum mismatch/);
  assert.deepEqual(await h.caches.keys(),[]);
  assert.equal(h.claimed,false);
});
test('activation only cleans its own scope; private/foreign/provenance requests are not cached', async () => {
  const h=harness(); await h.caches.open(prefix+'old'); await h.caches.open('ariadne-assets-/other/-old');
  await h.run('install'); await h.run('activate');
  assert.equal(h.stores.has(prefix+'old'),false);
  assert.equal(h.stores.has('ariadne-assets-/other/-old'),true);
  for (const url of [scope+'build-info.json', scope+'service-worker.js', 'https://remote.test/receipt', 'https://example.test/other/'])
    assert.equal(h.request(url),undefined);
  assert.equal(h.request(scope+'receipt','POST'),undefined);
  assert.equal((await h.request(scope+'unknown')).status,404);
  assert.equal(await (await h.caches.open(prefix+version)).match(scope+'unknown'),undefined);
});
