#!/usr/bin/env bash
# Runs unit tests, lint and the signed release build. Invoked by .github/workflows/build-apk.yml.
set -euo pipefail

chmod +x ./gradlew

echo "::group::Unit tests"
./gradlew testDebugUnitTest --stacktrace
echo "::endgroup::"

echo "::group::Lint"
./gradlew lintDebug --stacktrace
echo "::endgroup::"

if [[ -n "${KEYSTORE_BASE64:-}" ]]; then
  echo "$KEYSTORE_BASE64" | base64 -d > "$RUNNER_TEMP/release.p12"
  export KEYSTORE_PATH="$RUNNER_TEMP/release.p12"
  export KEYSTORE_TYPE="PKCS12"
  export KEY_ALIAS="${KEY_ALIAS:-dualapp}"
fi

echo "::group::Release APK"
./gradlew assembleRelease --stacktrace
echo "::endgroup::"

ls -lh app/build/outputs/apk/release/
sha256sum app/build/outputs/apk/release/app-release.apk

if [[ -z "${KEYSTORE_PATH:-}" ]]; then
  echo "ERROR: KEYSTORE_BASE64 secret is missing; the APK would be unsigned." >&2
  exit 1
fi
