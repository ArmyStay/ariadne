# The download page

A single static page for `vercel deploy`, and the one decision behind it: **the APK is
not in this folder.**

## Why the file lives on GitHub Releases

The release asset is about **120 MB** (`ariadne.apk`, 124,599,482 bytes for v1.0.0).
Vercel's Hobby plan caps static file uploads at **100 MB**; the drop limit for a whole
folder is 1 GB but each file is still capped the same way. Even where a deploy would be
allowed, re-uploading 120 MB per release buys nothing that GitHub does not already give:

```bash
curl -sIL https://github.com/ArmyStay/ariadne/releases/latest/download/ariadne.apk | grep -i content-
# content-type: application/vnd.android.package-archive
# content-disposition: attachment; filename=ariadne.apk
```

That pair is the whole trick. The browser downloads the file instead of rendering it, and
Android hands it to the package installer. So the page links the **`latest`** alias, which
follows every new release without this page changing at all:

```
https://github.com/ArmyStay/ariadne/releases/latest/download/ariadne.apk
```

GitHub ignores pre-releases when resolving `latest`, so an `rc` cannot become the download
by accident. `/apk` on the deployed site redirects to the same alias for a short link.

## Deploy

```bash
cd download
npx vercel deploy --prod          # first run links a project
```

or drag the folder onto <https://vercel.com/drop>. No build step, no framework, no
environment variables. `download/` is the deploy root; the redirect and header rules are
in `vercel.json`, and Vercel picks them up because the file sits beside `index.html`.

## What the page does

- **Android**: offers the download with the install steps, and marks the card as the one
  that applies to this device.
- **iPhone/iPad**: hides the Android card and says plainly that an APK cannot install
  there, pointing at the browser demo instead of pretending.
- **`?auto=1`**: starts the download on load, for a QR code you control. It is opt-in on
  purpose — a 120 MB download that begins because someone opened a page is hostile on a
  metered connection.
- Nothing else: no analytics, no fonts from a CDN, no cookies.

## Before you share the link

- **Size.** 120 MB is mostly the five bundled ML Kit script models (41.2 MB of Vosk voice
  assets on top). An `arm64-v8a`-only split or an App Bundle cut per device would remove
  most of it; that is a Gradle change, not a page change.
- **Signing.** `release.yml` produces a maintainer-signed, non-debuggable APK and publishes it
  as both `ariadne-<version>.apk` and the stable `ariadne.apk` this page links. Play Protect may
  still warn about a build from outside a store. The 1.0.0 preview was debug-signed, so Android
  will refuse to update it in place; uninstalling to force the change deletes local trips, so
  export a ZIP first (`docs/RELEASE-AND-RECOVERY.md`).
- **The mock-glasses path needs a debug build.** `mock_glasses` is gated on `BuildConfig.DEBUG`,
  so a release APK cannot drive it; build from source for that walkthrough step.
- **The release workflow needs four secrets.** `release.yml` stops at `Missing release signing
  configuration` when `ARIADNE_KEYSTORE_BASE64`, `ARIADNE_STORE_PASSWORD`, `ARIADNE_KEY_ALIAS`
  or `ARIADNE_KEY_PASSWORD` is absent — that is what the `v1.1.0` tag hit. With no APK attached
  to a newer release, `latest` keeps resolving to the previous one, and this page keeps offering
  it. Either add the secrets and re-run the workflow on the existing tag, or upload a local build:

  ```bash
  ./gradlew :app:android:assembleDebug
  gh release create v1.1.0 app/android/build/outputs/apk/debug/android-debug.apk#ariadne.apk \
    --title "Ariadne v1.1.0" --notes-file docs/releases/v1.1.0.md --latest
  ```
- **iOS is not covered.** There is no file to tap; TestFlight or the App Store would need a
  paid account, and the README already says iOS is built from source.
- **The gate:** `python3 download/verify.py` checks that the page links the latest alias,
  never a pinned tag, keeps auto-download opt-in, and ships no binary. It runs in a second
  and needs no network.
