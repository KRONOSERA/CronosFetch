# Android testing

Use a dedicated test emulator/profile. Instrumentation deliberately resets that
profile's consent state, writes owned fixture media and changes only disposable
copies of settings. It must not run against a person's populated daily-use app.
It does not delete downloaded media; published test outputs remain in the test
profile. `BUILD_REPORT.md` distinguishes actual results from this checklist.

## Commands

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest lintDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest -PnoSplits -PABI_FILTERS=x86_64
# A narrow first-run/cancellation run:
./gradlew :app:connectedDebugAndroidTest -PnoSplits -PABI_FILTERS=x86_64 \
  -Pandroid.testInstrumentationRunnerArguments.class=app.cronos.fetch.FirstRunTest,app.cronos.fetch.NativeCancellationTest
```

Both modules treat compiler and lint warnings as errors. No broad lint baseline
was added. Narrow suppressions retain checked synchronous preference commits,
the correct AV1 codec spelling and the maintained 32-bit MMKV LTS branch.

JVM tests cover accepted/rejected source inputs, Unicode/control/path cases,
filename normalization/byte limits/reserved names, settings versions/idempotence,
consent/major-version rules, process keys, cancellation epochs, redaction and
atomic engine replacement/preflight failure. The current suite has 67 tests, including three diagnostic privacy checks.

Instrumented tests cover first-run/persisted acknowledgment and re-prompting,
backend refusal before consent, a backup of actual runtime MMKV data, native
engine-copy rollback, QuickJS, owned video/audio/playlist, owned native child
cancellation, and API 29+ MediaStore duplicate/failure/cancellation behavior.
The fixed public HTTPS check below is opt-in. A built test APK is not evidence
that any of these tests passed; consult the recorded runner results.

## Authorized fixtures

Blender Foundation's Big Buck Bunny trailer:
https://media.w3.org/2010/05/bunny/trailer.mp4 . License: **CC BY 3.0**,
https://peach.blender.org/about/ . Attribute the Blender Foundation when sharing
copies/excerpts. The original baseline downloaded a two-second excerpt through
its UI over loopback; encoded video/audio stream hashes matched (docs/BUILD.md).
A generic local fixture does not prove current YouTube extraction works.

The Android engine smoke test generates a two-second video pattern and sine tone
with the packaged FFmpeg. The fork dedicates that generated fixture to **CC0 1.0**.
It serves two entries through a local test-only server and checks video bytes,
audio-only tracks and a two-entry HTML5 playlist. See fixtures/README.md.
Production source policy continues to reject its HTTP loopback URLs.

To opt in to the one fixed CC BY HTTPS source on API 29+:

```sh
adb shell am instrument -w -r \
  -e class app.cronos.fetch.PermittedHttpsDownloadTest \
  -e permittedUrl https://media.w3.org/2010/05/bunny/trailer.mp4 \
  app.cronos.fetch.debug.test/androidx.test.runner.AndroidJUnitRunner
```

The test acknowledges the actual UI, calls the normal downloader/foreground
service and checks the published MediaStore file's video/audio tracks. It does
not type through every configuration screen. No certificate-check bypass is
allowed. In the restricted workspace a test-only proxy CA may be added to the
emulator's private Python CA file and restored byte-for-byte afterward; any such
result must disclose that condition. The production APK remains unchanged.

## Manual checklist

Record commit/APK SHA, Android build/API, ABI, page size, fixture URL/license,
steps, expected result and actual result. Pending checks are not passes.

| Flow | Required checks |
| --- | --- |
| Clean launch | Notice appears, cannot be dismissed into a download, Exit works, relaunch still requires acknowledgment. |
| Consent | Explicitly acknowledge; verify timestamp and major persist after process restart. Re-prompt after a major change and retain prior-major records. |
| Video | Download the licensed fixture through the actual configure/download screens; verify tracks/hash and open the published URI from history. |
| Audio | Extract audio only, inspect tracks, open from history and verify destination. |
| Playlist | Two authorized entries; separate files/history rows. Test a supported real platform playlist separately from the HTML5 fixture. |
| Cancel | Cancel metadata, transfer, FFmpeg conversion and SAF/MediaStore export; repeat from notification. Native children must stop, stale results must not publish, existing media must remain intact. Test aria2c separately. |
| Pause | **Unsupported:** no pause control exists. Do not report cancellation as pause. |
| Resume | **Unsupported:** no resumable persistent queue/recovery UI exists. Retained private partials are not a verified resume feature. |
| Destination | API 24–28 requires SAF selection; API 29+ defaults to Downloads/CronosFetch. Test SAF grants, revoked grants, duplicate names, SD-card removal, provider readback failure and low disk space. |
| Notifications/FGS | On API 33+, allow and deny notification permission, toggle setting, background/lock the app and verify a correctly declared dataSync service. Test API 35+ FGS timeout with disposable work. |
| Sharing | Approved HTTPS source prompts without automatic download; credentials, unsupported hosts/ports, controls and malicious redirect URLs start no work. Test ACTION_SEND and ACTION_VIEW repeatedly. |
| History | Removing entries never removes media. Open/share content URIs with read grants; test backup/import and old links only on copied data. |
| Engine update | Current version is visible; update explanation names signed app releases. Reject corrupted/truncated/wrong-version candidates and keep the old executable copy. Test full APK/runtime upgrade failure separately. |
| Settings/data | Snapshot actual populated settings/database first. Run migration on a copy; compare schema, rows, values and media digests. Do not test a destructive migration on original data. |
| Interruptions | Network loss, process death, device restart, out of space and provider failure; verify preserved source/previous media. Recovery UI remains a known gap. |
| Accessibility | RTL/Arabic, large text, rotation, split screen, contrast, talkback and sheet gestures on small screens. |
| Compatibility | Minimum API 24, API 28/29, API 33/34/36, real arm64 hardware and a 16 KB device. Nested FFmpeg alignment currently blocks 16 KB readiness. |

## Observed results

Baseline: source-built Seal installed/launched on Android 9 and completed the
licensed excerpt; Android 14 software boot failed. Current fork: 67 JVM tests
pass; app and color lint each report zero findings. Initial Android 9 full
instrumentation passed 7/8: engine video/audio/playlist, rollback, QuickJS,
consent and MMKV-copy migration passed; native cancellation failed. The code
was revised and later retest/setup results are recorded in BUILD_REPORT.md.
Android 16 software boot timed out. No production/physical-device, remote CI or
16 KB behavior is claimed. The current source uses Material 3 sheets throughout;
manual configuration, gesture and old-file playback checks remain pending.


After the cancellation fix, a fresh Android 9 profile passed all three targeted
cancellation/consent tests. Android 10 completed its full 11-test run with 10
passes: the optional external HTTPS check failed during metadata retrieval.
Storage/cancellation/migration checks passed. Public network retest results and
the test-only transport/CA conditions are recorded in BUILD_REPORT.md.

After classifying the failure as a metadata socket timeout, the bounded timeout
was raised from five to 30 seconds. The same fixed CC BY source then passed its
API 29 targeted **1/1** retest in **243.465 seconds**, with the actual UI consent,
normal downloader, foreground service, MediaStore export and video/audio-track
checks. TLS verification stayed enabled. The temporary fixed-host route and
private CA file were restored; raw results are in `docs/verification/android10-public/`.
The full 11-test run was not repeated after this fix.
