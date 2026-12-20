#!/bin/bash
set -eu
cd "$(dirname "$0")"
BT=${BT:-$ANDROID_HOME/build-tools/34.0.0}
JAR=${JAR:-$ANDROID_HOME/platforms/android-34/android.jar}
mkdir -p out/classes out/dex
if ! test -s out/ok.jar; then curl -fsSL https://repo.maven.apache.org/maven2/com/squareup/okhttp3/okhttp/3.12.13/okhttp-3.12.13.jar -o out/ok.jar; fi
if ! test -s out/io.jar; then curl -fsSL https://repo.maven.apache.org/maven2/com/squareup/okio/okio/1.17.5/okio-1.17.5.jar -o out/io.jar; fi
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/base.apk -I "$JAR" --manifest AndroidManifest.xml --version-code 1 --version-name 0.1.0 out/res.zip
javac -encoding UTF-8 --release 8 -cp "$JAR:out/ok.jar:out/io.jar" -d out/classes src/*.java
jar cf out/code.jar -C out/classes .
"$BT/d8" --release --min-api 27 --lib "$JAR" --output out/dex out/code.jar out/ok.jar out/io.jar
jar uf out/base.apk -C out/dex classes.dex
"$BT/zipalign" -f 4 out/base.apk out/aligned.apk
if ! test -f out/sign.p12; then keytool -genkeypair -keystore out/sign.p12 -storepass:env SIGN_PASS -alias pulse -keyalg RSA -keysize 3072 -validity 10000 -dname CN=PulseCore; fi
"$BT/apksigner" sign --ks out/sign.p12 --ks-pass env:SIGN_PASS --out out/PulseCore.apk out/aligned.apk
"$BT/apksigner" verify --verbose out/PulseCore.apk
