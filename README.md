# Cronos Fetch

Unofficial continuation of Seal by JunkFood02. Cronos Fetch is an Android
media downloader based on the official Seal `v1.13.1` source and yt-dlp.
The app uses the `app.cronos.fetch` application ID and installs alongside
the original Seal app.

This branch is under development. See the [build notes](docs/BUILD.md)
and [engine notes](docs/ENGINE.md) for the tested baseline and current pin.
The fork targets Android 16 (API 36) and requires Android 7.0 (API 24) or
newer, matching the downloader engine. Android 5 and 6 support was dropped.
Android 9 x86_64 was used for the upstream baseline launch.

## Build

Install JDK 17 and the Android SDK components in the
[build notes](docs/BUILD.md). Build the debug variant from a checkout using
`./gradlew assembleDebug`. Debug packages have the `.debug` suffix.

## Authorized use

Download only content you own, have a license to keep, or are otherwise
authorized to save. You are responsible for complying with the source
platform's terms and applicable copyright law.

## Moving from Seal

Android keeps Seal and Cronos Fetch's private app data separate. Existing
settings, local database, and history remain with Seal. Media already in
shared storage stays at its current path. Keep Seal installed if you still
need its private data. Export history from Seal before trying any manual
transfer. Cross-app history import and playback still need verification.

## Security reports

Follow the [private reporting instructions](SECURITY.md).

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
