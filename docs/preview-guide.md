# Scarecrow 0.3 preview guide

## Queue and resume

Use **Add to queue** for each supported HTTPS link. Each card uses the preferences in effect when you add it. Above the cards, **Simultaneous downloads** lets you choose one, two, three, or four active transfers. Extra items wait for a slot. Pausing a card frees its slot for the next waiting item.

For a first test, paste the public [Big Buck Bunny trailer][sample] into Scarecrow. The Blender Foundation publishes it under [CC BY 3.0][attribution]. Tap **Add to queue** to try normal extraction. On supported direct-media hosts, **Download original file** saves the original bytes.

| What the card shows | What to do |
| --- | --- |
| **Paused** | Tap **Resume** when you want this item to run again. |
| **Interrupted · ready to retry** | Reopen the app and tap **Resume**. Extracted streams can reuse partial data when the source and yt-dlp support it. |
| **The source cannot resume these bytes** | Choose **Restart from zero** to discard the partial copy and re-download. Dismiss the prompt to keep the partial copy. |
| **Open** | The file has been exported. Open it from its card in the queue. |

On Android 10 and newer, video defaults to `Download/Scarecrow` and audio to `Download/Scarecrow/Audio`. On Android 7–9, select a destination in Settings with the system folder picker.

## Component updates

Open **Settings → General → Download components**. **Automatic component updates** schedules a daily check. **Unmetered networks only** is enabled by default. **Check now** uses the current connection.

| Component | Update path |
| --- | --- |
| yt-dlp and EJS | Scarecrow verifies the release signature and SHA-256, checks the engine version and matching EJS files, then activates the update when the engine is idle. It retains the previous verified copy. |
| Python, FFmpeg, aria2, and QuickJS | The dialog checks the upstream Android runtime bundle. New binaries arrive together in a signed Scarecrow app update. |

## Build from source

Open the [0.3 source archive on GitHub][source], sign in with an account that can read the repository, and choose **Download raw file**. The ZIP contains the `Scarecrow/` Gradle project. Install JDK 17, Android SDK Platform 36, and Android SDK Build-Tools 35.0.0. Set `ANDROID_HOME` to your SDK directory.

```bash
unzip -q Scarecrow-0.3-source.zip
cd Scarecrow
./gradlew :app:assembleDebug :app:testDebugUnitTest \
  -PnoSplits -PABI_FILTERS=arm64-v8a -PscarecrowPreview=true
```

The APK is written under `app/build/outputs/apk/debug/`. The preview uses application ID `app.kronosera.scarecrow.preview03` and installs alongside the 0.2 preview. Each preview keeps its own settings and history. The source archive also includes the full engine, testing, and release notes in `Scarecrow/docs/`.

### Verify the distributed preview

The [0.3.0 build report][run] records the published APK digest, 73 passing JVM tests, and Android 16 emulator results. To verify the APK from **that run** on Linux or in Termux, run this from its download directory.

```bash
printf '%s  %s\n' \
  99b8dfc1601e9f631503c283d59e8dee5c53653358bf0b116c62cf11b72e504c \
  Scarecrow-0.3.0-arm64-preview.apk | sha256sum --check
```

[sample]: https://media.w3.org/2010/05/bunny/trailer.mp4
[attribution]: https://peach.blender.org/about/
[source]: https://github.com/KRONOSERA/CronosFetch/blob/refs/heads/build/scarecrow-0.3/Scarecrow-0.3-source.zip
[run]: https://github.com/KRONOSERA/CronosFetch/actions/runs/46340825081
