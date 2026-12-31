#!/usr/bin/env bash
# Emulator verification for the video keyboard build.
# Run by the emulator job in .github/workflows/build.yml; needs adb + ffmpeg.
set -x
set +e
mkdir -p shots
adb install -r out/unexpected-keyboard-video.apk
adb shell pm list packages | grep keyboard2
# A short test video with moving colours, so a screenshot shows it is playing.
ffmpeg -y -f lavfi -i testsrc2=size=720x1280:rate=30:duration=8 -f lavfi -i sine=frequency=440:duration=8 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest /tmp/bg.mp4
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
adb shell input tap 540 2170 || true
sleep 20
adb shell am force-stop com.google.android.apps.nexuslauncher || true
adb shell dumpsys input_method > shots/02-ime-state.txt || true
grep -E 'mCurMethodId|mInputShown|mCurId=' shots/02-ime-state.txt | head -6 || true
adb exec-out screencap -p > shots/03-keyboard-video-silent.png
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
# Decorated text panel: swipe left on the Ctrl key (key5 = "decor").
# The keyboard must be showing first: the earlier steps can leave it hidden.
ensure_our_keyboard() {
  for i in 1 2 3 4; do
    cur=$(adb shell settings get secure default_input_method | tr -d '\r')
    echo "IME now: $cur"
    case "$cur" in
      *juloo.keyboard2.video*)
        if adb shell dumpsys input_method | grep -q 'mInputShown=true'; then
          echo "our keyboard is showing"
          return 0
        fi
        adb shell input tap 540 1240 || true
        sleep 4
        ;;
      *)
        adb shell ime enable juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
        adb shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
        sleep 3
        adb shell input tap 540 1240 || true
        sleep 4
        ;;
    esac
  done
  return 1
}
adb shell am start -a android.intent.action.SENDTO -d sms:10086 || true
sleep 6
adb shell input tap 540 1240 || true
sleep 4
ensure_our_keyboard || true
adb shell input text "hello" || true
sleep 3
ensure_our_keyboard || true
adb exec-out screencap -p > shots/07a-typed.png
adb logcat -c || true
for y in 2115 2160 2075; do
  adb shell input swipe 130 $y 5 $y 400 || true
  sleep 5
  if adb logcat -d -s UKVideo | grep -q 'decor pane: opening'; then
    echo "decor pane opened with a left swipe at y=$y"
    break
  fi
done
adb exec-out screencap -p > shots/07-decor-panel.png
adb logcat -d -s UKVideo | grep 'decor pane' | head -5 || true
adb shell uiautomator dump /sdcard/ui4.xml > /dev/null 2>&1
adb shell cat /sdcard/ui4.xml > shots/07-decor-ui.xml || true

# Toolbar: the grid button at the right end opens the tools panel.
adb shell input keyevent 4 || true
sleep 2
ensure_our_keyboard || true
adb logcat -c || true
for y in 1360 1400 1440 1300; do
  adb shell input tap 1000 $y || true
  sleep 4
  if adb logcat -d -s UKVideo | grep -q 'tools pane: opening'; then
    echo "tools pane opened with a tap at y=$y"
    break
  fi
done
adb exec-out screencap -p > shots/08-tools-panel.png
adb logcat -d -s UKVideo | grep 'tools pane' | head -5 || true
adb logcat -d > shots/logcat-silent.txt
grep -i -E 'FATAL|AndroidRuntime|Video background|AndroidXMedia3' shots/logcat-silent.txt | head -40 || true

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
