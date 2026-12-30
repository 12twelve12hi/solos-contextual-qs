#!/usr/bin/env bash
set -euo pipefail

# Sol:OS Contextual Quick Settings — Zero-Dep Android DC1 APK Builder
# Uses Android SDK build-tools 35.0.0 + platforms/android-33/android.jar (zero Gradle/Maven deps).

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
ANDROID_DIR="$ROOT_DIR/android"
BUILD_DIR="$ANDROID_DIR/build"
DIST_DIR="$ROOT_DIR/dist"
APK_OUT="$DIST_DIR/solos-contextual-qs.apk"

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
BT="$SDK_ROOT/build-tools/35.0.0"
JAR="$SDK_ROOT/platforms/android-33/android.jar"

if [[ ! -x "$BT/aapt2" || ! -x "$BT/d8" || ! -x "$BT/zipalign" || ! -x "$BT/apksigner" ]]; then
    echo "ERROR: Android build-tools 35.0.0 not found at $BT" >&2
    exit 1
fi
if [[ ! -f "$JAR" ]]; then
    echo "ERROR: android-33 platform jar not found at $JAR" >&2
    exit 1
fi

# Sync shared catalog & app archetypes from spec/ into android/assets/
mkdir -p "$ANDROID_DIR/assets"
cp "$ROOT_DIR/spec/contextual-shortcuts.json" "$ANDROID_DIR/assets/contextual-shortcuts.json"
if [[ -f "$ROOT_DIR/spec/app-archetypes.json" ]]; then
    cp "$ROOT_DIR/spec/app-archetypes.json" "$ANDROID_DIR/assets/app-archetypes.json"
fi

# Clean build dir
rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex" "$DIST_DIR"

echo "==> [1/6] aapt2 compile resources"
"$BT/aapt2" compile --dir "$ANDROID_DIR/res" -o "$BUILD_DIR/res.zip"

echo "==> [2/6] aapt2 link manifest, resources & assets"
"$BT/aapt2" link \
    -o "$BUILD_DIR/unsigned.apk" \
    -I "$JAR" \
    --manifest "$ANDROID_DIR/AndroidManifest.xml" \
    --java "$BUILD_DIR/gen" \
    --min-sdk-version 33 \
    --target-sdk-version 33 \
    -A "$ANDROID_DIR/assets" \
    "$BUILD_DIR/res.zip"

echo "==> [3/6] javac --release 11 compile Java sources"
JAVA_FILES=()
while IFS= read -r f; do
    JAVA_FILES+=("$f")
done < <(find "$ANDROID_DIR/src" "$BUILD_DIR/gen" -name '*.java' | sort)

echo "    Compiling ${#JAVA_FILES[@]} Java files..."
javac --release 11 -Xlint:-options,-deprecation \
    -classpath "$JAR" \
    -d "$BUILD_DIR/classes" \
    "${JAVA_FILES[@]}"

echo "==> [4/6] jar & d8 dex bytecode"
jar cf "$BUILD_DIR/classes.jar" -C "$BUILD_DIR/classes" .
"$BT/d8" --release --lib "$JAR" --min-api 33 \
    --output "$BUILD_DIR/dex" \
    "$BUILD_DIR/classes.jar"

(cd "$BUILD_DIR/dex" && zip -qj "$BUILD_DIR/unsigned.apk" classes.dex)

echo "==> [5/6] zipalign"
"$BT/zipalign" -f 4 "$BUILD_DIR/unsigned.apk" "$BUILD_DIR/aligned.apk"

# Signing keystore: reuse ~/.android/debug.keystore or generate local debug keystore
KS="$HOME/.android/debug.keystore"
if [[ ! -f "$KS" ]]; then
    KS="$BUILD_DIR/debug.keystore"
    keytool -genkeypair -v -keystore "$KS" \
        -storepass android -alias androiddebugkey -keypass android \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=SolOS Contextual QS,O=Daylight,C=US" >/dev/null 2>&1
fi

echo "==> [6/6] apksigner sign & verify"
"$BT/apksigner" sign \
    --ks "$KS" \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "$APK_OUT" \
    "$BUILD_DIR/aligned.apk"

"$BT/apksigner" verify --print-certs "$APK_OUT"

SIZE_BYTES="$(stat -f%z "$APK_OUT" 2>/dev/null || stat -c%s "$APK_OUT")"
echo ""
echo "SUCCESS: Built & verified $APK_OUT (${SIZE_BYTES} bytes)"
