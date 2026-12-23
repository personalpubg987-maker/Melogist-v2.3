#!/usr/bin/env bash
# Installs the APK, opens it, plays a song from its search and reports what happened as annotations.
set -uo pipefail
app=com.raza.melogist.music.debug
adb() { timeout 60 "$(type -P adb)" "$@"; }
notice() { local text=${1//'%'/%25}; [ -z "$1" ] || echo "::notice::${text//$'\n'/%0A}"; }
screen() {
  adb shell rm -f /sdcard/ui.xml
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  echo "screen $1: $(adb shell cat /sdcard/ui.xml 2>/dev/null | grep -oE '(text|content-desc)="[^"]+"' | cut -d'"' -f2 | sort -u | tr '\n' '|' | cut -c1-700)"
}
# A crash, or a screen that stopped responding.
problems() {
  adb logcat -d -b crash | grep -vE '^-+' | cut -c1-240 | head -30
  adb logcat -d | grep "ANR in $app" | cut -c1-240 | head -3
}
session() { adb shell dumpsys media_session | tr -d '\r' | grep -A25 "package=$app" | grep -oE 'state=PLAYING.*speed=[0-9.]+|state=[A-Z]+\([0-9]\), position=[0-9]+|description=.*' | head -2 | tr '\n' ' '; }
fail() { echo "::error::$1%0A${2//$'\n'/%0A}"; exit 1; }

adb install -r "$(find apk -name '*.apk' | head -1)" || fail "The APK does not install" ""
adb logcat -c
adb shell pm grant $app android.permission.POST_NOTIFICATIONS
adb shell monkey -p $app -c android.intent.category.LAUNCHER 1 > /dev/null
sleep 40
timeout 60 python3 .github/tap.py Wait > /dev/null && sleep 5
report=$(screen welcome)
found=$(problems); [ -n "$(adb shell pidof $app)" ] && [ -z "$found" ] || fail "The app crashed on launch" "$found"

for _ in $(seq 1 15); do
  timeout 60 python3 .github/tap.py 'Wait' 'Begin setup' 'Finish setup' 'Finish' 'Start listening' 'Get started' 'Done' 'Skip' 'Skip for now' \
    'Not now' 'Continue' 'Next' 'No' 'Allow' 'While using the app' 'OK' > /dev/null || break
  sleep 3
done
report+=$'\n'$(screen home)
notice "$report"

adb shell "am start -a android.media.action.MEDIA_PLAY_FROM_SEARCH --es query 'Tum Hi Ho Arijit Singh' $app" > /dev/null 2>&1
report=
for second in 20 40 60; do sleep 20; report+="after ${second}s: $(session)"$'\n'; done
notice "$report"
notice "$(adb logcat -d | grep -E ' D Failover| W MusicVideo: (resource|com)' | cut -c1-230 | tail -14)"

# Opens the full player and its lyrics; both keep moving, so the screen reader often cannot describe them.
report=
timeout 60 python3 .github/tap.py 'Tum Hi Ho' > /dev/null; sleep 6
report+="full player: $(session)"$'\n'$(screen player)$'\n'
adb shell input keyevent KEYCODE_MEDIA_PAUSE; sleep 3
report+=$(screen paused)$'\n'
timeout 60 python3 .github/tap.py 'Lyrics' > /dev/null; sleep 5
report+=$(screen lyrics)$'\n'
adb shell input keyevent KEYCODE_MEDIA_PLAY; sleep 5
report+="after pause and play: $(session)"
notice "$report"
found=$(problems); [ -z "$found" ] || fail "The app crashed or froze while playing" "$found"
