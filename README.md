# Cronos Fetch

**Unofficial continuation of Seal by JunkFood02.** This independent Android
media downloader starts from the official Seal `v1.13.1` source tag,
`a2d7e5d5819d0aa8b4f5dbb906731da283a28ed1`. No APK was decompiled.
The application ID and Kotlin namespace are `app.cronos.fetch`; debug builds
use `app.cronos.fetch.debug`. The launcher name and icon identify this fork.

This is an untagged development candidate. No public fork release channel or
private vulnerability inbox is configured yet. See [verification and known
gaps](BUILD_REPORT.md) before installing or distributing it.

## Changes from Seal 1.13.1

- Packaged yt-dlp 2026.10.26, verified against upstream's signed checksums,
  with the 0.18.1 Android wrapper, Python 3.12 and packaged QuickJS.
- Engine version in General settings; engine updates arrive inside signed
  app releases. Candidate engine files are verified and executed before
  atomic replacement; failure retains the previous file.
- Explicit first-download acknowledgment, saved with a timestamp for each
  major version. Source URLs pass a tested HTTPS host policy.
- Scoped storage through MediaStore on Android 10+ or a user-selected SAF
  folder. History removal does not delete media. Private staging files are
  retained when export fails or is canceled.
- Declared data-sync foreground service, Android 13+ notification permission
  controls, private receivers and guarded share-sheet input.
- JDK 17, Gradle 8.13, AGP 8.13.2, Kotlin 2.2.21, supported AndroidX/Compose,
  Room 2.8.5, Hilt 2.58, Coil 3.3.0 and OkHttp 5.3.2. Kotlin warnings fail builds.
- Cookie extraction/import, authenticated downloading, proxy controls and raw
  command execution are disabled. No analytics, advertising or tracking SDK
  has been added. The inherited credential-based sponsor query is disabled;
  the original creator's credits and support link remain.

## Android support

Requires **Android 7.0 / API 24** or newer, matching the engine's minimum.
Android 5 and 6 support was dropped. Compile and target SDK are **36**.
This meets the API level required for new mobile Play submissions as of
November 2026; it does not establish compliance with every Play policy.
Buildable ABIs are arm64-v8a, armeabi-v7a, x86 and x86_64. Actual device coverage
and 16 KB compatibility limitations are recorded in the verification report.

## Supported sources and use

Only HTTPS source URLs with no credentials, control characters or nonstandard
ports are accepted. The exact host list is in
[DownloadPolicy.kt](app/src/main/java/app/cronos/fetch/util/DownloadPolicy.kt).
It includes public YouTube, Vimeo, SoundCloud, Dailymotion, Blender video,
W3C sample media and Wikimedia upload hosts. An allowed host does not imply
that every extractor or video works. Redirects and extractor CDN requests
are handled by yt-dlp; this list is an app input policy, not a network sandbox.

Download only content you own, have a license to keep, or are otherwise
authorized to save. You are responsible for complying with the source
platform's terms and applicable copyright law. The first-run notice requires
an explicit acknowledgment. The app does not provide legal advice.

## Build and test

Install JDK 17 and the SDK components in [docs/BUILD.md](docs/BUILD.md).
Run from the checkout:

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest lintDebug :app:assembleDebugAndroidTest
# With a running x86_64 emulator:
./gradlew :app:connectedDebugAndroidTest -PnoSplits -PABI_FILTERS=x86_64
```

Artifacts appear under `app/build/outputs/apk/`. Release builds are unsigned;
[docs/RELEASE.md](docs/RELEASE.md) explains signing outside the repository.
The PR workflow builds, runs JVM tests and lint, and requests instrumented
checks on API 28 and 36. Remote CI results must be obtained before tagging.
See [docs/TESTING.md](docs/TESTING.md) for permitted fixtures and the manual checklist.

## Moving from Seal

The new application ID installs alongside Seal. **Private settings, consent,
cookies, database and history do not transfer automatically.** Keep Seal
installed while you need its private data; removing it can remove that data.
Downloaded media in shared storage stays where it is. This fork never deletes
those files as part of migration or history removal.

Choose a destination with the system folder picker (required on API 24–28);
on Android 10+ the default is `Downloads/CronosFetch`. Existing SAF grants do
not transfer across application IDs. Export history in Seal before any manual
transfer. Cross-app history import, old file links and a real user's full Seal
export have not been verified. Cookie import and raw command execution stay
disabled even if an old backup contains those records. Room remains at schema
version 5, with unchanged exported schemas. Destination preferences migrate
separately as version 1 while retaining the old values.

## Security reports

Follow [SECURITY.md](SECURITY.md). The private address is a placeholder and must
be configured by a maintainer before a public release. Do not post credentials,
private media or full source URLs in a public issue. Original Seal support
links in the app are clearly labeled as upstream resources.

## Known gaps

Pause/resume, persistent queue recovery, recovery UI for retained staging files,
full provider/OEM coverage and production release signing remain incomplete.
See the report for exact test results, warnings, dependencies deliberately kept
on compatible branches and release blockers. `v0.1.0-revive` is withheld until
Phases 1–5 pass. No production signing key or API token is included in the
current application source.

## Credits and license

Seal was created by [JunkFood02](https://github.com/JunkFood02/Seal).
Its downloader GUI uses [yt-dlp](https://github.com/yt-dlp/yt-dlp)
and [youtubedl-android](https://github.com/yausername/youtubedl-android).
The original credits include [Read You](https://github.com/Ashinch/ReadYou),
[Music You](https://github.com/Kyant0/MusicYou),
[dvd](https://github.com/yausername/dvd),
[Material color utilities](https://github.com/material-foundation/material-color-utilities),
and [Monet](https://github.com/Kyant0/Monet).
The translated upstream READMEs document the original project.

Cronos Fetch and the original Seal source carry the **GNU General Public
License, version 3**. See [LICENSE](LICENSE) and the
[upstream README](https://github.com/JunkFood02/Seal/blob/v1.13.1/README.md).
The engine includes its own license assets and bundled dependency notices.
