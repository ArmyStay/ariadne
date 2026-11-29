#!/usr/bin/env python3
"""Regression tests for rejecting stale/missing demo artifacts; these do not render Compose."""
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import demo_site

class DemoSiteTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name) / 'repo'
        self.site = Path(self.temp.name) / 'site'
        self.site.mkdir(parents=True)
        self.html = '<head></head><body><script src="ariadne.js"></script></body>'
        for name, data in {
            'app/wasm/src/wasmJsMain/resources/index.html': self.html,
            'ui/app/src/commonMain/Screen.kt': 'shared current UI',
            'core/design/src/commonMain/composeResources/drawable/trip_stock_00.jpg': 'photo bytes',
        }.items():
            target = self.root / name; target.parent.mkdir(parents=True, exist_ok=True); target.write_text(data)
        (self.site / 'index.html').write_text(self.html)
        (self.site / 'ariadne.js').write_text('Wasm entry')
        (self.site / 'app.wasm').write_bytes(b'\0asm')
        (self.site / 'composeResources').mkdir()
        (self.site / 'composeResources/trip_stock_00.jpg').write_text('photo bytes')
        for name in ('manifest.webmanifest', 'service-worker.js', 'icons/icon-192.png', 'icons/icon-512.png'):
            relative = Path('app/wasm/src/wasmJsMain/resources') / name
            for target in (self.root / relative, self.site / name):
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes((demo_site.ROOT / relative).read_bytes())
        self.patcher = patch.object(demo_site, 'ROOT', self.root); self.patcher.start(); self.addCleanup(self.patcher.stop)
        self.git = patch.object(demo_site.subprocess, 'check_output', side_effect=lambda command, **_: 'a' * 40 + '\n' if 'rev-parse' in command else '')
        self.git.start(); self.addCleanup(self.git.stop)
        (self.site / 'demo-source.sha256').write_text(demo_site.source_identity(demo_site.sources()) + '\n')

    def test_valid_build_records_revision_and_busts_entry_cache(self):
        demo_site.stamp(self.site); demo_site.verify(self.site)
        manifest = json.loads((self.site / 'build-info.json').read_text())
        self.assertEqual(manifest['commit'], 'a' * 40)
        self.assertFalse(manifest['dirty'])
        self.assertIn('ariadne.js?v=', (self.site / 'index.html').read_text())
        self.assertIn('ui/app/src/commonMain/Screen.kt', manifest['sources'])

    def test_offline_inventory_covers_wasm_dynamic_resources_and_versioned_shell(self):
        demo_site.stamp(self.site)
        offline = json.loads((self.site / 'offline-assets.json').read_text())
        self.assertIn(offline['version'], (self.site / 'service-worker.js').read_text())
        self.assertNotIn('__ARIADNE_OFFLINE_VERSION__', (self.site / 'service-worker.js').read_text())
        for name in ('index.html', 'ariadne.js', 'app.wasm', 'composeResources/trip_stock_00.jpg', 'icons/icon-512.png'):
            self.assertEqual(offline['assets'][name], demo_site.digest(self.site / name))
        self.assertNotIn('build-info.json', offline['assets'])
        self.assertNotIn('offline-assets.json', offline['assets'])
        demo_site.verify(self.site)

    def test_missing_pwa_icon_is_rejected_not_silently_published(self):
        (self.site / 'icons/icon-192.png').unlink()
        with self.assertRaisesRegex(ValueError, 'Missing/stale PWA'): demo_site.stamp(self.site)

    def test_stale_shell_is_rejected(self):
        (self.site / 'index.html').write_text('old site')
        with self.assertRaisesRegex(ValueError, 'does not match'): demo_site.stamp(self.site)

    def test_missing_or_changed_dynamic_photo_is_rejected(self):
        image = self.site / 'composeResources/trip_stock_00.jpg'
        image.write_text('old photo')
        with self.assertRaisesRegex(ValueError, 'Missing/stale'): demo_site.stamp(self.site)
        image.unlink()
        with self.assertRaisesRegex(ValueError, 'Missing/stale'): demo_site.stamp(self.site)

    def test_missing_wasm_or_js_is_rejected(self):
        (self.site / 'app.wasm').unlink()
        with self.assertRaisesRegex(ValueError, 'missing'): demo_site.stamp(self.site)

    def test_old_distribution_cannot_be_stamped_with_new_source_identity(self):
        (self.root / 'ui/app/src/commonMain/Screen.kt').write_text('newer design')
        with self.assertRaisesRegex(ValueError, 'marker is missing/stale'): demo_site.stamp(self.site)

    def test_source_changes_cannot_be_certified_as_current(self):
        demo_site.stamp(self.site)
        (self.root / 'ui/app/src/commonMain/Screen.kt').write_text('newer design')
        with self.assertRaisesRegex(ValueError, 'source has changed'): demo_site.verify(self.site)

    def test_artifact_tampering_is_rejected(self):
        demo_site.stamp(self.site)
        (self.site / 'app.wasm').write_text('old bundle')
        with self.assertRaisesRegex(ValueError, 'modified'): demo_site.verify(self.site)

if __name__ == '__main__': unittest.main()
