#!/usr/bin/env bash
# No Gradle, device or native OCR. Uses the existing registry-based toolchain bootstrap.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
python3 "$ROOT/tools/source_check.py"
# Import resolution: a stale or missing import is the one compile error a parser
# cannot see, and it is the one that keeps reaching CI.
python3 "$ROOT/tools/imports.py"
python3 "$ROOT/tools/source_check_test.py"
python3 "$ROOT/tools/android_build_config_test.py"
T="${ARIADNE_TOOLS:-$HOME/.cache/tools}"
[ -x "$T/kotlinc/bin/kotlinc" ] && [ -x "$T/jdk21/bin/java" ] && [ -f "$T/harness/Runner.kt" ] || {
  echo "Run tools/bootstrap-toolchain.sh first" >&2; exit 1;
}
export JAVA_HOME="$T/jdk21"
OUT="$ROOT/build/adversarial"
mkdir -p "$OUT"
rm -rf "$OUT/classes"
cat > "$OUT/Test.kt" <<'KT'
package kotlin.test
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Test
KT
cp "$T/harness/Runner.kt" "$OUT/Runner.kt"
# The twelve catalogues are generated from one table; the table is checked as data
# here, because the Compose half of the app is not compiled by this gate.
python3 "$ROOT/tools/i18n_test.py"
python3 "$ROOT/tools/i18n/build.py" --check
# A translated string drawn from a function with no language is a compile error
# only the Compose typecheck would find, and that needs Gradle and a network.
python3 "$ROOT/tools/i18n/scope_check.py"
# The other half: a heading handed to `Title` as a literal is English in every
# language and no catalogue test can see it. Every key a page names must exist,
# and every literal with an English word in it must be on the allow list.
python3 "$ROOT/tools/i18n/coverage_check.py"
# Compile the actual model without Compose. Extract unchanged boundary interfaces
# instead of replacing application logic or silently substituting a fake clock library.
python3 - "$ROOT" "$OUT" <<'PY_CONTRACTS'
import pathlib, re, sys
root, out = map(pathlib.Path, sys.argv[1:])
for name, source, package, imports in [
    ('Clock', 'core/time/src/commonMain/kotlin/com/ariadne/time/Clock.kt', 'com.ariadne.core.time', 'import com.ariadne.model.LocalDay'),
    ('Reminders', 'ui/app/src/commonMain/kotlin/com/ariadne/app/AppGraph.kt', 'com.ariadne.app', ''),
]:
    contract = re.search(r'public interface ' + name + r' \{.*?^\}', (root / source).read_text(), re.M | re.S).group()
    (out / (name + '.kt')).write_text('package ' + package + '\n' + imports + '\n' + contract + '\n')
