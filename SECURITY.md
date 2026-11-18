# Security policy

## Reporting

Report vulnerabilities privately at `security@example.invalid`.
**This is an unconfigured placeholder, not a working inbox.** A maintainer must
replace it or enable a private repository advisory channel before publishing.
Include the app version, Android version and minimal reproduction steps. Remove
credentials, cookies, full source URLs and personal media. Do not send secrets
to upstream Seal's issue tracker on behalf of this independent fork.

## Threat model

Shared intents, pasted URLs, extractor metadata, filenames, downloaded media,
backup files and document providers are untrusted. Android's application UID
and its private directories isolate settings, history and staging files from
other ordinary apps. User-selected SAF providers and shared media collections
are outside that boundary. The engine and its native children run with the
app's own permissions; they are not a separate sandbox.

The app accepts only policy-approved HTTPS source hosts, rejects userinfo,
nonstandard ports, controls and deceptive path forms, sanitizes final filenames,
and gates backend requests on consent and engine readiness. The host allowlist
applies to app inputs; yt-dlp still follows redirects and fetches media/CDNs.
It is not an SSRF-proof outbound firewall. Native extractor/parser bugs and a
compromised allowed service remain relevant risks.

Cookie extraction/import, authentication options, proxies and raw command
execution are disabled. Requests ignore external configs, disable plugin paths,
remote components and geo-bypass options. No DRM or access-control bypass has
been added. The inherited obfuscated GitHub credential was removed from active
source without using or validating it; its sponsor API request is disabled.
The copied credential was also scrubbed from fork-created Git blobs. The
required unchanged upstream/baseline objects remain a separate prerequisite;
do not reuse credentials found in original upstream revisions.

Consent timestamps and version records are stored locally. Logs and copyable
error reports omit raw engine output, redact URLs/headers and exclude exception
messages/causes. History intentionally contains source URLs and media locations;
these remain sensitive app data. Android backup is enabled as inherited;
device backup security and user-exported backups need separate care. No remote
crash-reporting or telemetry service has been added. Redaction covers app-controlled
diagnostics; Android system/native bug reports need separate review before sharing.

## Update trust model

The signed APK is the engine distribution boundary. Android validates the
installed app's signing identity on update. The maintainer must protect the
release key and publish matching GPL source and third-party notices.

The embedded yt-dlp pin is checked against upstream's signed checksum file.
The public signing key was obtained from the official GitHub project over
HTTPS and its fingerprint was recorded; this is not an independently verified
out-of-band trust anchor. Build dependencies and packaged Python/QuickJS/FFmpeg
come from their publishers' Maven artifacts over HTTPS. See [docs/ENGINE.md](docs/ENGINE.md).

At startup the app stages the embedded engine in the active engine's directory,
syncs it, checks its SHA-256, runs a bounded native version preflight and atomically
renames it. Failure leaves the prior engine file intact. There is no runtime
engine-code fetch or remote plugin installer. The version/update row explains
installing a newer signed app release; no fork download service is configured.

The wrapper still extracts its APK-packaged native runtime into private storage.
That wrapper extraction is separate from the engine file's atomic replacement;
whole-APK runtime rollback, power-loss recovery and every filesystem failure
have not been proved. Device rollback coverage is listed in the test report.

## Release boundaries

Release APKs are unsigned until explicitly signed outside the checkout.
Debug keys are for testing and cannot establish a production update identity.
PR jobs receive no signing secrets and have read-only repository permissions.
Pause/resume, OEM background behavior, provider failure recovery and older Room
schema upgrades require further validation. No security audit or store approval
is claimed. See [BUILD_REPORT.md](BUILD_REPORT.md) for observed coverage.
