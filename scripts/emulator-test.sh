#!/usr/bin/env bash
# Emulator verification for the video keyboard build.
# Run by the emulator job in .github/workflows/build.yml; needs adb + ffmpeg.
set -x
set +e
mkdir -p shots
adb install -r out/unexpected-keyboard-video.apk
adb shell pm list packages | grep keyboard2
# A short test video with moving colours, so a screenshot shows it is playing.
# A clean moving gradient (crimson to blue), no test pattern, no overlay:
# a screenshot over it shows the video colours through the keys and nothing
# that looks like a debug HUD.
ffmpeg -y -f lavfi -i "gradients=size=720x1280:rate=30:duration=8:c0=0xD81B60:c1=0x1E88E5:speed=0.03" -f lavfi -i sine=frequency=440:duration=8 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest /tmp/bg.mp4
ls -l /tmp/bg.mp4
adb root || true
sleep 3
adb wait-for-device
adb push /tmp/bg.mp4 /data/local/tmp/bg.mp4
adb shell mkdir -p /data/data/juloo.keyboard2.video/files
adb shell "cat /data/local/tmp/bg.mp4 > /data/data/juloo.keyboard2.video/files/bg.mp4"
UID_APP=$(adb shell dumpsys package juloo.keyboard2.video | grep -m1 'userId=' | tr -dc '0-9')
echo "app uid: $UID_APP"
adb shell chown -R $UID_APP:$UID_APP /data/data/juloo.keyboard2.video/files
adb shell chmod 755 /data/data/juloo.keyboard2.video/files
adb shell chmod 644 /data/data/juloo.keyboard2.video/files/bg.mp4
adb shell "ls -lZ /data/data/juloo.keyboard2.video/files"

# 1. The new settings section is reachable.
adb shell am start -n juloo.keyboard2.video/juloo.keyboard2.SettingsActivity
sleep 3
for i in 1 2 3 4 5 6; do adb shell input swipe 540 1800 540 400 200; sleep 1; done
sleep 1
adb exec-out screencap -p > shots/01-settings-video-section.png
adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
adb shell cat /sdcard/ui.xml > shots/01-ui.xml || true

# 2. Turn the video background on and show the keyboard.
adb shell am force-stop juloo.keyboard2.video
printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" "<boolean name=\"video_background_enabled\" value=\"true\" />" "<string name=\"video_background_uri\">file:///data/data/juloo.keyboard2.video/files/bg.mp4</string>" "<string name=\"video_background_sound\">silent</string>" "<int name=\"video_background_dim\" value=\"30\" />" "<string name=\"physical_keyboard_behavior\">show</string>" "<boolean name=\"need_migration\" value=\"false\" />" "</map>" > /tmp/prefs.xml
cat /tmp/prefs.xml
adb push /tmp/prefs.xml /data/local/tmp/prefs.xml
adb shell mkdir -p /data/user_de/0/juloo.keyboard2.video/shared_prefs
adb shell "cat /data/local/tmp/prefs.xml > /data/user_de/0/juloo.keyboard2.video/shared_prefs/juloo.keyboard2.video_preferences.xml"
adb shell chown -R $(adb shell dumpsys package juloo.keyboard2.video | grep -m1 userId= | tr -dc 0-9):$(adb shell dumpsys package juloo.keyboard2.video | grep -m1 userId= | tr -dc 0-9) /data/user_de/0/juloo.keyboard2.video
adb shell restorecon -R /data/user_de/0/juloo.keyboard2.video
adb shell ime list -a -s > shots/00-ime-list.txt 2>&1 || true
cat shots/00-ime-list.txt
adb shell ime disable com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME > shots/00-ime-disable-gboard.txt 2>&1 || true
cat shots/00-ime-disable-gboard.txt
adb shell ime disable com.google.android.tts/com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodService > shots/00-ime-disable-voice.txt 2>&1 || true
cat shots/00-ime-disable-voice.txt
adb shell ime enable juloo.keyboard2.video/juloo.keyboard2.Keyboard2 > shots/00-ime-enable.txt 2>&1 || true
cat shots/00-ime-enable.txt
adb shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2 > shots/00-ime-set.txt 2>&1 || true
cat shots/00-ime-set.txt
adb shell settings put secure default_input_method juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
adb shell settings get secure default_input_method
adb shell settings put secure show_ime_with_hard_keyboard 1 || true
adb shell settings get secure default_input_method
adb shell am start -a android.intent.action.SENDTO -d sms:10086 || true
sleep 6
# Tap the message field itself, twice with a pause, so the keyboard is really
# up in the video shot.
adb shell input tap 540 2230 || true
sleep 6
adb shell input tap 540 2230 || true
sleep 12
adb shell am force-stop com.google.android.apps.nexuslauncher || true
adb shell dumpsys input_method > shots/02-ime-state.txt || true
grep -E 'mInputShown' shots/02-ime-state.txt | head -2 || true
grep -E 'mCurMethodId|mInputShown|mCurId=' shots/02-ime-state.txt | head -6 || true
adb exec-out screencap -p > shots/03-keyboard-video-silent.png
# Every panel is opened through the debug broadcast, so the test does not
# depend on where the keys happen to be.
open_panel() {
  # The keyboard window can be hidden after a crash or a BACK: tap the field
  # first so the panel is actually on screen when the screenshot is taken.
  adb shell input tap 540 1240 || true
  sleep 2
  adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel "$1" > /dev/null || true
  sleep 4
  adb logcat -d -s UKVideo | grep "debug panel: $1" | tail -1 || true
}

