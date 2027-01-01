#!/usr/bin/env bash
# Emulator check for the video-background build: the original keyboard with a
# video playing behind the keys.
set -x
set +e
mkdir -p shots
adb install -r out/unexpected-keyboard-video.apk
ffmpeg -y -f lavfi -i "gradients=size=720x1280:rate=30:duration=8:c0=0xD81B60:c1=0x1E88E5:speed=0.03" -f lavfi -i sine=frequency=440:duration=8 -c:v libx264 -preset ultrafast -pix_fmt yuv420p -c:a aac -shortest /tmp/bg.mp4
adb root || true
sleep 3
adb wait-for-device
adb push /tmp/bg.mp4 /data/local/tmp/bg.mp4
adb shell mkdir -p /data/data/juloo.keyboard2.video/files
adb shell "cat /data/local/tmp/bg.mp4 > /data/data/juloo.keyboard2.video/files/bg.mp4"
UID_APP=$(adb shell dumpsys package juloo.keyboard2.video | grep -m1 'userId=' | tr -dc '0-9')
adb shell chown -R $UID_APP:$UID_APP /data/data/juloo.keyboard2.video/files
adb shell chmod 644 /data/data/juloo.keyboard2.video/files/bg.mp4
adb shell ime disable com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME || true
adb shell ime disable com.google.android.tts/com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodService || true
adb shell ime enable juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
adb shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
adb shell settings put secure default_input_method juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
adb shell settings put secure show_ime_with_hard_keyboard 1 || true
# The video background, on, with the sound off.
printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" "<boolean name=\"video_background_enabled\" value=\"true\" />" "<string name=\"video_background_uri\">file:///data/data/juloo.keyboard2.video/files/bg.mp4</string>" "<string name=\"video_background_sound\">silent</string>" "<int name=\"video_background_dim\" value=\"30\" />" "<int name=\"video_background_key_alpha\" value=\"40\" />" "<string name=\"physical_keyboard_behavior\">show</string>" "<string name=\"layout\">arab_alt</string>" "<boolean name=\"need_migration\" value=\"false\" />" "</map>" > /tmp/prefs.xml
adb push /tmp/prefs.xml /data/local/tmp/prefs.xml
adb shell mkdir -p /data/user_de/0/juloo.keyboard2.video/shared_prefs
adb shell "cat /data/local/tmp/prefs.xml > /data/user_de/0/juloo.keyboard2.video/shared_prefs/juloo.keyboard2.video_preferences.xml"
adb shell chown -R $UID_APP:$UID_APP /data/user_de/0/juloo.keyboard2.video
adb shell restorecon -R /data/user_de/0/juloo.keyboard2.video
adb shell am force-stop juloo.keyboard2.video
adb shell ime enable juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
adb shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
adb shell settings put secure default_input_method juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true
adb shell am start -a android.intent.action.SENDTO -d sms:10086 || true

# Tap the message field and wait for OUR keyboard to actually be on screen.
shown=0
for i in $(seq 1 12); do
  sleep 5
  adb shell input tap 540 2230 || true
  sleep 3
  cur=$(adb shell dumpsys input_method | grep -m1 'mCurMethodId' || true)
  sh=$(adb shell dumpsys input_method | grep -m1 'mInputShown' || true)
  echo "try $i: $cur | $sh"
  if echo "$cur" | grep -q juloo.keyboard2.video && echo "$sh" | grep -q 'true'; then
    shown=1
    break
  fi
  # Keep our IME selected if something switched it away.
  adb shell ime enable juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
  adb shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
  adb shell settings put secure default_input_method juloo.keyboard2.video/juloo.keyboard2.Keyboard2 || true
done

# Let the player start and the see-through state settle.
sleep 4
adb shell dumpsys input_method | grep -E 'mCurMethodId|mInputShown' > shots/ime-before-shot.txt || true
echo "SHOWN=$shown" >> shots/ime-before-shot.txt
cat shots/ime-before-shot.txt
adb exec-out screencap -p > shots/video-on.png
adb shell dumpsys input_method > shots/ime-state.txt || true
adb logcat -d > shots/logcat.txt || true
grep -iE "ExoPlayer|VideoBackground|FATAL" shots/logcat.txt | tail -20 || true
exit 0
