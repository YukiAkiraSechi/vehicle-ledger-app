#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="$PWD/tools/jdk17"
export PATH="$JAVA_HOME/bin:$PATH"
ANDROID_JAR="$PWD/tools/android-sdk/platforms/android-34/android.jar"
BT="$PWD/tools/android-sdk/build-tools/34.0.0"
rm -rf build/classes build/dex build/unsigned.apk build/aligned.apk build/res.zip
mkdir -p build/classes build/dex
"$BT/aapt2" compile --dir res -o build/res.zip
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 \
  -classpath "$ANDROID_JAR" \
  -d build/classes src/com/xue/vehicleledger/MainActivity.java src/com/xue/vehicleledger/ExcelIO.java
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex \
  $(find build/classes -name '*.class')
"$BT/aapt2" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  build/res.zip \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 50 --version-name 5.9
cd build/dex && zip -q ../unsigned.apk classes.dex && cd ../..
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
if [ ! -f vehicle-ledger.keystore ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore vehicle-ledger.keystore \
    -alias vehicleledger -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass vehicleledger -keypass vehicleledger \
    -dname "CN=Vehicle Ledger, O=Personal, C=CN"
fi
"$BT/apksigner" sign --ks vehicle-ledger.keystore \
  --ks-pass pass:vehicleledger --key-pass pass:vehicleledger \
  --out vehicle-ledger-v5.9.apk build/aligned.apk
cp vehicle-ledger-v5.9.apk vehicle-ledger.apk
"$BT/apksigner" verify --verbose vehicle-ledger-v5.9.apk
"$BT/aapt2" dump badging vehicle-ledger-v5.9.apk > build/badging.txt
head -5 build/badging.txt
ls -lh vehicle-ledger-v5.9.apk
sha256sum vehicle-ledger-v5.9.apk
