#!/bin/bash
set -e

cd ~/GeminiShell
rm -rf build/*
mkdir -p build/gen build/obj build/apk

echo "1. Компилируем ресурсы и манифест (aapt2)..."
aapt2 compile --dir res -o build/res.zip && aapt2 link build/res.zip -o build/unaligned.apk \
    --manifest AndroidManifest.xml \
    -I /system/framework/framework-res.apk \
    --java build/gen

echo "2. Компилируем Java код (javac)..."
javac -source 1.8 -target 1.8 \
    -classpath android.jar \
    -d build/obj \
    build/gen/com/gemini/shell/R.java src/com/gemini/shell/ChatHistoryManager.java src/com/gemini/shell/KeepAliveService.java src/com/gemini/shell/MainActivity.java

echo "3. Конвертируем в DEX (dx)..."
dx --dex --output=build/classes.dex build/obj

echo "4. Упаковываем classes.dex в APK..."
cd build
cp unaligned.apk aligned.apk
zip -uj aligned.apk classes.dex
cd ..

echo "5. Создаем ключ подписи (если еще нет)..."
if [ ! -f debug.keystore ]; then
    keytool -genkey -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
fi

echo "6. Подписываем APK..."
apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out GeminiShell.apk build/aligned.apk

cp GeminiShell.apk /sdcard/Download/GeminiShell.apk
echo "✅ ГОТОВО! Файл сохранен в /sdcard/Download/GeminiShell.apk"
