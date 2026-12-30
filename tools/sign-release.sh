#!/usr/bin/env bash
# Signs a release APK and proves that it carries abendkasse's own signature. The release workflow runs it.
# What it checks and what to do when it fails:
# https://github.com/thomaswening/abendkasse/blob/main/docs/development.md#release-workflow
#
# Usage: tools/sign-release.sh <unsigned APK> <signed APK to write>
# Environment:
#   ANDROID_HOME                   the Android SDK
#   RELEASE_KEYSTORE_FILE          the keystore file (PKCS 12)
#   RELEASE_KEYSTORE_PASSWORD      its password
#   RELEASE_KEY_ALIAS              the key's name in it
#   RELEASE_CERTIFICATE_SHA256     the fingerprint the signed APK must have
set -euo pipefail

readonly UNSIGNED_APK="$1"
readonly SIGNED_APK="$2"

# Reduces a fingerprint to lower-case hex digits: keytool prints "39:CA:…", apksigner "39ca…".
plain_fingerprint() {
  tr -d ':[:space:]' | tr '[:upper:]' '[:lower:]'
}

newest_build_tools=$(ls -d "$ANDROID_HOME"/build-tools/[0-9]* | sort -V | tail -n 1)
# java instead of the apksigner script: the script has another name on Windows (apksigner.bat).
apksigner() {
  java -jar "$newest_build_tools/lib/apksigner.jar" "$@"
}

expected=$(plain_fingerprint <<<"$RELEASE_CERTIFICATE_SHA256")
if [[ ! "$expected" =~ ^[0-9a-f]{64}$ ]]; then
  echo "RELEASE_CERTIFICATE_SHA256 is not a SHA-256 fingerprint of 64 hex digits." >&2
  exit 1
fi

# The password goes through the environment: an argument would show in the runner's process list.
apksigner sign \
  --ks "$RELEASE_KEYSTORE_FILE" --ks-type PKCS12 --ks-key-alias "$RELEASE_KEY_ALIAS" \
  --ks-pass env:RELEASE_KEYSTORE_PASSWORD \
  --v4-signing-enabled false \
  --out "$SIGNED_APK" "$UNSIGNED_APK"

certificates=$(apksigner verify --print-certs "$SIGNED_APK")
actual=$(sed -n 's/^.*certificate SHA-256 digest: //p' <<<"$certificates" | sort -u | plain_fingerprint)
if [[ "$actual" != "$expected" ]]; then
  rm -f "$SIGNED_APK"
  echo "Signed with the wrong key: its fingerprint is $actual, not $expected. The APK was deleted." >&2
  exit 1
fi
echo "Signed $SIGNED_APK with the certificate $actual."
