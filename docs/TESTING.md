# Android test checklist

Use a clean Android emulator or test device and only authorized fixtures.
The Blender Foundation's [Big Buck Bunny trailer](https://media.w3.org/2010/05/bunny/trailer.mp4)
carries [CC BY 3.0](https://peach.blender.org/about/). The same license
applies to the five-second excerpt used for the host playlist check.
See [engine verification](ENGINE.md) for the host commands.

| Flow | Check |
| --- | --- |
| Clean launch | Start the debug APK. Verify the first-run notice, exit the app without acknowledgment, relaunch, acknowledge, and verify the recorded state survives restart. |
| Major-version change | Install a signed test upgrade with a new major version. Check that the notice returns and blocks download entry points until acknowledged. |
| Video | Download a licensed video, verify the checksum or streams, and open it from history. |
| Audio | Extract audio from the same fixture. Check that the output contains audio only and opens from history. |
| Playlist | Download two permitted entries. Confirm that each produces a separate file and history item. |
| Share sheet | Share a supported HTTPS URL. Check confirmation, then send malformed input and check that no task starts. |
| Cancel | Cancel during transfer. Verify that the active work stops and prior media remains available. |
| Pause | Pause during transfer if the UI offers the action. Check that execution stops and the partial transfer stays available. Upstream lacks an explicit pause control. |
| Resume | Resume a paused or interrupted transfer if offered. Verify completion without a duplicate file or history entry. |
| Notifications | On API 33 and later, test permission grant and denial and check that the background notification follows the app setting. |
| Destination | Verify shared storage export using the system picker or media collection. Deny permission and repeat. |
| Old data | Exercise an upgrade on a copy of populated test history and settings. Verify rows and media before and after. |
| Compatibility | Repeat launch and core flows at minimum API, API 33, API 34, and API 36. Use at least one arm64 device and a 16 KB page-size system before release. |

Record build ID, API level, ABI, fixture URL and license, expected result,
and observed result for each check. A manual checklist item is pending until
its result is recorded.

## Observed baseline results

The source-built Seal APK installed and launched on Android 9 x86_64.
It then saved a two-second licensed excerpt. The saved H.264 and AAC
stream hashes matched the fixture. See the **Permitted download** subsection
of `docs/BUILD.md` on the `revive/baseline` branch for exact commands.
The Android 14 software emulator stopped during first-boot system setup.

The clean Cronos Fetch debug build used these commands against Gradle 8.7.

```sh
./gradlew :app:clean
./gradlew assembleDebug testDebugUnitTest :app:assembleDebugAndroidTest
aapt dump badging app/build/outputs/apk/debug/CronosFetch-0.1.0-x86_64-debug.apk
```

Both unit tests passed, and the test APK assembled. The debug APK declared
`app.cronos.fetch.debug` and the Cronos Fetch Debug launcher label. The unit
tests and instrumentation build leave the fork's Android download flows
and instrumentation execution pending.
