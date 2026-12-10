<img src="assets/readme/scarecrow-banner.png" alt="Scarecrow by KRONOSERA, with a crimson scarecrow above a dark field" width="100%">

# Scarecrow

> Save audio and video on Android, one link or four at a time.

<p align="center">
  <a href="https://github.com/KRONOSERA/CronosFetch/releases/latest/download/Scarecrow-arm64.apk"><img alt="Download the latest stable Scarecrow APK for ARM64" src="https://img.shields.io/badge/download-ARM64-A31D3A?style=flat-square"></a>
  <a href="#quickstart"><img alt="Android 7.0 or newer" src="https://img.shields.io/badge/Android-7.0%2B-3D4852?style=flat-square&amp;labelColor=262329"></a>
  <a href="#quickstart"><img alt="APK architecture ARM64" src="https://img.shields.io/badge/APK-ARM64-534152?style=flat-square&amp;labelColor=262329"></a>
  <a href="https://github.com/KRONOSERA/CronosFetch/actions/runs/47512908807"><img alt="Tested on an Android 16 emulator" src="https://img.shields.io/badge/emulator-Android_16-315548?style=flat-square&amp;labelColor=262329"></a>
  <a href="LICENSE"><img alt="GNU GPL version 3" src="https://img.shields.io/badge/license-GPLv3-71404D?style=flat-square&amp;labelColor=262329"></a>
</p>

<!-- Self-hosted copies of the five Shields.io badges are in assets/readme/badges/. -->

---

## What is this?

Scarecrow is an independent continuation of [Seal][seal], built around [yt-dlp][ytdlp]. Paste a supported public HTTPS link, choose video or audio, and save it to your phone. Use it for media you own or have permission to download.

---

## Features

| Feature | What you can do |
| --- | --- |
| Parallel downloads | Run one to four independent transfers. The default is two. |
| Pause and resume | Pause one transfer while the others continue. **Download original file** can resume from saved bytes when the server confirms the file still matches. |
| Automatic updates | Get signed yt-dlp updates with matching EJS scripts. Scarecrow checks daily on unmetered networks by default. |
| AMOLED appearance | Pair a pure-black background with crimson, ice blue, mint, violet, or amber. The animated opening credits KRONOSERA. |

---

## Quickstart

[**Download APK for Android (ARM64)**][apk] · [Latest release][release] · [APK SHA-256][checksum] · [Matching source][source]

The stable release runs on ARM64 phones with Android 7.0 or newer. Open the APK in your phone’s Downloads folder to install it. Stable releases use KRONOSERA’s permanent signing key so later stable updates can install over the existing app.

Moving from an older preview? Keep it installed until you’ve checked your settings and history and opened a saved file in the stable app. See the [preview migration guide][migration].

### Older test builds

The [0.4.0 device-test release][device-test] and the [0.3.0 Preview APK][preview-03] are archived for testing. For a fresh install, use the stable APK above.

---

## Usage

1. Paste a supported link. For an audio file, enable **Save as audio** in your download preferences.
2. Tap **Add to queue**. Home shows a shortcut while transfers run. In **Downloads → Active**, choose one to four simultaneous downloads or pause a single item.
3. **Downloads → Failed** shows the reason and offers Retry and Export log (.txt). **History** opens completed files. When a source cannot match saved bytes, Scarecrow asks before starting over.


---

## Architecture and scope

The Kotlin and Jetpack Compose interface hands queued jobs to an Android foreground service. Each job keeps its own options and partial files. Scarecrow uses yt-dlp for supported sites and FFmpeg for media processing. On Android 10 and newer, the default destination is `Download/Scarecrow`, with audio in the `Audio` subfolder.

---

## Documentation

| Guide | Contents |
| --- | --- |
| [Queue and resume](docs/preview-guide.md#queue-and-resume) | Original files, interrupted transfers, and restart prompts |
| [Component updates](docs/preview-guide.md#component-updates) | Manual checks, network preferences, and native runtimes |
| [Build from source](docs/preview-guide.md#build-from-source) | Source archive, Android SDK, and ARM64 Gradle command |

---

## Contributing

[Open an issue][issues] with your Scarecrow version, Android version, and steps to reproduce the problem. For download bugs, include a public sample you have permission to share. To test a change, follow the [build guide](docs/preview-guide.md#build-from-source).

---

## License

Scarecrow is licensed under the [GNU General Public License v3](LICENSE). Bundled component licenses and upstream credits are available in **Settings → About → Open-source licenses**.

---

Maintained by [KRONOSERA][maintainer] · Based on [Seal by JunkFood02][seal].

[apk]: https://github.com/KRONOSERA/CronosFetch/releases/latest/download/Scarecrow-arm64.apk
[release]: https://github.com/KRONOSERA/CronosFetch/releases/latest
[checksum]: https://github.com/KRONOSERA/CronosFetch/releases/latest/download/Scarecrow-arm64.apk.sha256
[source]: https://github.com/KRONOSERA/CronosFetch/releases/latest/download/Scarecrow-source.zip
[device-test]: https://github.com/KRONOSERA/CronosFetch/releases/tag/v0.4.0-device-test.1
[preview-03]: https://github.com/KRONOSERA/CronosFetch/releases/download/v0.3.0-preview/Scarecrow-0.3.0-arm64-preview.apk
[migration]: https://github.com/KRONOSERA/CronosFetch/blob/v0.5.0/docs/0.4-upgrade.md
[issues]: https://github.com/KRONOSERA/CronosFetch/issues
[maintainer]: https://github.com/KRONOSERA
[seal]: https://github.com/JunkFood02/Seal
[ytdlp]: https://github.com/yt-dlp/yt-dlp

