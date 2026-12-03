#!/bin/bash
# Builds aa-daynight-fix.apk without Gradle.
# Usage: SDK=/path/to/android-sdk ./build.sh
set -euo pipefail
cd "$(dirname "$0")"

: "${SDK:?set SDK to the Android SDK root}"
BT="$SDK/build-tools/36.0.0"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
OUT=build
rm -rf "$OUT"; mkdir -p "$OUT/stubs" "$OUT/classes" "$OUT/dex"

# 1. Compile Xposed API stubs (compile-time only, not packaged).
javac --release 8 -nowarn -cp "$ANDROID_JAR" -d "$OUT/stubs" $(find stubs -name '*.java')

# 2. Compile the module.
javac --release 8 -nowarn -cp "$ANDROID_JAR:$OUT/stubs" -d "$OUT/classes" $(find src -name '*.java')

# 3. Dex only the module classes.
"$BT/d8" --release --min-api 26 --lib "$ANDROID_JAR" --classpath "$OUT/stubs" \
    --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

# 4. Resources + manifest.
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$ANDROID_JAR" \
    --manifest AndroidManifest.xml -A assets "$OUT/res.zip"

# 5. Add classes.dex, align, sign.
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

KS=keystore/debug.jks
if [ ! -f "$KS" ]; then
    mkdir -p keystore
    keytool -genkeypair -keystore "$KS" -storepass android -keypass android \
        -alias aadaynight -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=AA DayNight Fix" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
    --out aa-daynight-fix.apk "$OUT/aligned.apk"
"$BT/apksigner" verify aa-daynight-fix.apk
echo "Built $(pwd)/aa-daynight-fix.apk"
