#!/usr/bin/env bash
set -euo pipefail
umask 077
keydir=${XDG_DATA_HOME:-"$HOME/.local/share"}/scarecrow-signing
keyfile=${SCARECROW_KEYSTORE_PATH:-"$keydir/release.p12"}
alias_name=${SCARECROW_KEY_ALIAS:-scarecrow}
mkdir -p "$(dirname "$keyfile")"
if [[ ! -e "$keyfile" ]]; then
  keytool -genkeypair -storetype PKCS12 -keystore "$keyfile" -alias "$alias_name" \
    -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=Scarecrow Release,O=KRONOSERA"
fi
echo "Keep an encrypted offline backup of $keyfile and its password before signing."
if ! IFS= read -r -s -p 'Enter the existing keystore password (typing stays hidden): ' SC_STORE_PASS </dev/tty; then
  printf '\nPassword entry interrupted. Your keystore is unchanged.\n' >&2
  exit 1
fi
echo
export SC_STORE_PASS
certfile=$(mktemp)
trap 'rm -f "$certfile"; unset SC_STORE_PASS' EXIT
if ! keytool -exportcert -alias "$alias_name" -keystore "$keyfile" -storepass:env SC_STORE_PASS -file "$certfile"; then
  echo 'Unable to unlock the existing key. Retry with the password used when you created it.' >&2
  exit 1
fi
cert=$(sha256sum "$certfile" | cut -d' ' -f1)
echo "Release certificate SHA-256 $cert"
[[ ${1:-} == --configure-github ]] || exit 0
repo=KRONOSERA/CronosFetch
environment=scarecrow-release
environments=$(gh api --paginate "repos/$repo/environments?per_page=100" --jq '.environments[].name')
if grep -Fxq "$environment" <<< "$environments"; then
  pinned=$(gh api --paginate "repos/$repo/environments/$environment/variables?per_page=100" \
    --jq '.variables[] | select(.name == "SC_CERT_SHA256") | .value')
  if [[ -n "$pinned" && "${pinned,,}" != "${cert,,}" ]]; then
    echo 'This repository already has a different release certificate. Use the backed-up keystore that matches it.' >&2
    exit 1
  fi
else
  gh api --method PUT "repos/$repo/environments/$environment" >/dev/null
fi
base64 < "$keyfile" | tr -d '\n' | gh secret set SC_KEYSTORE --env scarecrow-release --repo "$repo"
printf '%s' "$SC_STORE_PASS" | gh secret set SC_STORE_PASS --env scarecrow-release --repo "$repo"
printf '%s' "$alias_name" | gh variable set SC_KEY_ALIAS --env scarecrow-release --repo "$repo"
printf '%s' "$cert" | gh variable set SC_CERT_SHA256 --env scarecrow-release --repo "$repo"
unset SC_STORE_PASS
echo "Signing configured for KRONOSERA/CronosFetch."