PY_CONTRACTS
cd "$ROOT"
CP="$T/kotlinc/lib/kotlin-stdlib.jar:$T/kotlinc/lib/kotlin-test.jar:$T/kotlinc/lib/kotlinx-coroutines-core-jvm.jar"
mapfile -t SOURCES < <(find "$ROOT/core/"{model,queue,extract,fx,search,intelligence}/src/commonMain -name '*.kt')
"$T/kotlinc/bin/kotlinc" -nowarn -jvm-target 17 -Xallow-kotlin-package -cp "$CP" \
  "${SOURCES[@]}" "$OUT/Test.kt" "$OUT/Runner.kt" "$OUT/Clock.kt" "$OUT/Reminders.kt" \
  "$ROOT"/core/store/src/commonMain/kotlin/com/ariadne/store/{Store,InMemoryStore,PhotoPaths}.kt \
  "$ROOT"/core/design/src/commonMain/kotlin/com/ariadne/design/DemoReceipt.kt \
  "$ROOT"/core/intelligence/src/commonTest/kotlin/com/ariadne/intelligence/*.kt \
  "$ROOT"/ui/app/src/commonMain/kotlin/com/ariadne/app/{AppCopy,AppCopyCatalogues,AppTextKey,Language,PhotoFiles,PhotoLifecycle,AppModel,Route,DataArchive,DataArchiveCodec,PngCodec,DemoRoll,AppReviewManager,ViewportPolicy,CalendarPresentation,LegalContent,TripsPresentation,ManualExpenseDraft,OnboardingPreferences,OnboardingCopy,CaptureState,LedgerState,ReminderState,SettingsState,ShareState,TripState}.kt \
  "$ROOT"/ui/app/src/jvmTest/kotlin/com/ariadne/app/ui/pages/TripCardPngTest.kt \
  "$ROOT"/app/desktop/src/main/kotlin/com/ariadne/desktop/DesktopFiles.kt \
  "$ROOT"/tools/adversarial/*.kt "$ROOT"/tools/adversarial/stubs/*.kt \
  "$ROOT"/app/android/src/main/kotlin/com/ariadne/android/{AndroidFiles,OfflineVoiceModel}.kt \
  "$ROOT"/core/extract/src/commonTest/kotlin/com/ariadne/extract/ReceiptParser{Fixture,Trap}Test.kt \
  "$ROOT"/core/extract/src/commonTest/kotlin/com/ariadne/extract/ReceiptFixtures.kt \
  "$ROOT"/core/model/src/commonTest/kotlin/com/ariadne/model/ShareCode{,Fuzz}Test.kt \
  "$ROOT"/core/model/src/commonTest/kotlin/com/ariadne/model/{LocalIntelligenceTest,CaptureIntegrityTest,SettlingTest}.kt \
  "$ROOT"/core/fx/src/commonTest/kotlin/com/ariadne/fx/TripSummaryTest.kt \
  "$ROOT"/core/queue/src/commonTest/kotlin/com/ariadne/queue/QueueStateMachineTest.kt \
  "$ROOT"/app/desktop/src/main/kotlin/com/ariadne/desktop/{DesktopOcr,ImageSecurity,DesktopPhotoLoader}.kt \
  "$ROOT"/app/desktop/src/jvmTest/kotlin/com/ariadne/desktop/{DesktopOcrProcessTest,DesktopPhotoImageLoaderTest}.kt \
  -d "$OUT/classes"
# A hard process deadline catches even a non-cooperative parser/worker hang.
timeout 120 "$JAVA_HOME/bin/java" -Djava.awt.headless=true -Xmx512m -cp "$OUT/classes:$CP" RunnerKt \
  com.ariadne.intelligence.FeatureParityTest com.ariadne.intelligence.ClassifierTest com.ariadne.intelligence.ConfidenceTest com.ariadne.intelligence.ExpensePersonalizerTest com.ariadne.intelligence.ExpenseQueryParserTest com.ariadne.intelligence.OfflineInferenceTest \
  com.ariadne.model.LocalIntelligenceTest com.ariadne.model.CaptureIntegrityTest com.ariadne.model.SettlingTest com.ariadne.fx.TripSummaryTest com.ariadne.audit.SettlingIntegrationTest com.ariadne.audit.LocalIntelligenceIntegrationTest com.ariadne.audit.CaptureIntegrityIntegrationTest com.ariadne.audit.OnboardingTest com.ariadne.audit.CoreFlowCopyTest com.ariadne.audit.OfflineVoiceTest com.ariadne.audit.PresentationAdversarialTest com.ariadne.audit.AndroidFileAlgorithmTest com.ariadne.audit.ArtifactAdversarialTest com.ariadne.queue.QueueStateMachineTest \
  com.ariadne.audit.ReceiptAdversarialTest com.ariadne.audit.QueueAdversarialTest \
  com.ariadne.audit.PhotoLifecycleTest com.ariadne.audit.ExtractionAdversarialTest com.ariadne.audit.ModelAdversarialTest \
  com.ariadne.extract.ReceiptParserFixtureTest com.ariadne.extract.ReceiptParserTrapTest \
  com.ariadne.model.ShareCodeTest com.ariadne.model.ShareCodeFuzzTest \
  com.ariadne.desktop.DesktopOcrProcessTest com.ariadne.desktop.DesktopPhotoImageLoaderTest \
  com.ariadne.audit.DataArchiveAdversarialTest com.ariadne.app.ui.pages.TripCardPngTest
