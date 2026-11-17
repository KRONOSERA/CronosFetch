# Android build

The baseline tracks the official `JunkFood02/Seal` tag `v1.13.1`
(`a2d7e5d5819d0aa8b4f5dbb906731da283a28ed1`). The attached source ZIP
matched all 374 paths and file contents at that tag. The release APK was
unused. Use the `revive/baseline` branch to reproduce the baseline.

## Baseline toolchain

| Component | Version |
| --- | --- |
| Android Studio installed | Rabbit 2 2026.2.2 Patch 1, build AI-262.10968.63.2622.16840690 |
| Gradle JVM | Eclipse Temurin 17.0.21+9 |
| App JVM toolchain | Eclipse Temurin 11.0.33+10 |
| Color JVM toolchain | Eclipse Temurin 8u512-b09 |
| Gradle wrapper | 8.7 |
| Android Gradle Plugin | 8.5.2 |
| Kotlin and Compose compiler | 1.9.23 and 1.5.11 |
| Android SDK Platform | Android 14, API 34, revision 3, extension 7 |
| Android SDK Build-Tools | 34.0.0 |
| Android SDK Command-line Tools | 23.0, build 16111833 |
| Android SDK Platform-Tools | 37.0.1 |
| Android Emulator | 37.2.13.0, build 16740729 |
| Emulator system image | Android 14 AOSP x86_64, download `x86_64-34_r04.zip`, build `UE1A.230829.036.A1/11228894` |

Install SDK packages `platforms;android-34`, `build-tools;34.0.0`,
`platform-tools`, and, for device checks, `emulator` and
`system-images;android-34;default;x86_64` through the Android Studio SDK
Manager. Set the IDE Gradle JDK or `JAVA_HOME` to JDK 17. Install JDK 8
and 11 separately or let the Foojay resolver provision them. If Gradle
cannot discover installed JDKs, list their absolute paths in
`~/.gradle/gradle.properties` under `org.gradle.java.installations.paths`.
Set `ANDROID_HOME` to the SDK directory for builds from the shell.