adb shell input text "hello" || true
sleep 2
adb logcat -c || true

open_panel decor
adb exec-out screencap -p > shots/07-decor-panel.png
open_panel tools
adb exec-out screencap -p > shots/08-tools-panel.png
open_panel quick
adb exec-out screencap -p > shots/09-quick-settings.png
open_panel translate
adb exec-out screencap -p > shots/10-translation.png
open_panel text_tools
adb exec-out screencap -p > shots/11-text-tools.png
open_panel text_edit
adb exec-out screencap -p > shots/12-text-edit.png
open_panel sound
adb exec-out screencap -p > shots/13-sound.png
open_panel phrases
adb exec-out screencap -p > shots/14-phrases.png
open_panel emoji_search
adb exec-out screencap -p > shots/15-emoji-search.png
open_panel stickers
adb exec-out screencap -p > shots/16-stickers.png
open_panel keyboard
adb exec-out screencap -p > shots/17-keyboard-again.png
adb logcat -d -s UKVideo | grep 'debug panel' | tail -12 || true
# Touch accuracy: taps on key edges, on a corner and between two keys must
# each produce exactly one letter, and fast repeated taps must not drop any.
field_text() {
  adb shell uiautomator dump /sdcard/ui9.xml > /dev/null 2>&1
  adb shell cat /sdcard/ui9.xml 2>/dev/null \
    | grep 'class="android.widget.EditText"' \
    | grep -o 'text="[^"]*"' | tail -1
}
adb shell am start -a android.intent.action.SENDTO -d sms:10087 || true
sleep 6
adb shell input tap 540 1240 || true
sleep 3
adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null || true
sleep 4
adb exec-out screencap -p > shots/18a-touch-start.png
# Word suggestions: type a word prefix through the editor and look at the strip.
adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel type --es text "يس" > /dev/null 2>&1 || true
sleep 3
adb exec-out screencap -p > shots/19-suggestions.png
adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel type --es text "تعا" > /dev/null 2>&1 || true
sleep 3
adb exec-out screencap -p > shots/19b-suggestions2.png
for panel in tools calc counter date; do
  adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel $panel > /dev/null 2>&1 || true
  sleep 3
  adb exec-out screencap -p > shots/20-$panel.png
done
adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null 2>&1 || true
sleep 2
echo "touch: starting" > shots/18-touch.txt
for point in "60 1684 edge-left" "196 1684 between-keys" "940 1684 edge-right" "540 1640 top-of-key" "540 1730 bottom-of-key"; do
  set -- $point
  adb shell input tap $1 $2 || true
  sleep 2
  echo "tap $1,$2 ($3) -> $(field_text)" >> shots/18-touch.txt
done
adb shell input tap 540 1684 || true
adb shell input tap 540 1684 || true
adb shell input tap 540 1684 || true
sleep 3
echo "fast triple tap -> $(field_text)" >> shots/18-touch.txt
adb exec-out screencap -p > shots/18-touch.png
cat shots/18-touch.txt

