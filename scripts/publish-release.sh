#!/usr/bin/env bash
# Publishes the built APK to a GitHub Release tagged v<versionName>-<YYMMDD (Asia/Seoul).
set -euo pipefail

VER=$(grep -m1 'versionName' app/build.gradle.kts | sed 's/.*"\(.*\)".*/\1/')
DATE=$(TZ=Asia/Seoul date +%y%m%d)
TAG="v${VER}-${DATE}"
APK_NAME="dualapp-installer-${TAG}.apk"

cp app/build/outputs/apk/release/app-release.apk "$APK_NAME"

if gh release view "$TAG" -R "$GITHUB_REPOSITORY" >/dev/null 2>&1; then
  gh release upload "$TAG" "$APK_NAME" -R "$GITHUB_REPOSITORY" --clobber
else
  gh release create "$TAG" "$APK_NAME" -R "$GITHUB_REPOSITORY" \
    --title "$TAG" \
    --notes "듀얼앱 설치기 ${TAG} 릴리스 (Shizuku 기반 DUAL_APP 프로필 앱 복사 설치 · 업무 프로필 만들기/삭제 · 게스트 설치/삭제)"
fi

echo "Published: https://github.com/${GITHUB_REPOSITORY}/releases/tag/${TAG}"
