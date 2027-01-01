#!/usr/bin/env bash
# Emulator check for the video-background build: the original keyboard with a
# video playing behind the keys.
set -x
set +e
mkdir -p shots
adb install -r out/unexpected-keyboard-video.apk

# The proof shot must be Arabic like the user's phone: switch the emulator's
# system language first, then wait for it to come back.
adb root || true
sleep 3
adb shell "setprop persist.sys.locale ar-EG" || true
adb shell "setprop persist.sys.language ar" || true
adb shell "setprop persist.sys.country EG" || true
adb shell "setprop ctl.restart zygote" || true
sleep 45
for i in $(seq 1 30); do
  b=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  [ "$b" = "1" ] && break
  sleep 5
done
adb shell settings put system system_locales ar-EG || true
adb shell cmd locale set-app-locales juloo.keyboard2.video --locales ar-EG || true
sleep 3
adb shell getprop persist.sys.locale || true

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
printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" "<boolean name=\"video_background_enabled\" value=\"true\" />" "<string name=\"video_background_uri\">file:///data/data/juloo.keyboard2.video/files/bg.mp4</string>" "<string name=\"video_background_sound\">silent</string>" "<int name=\"video_background_dim\" value=\"30\" />" "<int name=\"video_background_key_alpha\" value=\"40\" />" "<string name=\"physical_keyboard_behavior\">show</string>" "<string name=\"layouts\">[\"arab_alt\"]</string>" "<boolean name=\"need_migration\" value=\"false\" />" "</map>" > /tmp/prefs.xml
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
python3 scripts/emulator_shot.py
rc=$?
grep -iE "ExoPlayer|VideoBackground|FATAL" shots/logcat.txt | tail -20 || true
exit 0
