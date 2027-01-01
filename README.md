# Unexpected Keyboard with video backgrounds

This is a fork of [Unexpected Keyboard](https://github.com/Julow/Unexpected-Keyboard)
(GPLv3) that adds a **video background** behind the keys.

## What is added

- A new settings section, **Video backgrounds** (`res/xml/settings.xml`):
  - pick any video from the phone with the system file picker,
  - enable or disable the background,
  - choose **Picture only (muted)** or **Picture and sound**,
  - darken the video so the keys stay readable.
- The whole video frame is always visible: it is scaled to fit inside the
  keyboard area and letterboxed, never cropped. Any duration works and the
  video loops.
- In *Picture and sound* mode the player takes the audio focus, which pauses
  whatever else was playing. In *Picture only* mode the player stays muted and
  never asks for the audio focus.
- The keys, their layout and their look are unchanged: the video is only drawn
  behind them.

## Technical notes

- The video is rendered by a `TextureView` (`res/layout/keyboard.xml`) driven by
  `srcs/juloo.keyboard2/VideoBackground.java` with AndroidX Media3 ExoPlayer,
  which handles the aspect-fit scaling, the rotation metadata of phone videos,
  looping and the audio focus.
- `srcs/juloo.keyboard2/prefs/VideoBackgroundPreference.java` holds the picker
  preference. The chosen URI is persisted with
  `takePersistableUriPermission` and stored in the shared preferences, which are
  copied to the device-protected storage like the other keyboard settings.
- The keyboard window is hardware accelerated so that the `TextureView` can
  render; the keyboard background is made transparent while a video plays.
- The application id is `juloo.keyboard2.video` so this build can be installed
  next to the official keyboard.
- The APK is built by `.github/workflows/build.yml` and published as a release
  asset, signed with the same key on every build so that updates install over
  the previous one.

Source code of this fork: https://github.com/qwaszxcvb349-arch/unexpected-keyboard-video
It stays under the GPLv3, like the original project.

# Unexpected Keyboard [<img src="https://hosted.weblate.org/widget/unexpected-keyboard/svg-badge.svg" alt="État de la traduction" />](https://hosted.weblate.org/engage/unexpected-keyboard/)

---

⚠️ Google wants to kill the open-source Android community.

See [keepandroidopen.org](https://keepandroidopen.org/) and the [F-Droid blog](https://f-droid.org/en/2025/09/29/google-developer-registration-decree.html).

---

<p align="center">
<img src="./logo.hex.svg" alt="logo" width="250"/>
</p>

[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png"
     alt="Get it on F-Droid"
     height="80">](https://f-droid.org/packages/juloo.keyboard2/)
[<img src="https://play.google.com/intl/en_us/badges/images/generic/en-play-badge.png"
     alt="Get it on Google Play"
     height="80">](https://play.google.com/store/apps/details?id=juloo.keyboard2)

Lightweight and privacy-conscious virtual keyboard for Android.

https://github.com/Julow/Unexpected-Keyboard/assets/2310568/28f8f6fe-ac13-46f3-8c5e-d62443e16d0d

The main feature is that you can type more characters by swiping the keys towards the corners.

This application was originally designed for programmers using Termux.
Now perfect for everyday use.

This application contains no ads and is open source.

Usage: to apply the symbols located in the corners of each key, slide your finger in the direction of the symbols. For example, the Settings are opened by sliding in the left down corner.

| <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Screenshot-1" /> | <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" alt="Screenshot-2"/> | <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" alt="Screenshot-3"/> |
| --- | --- | --- |
| <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" alt="Screenshot-4" /> | <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" alt="Screenshot-5" /> | <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" alt="Screenshot-6" /> |

## Help translate the application

Improve the application translations [using Weblate](https://hosted.weblate.org/engage/unexpected-keyboard/).

[<img src="https://hosted.weblate.org/widget/unexpected-keyboard/multi-auto.svg" alt="État de la traduction" />](https://hosted.weblate.org/engage/unexpected-keyboard/)

## Contributing

For instructions on building the application, see
[Contributing](CONTRIBUTING.md).

## Acknowledgement

The spell checking feature has been funded through through [NGI Mobifree Fund](https://nlnet.nl/mobifree), a fund established by [NLnet](https://nlnet.nl) with financial support from the European Commission's [Next Generation Internet](https://ngi.eu) program. Learn more at the [NLnet project page](https://nlnet.nl/project/UnexpectedKeyboard).

[<img src="https://nlnet.nl/logo/banner.png" alt="NLnet foundation logo" width="20%" />](https://nlnet.nl)
