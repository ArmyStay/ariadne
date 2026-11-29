# Bundled English voice notes

## Scope

Android first, English only. Home's microphone opens Manual Entry. When dictation contains
a price that `SpokenExpense` can parse, the UI asks the traveller to confirm it before
filling the amount field; the expense is not saved until **Add Expense**. Speech without a
recognizable price appends to Notes. There is no LLM or automatic expense save on this path.
Typed and dictated notes share a 2,000-character save limit; overflow remains visible for
editing rather than silently disappearing. The photograph's **Say the amount** action uses
the same deterministic parser and also requires an explicit confirmation before saving.

The reference's “Add from your expenses list” opens existing records, not a template or
an automatic duplicate. The draft is retained in memory while visiting that list.

## Engine and provenance

- Vosk Android: `com.alphacephei:vosk-android:0.3.75@aar`.
- JNA Android runtime: `net.java.dev.jna:jna:5.18.1@aar`.
- Model: `vosk-model-small-en-us-0.15`, Alpha Cephei, Apache 2.0.
- Official catalogue/license: https://alphacephei.com/vosk/models .
- Official archive: https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip .
- Downloaded through the GitHub mirror `kercre123/vosk-models`, immutable Git blob
  `0c94ec8ae263db99baa7b508ebd474c8f1ab2384`, because sandbox networking is restricted.
- SHA-256: `30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498`.
  This also matches the content digest in the `dz0nni/voicebell` and
  `adeptps/scs-voice-control` Git LFS pointers for this model.
- Model copyright: 2020 Alpha Cephei Inc. The original README remains in the archive;
  the Apache 2.0 license is bundled alongside it.

The real model ZIP is committed as a required app asset, not an LFS pointer or a placeholder.
There is no first-run network download. The archive contains 70,898,967 uncompressed bytes;
the bundled file is 41,205,931 bytes. APK/install overhead and native library sizes are extra.
The official catalogue says small Vosk models typically need about **300 MB runtime RAM**:
this is lightweight relative to general-purpose speech/LLM models, not a tiny-memory promise.
Actual Android RAM/CPU measurements are still required.

## Privacy and lifecycle

Microphone permission is requested only on a voice action. Permission denial keeps typing
available. Audio is fed from the in-process microphone service to Vosk in memory and is
not persisted as an audio file. Neither this engine path nor the model installer contains a
network client or external speech intent. The app retains INTERNET permission for explicitly
requested exchange rates and existing integrations; do not claim the whole APK lacks networking.

The checksum-pinned model extracts to `noBackupFilesDir`, with path validation, bounded
expanded size and entry count, a staging directory, and a completion marker. Interrupted
extraction is retried. It is not part of expense exports. The native model is loaded on a
worker and released after each session; first-use loading/extraction may take time. Native
microphone/recognizer objects are closed on cancel, final result, timeout, backgrounding,
and Activity destruction. Recording is capped at 60 seconds. Leaving Manual Entry cancels
pending dictation; stale asynchronous results cannot edit an abandoned form.

## What was actually checked

- Actual bundled model loaded with Vosk's native desktop runtime; upstream
  `alphacep/vosk-api/python/example/test.wav` was transcribed locally. Output:
  `one zero zero zero one nah no to i know zero one eight zero three`.
  This proves loading/inference, not perfect transcription or Android compatibility.
- No-Gradle Kotlin tests install the real archive, verify reuse/recovery, reject corrupted
  archives and path traversal, check note overflow, draft retention, explicit-save behavior,
  and guard against reintroducing an external recognizer/automatic Home voice save.
- The manifest gate's old ban on RECORD_AUDIO was intentionally replaced: local audio
  capture now requires it. The gate requires an **optional** microphone and rejects
  external recognition-service visibility; location/storage/backup restrictions remain.
- Android build, physical microphone accuracy/permissions/lifecycle, 16 KB native alignment,
  rendered layout and pixel-for-pixel comparison remain unverified in this sandbox.

## Manual-entry artwork

`manual_travel_footer.png` is the skyline cropped from the user's supplied
`WhatsApp Image 2026-11-29 at 04.16.15.jpeg`; paper was converted to transparency so it
adapts to day/night stock. The original reference is not used as a full-screen mockup.
