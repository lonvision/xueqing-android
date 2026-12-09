#!/usr/bin/env bash
set -euo pipefail

# 1. 定位 GitHub Runner 预装的 Android SDK 并自动确认全部许可证
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"

echo "ANDROID_HOME=$ANDROID_HOME"
SDKMANAGER="$(find "$ANDROID_HOME/cmdline-tools" -name sdkmanager -type f 2>/dev/null | sort -V | tail -n 1 || true)"
if [ -n "$SDKMANAGER" ]; then
  echo "Using sdkmanager: $SDKMANAGER"
  yes | "$SDKMANAGER" --licenses > /dev/null || true
fi

# 2. 准备 APK 签名密钥库（优先使用 GitHub Secrets，未配置时自动生成有效密钥库）
KEYSTORE_FILE="${RUNNER_TEMP:-/tmp}/release.jks"
rm -f "$KEYSTORE_FILE"

if [ -n "${SIGNING_KEYSTORE_BASE64:-}" ]; then
  echo "Using custom signing keystore from GitHub Secrets..."
  echo "$SIGNING_KEYSTORE_BASE64" | base64 --decode > "$KEYSTORE_FILE"
  export SIGNING_KEYSTORE_PATH="$KEYSTORE_FILE"
else
  echo "Generating default signing keystore..."
  keytool -genkeypair -v \
    -keystore "$KEYSTORE_FILE" \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -alias xueqing \
    -storepass xueqing123 \
    -keypass xueqing123 \
    -dname "CN=XueQing, O=XueQing, C=CN"
  export SIGNING_KEYSTORE_PATH="$KEYSTORE_FILE"
  export SIGNING_KEYSTORE_PASSWORD="xueqing123"
  export SIGNING_KEY_ALIAS="xueqing"
  export SIGNING_KEY_PASSWORD="xueqing123"
fi

# 3. 编译已签名的 Release APK
chmod +x ./gradlew
./gradlew assembleRelease --no-daemon --stacktrace | tee build.log

cp app/build/outputs/apk/release/app-release.apk XueQing.apk
ls -lh XueQing.apk
