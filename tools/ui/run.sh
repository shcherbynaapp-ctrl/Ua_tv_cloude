#!/usr/bin/env bash
# Сценарій перевірки на емуляторі: запуск, проходження вкладок, скріншоти і лог падінь.
set -x
OUT=ui-out
mkdir -p $OUT
shot() { sleep "${2:-4}"; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1; adb exec-out screencap -p > "$OUT/$1.png"; adb logcat -d -b crash > "$OUT/crash.txt"; }
tap() { python3 tools/ui/tap.py "$1"; }
adb install -r Efir.apk
adb shell pm grant ua.efir.tv android.permission.POST_NOTIFICATIONS || true
adb logcat -c; adb logcat -b crash -c
adb shell am start -n ua.efir.tv/.ui.MainActivity
shot 01-splash 2
shot 02-home 50
shot 02b-home-preview 8
adb shell input swipe 900 500 150 500 250; shot 02c-home-preview-next 10
adb shell input swipe 540 1800 540 700 400; shot 03-home-scroll 4
# Довге натискання на картку каналу: меню.
adb shell input swipe 200 1500 200 1500 900; shot 04-channel-menu 3
adb shell input keyevent KEYCODE_BACK; sleep 2
# Якщо BACK закрив застосунок, відкриваємо знову.
adb shell am start -n ua.efir.tv/.ui.MainActivity; sleep 3
tap "Канали";   shot 05-channels 6
tap "Суспільне"; shot 06-channels-public 3
tap "Регіони";  shot 07-regions 5
tap "Улюблені"; shot 08-favorites 4
tap "Більше";   shot 09-more 4
adb shell input swipe 540 1800 540 500 400; shot 10-more-scroll 3
tap "Головна";  shot 11-home-again 4
tap "Телепрограма"; shot 12-guide 8
adb shell input keyevent KEYCODE_BACK; sleep 3
tap "1+1 Марафон"; shot 13-player 20
tap "Показати на телевізорі"; shot 13b-cast-sheet 6
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell input swipe 540 1800 540 1100 300; sleep 1; adb shell input tap 540 1300; shot 14-programme-sheet 3
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; shot 15-fullscreen 8
adb shell input tap 1200 500; shot 16-fullscreen-controls 1
adb shell settings put system user_rotation 0; shot 17-portrait-again 5
adb shell input keyevent KEYCODE_BACK; shot 18-back-home 4
# Планшет / телевізор: широкий екран.
adb shell wm size 2560x1600; adb shell wm density 320; shot 19-tablet 8
tap "Канали"; shot 20-tablet-channels 4
adb shell wm size reset; adb shell wm density reset
adb logcat -d | grep -E "Efir|ua.efir|AndroidRuntime" | tail -300 > $OUT/app-log.txt
adb logcat -d -b crash > $OUT/crash.txt
exit 0