Sources for the toolchain include [Android Studio](https://developer.android.com/studio),
[SDK Manager](https://developer.android.com/tools/sdkmanager), and
[Temurin](https://adoptium.net/temurin/releases/). Verification used the
command-line Gradle wrapper with the JDKs above. Android Studio was installed
for IDE compatibility reference. Project sync in the IDE was outside the command-line checks.

## Baseline commands

```sh
git switch revive/baseline
git rev-parse HEAD
./gradlew --version
./gradlew assembleDebug
./gradlew testDebugUnitTest lintDebug :app:assembleDebugAndroidTest --continue
```

For a clean x86_64 emulator, use the x86_64 APK under
`app/build/outputs/apk/debug/`. Debug builds use the upstream application
ID with the `.debug` suffix. The packaged stable release is separate.

The initial Gradle process used a proxy hostname that was unreachable in
the build workspace. The successful run used the workspace HTTPS proxy and
its Java trust store via user-level Gradle properties. A separate retry used
the following additional user-level properties after the first Gradle
daemon stopped during Kotlin compilation.

```properties
org.gradle.workers.max=2
org.gradle.jvmargs=-Xmx2560m -XX:MaxMetaspaceSize=768m -XX:ActiveProcessorCount=4 -Dfile.encoding=UTF-8
kotlin.compiler.execution.strategy=in-process
```

| Baseline check | Result |
| --- | --- |
| `./gradlew assembleDebug` | Passed. Four ABI APKs and a universal APK. |
| `./gradlew testDebugUnitTest lintDebug :app:assembleDebugAndroidTest --continue` | Passed. Two JVM tests ran. App lint reported 0 errors, 99 warnings and 3 informational findings. The color module reported no lint findings. The instrumentation APK assembled. |
| `apksigner verify --verbose app/build/outputs/apk/debug/Seal-1.13.1-x86_64-debug.apk` | Passed with v1 and v2 signatures. The run used the workspace debug key. |
| Android 14 AOSP x86_64 | The system watchdog killed `system_server` while waiting for Android's permission controller during first boot. `adb install --no-incremental` returned a broken pipe. |

The baseline debug build targets API 34. It inherits the upstream storage and
permission model. The downloader library declares minimum API 24, and the
upstream app overrides that declaration to advertise API 21.

## Baseline engine

Seal `v1.13.1` uses `io.github.junkfood02.youtubedl-android:library:0.17.1`
with bundled Python 3.11 and yt-dlp `2024.09.27`. The engine version was
verified by extracting the raw resource from the published Maven dependency
and running it on the build host.

```sh
unzip -p library-0.17.1.aar res/raw/ytdlp > baseline-yt-dlp
python3 baseline-yt-dlp --version
```

The upstream app can fetch stable or nightly engine code from GitHub at
runtime. The library selects the `yt-dlp` release asset from the GitHub API,
downloads it using HTTPS, then replaces the app-private copy. The updater
does not verify the downloaded hash or a release signature. Its replacement
deletes the prior engine directory and attempts to restore the embedded
engine if installation fails.

## Emulator launch

The Android 9 AOSP x86_64 image at revision 4 booted using the software CPU
emulator. Its fingerprint was
`Android/sdk_phone_x86_64/generic_x86_64:9/PSR1.180720.012/4923214:userdebug/test-keys`.

```sh
emulator -avd seal-api28 -port 5556 -no-window -accel off -gpu swiftshader_indirect -no-audio -no-snapshot -no-boot-anim -show-kernel
adb -s emulator-5556 install --no-incremental app/build/outputs/apk/debug/Seal-1.13.1-x86_64-debug.apk
adb -s emulator-5556 shell am start -W -a android.intent.action.MAIN -n com.junkfood.seal.debug/com.junkfood.seal.MainActivity
adb -s emulator-5556 shell dumpsys activity activities
```

Installation passed and Android reported the launcher activity as resumed.
The cold `am start -W` command timed out in software emulation. The app
subsequently rendered its first-run guide and download screen. The extracted
engine on the emulator matched the engine bundled in the Maven dependency
(SHA-256 `30138173b7ffc2c7659e8b58583e9fa991c683f41b3eb182f9e3097e772f1e3b`).

## Permitted download

The source-built APK downloaded a two-second excerpt from the Blender
Foundation's [Big Buck Bunny trailer](https://media.w3.org/2010/05/bunny/trailer.mp4),
licensed [CC BY 3.0](https://peach.blender.org/about/). The emulator ran it
through the normal share, configure, and download screens.

```sh
ffmpeg -hide_banner -loglevel error -y -i bigbuckbunny-trailer.mp4 -ss 1 -t 2 -vf scale=160:90 -c:v libx264 -preset fast -crf 28 -c:a aac -b:a 32k bigbuckbunny-smoke.mp4
python3 -m http.server --bind 127.0.0.1 --directory baseline-fixture 8765
adb -s emulator-5556 reverse tcp:8765 tcp:8765
adb -s emulator-5556 shell pm grant com.junkfood.seal.debug android.permission.WRITE_EXTERNAL_STORAGE
adb -s emulator-5556 shell pm grant com.junkfood.seal.debug android.permission.READ_EXTERNAL_STORAGE
adb -s emulator-5556 shell am force-stop com.junkfood.seal.debug
adb -s emulator-5556 shell am start -a android.intent.action.MAIN -n com.junkfood.seal.debug/com.junkfood.seal.MainActivity
adb -s emulator-5556 shell am start -a android.intent.action.VIEW -d http://127.0.0.1:8765/bigbuckbunny-smoke.mp4 -n com.junkfood.seal.debug/com.junkfood.seal.MainActivity
adb -s emulator-5556 pull '/sdcard/Download/Seal/bigbuckbunny-smoke [bigbuckbunny-smoke].mp4' baseline-completed.mp4
ffprobe -v error -show_entries stream=codec_name,codec_type:format=duration,size -of compact baseline-completed.mp4
ffmpeg -v error -i baseline-fixture/bigbuckbunny-smoke.mp4 -map 0 -c copy -f streamhash -hash sha256 -
ffmpeg -v error -i baseline-completed.mp4 -map 0 -c copy -f streamhash -hash sha256 -
```

With the fixture server running, I selected **Video**, **Auto**, **Download**,
and **Allow once**. The completed MP4 contained H.264 and AAC, ran for
2 seconds, and had identical audio and video stream hashes to the fixture.
Seal added container metadata. A previous attempt on the same emulator
failed for lacking the legacy storage grant. A full-length trailer transfer
also left a partial file on the software emulator.

The test server used a loopback URL and an authorized source copy. These
results cover the Android app's direct-file flow. The build host's direct
HTTPS attempt through the workspace network returned HTTP 403.
