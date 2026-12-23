#!/bin/bash
set -eu
cd "$(dirname "$0")"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/36.0.0:$PATH"
api="$ANDROID_HOME/platforms/android-36/android.jar"
deps=${DEPS:-"$PWD/.deps"}
mkdir -p "$deps"
(
cd "$deps"
test -s rtc.aar || curl -fsSL https://repo.maven.apache.org/maven2/io/github/webrtc-sdk/android/144.7559.14/android-144.7559.14.aar -o rtc.aar
test -s qr.jar || curl -fsSL https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar -o qr.jar
echo "44c243bb0c6ac5b0a4425e6211f7994b0d60df3cf2f5721c20c6a88aa1a68f64  rtc.aar
8d8064c1636fdaef7189dd9055c7d59950a8940a12f2293956446ec3c109fd82  qr.jar" | sha256sum -c -
unzip -qo rtc.aar classes.jar 'jni/*'
)
rm -rf out
mkdir -p out/{classes,generated,dex,lib}
aapt2 compile --dir res -o out/res.zip
aapt2 link -I "$api" --manifest AndroidManifest.xml --java out/generated -o out/base.apk out/res.zip
javac -encoding UTF-8 --release 8 -cp "$api:$deps/classes.jar:$deps/qr.jar" -d out/classes src/*.java out/generated/org/grimmoir/tailremote/R.java
jar cf out/code.jar -C out/classes .
d8 --release --min-api 26 --lib "$api" --output out/dex out/code.jar "$deps/classes.jar" "$deps/qr.jar"
cd out
cp -r "$deps"/jni/* lib/
zip -q -j base.apk dex/classes.dex
zip -qr base.apk lib/
zipalign -f -p 4 base.apk aligned.apk
: "${KEYSTORE:=$HOME/.android/tailremote-test.jks}"
mkdir -p "$(dirname "$KEYSTORE")"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -alias community -keystore "$KEYSTORE" -storepass:env STOREPASS -keypass:env STOREPASS -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=TailRemote Community Test"
fi
apksigner sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --out TailRemote-1.0.0-alpha01.apk aligned.apk
apksigner verify --verbose --print-certs TailRemote-1.0.0-alpha01.apk
