#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${JAVA_HOME:?Set JAVA_HOME to JDK 17}"
: "${ANDROID_JAR:?Set ANDROID_JAR to API 34 android.jar}"
: "${BUILD_TOOLS:?Set BUILD_TOOLS to Android build-tools 34.0.0 directory}"
export PATH="$JAVA_HOME/bin:$PATH"
export TZ=UTC LC_ALL=C.UTF-8
rm -rf build/classes build/generated build/dex
mkdir -p build/{classes,generated,dex}
rm -f build/res.zip build/unsigned.apk build/aligned.apk
"$BUILD_TOOLS/aapt2" compile --dir src/main/res -o build/res.zip
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest src/main/AndroidManifest.xml --java build/generated -o build/unsigned.apk build/res.zip
mapfile -t sources < <(find src/main/java build/generated -name '*.java' | sort)
javac -encoding UTF-8 --release 8 -classpath "$ANDROID_JAR" -d build/classes "${sources[@]}"
mapfile -t classes < <(find build/classes -name '*.class' | sort)
"$BUILD_TOOLS/d8" --min-api 26 --lib "$ANDROID_JAR" --output build/dex "${classes[@]}"
touch -t 200001010000 build/dex/classes.dex
(cd build/dex && zip -X -q ../unsigned.apk classes.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
if [[ "${UNSIGNED:-0}" == 1 ]]; then
  echo "Unsigned, aligned APK: build/aligned.apk"
  exit 0
fi
MODGUARD_KEYSTORE="${HAMSZA_KEYSTORE:-${MODGUARD_KEYSTORE:-}}"
: "${MODGUARD_KEYSTORE:?Set HAMSZA_KEYSTORE to your private PKCS12 signing keystore}"
MODGUARD_KEY_PASSWORD_FILE="${HAMSZA_KEY_PASSWORD_FILE:-${MODGUARD_KEY_PASSWORD_FILE:-}}"
: "${MODGUARD_KEY_PASSWORD_FILE:?Set HAMSZA_KEY_PASSWORD_FILE to the password file}"
rm -f build/HamSZa-0.8.1-beta.apk
"$BUILD_TOOLS/apksigner" sign --ks "$MODGUARD_KEYSTORE" --ks-type PKCS12 --ks-key-alias modguard --ks-pass "file:$MODGUARD_KEY_PASSWORD_FILE" --out build/HamSZa-0.8.1-beta.apk build/aligned.apk
"$BUILD_TOOLS/apksigner" verify --verbose --print-certs build/HamSZa-0.8.1-beta.apk
"$BUILD_TOOLS/zipalign" -c -p 4 build/HamSZa-0.8.1-beta.apk
