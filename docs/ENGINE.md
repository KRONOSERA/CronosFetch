# Downloader engine

The upstream tag bundles yt-dlp `2024.09.27` through
`io.github.junkfood02.youtubedl-android:library:0.17.1`. The fork uses that
wrapper and its Python 3.11 runtime with the official stable yt-dlp
`2026.10.26` ZIP executable. See the [build notes](BUILD.md) for the
upstream runtime updater and the [yt-dlp release](https://github.com/yt-dlp/yt-dlp/releases/tag/2026.10.26).

The **Update yt-dlp** row in General settings shows the active version after
initialization. Install a newer signed release of the app to update the
engine. Android verifies the signing identity when updating an installed app.
At startup the app hashes the embedded release and stages the file beside the
active engine. It synchronizes the staged file before renaming it into place.
A write, checksum, or rename failure leaves the previous engine file in place.

## Updating the pin

Download the versioned `yt-dlp`, `SHA2-256SUMS`, and `SHA2-256SUMS.sig`
assets from the official release. Use the [upstream signing key](https://github.com/yt-dlp/yt-dlp/blob/master/public.key)
with fingerprint `AC0C BBE6 848D 6A87 3464 AF4E 57CF 6593 3B5A 7581`.
Check the signature and checksum before replacing the app resource.

```sh
gpg --show-keys --with-fingerprint public.key
gpg --import public.key
gpg --verify SHA2-256SUMS.sig SHA2-256SUMS
grep '  yt-dlp$' SHA2-256SUMS | sha256sum --check -
python3 yt-dlp --version
```

Replace `app/src/main/res/raw/ytdlp` and update `RELEASE` and
`EXPECTED_HASH` in `BundledEngine.kt`. Review the release's Python and
extractor dependencies. Preserve updated license files in the app's license
assets. The yt-dlp and EJS code is distributed under the Unlicense. The
bundled JavaScript asset headers retain the ISC and MIT notices for their
dependencies. Matching source is available in the versioned release and
[ytdlp-ejs 0.8.0 tag](https://github.com/yt-dlp/ejs/tree/0.8.0).

The Regular Settings screen has no runtime yt-dlp fetch. The inherited
custom-command feature remains a separate path that can pass arguments
directly to the engine. Its hardening is tracked in the release checklist.

## Verification

The build used `./gradlew assembleDebug testDebugUnitTest`. The resulting
x86_64 APK contained `res/raw/ytdlp` with the signed release checksum.

On the Linux build host, the official ZIP executable downloaded
a byte-identical MP4, extracted one AAC stream to M4A, and downloaded both
entries of an HTML5 media playlist. The fixtures used the Blender Foundation's
[Big Buck Bunny trailer](https://media.w3.org/2010/05/bunny/trailer.mp4) and a
five-second excerpt from it, under [CC BY 3.0](https://peach.blender.org/about/).
The host ran `python3 -m http.server` with the fixtures and used these engine
commands with its loopback URLs.

```sh
python3 yt-dlp --ignore-config --proxy '' --no-progress -o 'video.%(ext)s' http://127.0.0.1:8876/bigbuckbunny-trailer.mp4
python3 yt-dlp --ignore-config --proxy '' --no-progress -x --audio-format m4a -o 'audio.%(ext)s' http://127.0.0.1:8876/bigbuckbunny-trailer.mp4
python3 yt-dlp --ignore-config --proxy '' --no-progress --yes-playlist -o '%(playlist_index)s-%(id)s.%(ext)s' http://127.0.0.1:8877/index.html
```

A public Blender PeerTube playlist was tried separately and returned
`Unsupported URL` from the engine. The host checks leave Android playback,
engine replacement under a simulated write failure, and live YouTube
extraction unverified.
