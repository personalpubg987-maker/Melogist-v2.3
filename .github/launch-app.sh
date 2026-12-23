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
sleep 45
screen home
if [ -z "$(adb shell pidof $app)" ] || [ -n "$(crashes)" ]; then
  crash=$(crashes); echo "::error::The app crashed on launch%0A${crash//$'\n'/%0A}"
  exit 1
fi
adb shell am start -a android.intent.action.VIEW -d 'https://music.youtube.com/watch?v=4NRXx6U8ABQ' $app > /dev/null
sleep 50
screen player
notice "media session: $(adb shell dumpsys media_session | grep -A14 "$app" | grep -E 'state=|metadata|active=' | head -6)"
notice "log: $(adb logcat -d | grep -E 'MusicService|MusicVideo|PlaybackEvent|ExoPlayer|StreamResolver' | cut -c1-230 | tail -14)"
crash=$(crashes); [ -z "$crash" ] || { echo "::error::The app crashed while playing%0A${crash//$'\n'/%0A}"; exit 1; }