# Clean look for the final screenshots: no video behind the keys.
adb shell "sed -i 's|name=\"video_background_enabled\" value=\"true\"|name=\"video_background_enabled\" value=\"false\"|' /data/user_de/0/juloo.keyboard2.video/shared_prefs/juloo.keyboard2.video_preferences.xml" || true

# Themes: light, Ramadan and Eid, each with words in the strip.
for th in dark light ramadan eid; do
  adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel theme --es value $th > /dev/null 2>&1 || true
  sleep 2
  adb shell am force-stop juloo.keyboard2.video
  adb shell ime enable juloo.keyboard2.video/juloo.keyboard2.Keyboard2 > /dev/null 2>&1 || true
  adb shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2 > /dev/null 2>&1 || true
  sleep 2
  adb shell am start -a android.intent.action.SENDTO -d sms:10086 || true
  sleep 8
  adb shell input tap 540 2170 || true
  sleep 8
  # Empty the field before the toolbar shot: a field that still holds text
  # keeps the word strip open, and the toolbar is what shows the circle.
  adb shell input keyevent KEYCODE_MOVE_END || true
  for i in $(seq 1 40); do adb shell input keyevent 67 || true; done
  sleep 4
  adb shell dumpsys input_method | grep -E 'mCurMethodId' | head -1 >> shots/30-theme-$th.txt
  adb exec-out screencap -p > shots/30-theme-$th.png
  adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel type --es text "تعا" > /dev/null 2>&1 || true
  sleep 2
  adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel type --es text "" > /dev/null 2>&1 || true
  sleep 2
  adb exec-out screencap -p > shots/31-theme-$th-suggestions.png
  adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel suggest --ei index 0 > /dev/null 2>&1 || true
  sleep 3
  adb exec-out screencap -p > shots/32-theme-$th-applied.png
  adb logcat -d | grep -E 'suggestions count|strip label' | tail -8 > shots/33-theme-$th-log.txt || true
done
# Real key taps, the way a person types: «تعا» on the Arabic layout, with no
# debug broadcast involved, so the suggestions must come from the real path.
adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel theme --es value light > /dev/null 2>&1 || true
adb shell am force-stop juloo.keyboard2.video
adb shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2 > /dev/null 2>&1 || true
adb shell am start -a android.intent.action.SENDTO -d sms:10084 || true
sleep 8
adb shell input tap 540 2230 || true
sleep 8
adb shell input keyevent KEYCODE_MOVE_END || true
for i in $(seq 1 30); do adb shell input keyevent 67 || true; done
sleep 2
adb exec-out screencap -p > shots/60-real-typing-empty.png
adb shell input tap 641 1690 || true
sleep 1
adb shell input tap 641 1535 || true
sleep 1
adb shell input tap 543 1690 || true
sleep 3
adb exec-out screencap -p > shots/61-real-typing-suggestions.png
adb logcat -d | grep -E 'suggestions count' | tail -6 > shots/62-real-typing-log.txt || true
cat shots/62-real-typing-log.txt

# The 123+ row must give Arabic digits on the Arabic layout.
adb shell input tap 63 2025 || true
sleep 4
adb exec-out screencap -p > shots/55-numbers-row.png
adb shell input keyevent KEYCODE_BACK || true
sleep 2

# The tools that are built but were never photographed.
for tool in clipboard onehand backup privacy size sound text_tools phrases stickers edit_text; do
  adb shell input tap 540 2230 || true
  sleep 2
  adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel tool --es id $tool > /dev/null 2>&1 || true
  sleep 4
  adb exec-out screencap -p > shots/70-tool-$tool.png
done
adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null 2>&1 || true
sleep 2

