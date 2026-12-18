#!/bin/sh
# Builds gestos.apk with the Android SDK tools only (no Gradle). Usage: ./build.sh
set -eu
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BT="$SDK/build-tools/${BUILD_TOOLS:-36.0.0}"
JAR="$SDK/platforms/android-36/android.jar"
KS="${KEYSTORE:-$HOME/.android/debug.keystore}"
OUT=build

[ -d "$BT" ] || { echo "Missing $BT: install build-tools 36 or set BUILD_TOOLS=<version>"; exit 1; }
[ -f "$JAR" ] || { echo "Missing $JAR: install the Android 36 platform"; exit 1; }
# Android Studio creates this key on first run; make one if it never ran here.
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storepass android -keypass android \
    -alias androiddebugkey -dname "CN=Android Debug,O=Android,C=US" -keyalg RSA -validity 10000

rm -rf "$OUT" && mkdir -p "$OUT/classes" "$OUT/test" "$OUT/dex"

# 1. Test the pure gesture logic on the Mac first.
javac -d "$OUT/test" src/app/gestos/Gestures.java test/GesturesTest.java
java -ea -cp "$OUT/test" GesturesTest

# 2. Resources + manifest.
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$JAR" --manifest AndroidManifest.xml \
    --min-sdk-version 34 --target-sdk-version 36 --java "$OUT/gen" "$OUT/res.zip"

# 3. Code.
javac -source 17 -target 17 -Xlint:-options -cp "$JAR" -d "$OUT/classes" $(find src "$OUT/gen" -name '*.java')
"$BT/d8" --release --min-api 34 --lib "$JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)

# 4. Align and sign with the local debug key.
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
# Same key every build, so `adb install -r` can update. No v4 signature: nothing here uses it.
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
    --v4-signing-enabled false --out gestos.apk "$OUT/aligned.apk"
echo "OK: $(pwd)/gestos.apk"
