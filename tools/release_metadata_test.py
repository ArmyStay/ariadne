import tempfile
import unittest
from pathlib import Path
from release_metadata import ROOT, validate


class ReleaseMetadataTest(unittest.TestCase):
    def test_current_candidate_has_matching_version_and_complete_notes(self):
        version = dict(line.split('=', 1) for line in (ROOT / 'version.properties').read_text().splitlines())
        self.assertTrue(validate(ROOT, 'v' + version['versionName']).is_file())

    def test_tag_mismatch_invalid_tag_old_code_and_incomplete_notes_are_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / 'docs/releases').mkdir(parents=True)
            version = root / 'version.properties'
            version.write_text('versionCode=2\nversionName=1.1.0\n')
            for tag in ('v1.0.0', '../secret', 'main', 'v1', 'v1.01.0', 'v1.1.0;echo unsafe'):
                with self.subTest(tag=tag), self.assertRaises(ValueError): validate(root, tag)
            (root / 'docs/releases/v1.1.0.md').write_text('Incomplete notes')
            with self.assertRaisesRegex(ValueError, 'section'): validate(root, 'v1.1.0')
            version.write_text('versionCode=1\nversionName=1.1.0\n')
            with self.assertRaisesRegex(ValueError, 'versionCode'): validate(root, 'v1.1.0')


if __name__ == '__main__':
    unittest.main()
