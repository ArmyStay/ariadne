# PR 43 iOS launch investigation

The UI rollback remains unchanged. Investigation starts from run `46302764691`,
iOS job `141471184320` (PR merge checkout `2e8f7db0948015b9914a5c1275c80a0302a80362`).

## Observed, not inferred

- Shared Kotlin device/simulator compilation succeeded.
- Native simulator build-for-testing and unsigned device build succeeded.
- Xcode 26.6 selected an iPhone Air on iOS 26.5.
- First `bootstatus` returned exit 0 but terminal `Data Migration Failed`.
- The recovery shutdown timed out after 30 seconds.
- The next `bootstatus` said `Device already booted, nothing to do.` The old
  verifier accepted that without proving shutdown or discarding failed migration data.
- Install and launch succeeded. The returned Ariadne PID was alive before the
  screenshot but absent immediately afterward. The verifier correctly failed and
  deleted the screenshot rather than presenting it as successful app evidence.
- The exposed app log contains CoreFSCache `fopen` failures, but no exception or
  termination cause. Those messages alone do not establish why the app exited.

The preceding main-revision iOS job `141465677917` completed successfully, so the
failure is not evidence that iOS can never launch. It also does not prove that this
particular failure is only infrastructure. The simulator readiness bug is proven;
the cause of the app process exit remains unconfirmed until the next native run.

## Verifier correction

Recovery now requires the **selected** simulator to be confirmed `Shutdown` using
`simctl list devices --json`. Shutdown has a bounded 90-second timeout. If the
simulator remains Booted or its state cannot be found, verification fails at boot;
there is no already-booted shortcut after an unsuccessful shutdown.

After failed data migration, the disposable simulator created by this verifier is
erased only after confirmed shutdown, before the next boot attempt. Existing user
simulators are never selected for erasure. Three-attempt bound retained; app launch
failures are **not** retried or suppressed. PID/executable checks before and after
the screenshot, invalid-image rejection and stale-screenshot removal are unchanged.

## More evidence, not a weaker gate

- Command logs include UTC timestamps and elapsed duration.
- `simctl launch` redirects native stdout/stderr to artifact files, catching Kotlin
  runtime/Swift errors that may not appear in unified logging.
- Additional simulator system logging is scoped to `com.ariadne.app`, to capture
  RunningBoard/SpringBoard/watchdog termination messages.
- Failure summaries expose these logs through GitHub Checks annotations as well as
  downloadable artifacts. No extra application permissions, data or UI changes.

Local mocked harness suite: 19 tests passed. Added regressions reproduce the failed
shutdown/already-booted sequence, require scoped erasure only after shutdown, and
check native stdout/stderr capture. Existing dead-process, PID-reuse, launch-failure
and screenshot-failure assertions remain. Mocked tests are not native runtime proof.
Native rerun results must be recorded separately; PR stays open pending investigation.
