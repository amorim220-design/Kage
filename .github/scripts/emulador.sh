#!/usr/bin/env bash
# Abre o app no emulador, no formato de tela do celular (2400x1080 deitado), e guarda fotos, vídeo e o registro.
set -x
mkdir -p saida
APK=$(ls apk/*.apk | head -1)
adb install -r "$APK"
PKG=$(adb shell pm list packages | grep kagethunder | head -1 | sed 's/package://' | tr -d '\r')
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb logcat -c
adb shell am start -W -n "$PKG/com.example.MainActivity" | tee saida/inicio.txt
sleep 12
adb exec-out screencap -p > saida/01-titulo.png
adb shell uiautomator dump /sdcard/ui.xml; adb pull /sdcard/ui.xml saida/ui.xml
adb shell pidof "$PKG" > saida/pid.txt
adb logcat -d > saida/logcat.txt
exit 0
