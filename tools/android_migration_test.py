"""Test the emulator action's sh -> bash boundary without Gradle or a device."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from ci_failure_summary import summary, annotations


class MigrationRunnerTest(unittest.TestCase):
    def test_diagnostics_keep_causes_not_progress_or_stacktrace_tail(self):
        progress = '\n'.join(f'> Task :module:work{i} FROM-CACHE' for i in range(1000))
        errors = "e: file:///Test.kt:9:4 Unresolved reference\n> Task :app:compile FAILED\n> A failure occurred\nCaused by: Compiler error"
        stack = '\n'.join('    at org.gradle.internal.execution.Step.execute(Step.java:1)' for _ in range(200))
        result = summary('> Configure project :app\n' + progress + '\n' + errors + '\n' + stack)
        self.assertEqual(result, errors)
        self.assertNotIn('FROM-CACHE', result)
        self.assertNotIn('Step.execute', result)
        encoded = annotations('error: 100% failed\n> root cause')
        self.assertEqual(encoded, ['::error::error: 100%25 failed%0A> root cause'])

    def test_action_shell_preserves_gradle_success_and_failure_and_log(self):
        script = Path(__file__).with_name('android-migration-test.sh')
        for status in (0, 42):
            with self.subTest(status=status), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                (root / 'tools').mkdir()
                shutil.copy2(script, root / 'tools' / script.name)
                gradle = root / 'gradlew'
                gradle.write_text(f'#!/bin/sh\nprintf "gradle-test-fixture %s\\n" "$*"\nexit {status}\n')
                gradle.chmod(0o755)
                env = {**os.environ, 'GITHUB_WORKSPACE': str(root)}
                result = subprocess.run(['sh', '-c', 'bash tools/android-migration-test.sh'],
                                        cwd=root, env=env, capture_output=True, text=True, timeout=5)
                self.assertEqual(result.returncode, status, result.stderr)
                log = (root / 'migration-test.log').read_text()
                self.assertIn(':app:android:connectedDebugAndroidTest', log)
                self.assertIn('com.ariadne.android.AndroidDatabaseMigrationTest', log)


if __name__ == '__main__':
    unittest.main()
