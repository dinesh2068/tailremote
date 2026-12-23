#!/bin/bash
set -eu
cd "$(dirname "$0")"/..
export PATH="$JAVA_HOME/bin:$PATH"
deps=${DEPS:-"$PWD/.deps"}
mkdir -p "$deps" checks
test -s "$deps/json.jar" || curl -fsSL https://repo.maven.apache.org/maven2/org/json/json/20250517/json-20250517.jar -o "$deps/json.jar"
echo "3ea61b2a06e31edf1c91134fe9106b0ebb16628be169f3db75bc7a2b06b45796  $deps/json.jar" | sha256sum -c -
cp tests/vectors.mjs checks/
if [ -f ../web/input-sender.js ]; then
  cp ../web/input-sender.js checks/input-sender.mjs
else
  curl -fsSL https://raw.githubusercontent.com/LewisOrton/tailremote/f35f2523b973c085f096e1505306072e11428e99/web/input-sender.js -o checks/input-sender.mjs
fi
node checks/vectors.mjs > checks/packets
cp="checks:$deps/json.jar:$deps/qr.jar"
javac -cp "$cp" -d checks src/Wire.java tests/Scenarios.java
java -Dsun.net.http.allowRestrictedHeaders=true -cp "$cp" org.grimmoir.tailremote.Scenarios checks/packets
