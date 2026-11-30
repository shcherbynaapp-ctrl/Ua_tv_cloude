#!/usr/bin/env bash
# Сценарій перевірки на емуляторі: запуск, проходження вкладок, скріншоти і лог падінь.
set -x
OUT=ui-out
mkdir -p $OUT
shot() { sleep "${2:-4}"; adb exec-out screencap -p > "$OUT/$1.png"; }
adb install -r Efir.apk
adb logcat -c
adb shell am start -n ua.efir.tv/.ui.MainActivity
shot 01-start 20
shot 02-home 40
python3 tools/ui/tap.py "Канали";   shot 03-channels 6
adb shell input swipe 500 1500 500 600 300; shot 04-channels-scroll 4
python3 tools/ui/tap.py "Регіони";  shot 05-regions 5
python3 tools/ui/tap.py "Улюблені"; shot 06-favorites 4
python3 tools/ui/tap.py "Більше";   shot 07-more 4
python3 tools/ui/tap.py "Головна";  shot 08-home-again 4
# Відкрити перший канал з головного екрана.
python3 tools/ui/tap.py "Дивитися"; shot 09-player 15
adb shell input tap 540 300; shot 10-player-controls 2
adb shell input keyevent KEYCODE_BACK; shot 11-back 4
adb shell uiautomator dump /sdcard/ui.xml >/dev/null; adb pull /sdcard/ui.xml $OUT/last-ui.xml
adb logcat -d > $OUT/logcat-full.txt
grep -E "AndroidRuntime|FATAL|EfirRepo|Exception" -A 30 $OUT/logcat-full.txt | head -400 > $OUT/crash.txt || true
tail -c 2000000 $OUT/logcat-full.txt > $OUT/logcat.txt; rm $OUT/logcat-full.txt
exit 0
