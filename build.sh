#!/bin/bash
set -e
cd ~/GeminiShell
rm -rf build/*
mkdir -p build/gen build/obj build/apk
aapt2 compile --dir res -o build/res.zip && aapt2 link build/res.zip -o build/unaligned.apk --manifest AndroidManifest.xml -I /system/framework/framework-res.apk --java build/gen
javac -source 1.8 -target 1.8 -classpath android.jar -d build/obj build/gen/com/gemini/shell/R.java src/com/gemini/shell/KeepAliveService.java src/com/gemini/shell/MainActivity.java
D8_BIN=$(command -v d8 || find "$HOME/android-sdk/build-tools" -name "d8" 2>/dev/null | head -n 1)
if [ -n "$D8_BIN" ]; then
  "$D8_BIN" --min-api 24 --output build/ build/obj/com/gemini/shell/*.class
else
  dx --dex --output=build/classes.dex build/obj
fi
cd build && cp unaligned.apk aligned.apk && zip -uj aligned.apk classes.dex && cd ..
if [ ! -f debug.keystore ]; then keytool -genkey -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"; fi
apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out GeminiShell.apk build/aligned.apk
cp GeminiShell.apk /sdcard/Download/GeminiShell.apk
echo "✅ ГОТОВО! /sdcard/Download/GeminiShell.apk"