# Long press a letter: the popup shows its digit, and releasing types it.
adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel theme --es value light > /dev/null 2>&1 || true
adb shell am force-stop juloo.keyboard2.video
adb shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2 > /dev/null 2>&1 || true
adb shell am start -a android.intent.action.SENDTO -d sms:10085 || true
sleep 8
adb shell input tap 540 2170 || true
sleep 10
adb exec-out screencap -p > shots/50-before-longpress.png
adb shell "input swipe 90 1540 90 1540 1400" &
sleep 1
adb exec-out screencap -p > shots/51-longpress-popup.png
wait
sleep 2
adb exec-out screencap -p > shots/52-longpress-typed.png
# Dragging on the space bar moves the cursor instead of typing spaces.
adb shell input swipe 640 2025 950 2025 600 || true
sleep 2
adb exec-out screencap -p > shots/53-space-drag.png
# Long press backspace deletes repeatedly.
adb shell input swipe 1010 1550 1010 1550 1600 || true
sleep 2
adb exec-out screencap -p > shots/54-backspace-repeat.png
adb logcat -d > shots/logcat-silent.txt

adb shell ls -la /data/user_de/0/juloo.keyboard2.video/shared_prefs > shots/06-prefs-dir.txt 2>&1 || true
adb shell cat /data/user_de/0/juloo.keyboard2.video/shared_prefs/juloo.keyboard2.video_preferences.xml > shots/06-prefs.txt 2>&1 || true
cat shots/06-prefs-dir.txt shots/06-prefs.txt
adb shell "ls -lZ /sdcard/Android/data/juloo.keyboard2.video/files" || true
adb shell am start -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact -e phone 01000000000 || true
sleep 5
adb shell input tap 540 600 || true
sleep 20
adb exec-out screencap -p > shots/03b-keyboard-video-contact.png
adb shell dumpsys input_method | grep -E 'mCurMethodId|mInputShown' | head -4 || true
# 3. Sound mode: the player must take the audio focus.
adb shell "sed -i 's|>silent<|>sound<|' /data/user_de/0/juloo.keyboard2.video/shared_prefs/juloo.keyboard2.video_preferences.xml"
adb shell am force-stop juloo.keyboard2.video
adb shell am start -a android.intent.action.SENDTO -d sms:10086 || true
sleep 8
adb shell input tap 540 2170 || true
sleep 20
adb shell dumpsys input_method | grep -E 'mCurMethodId|mInputShown' | head -4 || true
adb exec-out screencap -p > shots/04-keyboard-video-sound.png
adb shell dumpsys audio > shots/05-dumpsys-audio.txt
grep -n -A8 'Audio Focus stack' shots/05-dumpsys-audio.txt | head -40 || true
grep -n 'juloo.keyboard2.video' shots/05-dumpsys-audio.txt | head -20 || true
adb logcat -d > shots/logcat-sound.txt
grep -i -E 'FATAL|AndroidRuntime|Video background|AndroidXMedia3' shots/logcat-sound.txt | head -40 || true
grep -c 'AndroidXMedia3' shots/logcat-silent.txt || true
grep -i -E 'FATAL EXCEPTION|BadToken' shots/logcat-silent.txt shots/logcat-sound.txt | head -10 || true
if grep -q 'FATAL EXCEPTION' shots/logcat-silent.txt shots/logcat-sound.txt; then echo "The app crashed"; exit 1; fi
ls -l shots

# The official keyboard from upstream, installed next to ours, for comparison.
curl -sL -o /tmp/upstream.apk https://github.com/Julow/Unexpected-Keyboard/releases/download/2.3.0/Unexpected-Keyboard-release.apk || true
adb install -r /tmp/upstream.apk > shots/78-upstream-install.txt 2>&1 || true
cat shots/78-upstream-install.txt
adb shell ime list -a -s > shots/79-ime-list-upstream.txt 2>&1 || true
cat shots/79-ime-list-upstream.txt
adb shell ime enable juloo.keyboard2/juloo.keyboard2.Keyboard2 || true
adb shell ime set juloo.keyboard2/juloo.keyboard2.Keyboard2 || true
adb shell settings put secure default_input_method juloo.keyboard2/juloo.keyboard2.Keyboard2 || true
adb shell am start -a android.intent.action.SENDTO -d sms:10083 || true
sleep 8
adb shell input tap 540 2230 || true
sleep 10
adb shell input tap 540 2230 || true
sleep 12
adb exec-out screencap -p > shots/80-upstream-default.png
adb shell input swipe 90 1540 90 1540 1400 &
sleep 1
adb exec-out screencap -p > shots/81-upstream-longpress.png
wait
adb shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
