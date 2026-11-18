# Downloader engine

## Pins and changes

The original `v1.13.1` tag uses Android wrapper **0.17.1**, Python **3.11** and
bundled yt-dlp **2024.09.27**. Its runtime stable/nightly updater downloads
executable Python code using GitHub HTTPS, without validating the release
signature/hash, and deletes the old engine directory during replacement.

Cronos Fetch uses `io.github.junkfood02.youtubedl-android` **0.18.1**, packaged
Python **3.12**, FFmpeg, aria2c and QuickJS. The wrapper's own embedded yt-dlp
2025.11.12 is replaced by the app's pinned official stable **2026.10.26** asset.

- Official release: https://github.com/yt-dlp/yt-dlp/releases/tag/2026.10.26
- Packaged `app/src/main/res/raw/ytdlp` SHA-256:
  `e51e69e89489f199530f13d32a4342da3ddb2cf34842f364603a066db05afbf3`
- Signed checksum key fingerprint:
  `AC0C BBE6 848D 6A87 3464 AF4E 57CF 6593 3B5A 7581`
- Signing key source: https://github.com/yt-dlp/yt-dlp/blob/master/public.key
- Bundled EJS source: https://github.com/yt-dlp/ejs/tree/0.8.0

The upstream signature was verified before the resource was committed. The key
was bootstrapped from official GitHub HTTPS; its recorded fingerprint is not a
claim of independent out-of-band identity verification. Unlicense, MIT and ISC
notices for yt-dlp/EJS and their bundled JavaScript dependencies are retained
in the app's license assets; upstream wrapper/runtime notices are also retained.

## User-visible version and updating

General settings shows the active engine version after initialization. Tap the
update row for an explanation: install a newer signed Cronos Fetch app release.
The fork has no configured public release channel yet. The app neither downloads
engine code nor installs remote plugin/EJS components at runtime. Raw command,
cookie, authentication, proxy and geo-bypass controls are disabled.

`VerifiedEngineFile` stages in the active file's directory, synchronizes the
candidate, checks its digest and invokes `EngineProbe`. The probe executes the
packaged native Python with `--version`, ignores config/plugin/remote components,
checks the expected release and has a 90-second deadline. Only a valid candidate
is atomically renamed over the old file. The cached engine also gets a preflight.
An installation failure retains the previous file and reports its actual version.
`EngineReady` blocks entry until Python, FFmpeg and aria2c initialize successfully.

Four JVM tests cover engine-copy success and rejected candidates, including an
injected preflight failure. `EngineRollbackTest` verifies a real engine copy
before/after a rejected replacement and checks packaged QuickJS. Consult the
report for whether those Android tests actually ran. This file-level guarantee
does not prove rollback of the wrapper's separate native-runtime extraction or
an interrupted Android package installation.

## Updating the pin as a maintainer

Download `yt-dlp`, `SHA2-256SUMS`, `SHA2-256SUMS.sig` from the versioned official
release. Obtain/review the upstream public key and verify the fingerprint first.

```sh
gpg --show-keys --with-fingerprint public.key
gpg --import public.key
gpg --verify SHA2-256SUMS.sig SHA2-256SUMS
rg '  yt-dlp$' SHA2-256SUMS | sha256sum --check -
python3 yt-dlp --version
```

Replace the app raw resource and update `BundledEngine.RELEASE` and its expected
hash. Review Python, EJS and native-runtime requirements; update matching notices
and corresponding source references. Run unit, instrumented rollback, video,
audio and playlist checks, then build/sign a new app release. Never reuse an
unverified runtime download or disable TLS validation to make an update work.

## Fixtures and coverage boundaries

Host engine checks downloaded a byte-identical licensed Blender MP4, extracted
AAC to M4A and downloaded both HTML5 playlist entries from a local fixture server.
The upstream Android baseline completed a two-second licensed excerpt through
its normal UI. Exact historical commands are in [BUILD.md](BUILD.md).

`EngineSmokeTest` generates owned two-second video/audio inside the Android test
app using packaged FFmpeg, serves it over loopback and tests video, audio-only
and a two-entry HTML5 playlist through the native engine. Its loopback calls
are test-only: production input validation rejects HTTP/loopback. The fixture
license and URLs are in [fixtures/README.md](fixtures/README.md).

`PermittedHttpsDownloadTest` is opt-in, fixed to Blender's CC BY 3.0 trailer:
https://media.w3.org/2010/05/bunny/trailer.mp4
License: https://peach.blender.org/about/ . It acknowledges the actual first-run
UI, calls the normal downloader/foreground service, and checks published
MediaStore video/audio tracks. It does not enable arbitrary network inputs.

A Blender PeerTube playlist previously returned `Unsupported URL`; live YouTube
extraction, authentication-requiring media and arbitrary source platforms are
not established by generic fixture checks. See [TESTING.md](TESTING.md) and the
verification report for actual results and network/emulator limitations.

The API 29 fixed-source HTTPS check passed after the inherited metadata socket
timeout was raised from five to 30 seconds. It retained certificate validation
and used a disclosed emulator-only transport/CA fixture; see BUILD_REPORT.md.
This demonstrates the licensed direct-file path, not current YouTube extraction.
