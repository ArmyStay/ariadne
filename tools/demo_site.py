#!/usr/bin/env python3
"""Build provenance for the real Compose distribution, never a fallback/mock website."""
import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path
from datetime import datetime, timezone

ROOT = Path(__file__).resolve().parents[1]

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def sources():
    paths = []
    for folder in ('ui/app/src/commonMain', 'core/design/src/commonMain', 'app/wasm/src'):
        paths.extend(p for p in (ROOT / folder).rglob('*') if p.is_file())
    return {p.relative_to(ROOT).as_posix(): digest(p) for p in sorted(paths)}

def source_identity(hashes):
    return hashlib.sha256('\n'.join(f'{name} {value}' for name, value in sorted(hashes.items())).encode()).hexdigest()

def stamp(site):
    index = site / 'index.html'
    html = index.read_text()
    canonical = (ROOT / 'app/wasm/src/wasmJsMain/resources/index.html').read_text()
    if html != canonical:
        raise ValueError('Built index.html does not match current source. Clean and rebuild; never reuse an old distribution.')
    if not (site / 'ariadne.js').is_file() or not list(site.glob('*.wasm')):
        raise ValueError('The real JS/Wasm application is missing')
    # Compose resources are dynamic requests, absent from index.html. Prove the
    # current image pack was copied, not merely that one JS script answers 200.
    expected = list((ROOT / 'core/design/src/commonMain/composeResources/drawable').glob('*'))
    for source in expected:
        matches = list(site.rglob(source.name))
        if not matches or not any(digest(p) == digest(source) for p in matches):
            raise ValueError(f'Missing/stale shared UI asset: {source.name}')
    sha = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()
    dirty = bool(subprocess.check_output(['git', 'status', '--porcelain'], cwd=ROOT, text=True).strip())
    source_hashes = sources()
    source_id = source_identity(source_hashes)
    compiled_identity = site / 'demo-source.sha256'
    if not compiled_identity.is_file() or compiled_identity.read_text().strip() != source_id:
        raise ValueError('Built source marker is missing/stale. Rebuild the Wasm distribution from current shared UI.')
    html = html.replace('<head>', f'<head>\n<meta name="ariadne-build" content="{sha}">')
    html = html.replace('src="ariadne.js"', f'src="ariadne.js?v={sha}-{source_id}"')
    index.write_text(html)
    # Build one immutable, complete app-asset generation. Data is NOT cached here.
    for name in ('manifest.webmanifest', 'service-worker.js', 'icons/icon-192.png', 'icons/icon-512.png'):
        expected = ROOT / 'app/wasm/src/wasmJsMain/resources' / name
        if not (site / name).is_file() or digest(site / name) != digest(expected):
            raise ValueError(f'Missing/stale PWA resource: {name}')
    worker = site / 'service-worker.js'
    version = sha + '-' + source_id
    worker.write_text(worker.read_text().replace('__ARIADNE_OFFLINE_VERSION__', version))
    offline = {'version': version, 'assets': {
        p.relative_to(site).as_posix(): digest(p) for p in sorted(site.rglob('*'))
        if p.is_file() and p.name not in ('offline-assets.json', 'build-info.json', 'service-worker.js')}}
    (site / 'offline-assets.json').write_text(json.dumps(offline, indent=2) + '\n')
    manifest = {'commit': sha, 'dirty': dirty, 'sourceId': source_id,
                'builtAt': datetime.now(timezone.utc).isoformat(), 'renderer': 'shared-compose',
                'sources': source_hashes,
                'assets': {p.relative_to(site).as_posix(): digest(p) for p in sorted(site.rglob('*')) if p.is_file() and p.name != 'build-info.json'}}
    (site / 'build-info.json').write_text(json.dumps(manifest, indent=2) + '\n')
    print(f'demo-site: shared Compose build {sha[:12]}, source {source_id[:12]}, dirty={dirty}')

def verify(site):
    manifest = json.loads((site / 'build-info.json').read_text())
    if manifest['renderer'] != 'shared-compose':
        raise ValueError('Not the shared UI')
    for name, expected in manifest['assets'].items():
        path = (site / name).resolve()
        if not path.is_relative_to(site.resolve()) or not path.is_file() or digest(path) != expected:
            raise ValueError(f'Artifact was modified or is incomplete: {name}')
    if manifest['sources'] != sources():
        raise ValueError('Shared UI source has changed since this artifact was built')
    print('demo-site: source and artifact checksums match')

if __name__ == '__main__':
    try:
        action, folder = sys.argv[1:]
        {'stamp': stamp, 'verify': verify}[action](Path(folder).resolve())
    except Exception as error:
        raise SystemExit(f'demo-site: {error}')
