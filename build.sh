#!/bin/bash
# 一键打包脚本：纯 javac + aapt2 + d8 + apksigner，不依赖 Gradle
set -e

ROOT=$(cd "$(dirname "$0")" && pwd)

# SDK / JDK 可用环境变量覆盖
if [ -z "$JAVA_HOME" ]; then
  export JAVA_HOME=/home/user/build_apk/jdk-17.0.13+11
fi
SDK=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/home/user/build_apk/sdk}}
BT=$SDK/build-tools/34.0.0
PLATFORM=$SDK/platforms/android-34/android.jar

export PATH=$JAVA_HOME/bin:$BT:$PATH
unset HTTP_PROXY HTTPS_PROXY http_proxy https_proxy ALL_PROXY all_proxy

APP=$ROOT/app
OUT=$ROOT/out
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "== 1. aapt2 compile =="
"$BT/aapt2" compile --dir "$APP/res" -o "$OUT/res.zip"

echo "== 2. aapt2 link =="
"$BT/aapt2" link -o "$OUT/base.apk" -I "$PLATFORM" \
  --manifest "$APP/AndroidManifest.xml" -R "$OUT/res.zip" \
  --java "$OUT/gen" \
  --min-sdk-version 21 --target-sdk-version 33 \
  --version-code 5 --version-name 2.0 --auto-add-overlay

echo "== 3. javac =="
find "$APP/src" -name "*.java" > "$OUT/sources.txt"
find "$OUT/gen" -name "*.java" >> "$OUT/sources.txt"
javac -source 8 -target 8 -nowarn -encoding UTF-8 \
  -bootclasspath "$PLATFORM" -d "$OUT/classes" @"$OUT/sources.txt" 2>&1 | grep -v "bootstrap class path" || true

if [ ! -f "$OUT/classes/com/jiaxiang/apihub/MainActivity.class" ]; then
  echo "COMPILE_FAILED"
  exit 1
fi

echo "== 4. d8 =="
find "$OUT/classes" -name "*.class" > "$OUT/classes.txt"
"$BT/d8" --release --min-api 21 --lib "$PLATFORM" --output "$OUT/dex" @"$OUT/classes.txt"

echo "== 5. zip dex =="
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -X "$OUT/unsigned.apk" classes*.dex)

echo "== 6. zipalign + sign =="
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

KS=${KEYSTORE:-$ROOT/keystore.jks}
KS_PASS=${KS_PASS:-snake123}
KS_ALIAS=${KS_ALIAS:-snake}
if [ ! -f "$KS" ]; then
  echo "keystore 不存在，自动生成一个（仅适合本地调试，正式发布请用自己的 keystore）"
  keytool -genkeypair -v -keystore "$KS" -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -alias "$KS_ALIAS" -keyalg RSA -keysize 2048 -validity 10950 \
    -dname "CN=key-quick-config, OU=Personal, O=Personal, C=CN" > /dev/null 2>&1
fi

"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
  --ks-key-alias "$KS_ALIAS" --v1-signing-enabled true --v2-signing-enabled true \
  --out "$OUT/apihub.apk" "$OUT/aligned.apk"

echo "== 7. verify =="
"$BT/apksigner" verify "$OUT/apihub.apk" && echo SIGN_OK
ls -lh "$OUT/apihub.apk"
"$BT/aapt2" dump badging "$OUT/apihub.apk" | head -4
