"""Static migration regressions; Gradle/SDK validation remains a separate CI job."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MODULES = [ROOT / 'core' / name for name in
           ('design', 'extract', 'fx', 'model', 'queue', 'search', 'store', 'time')]
MODULES.append(ROOT / 'ui/app')


class AndroidBuildConfigTest(unittest.TestCase):
    def test_shared_modules_use_single_variant_kmp_plugin(self):
        for module in MODULES:
            with self.subTest(module=module.name):
                text = (module / 'build.gradle.kts').read_text()
                self.assertIn('alias(libs.plugins.android.kmp.library)', text)
                self.assertNotIn('alias(libs.plugins.android.library)', text)
                self.assertNotIn('androidTarget(', text)
                self.assertNotIn('\nandroid {', text)
                self.assertIn('JvmTarget.JVM_17', text)

    def test_common_tests_have_android_host_compilations(self):
        for module in MODULES:
            with self.subTest(module=module.name):
                self.assertIn('withHostTest {}', (module / 'build.gradle.kts').read_text())

    def test_design_resources_are_opted_in(self):
        text = (ROOT / 'core/design/build.gradle.kts').read_text()
        self.assertIn('androidResources { enable = true }', text)
        self.assertTrue(any((ROOT / 'core/design/src/commonMain/composeResources').rglob('*')))

    def test_no_legacy_opt_out_or_warning_suppression(self):
        properties = (ROOT / 'gradle.properties').read_text()
        for setting in ('android.builtInKotlin=', 'android.newDsl=', 'android.enableLegacyVariantApi=',
                        'android.sync.suppressAgpWarnings='):
            self.assertNotIn(setting, properties)
        for file in ('build.gradle.kts', 'app/android/build.gradle.kts'):
            self.assertNotIn('libs.plugins.kotlin.android', (ROOT / file).read_text())

    def test_configuration_cache_stays_off_until_the_compose_plugin_is_ready(self):
        # Turned on in 74c5f19 and turned back off here: the Compose plugin's hot-reload
        # runtime resolves a configuration during configuration, which the cache cannot
        # store, so every Gradle job failed while configuring — before any test ran. This
        # test is the tripwire: re-enabling it is a deliberate act that must also delete
        # the comment explaining why it is off.
        properties = (ROOT / 'gradle.properties').read_text()
        self.assertIn('org.gradle.configuration-cache=false', properties)
        self.assertNotIn('org.gradle.configuration-cache=true', properties)
        self.assertIn('hot-reload', (ROOT / 'docs/BUILD.md').read_text(),
                      'the reason this setting is off belongs next to it')

    def test_manifest_keeps_privacy_without_unnecessary_merge_override(self):
        text = (ROOT / 'app/android/src/main/AndroidManifest.xml').read_text()
        self.assertIn('android:usesPermissionFlags="neverForLocation"', text)
        self.assertNotIn('tools:replace=', text)

    def test_ci_runs_host_tests_and_keeps_full_warning_output(self):
        ci = (ROOT / '.github/workflows/ci.yml').read_text()
        self.assertIn('jvmTest testAndroidHostTest --warning-mode all', ci)
        self.assertIn('**/build/test-results/', ci)
        self.assertIn('python3 tools/source_check.py', ci)


if __name__ == '__main__':
    unittest.main()
