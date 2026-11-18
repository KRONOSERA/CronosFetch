# Release signing

Keep a dedicated release keystore outside the checkout. Run `keytool`
interactively to avoid placing passwords in shell history.

```sh
umask 077
mkdir -p "$HOME/.local/share/cronos-fetch-signing"
keytool -genkeypair -storetype PKCS12 \
  -keystore "$HOME/.local/share/cronos-fetch-signing/release.p12" \
  -alias cronos-fetch -keyalg RSA -keysize 3072 -validity 10000
```

Keep a restricted backup of the key and record its certificate fingerprint.
Keep the release key separate from the debug key. For an APK release, build the unsigned candidate and sign the aligned artifact
outside the working tree. Gradle never reads `keystore.properties`; it uses the
standard debug identity only for debug variants and leaves release variants
unsigned. There is no release fallback to the debug key.

```sh
./gradlew assembleRelease
release_tools="$ANDROID_HOME/build-tools/35.0.0"
"$release_tools/zipalign" -f -P 16 -v 4 "$CRONOS_UNSIGNED_APK" "$CRONOS_ALIGNED_APK"
"$release_tools/apksigner" sign \
  --ks "$CRONOS_KEYSTORE_PATH" --ks-key-alias "$CRONOS_KEY_ALIAS" \
  --ks-pass env:CRONOS_KEYSTORE_PASSWORD \
  --out "$CRONOS_SIGNED_APK" "$CRONOS_ALIGNED_APK"
"$release_tools/apksigner" verify --verbose --print-certs "$CRONOS_SIGNED_APK"
sha256sum "$CRONOS_SIGNED_APK"
```

Set the unsigned, aligned, and signed APK variables to distinct paths.
For Google Play, use the upload key and your Play App Signing setup for AAB
publication. The ZIP alignment command checks the APK layout. Verify the
bundled native libraries on a 16 KB system separately.

In a protected release workflow, map secrets `CRONOS_KEYSTORE_B64`,
`CRONOS_KEYSTORE_PASSWORD`, and `CRONOS_KEY_ALIAS` to environment variables.
Decode the keystore into the runner's temporary directory. Run the signing
command above using that path, and publish the signed APK and corresponding
source only after verification.

```sh
umask 077
CRONOS_KEYSTORE_PATH="$(mktemp "$RUNNER_TEMP/cronos-fetch-signing.XXXXXX")"
export CRONOS_KEYSTORE_PATH
trap 'rm -f "$CRONOS_KEYSTORE_PATH"' EXIT
printf '%s' "$CRONOS_KEYSTORE_B64" | base64 --decode > "$CRONOS_KEYSTORE_PATH"
unset CRONOS_KEYSTORE_B64
```

Keep signing secrets out of PR jobs and the repository. Use the same
signing identity for later updates. Enable private reporting before
publishing. Tag `v0.1.0-revive` only after the baseline, engine, platform,
safety, and test gates have passed.


The manual release-candidate workflow uploads unsigned build artifacts only.
It does not sign, tag, publish a release or modify repository contents. Production
signing, key backup/recovery, a protected CI signing environment and Play upload
have not been exercised. Configure the private security contact and a fork
release location first. Never use the placeholder address or upstream Seal's
release link as the fork's release support channel.
