#!/bin/bash
# Elden Desktop - build without Gradle (aapt2 + javac + d8 + apksigner)
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
if [ ! -d "$SDK" ]; then
  echo "Android SDK not found. Set ANDROID_HOME (e.g. export ANDROID_HOME=\$HOME/Library/Android/sdk)" >&2
  exit 1
fi
BT="$SDK/build-tools/36.0.0"
AJ="$SDK/platforms/android-36/android.jar"
OUT=build
APK_NAME=EldenDesktop.apk

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "== compile resources =="
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"

echo "== link resources =="
"$BT/aapt2" link \
  -o "$OUT/base.apk" \
  -I "$AJ" \
  --manifest AndroidManifest.xml \
  "$OUT/res.zip" \
  --java "$OUT/gen" \
  --min-sdk-version 29 \
  --target-sdk-version 35 \
  --version-code 15 \
  --version-name 1.4.1

# Keep a copy of the generated R.java under ide-gen/ so Android Studio can resolve R.* in the editor.
if [ -d ide-gen ]; then
  mkdir -p ide-gen/com/elden/desktop
  cp "$OUT/gen/com/elden/desktop/R.java" ide-gen/com/elden/desktop/R.java
fi

echo "== compile java =="
find src "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -encoding UTF-8 -nowarn -source 8 -target 8 -bootclasspath "$AJ" \
  -d "$OUT/classes" "@$OUT/sources.txt"

echo "== dex =="
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$BT/d8" --release --min-api 29 --lib "$AJ" --output "$OUT/dex" "@$OUT/classes.txt"

echo "== package =="
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -X ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
if [ ! -f debug.keystore ]; then
  echo "== create debug keystore =="
  keytool -genkeypair -keystore debug.keystore -storepass elden123 -keypass elden123 \
    -alias elden -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Elden Desktop, OU=Elden, O=Elden, L=, S=, C=CN" >/dev/null 2>&1
fi

"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:elden123 --key-pass pass:elden123 \
  --ks-key-alias elden --out "$APK_NAME" "$OUT/aligned.apk"
"$BT/apksigner" verify "$APK_NAME" >/dev/null
ls -lh "$APK_NAME"
