#!/bin/bash
set -eu
bt=${BT:-$ANDROID_HOME/build-tools/35.0.0}
jar=${JAR:-$ANDROID_HOME/platforms/android-35/android.jar}
out=$(mktemp -d)
src=app/src/main
mkdir -p "$out"/{gen,classes,lib}
sed 's/<manifest /<manifest package="app.perch" /' $src/AndroidManifest.xml > "$out/AndroidManifest.xml"
for a in app/libs/*.aar; do unzip -p "$a" classes.jar > "$out/$(basename "$a").jar"; done
unzip -q app/libs/tensorflow-lite.aar 'jni/*' -d "$out"
cp -r "$out"/jni/arm* "$out/lib/"
"$bt/aapt" package -m -J "$out/gen" -M "$out/AndroidManifest.xml" -S "$src/res" -A "$src/assets" -I "$jar" --min-sdk-version 23 --target-sdk-version 34 --version-code 5 --version-name 1.3 -F "$out/raw.apk"
compiler=(javac -source 8 -target 8)
if [ -n "${ECJ:-}" ]; then compiler=(java -jar "$ECJ" -8 -proc:none); fi
"${compiler[@]}" -nowarn -bootclasspath "$jar:$bt/core-lambda-stubs.jar" -classpath "$out/tensorflow-lite.aar.jar:$out/tensorflow-lite-api.aar.jar" -d "$out/classes" $(find "$src/java" "$out/gen" -name '*.java')
(cd "$out/classes"; zip -qr "$out/app.jar" .)
"$bt/d8" --min-api 23 --lib "$jar" --output "$out" "$out"/*.jar
(cd "$out"; zip -qr raw.apk lib classes.dex)
"$bt/zipalign" 4 "$out/raw.apk" "$out/aligned.apk"
: "${KEYSTORE:=$HOME/.perch-gate.p12}"
if [ ! -f "$KEYSTORE" ]; then
 keytool -genkeypair -keystore "$KEYSTORE" -alias perch -keyalg RSA -validity 10000 -dname CN=Perch -storepass:env STOREPASS
fi
"$bt/apksigner" sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --out Perch.apk "$out/aligned.apk"
"$bt/apksigner" verify Perch.apk
