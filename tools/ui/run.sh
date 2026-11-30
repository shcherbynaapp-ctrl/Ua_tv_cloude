#!/usr/bin/env bash
# Сценарій перевірки на емуляторі: запуск, проходження вкладок, скріншоти і лог падінь.
set -x
OUT=ui-out
mkdir -p $OUT
shot() { sleep "${2:-4}"; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1; adb exec-out screencap -p > "$OUT/$1.png"; adb logcat -d -b crash > "$OUT/crash.txt"; }
tap() { python3 tools/ui/tap.py "$1"; }
adb install -r Efir.apk
adb logcat -c; adb logcat -b crash -c
adb shell am start -n ua.efir.tv/.ui.MainActivity
shot 01-start 25
shot 02-home 45
adb shell input swipe 540 1800 540 700 400; shot 03-home-scroll 4
tap "Канали";   shot 04-channels 6
tap "Суспільне"; shot 05-channels-public 3
tap "Інші"; shot 06-channels-other 3
tap "Регіони";  shot 07-regions 5
tap "Улюблені"; shot 08-favorites 4
tap "Більше";   shot 09-more 4
tap "Головна";  shot 10-home-again 4
tap "Дивитися"; shot 11-player 20
adb shell input tap 540 400; shot 12-player-controls 1
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; shot 13-fullscreen 8
adb shell input tap 1200 500; shot 13b-fullscreen-controls 1
adb shell settings put system user_rotation 0; shot 13c-portrait-again 5
adb shell input keyevent KEYCODE_BACK; shot 14-after-fullscreen 5
adb shell input keyevent KEYCODE_BACK; shot 15-back-home 4
adb logcat -d | grep -E "Efir|ua.efir|AndroidRuntime" | tail -300 > $OUT/app-log.txt
adb logcat -d -b crash > $OUT/crash.txt
exit 0
