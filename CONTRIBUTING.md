# Contributing to Ariadne

Start with a small issue describing the problem, expected result and a reproducible
case. Discuss new storage formats, platform changes or broad UI redesigns first.
Do not include private receipts, secrets, signing keys or personal trip exports.

## Local checks

```bash
bash tools/bootstrap-toolchain.sh
bash tools/adversarial-check.sh
bash tools/a11y-check.sh
bash tools/claim-check.sh
python3 tools/demo_site_test.py
python3 tools/android_migration_test.py
python3 -m unittest discover -s tools -p ios_verify_test.py
```

These checks do not replace Gradle, browser, emulator or physical-device testing.
See [TESTING.md](TESTING.md) for real builds and [iPhone instructions](docs/IPHONE.md).

- Keep money in integer minor units; preserve date and shared manual-entry rules.
- Keep accessibility labels and offline localization intact.
- Add reproduction/regression evidence. Never delete or loosen assertions simply
  to get a green check. Distinguish source checks from executed platform tests.
- Keep changes focused. Avoid unrelated redesign, restructuring and cleanup.
- Test dark/light, narrow/wide windows and cancellation/error paths when changing UI.
- Production credentials stay local or in GitHub secrets. CI signs test builds with
  a disposable identity that must never be distributed.

Submit a PR with what changed, why, checks run, screenshots where applicable, and
remaining limitations. Passing CI is not permission to merge or publish. Contributions
are under the repository's Apache-2.0 license; include provenance/licenses for assets.
