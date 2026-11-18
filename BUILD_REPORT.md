# Cronos Fetch revival verification

Status: **untagged development candidate**. This report distinguishes command
completion, device behavior and unverified release requirements. Verification
ran on 17–18 November 2026; interrupted workspaces were recovered from saved
source. No remote CI run, production signature, public fork release or
`v0.1.0-revive` tag is claimed.

## Upstream report completed before code changes

Official repository: https://github.com/JunkFood02/Seal . Baseline: official
`v1.13.1`, commit `a2d7e5d5819d0aa8b4f5dbb906731da283a28ed1`, 16 October 2024.
All 374 source paths matched the official tag archive; no APK was decompiled.
At the initial inspection, latest main commit was
`7677f61a20fda4210e84215fef9e9b51d25daa47` (25 September 2026; README sponsor
change); last app-code commit was `96129e19` (6 April 2025). The release was
about two years old, rather than the stated four years.

Open breakage discussions inspected included issues
[#2406](https://github.com/JunkFood02/Seal/issues/2406) (JavaScript runtime/403)
and [#2640](https://github.com/JunkFood02/Seal/issues/2640) (runtime requests),
and pull requests [#2659](https://github.com/JunkFood02/Seal/pull/2659) (0.18.1,
QuickJS) and [#2524](https://github.com/JunkFood02/Seal/pull/2524) (alternative
engine work). Their status is a snapshot of that inspection, not a statement
that every issue remains open indefinitely.

LICENSE is GPL version 3, matching the upstream README. No NOTICE file existed
at this tag. LICENSE, source headers and third-party notices are retained;
the fork records the license in README and CHANGELOG. The rename is commit
`a661b71e`: name, ID, namespace and launcher icon together, with attribution.
`revive/baseline` preserves the original application source and baseline notes.

**Order deviation:** baseline build and launch preceded the fork changes, but
the permitted-download proof came after the first engine/rename commits. It
was then obtained on the untouched baseline branch. The requested strict phase
order was not fully followed, and history has not been presented otherwise.

## Phase results and exact commands

| Phase | Observed results | Remaining requirements |
| --- | --- | --- |
| 1 Baseline | `./gradlew assembleDebug` passed; `./gradlew testDebugUnitTest lintDebug :app:assembleDebugAndroidTest --continue` passed with 2 JVM tests, 0 lint errors/99 warnings/3 info findings. Source-built app installed/launched on API 28 and saved a licensed 2-second excerpt with matching audio/video stream hashes. | API 34 software boot failed; IDE sync untested. See docs/BUILD.md for toolchain, adb and ffmpeg commands. |
| 2 Engine | Official signed yt-dlp 2026.10.26 pin, wrapper 0.18.1/Python 3.12/QuickJS. Four atomic-install JVM checks. Host video/audio/HTML playlist passed. Android API 28 engine copy rollback, QuickJS and owned video/audio/two-entry playlist passed. | Public platform extraction and complete APK-runtime rollback coverage remain limited. |
| 3 Platform | target/compile 36, min 24. Dependency upgrades built separately. Scoped destinations, dataSync foreground service, guarded intents and native execution ownership implemented. Both modules compile with warnings as errors; lint has zero findings with warnings as errors. | Android 16 device run and 16 KB native compatibility are not established; ten nested FFmpeg libraries have 4 KB alignment. |
| 4 Safety | 67 JVM tests pass, covering URL inputs, filenames, consent, versioned preferences, diagnostics and engine file safety. API 28 tests passed first-run acknowledgment/persistence, major-version re-prompt and an actual copied MMKV migration without modifying the source. | A real user's complete Seal export and cross-ID history playback have not been tested. |
| 5 Quality | PR CI builds/tests/lints and requests API 28/36 instrumentation; action SHAs pinned, permissions read-only. Instrumented first-run tests executed on API 28. Initial full device run passed 7/8; cancellation initially failed and was fixed. API 28 targeted retest passed 3/3. The API 29 full run passed 10/11; after the metadata timeout fix, the previously failing public HTTPS check passed its targeted 1/1 retest. | Remote CI has not run. Device results below distinguish failed setup from test results. Pause/resume is unsupported. |
| 6 Readiness | README, CHANGELOG, SECURITY and build/engine/testing/release docs supplied. Release signing remains outside the checkout. | Production signing, private reporting address and public release channel unconfigured; no release tag. |

Current integration commands (all use the actual checked-in wrapper):

```sh
./gradlew assembleDebug
./gradlew assembleDebug testDebugUnitTest :app:assembleDebugAndroidTest -PnoSplits -PABI_FILTERS=x86_64
./gradlew assembleDebug testDebugUnitTest lintDebug :app:assembleDebugAndroidTest -PnoSplits -PABI_FILTERS=x86_64
./gradlew :app:connectedDebugAndroidTest -PnoSplits -PABI_FILTERS=x86_64
# Direct equivalent used by the device harness after installing both APKs:
adb -s emulator-5556 install --no-incremental -r <source-built-x86_64-debug.apk>
adb -s emulator-5556 install --no-incremental -r <source-built-test.apk>
adb -s emulator-5556 shell am instrument -w -r app.cronos.fetch.debug.test/androidx.test.runner.AndroidJUnitRunner
# Narrow cancellation and consent recheck:
adb -s emulator-5556 shell am instrument -w -r -e class app.cronos.fetch.NativeCancellationTest,app.cronos.fetch.FirstRunTest app.cronos.fetch.debug.test/androidx.test.runner.AndroidJUnitRunner
# Opt-in fixed licensed HTTPS download, API 29+ only:
adb -s emulator-5558 shell am instrument -w -r -e class app.cronos.fetch.PermittedHttpsDownloadTest -e permittedUrl https://media.w3.org/2010/05/bunny/trailer.mp4 app.cronos.fetch.debug.test/androidx.test.runner.AndroidJUnitRunner
```

The local wrapper invocations add `--no-daemon -I <external-local-repository-init>`;
JDK/SDK paths and worker limits are in docs/BUILD.md. The local repository cache
reads official Google Maven/Maven Central/plugin artifacts, with no app-source
repository rewrite. No proxy credentials or certificates are included.

The successful clean recovery integration took 5m51s (64 JVM tests). The final
warning-free cleanup integration took 2m25s, and the first cancellation fallback
integration took 1m52s; all passed build, JVM, lint and test-APK assembly. The
intermediate Compose resource lint errors and sheet API compile error were
corrected before the passing runs. The narrower synchronous preference-commit
and correct codec-name suppressions are documented at their source locations;
no blanket warning suppression or lint baseline was added.

## Dependency steps

Every major dependency change was followed by `./gradlew assembleDebug` before
continuing. The 16 subsequent AndroidX/library steps each also built debug;
Test Ext and Espresso additionally rebuilt JVM/test APK tasks. Logs accompany
the saved development archive. Exact pins are in docs/BUILD.md and the catalog.
Room 2.7.2 was a compatibility bridge before Kotlin 2.2, followed by Room 2.8.5;
all exported schema bytes stayed unchanged at database version 5.

Later non-dependency cleanup commits were verified as one full integration
snapshot and checked separately at their exact committed source revisions:

```json
[
  {
    "commit": "7f52f6a6",
    "exit": 0,
    "seconds": 83,
    "command": "./gradlew --no-daemon --offline -I <external-init> :app:compileDebugKotlin -PnoSplits -PABI_FILTERS=x86_64"
  },
  {
    "commit": "f472faf0",
    "exit": 0,
    "seconds": 61,
    "command": "./gradlew --no-daemon --offline -I <external-init> :app:compileDebugKotlin -PnoSplits -PABI_FILTERS=x86_64"
  },
  {
    "commit": "6eb99037",
    "exit": 0,
    "seconds": 49,
    "command": "./gradlew --no-daemon --offline -I <external-init> :app:compileDebugKotlin -PnoSplits -PABI_FILTERS=x86_64"
  }
]

```

## Device evidence

The Android 9 / API 28 software image fingerprint was
`Android/sdk_phone_x86_64/generic_x86_64:9/PSR1.180720.012/4923214:userdebug/test-keys`,
revision 4, measured 4096-byte pages. The first full run passed **7/8**; native
parent cancellation failed. After a strict same-UID/parent-chain/executable fix,
a fresh profile passed **3/3** targeted tests: native parent/relative-child
cancellation and both consent flows. The code did not disable SELinux or grant
extra privileges to the app. Some intermediate emulator/streamed-install setup
attempts failed before tests; non-streaming installation succeeded.

The Android 10 / API 29 AOSP revision 8 image was
`Android/sdk_phone_x86_64/generic_x86_64:10/QSR1.210820.001/7663313:userdebug/test-keys`,
with 4096-byte pages. The full run executed 11 tests in 550.819 seconds:
**10 passed, 1 failed**. Engine rollback/QuickJS, owned video/audio/playlist,
first-run/major consent, cancellation, MediaStore duplicate/failure/cancellation
safety and MMKV-copy migration passed. The optional public HTTPS test initially failed
while fetching metadata. Subsequent checks safely classified this as
`NETWORK_TIMEOUT`; no raw URLs, headers or engine messages were included in the
app diagnostic. The original full run remains a recorded failure, not an 11/11
pass.

Subsequent targeted public checks used a byte-transparent tunnel to the same
fixed licensed W3C source through the workspace's existing proxy. A temporary
emulator hosts entry and adb reverse routed only that hostname; the target app
kept its normal UID/permissions and TLS verification. The fixture did not turn
off SELinux, change the production APK or authenticate to the source website.
The private Python CA file was extended with the workspace's public CA and
restored from the packaged publisher CA with an explicit sync. Hosts mounts
and reverse routes were restored/removed. Proxy CONNECT returned 200. Raising the inherited metadata/playlist socket
timeout from five to a bounded **30 seconds** resolved the measured network
timeout without changing retries, TLS validation, host policy or access controls.
The final targeted check passed **1/1 in 243.465 seconds** on API 29. It clicked
the actual consent acknowledgment, used the normal downloader/foreground service,
saved the full licensed trailer through MediaStore and verified video/audio
tracks. The runner reported `OK (1 test)`; restoration checks reported both
`test_hosts_restored: true` and `test_ca_restored: true`. This is a real licensed
HTTPS source under disclosed test transport/trust conditions, not a stock-network
or live YouTube result. The entire 11-test suite was not rerun after that fix.
See `docs/verification/android10-public/` for the final raw runner/result and
`android10-full-tail.txt` for the earlier failed full-run summary.

Android 16 / API 36 software emulation did not finish booting within ten minutes.
The command-line `-prop ro.hw_timeout_multiplier=100` option was rejected (only
`qemu.*` names are accepted). An early userdebug adb-root property attempt did
measure `ro.hw_timeout_multiplier=100`, followed by a zygote restart; it still
did not finish boot. No app tests ran on that image. The older API 34 baseline
emulator also failed first boot. No KVM was available. These setup failures do
not establish the app's behavior on physical Android 14/16 devices.

Native alignment audit checked **544 64-bit ELF files**, including nested Python,
FFmpeg, aria2c and QuickJS runtime ZIPs and MMKV artifacts. **Ten** FFmpeg WebP
libraries (five each for arm64-v8a/x86_64) still advertise 4096-byte PT_LOAD
alignment: `libsharpyuv`, `libwebpdecoder`, `libwebp`, `libwebpdemux`, `libwebpmux`.
Their native runtime must be rebuilt/replaced and tested on a 16 KB system.
APK `zipalign -c -P 16 -v 4` passed for x86_64; this does not repair the nested
ELFs or prove 16 KB readiness. `apksigner verify --verbose --print-certs` passed
for the debug APK with its Android Debug v2 signature. Production signing was
not tested. Maven Central metadata confirms 0.18.1 is the latest official
wrapper artifact, so no unverified binary provider was substituted.

## Fixtures and licenses

- Baseline and public opt-in source: https://media.w3.org/2010/05/bunny/trailer.mp4
  — Big Buck Bunny, Blender Foundation, CC BY 3.0; license
  https://peach.blender.org/about/ . The baseline used a 2-second excerpt over
  loopback, with matching encoded stream hashes (docs/BUILD.md).
- Android engine test: two-second FFmpeg-generated test pattern and sine tone,
  dedicated to CC0 1.0 by the fork, served only from the instrumented app's
  loopback fixture server. Video, audio-only and HTML5 playlist outputs were
  checked using bytes and MediaExtractor tracks. This lower-layer test does
  not relax production URL policy. Details: docs/fixtures/README.md.
- The fixed public HTTPS test uses the normal downloader and MediaStore after
  acknowledging the real UI. Its API 29 targeted result passed 1/1 in 243.465 seconds under the
  test-only transport/trust conditions recorded above. A restricted-network test may append
  the workspace's public CA bundle only to the emulator's private Python CA
  file; TLS checks stay enabled, the APK stays unchanged and the original
  bytes are restored. Such a result must state this trust condition.

## What could not be verified and why

No physical Android device, arm64 execution, minimum API 24, Android 13
notification grant/denial matrix, Android 14/16 foreground-service behavior,
16 KB runtime, arbitrary SAF/cloud providers, SD-card loss, low disk/power-loss
recovery, long-running FGS timeout, OEM battery management or full RTL/large-font
coverage was available. Emulator setup limitations are distinguished above.
Live YouTube/SoundCloud/Vimeo extraction, a real platform playlist and source
platform changes are not covered by a generic HTML5 fixture. A Blender PeerTube
playlist returned Unsupported URL. No authenticated/private/DRM content was used.

No complete personal Seal database/preferences export was provided. The device
migration test uses a backup of the actual running app's MMKV file, extending
only that copy with representative legacy paths and checking the original
file's digest. It is not a claim about every user's backup. Existing Room
1→5 auto-migrations were retained but not re-exercised on a user's database.

GitHub CI and store publication were not run: there is no configured fork
remote/release channel, and the declined GitHub plugin was not used. Production
signing/key recovery and Android Studio IDE sync are also unverified.

## Known gaps

AGP 8.13.2/Gradle 8.13/Kotlin 2.2.21 and compatible AndroidX/Compose lines remain
behind newer AGP 9/SDK 37 lines; their major migration was not combined with
this work. MMKV 1.3.17 is deliberately the maintained 32-bit LTS line. The
wrapper still brings **Commons IO 2.5 and Jackson core/annotations/databind
2.11.1** as older transitive runtime dependencies; this is not a complete
dependency vulnerability audit. Its separately extracted native
runtime is not covered by the engine file's atomic swap. The WebP alignment
finding is a release blocker. Original translations need review for new copy.

Cookie import/extraction, authentication/proxy controls, raw commands and
quick-download bypass paths are disabled. Metadata history removal never
deletes media. Pause/resume and a persistent recoverable queue are absent;
failed/canceled private staging is retained without a recovery UI. Direct
history playback/import across application IDs, clip/chapter/subtitle/SponsorBlock
variants, real aria2c cancellation, playback apps and native OEM behavior remain
untested. A private reporting address and fork support/release URLs must be
configured before distribution. No analytics, ads or tracking SDK was added.

## Migration from Seal

New ID `app.cronos.fetch` (debug `.debug`) means separate Android private data.
Seal's history, settings, consent, cookies and SAF grants do not automatically
carry over. Keep Seal installed while its data is needed; export history before
manual experiments. Shared downloaded media stays at its existing location.
Choose a new SAF folder on API 24–28, or use Downloads/CronosFetch on API 29+.
This fork does not delete downloaded media. A full cross-app import remains
unverified. A debug APK uses an ephemeral test key; do not uninstall an existing
app to bypass an update signature mismatch without first protecting its data.

## Credential/history hygiene

The inherited sponsor query embedded an obfuscated GitHub credential. It was
not decoded, validated or used. The active request was disabled and its copied
versions were removed from every fork-created blob in the unpublished history.
The required official tag and untouched baseline remain unchanged; their
original upstream objects are an explicit prerequisite of the incremental Git
bundle. The final continuation tree at cleanup was byte-identical to the
verified tree. Author attribution was preserved. The history-cleanup audit scanned 461 new
fork blobs and found zero copies of the credential. A final audit includes the
subsequent commits and is saved as `docs/verification/final-hygiene.json`. The mapping and tree
comparisons are in docs/verification/history-sanitization.json.

Historical dependency build logs use the original commit identifiers. Their
source differs only by this sponsor-query removal where the mapping says the
tree changed. The later four individually compiled cleanup trees were unchanged
by the scrub, and the final integration suite was repeated. No claim is made
that rewritten identifiers were the hashes printed by the older runs.

## Final command and artifact checks

The final code revision is `105043f7` (bounded metadata timeout). Its x86_64
integration command below passed in **1m52s**, with **67 tests, 0 failures,
0 errors, 0 skipped** and **zero app/color lint findings**. The later ARM64
command built both debug and R8-minified unsigned release in **2m35s**.

```sh
./gradlew --no-daemon -I <external-init> assembleDebug testDebugUnitTest lintDebug :app:assembleDebugAndroidTest -PnoSplits -PABI_FILTERS=x86_64
./gradlew --no-daemon -I <external-init> assembleDebug assembleRelease -PnoSplits -PABI_FILTERS=arm64-v8a
"$ANDROID_HOME/build-tools/35.0.0/aapt" dump badging <apk>
"$ANDROID_HOME/build-tools/35.0.0/zipalign" -c -P 16 -v 4 <apk>
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs <apk>
sha256sum <apk>
git diff --check
git diff v1.13.1 -- LICENSE app/schemas
```

| Artifact | Bytes | SHA-256 |
| --- | ---: | --- |
| `CronosFetch-0.1.0-arm64-debug.apk` | 87668826 | `451640849fc05b0d288b75c8a5a1e3d62328af91d0aea52959ad741ebf9aa09e` |
| `CronosFetch-0.1.0-arm64-unsigned.apk` | 64799579 | `b2cab9f98de64f506759019dcde78c75761467539af5abfad08638ea7fddf2fc` |

Both APKs advertise only `arm64-v8a`, minimum SDK 24 and target SDK 36.
Debug ID/name are `app.cronos.fetch.debug` / **Cronos Fetch Debug**; the unsigned
candidate uses `app.cronos.fetch` / **Cronos Fetch**. The manifests contain no
legacy broad storage permission. Both pass APK 16 KB ZIP layout checking;
this does **not** resolve the nested ELF alignment blocker. The debug signature
verifies; unsigned release verification intentionally fails with missing signature
metadata, confirming no accidental debug signing. Neither ARM64 APK was executed
on a physical device, and R8 release runtime behavior is untested. The debug key
is an ephemeral test identity, not a production update key.

Raw JVM XML, lint XML/text, device runner results, APK metadata and native audit
are retained under `docs/verification/`; build and per-dependency logs accompany
the source archive. The source archive's Git bundle is incremental, requiring
upstream `v1.13.1`; `ARCHIVE.md` explains recovery. The continuation source is
clean and committed when packaged. No signing keystore, API token, emulator
profile, downloaded user media or CA private key is included.

## Commits and purposes

Implementation and baseline commits are listed below. The separately saved final
verification report also lists the final documentation commit. Older dependency
logs can be matched through the documented history-sanitization mapping.

| Commit | One-line purpose |
| --- | --- |
| `e707aedc` | docs: record the Seal 1.13.1 baseline build |
| `1252bf57` | docs: record the permitted baseline Android download |
| `14598a61` | security: discard the inherited embedded sponsor credential |
| `a5116518` | Bundle and verify the stable yt-dlp release |
| `a661b71e` | Rename the fork to Cronos Fetch |
| `5b0a0ea6` | Document Android testing, vulnerability reports and signing |
| `9a472e7d` | Run debug builds, lint and tests on pull requests |
| `f1cfc9f3` | Upgrade the pinned Gradle wrapper to 8.13 |
| `363bd29c` | docs: record the permitted baseline Android download |
| `68c81b3b` | build: upgrade Android Gradle Plugin to 8.13.2 |
| `9844bd30` | build: upgrade downloader wrapper with bundled QuickJS |
| `38f39dbd` | fix: preserve the working engine across failed installs |
| `c5475351` | build: bridge Hilt to 2.52 before the Kotlin upgrade |
| `cc201e47` | build: move Kotlin to 2.0.21 with matching compiler plugins |
| `1d7960f1` | build: bridge Hilt to 2.57.2 for newer Kotlin metadata |
| `983f1386` | build: ignore compiler state and signing-key files |
| `5fe3c7b7` | build: target API 36 and honor the engine minimum SDK |
| `ff6c2f70` | build: use JDK 17 and retain packaged license notices |
| `00b24655` | build: bridge Room to 2.7 before the Kotlin update |
| `995718e8` | build: update Kotlin and KSP2 to 2.2.21 |
| `fd01243f` | build: update Hilt to the supported AGP 8 release |
| `ff22b2f5` | build: update Room while retaining database version 5 |
| `b6dbd668` | build: update MMKV to the maintained 32-bit LTS release |
| `c2d9631f` | fix: verify bundled engines before activating them |
| `47d5db8b` | safety: require consent and validate every source URL |
| `ebb224ff` | storage: export safely with MediaStore and persisted SAF grants |
| `a77dd51d` | fix: cancel owned native processes and discard stale results |
| `21e4d1fc` | build: adopt the stable Compose BOM and replace deprecated UI APIs |
| `96480399` | build: update androidxCore to 1.17.0 |
| `e56fd9f6` | build: update androidxActivity to 1.12.4 |
| `54e02886` | build: update androidxAppCompat to 1.7.1 |
| `fc9d3450` | build: update androidxLifecycle to 2.10.0 |
| `41728491` | build: update androidxNavigation to 2.9.8 |
| `c28529bf` | build: update androidxSplashscreen to 1.2.0 |
| `72744ca2` | build: update androidMaterial to 1.13.0 |
| `447068af` | build: update androidxHiltNavigationCompose to 1.3.0 |
| `4b05e763` | build: update accompanist to 0.37.3 |
| `b417856b` | build: update androidxTestExt to 1.3.0 |
| `2bf7a5da` | build: update androidxEspresso to 3.7.0 |
| `18d261dd` | build: update kotlinxCoroutines to 1.10.2 |
| `27529aa4` | build: update kotlinxSerializationJson to 1.9.0 |
| `fcc5e03d` | build: update kotlinxDatetime to 0.7.1 |
| `562b698e` | build: update okhttp to 5.3.2 |
| `ef5c470b` | build: update coil to 3.3.0 |
| `db4b7cf1` | test: cover native media flows, consent upgrades and redacted diagnostics |
| `9975a102` | ci: pin actions and verify API 28 and 36 without release secrets |
| `ac50d568` | build: keep release signing entirely outside the checkout |
| `b538c6eb` | fix: label upstream support and original-creator credits |
| `f98c139e` | fix: resolve callback strings from observable Compose resources |
| `7f52f6a6` | cleanup: retire obsolete resources and battery-exemption hints |
| `f472faf0` | refactor: use Material 3 sheets across supported Android versions |
| `6eb99037` | fix: delegate uncaught crashes with redacted diagnostics |
| `5a21babd` | quality: enforce warning-free lint and remove obsolete platform paths |
| `56cce382` | fix: cancel owned native descendants when kernel child lists are absent |
| `86a8d6ea` | build: remove unused resolvers and keep inspection tooling debug-only |
| `c0a0e04c` | fix: classify network failures without exposing their messages |
| `105043f7` | fix: allow slow metadata handshakes with a bounded network timeout |
