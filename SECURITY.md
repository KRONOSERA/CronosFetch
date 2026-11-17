# Security policy

Cronos Fetch is a local Android downloader. Treat shared URLs, webpage and
extractor metadata, downloaded media, and open-file intents as untrusted.
The download process can access data the app can access. Review file
destinations, incoming intents, logs, and downloader arguments as security
boundaries. App-private settings and history can contain sensitive URLs.

The engine is pinned to an official yt-dlp release verified against the
upstream signed checksums. Signed app releases are the engine distribution
channel. Android checks the signing identity of an installed app update.
The app verifies the packaged engine hash before replacing its app-private
copy. See [engine verification](docs/ENGINE.md) and
[release signing](docs/RELEASE.md).

The development branch still carries inherited downloader paths and settings
that are subject to the release checklist. In particular, upstream's raw
command templates and cookie handling need review before a public release.
The baseline downloader emits URLs and arguments in logs.

Report vulnerabilities privately at `security@example.invalid`.
This address is a placeholder for the maintainer's private reporting address.
Include the app version, Android version, and reproduction steps. Remove
credentials, cookies, full source URLs, and personal media from reports.
