#!/usr/bin/env bash
# Installs the APK, opens it, asks it to play a song and reports what happened as annotations.
set -uo pipefail
app=com.raza.melogist.music.debug
notice() { local text=${1//'%'/%25}; [ -z "$1" ] || echo "::notice::${text//$'\n'/%0A}"; }
screen() {
  adb exec-out screencap -p > "$1.png"
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  notice "screen $1: $(adb shell cat /sdcard/ui.xml | grep -oE '(text|content-desc)="[^"]+"' | cut -d'"' -f2 | sort -u | tr '\n' '|' | cut -c1-900)"
}
crashes() { adb logcat -d -b crash | grep -vE '^-+' | cut -c1-240 | head -30; }

adb install -r "$(find apk -name '*.apk' | head -1)" || { echo "::error::The APK does not install"; exit 1; }
adb logcat -c
adb shell pm grant $app android.permission.POST_NOTIFICATIONS
adb shell monkey -p $app -c android.intent.category.LAUNCHER 1 > /dev/null
sleep 40
python3 .github/tap.py Wait > /dev/null && sleep 5
screen home
if [ -z "$(adb shell pidof $app)" ] || [ -n "$(crashes)" ]; then
  crash=$(crashes); echo "::error::The app crashed on launch%0A${crash//$'\n'/%0A}"
  exit 1
fi
steps=
for _ in $(seq 1 22); do
  tapped=$(python3 .github/tap.py 'Wait' 'Begin setup' 'Finish setup' 'Finish' 'Start listening' 'Get started' 'Done' 'Skip' 'Skip for now' 'Not now' 'Continue' 'Next' 'No' 'Allow' 'While using the app' 'OK') || { steps+=" [$tapped]"; break; }
  steps+=" $tapped;"; sleep 3
done
notice "setup:$(cut -c1-3000 <<< "$steps")"
screen setup
notice "search: $(adb shell "am start -a android.media.action.MEDIA_PLAY_FROM_SEARCH --es query 'Tum Hi Ho Arijit Singh' $app" 2>&1 | tail -2)"
for second in 15 30 60; do
  sleep $((second == 15 ? 15 : second / 2))
  notice "after ${second}s: $(adb shell dumpsys media_session | tr -d '\r' | grep -A25 "package=$app" | grep -E 'state=Playback|description=' | cut -c1-300 | head -4)"
done
screen player
python3 .github/tap.py 'Tum Hi Ho' 'Tum Hi Ho (From "Aashiqui 2")'; sleep 5
screen fullplayer
python3 .github/tap.py 'Lyrics' 'Show lyrics'; sleep 6
screen lyrics
notice "log: $(adb logcat -d --pid="$(adb shell pidof $app)" | grep -E 'Failover|MusicVideo|MusicService|StreamRes' | grep -vE '\sat |hints=' | cut -c1-260 | tail -14)"
crash=$(crashes); [ -z "$crash" ] || { echo "::error::The app crashed while playing%0A${crash//$'\n'/%0A}"; exit 1; }
