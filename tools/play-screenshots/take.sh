#!/usr/bin/env bash
# Projde aplikaci v emulátoru a uloží screenshoty do ./shots
set -x
PKG=io.github.marciano.smartreader
DIR=tools/play-screenshots
UI="python3 $DIR/ui.py"
mkdir -p shots

shot() { sleep "${2:-2}"; adb exec-out screencap -p > "shots/$1.png"; }
back() { adb shell input keyevent KEYCODE_BACK; sleep 1; }
launch() { adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; }

adb wait-for-device
adb shell settings put global window_animation_scale 0
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell cmd locale set-app-locales $PKG --locales cs-CZ || true

# čistý stavový řádek (10:00, plná baterie, bez notifikací)
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1000
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false

# 1) hlavní obrazovka s textem (přes sdílení textu do aplikace)
adb push $DIR/ukazka.txt /data/local/tmp/ukazka.txt
adb shell 'am start -W -a android.intent.action.SEND -t text/plain -n '$PKG'/.MainActivity --es android.intent.extra.TEXT "$(cat /data/local/tmp/ukazka.txt)"'
sleep 4
adb shell input keyevent KEYCODE_ESCAPE   # schovat klávesnici, kdyby vyskočila
shot 01-text

# 2) čtení nahlas
$UI tap btnPlayPause
shot 02-cteni 4
$UI tap btnPlayPause   # pauza
shot 02b-pauza 2

# 3) boční menu
$UI tap btnMenu
shot 03-menu 2

# 4) nastavení hlasu
$UI tap "Nastavení hlasu" && shot 04-hlas 3
back

# 5) obecné nastavení
$UI tap btnMenu; sleep 1
$UI tap "Nastavení" && shot 05-nastaveni 3
back

# 6) uložit do knihovny a ukázat knihovnu
$UI tap btnSave; sleep 2
$UI tap btnLibrary && shot 06-knihovna 3
back

# 7) dialog pro odkaz
$UI tap btnLink && shot 07-odkaz-dialog 2
back

# 8) článek z odkazu (sdílení odkazu do aplikace)
adb shell am start -W -a android.intent.action.SEND -t text/plain -n $PKG/.MainActivity --es android.intent.extra.TEXT "https://cs.wikipedia.org/wiki/Kniha"
sleep 12
adb shell input keyevent KEYCODE_ESCAPE
shot 08-clanek 1

# 9) historie
$UI tap btnHistory && shot 09-historie 3
back

# 10) tmavý režim
adb shell cmd uimode night yes
sleep 2
adb shell am force-stop $PKG
launch
adb shell input keyevent KEYCODE_ESCAPE
shot 10-tmavy 2
adb shell cmd uimode night no

ls -la shots
exit 0
