#!/bin/bash
# Builds, signs and verifies the launcher APK without Gradle/aapt2.
set -euo pipefail
APP=$(cd "$(dirname "$0")" && pwd); ROOT=$(dirname "$APP")
# toolchain folder with aj/android-36/android.jar and bt/common/framework/dx.jar (see docs/android-build-toolchain.md)
TC=${TC:-$HOME/tc}
AJ=$TC/aj/android-36/android.jar
OUT=$APP/build/out; NAME=${1:-launcher}
export JAVA_TOOL_OPTIONS=""
rm -rf "$OUT"; mkdir -p "$OUT/classes"
find "$APP/src" -name '*.java' > "$OUT/srcs.txt"
javac -nowarn -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath "$AJ" -d "$OUT/classes" @"$OUT/srcs.txt"
# guard: lambdas/method refs become invoke-custom under dx, which we avoid
if find "$OUT/classes" -name '*.class' | xargs javap -c -p 2>/dev/null | grep -q invokedynamic; then
  echo "ERROR: invokedynamic found (lambda / method reference / string concat). Use anonymous classes:"
  find "$OUT/classes" -name '*.class' | while read f; do javap -c -p "$f" 2>/dev/null | grep -q invokedynamic && echo "  $f"; done
  exit 1
fi
# stored-icon files (IconDisk has no Android classes, so its format and housekeeping are tested right here)
javac -nowarn -d "$OUT/icondisk" "$APP/src/app/personal/launcher/IconDisk.java" "$ROOT/tests/IconDiskTest.java"
java -cp "$OUT/icondisk" IconDiskTest | tail -1
javac -nowarn -d "$OUT/dates" "$APP/src/app/personal/launcher/Dates.java" "$ROOT/tests/DatesTest.java"
java -cp "$OUT/dates" DatesTest | tail -1
# what the reader keeps of a page, links in shared text, typed addresses and phone numbers
javac -nowarn -encoding UTF-8 -cp "$OUT/classes:$AJ" -d "$OUT/reading" "$ROOT/tests/ReadingTest.java"
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT/reading:$OUT/classes:$AJ" app.personal.launcher.ReadingTest
# which apps search suggests
javac -nowarn -d "$OUT/likely" "$APP/src/app/personal/launcher/Likely.java" "$ROOT/tests/LikelyTest.java"
java -cp "$OUT/likely" app.personal.launcher.LikelyTest | tail -20
jar cf "$OUT/classes.jar" -C "$OUT/classes" .
java -cp "$TC/bt/common/framework/dx.jar" com.android.dx.command.Main --dex --min-sdk-version=36 --output="$OUT/classes.dex" "$OUT/classes.jar"
python3 -I "$APP/tools/mkres.py" "$APP/res" "$OUT/resout"
python3 -I "$APP/tools/axml.py" "$APP/AndroidManifest.xml" "$OUT/AndroidManifest.bin" "$OUT/resout/restable.json"
python3 -I "$APP/tools/mkapk.py" "$OUT/unsigned.apk" "$OUT/classes.dex" "$OUT/AndroidManifest.bin" "$APP/assets" "$OUT/resout"
python3 -I "$APP/tools/sign.py" "$OUT/unsigned.apk" "$OUT/$NAME.apk" "${KEY:-$ROOT/launcher.p12}" "${KEY_PASS:?set KEY_PASS to the keystore password}"
apksigtool verify "$OUT/$NAME.apk" 2>&1 | grep -v PROTOTYPE
# Signing key guard: the APK must be signed by the key pinned in signing-cert.sha256, or it
# will not install as an update. Never make a new key to get past this; restore the existing one.
python3 -I $ROOT/tools/apk-cert.py "$OUT/$NAME.apk" --expect "$(tr -d ' \n' < $ROOT/signing-cert.sha256)" >/dev/null || { rm -f "$OUT/$NAME.apk"; echo "✗ Wrong signing key: restore the original key, do not create a new one." >&2; exit 1; }
echo "▸ Signer matches signing-cert.sha256"
ls -la "$OUT/$NAME.apk"
