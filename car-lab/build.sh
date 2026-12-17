#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${SDK:?Android SDK requerido}"
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-35/android.jar"
mkdir -p out/classes out/dex
test -f "$JAR"
mkdir -p out/tests
javac -encoding UTF-8 -d out/tests src/sv/chepebeat/carlab/SppParser.java tests/ParserTest.java
java -cp out/tests sv.chepebeat.carlab.ParserTest
javac -encoding UTF-8 -source 8 -target 8 -classpath "$JAR" -d out/classes src/sv/chepebeat/carlab/*.java
mapfile -t CLASSES < <(find out/classes -name '*.class')
"$BT/d8" --min-api 23 --lib "$JAR" --output out/dex "${CLASSES[@]}"
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -o out/unsigned.apk
(cd out/dex && zip -j ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
keytool -genkeypair -keystore out/lab.jks -storepass android -keypass android -alias carlab -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=ChepeBeat Car Lab Test" -noprompt
"$BT/apksigner" sign --ks out/lab.jks --ks-pass pass:android --key-pass pass:android --out out/ChepeBeat-Car-Lab-v0.6.apk out/aligned.apk
"$BT/apksigner" verify --verbose --print-certs out/ChepeBeat-Car-Lab-v0.6.apk
"$BT/aapt2" dump badging out/ChepeBeat-Car-Lab-v0.6.apk
