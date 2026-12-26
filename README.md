# Sleep timer for Android

Stops your music after you fall asleep. Start a timer, and it fades out and stops whatever is playing: music, podcasts, audiobooks, videos or browser audio.

**Free. No ads, no accounts, no tracking, no internet permission. Open source under Apache-2.0.**

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_timer.png" width="24%" alt="Home screen with the duration dial set to 30 minutes">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_running.png" width="24%" alt="Running timer with 24 minutes left">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_settings.png" width="24%" alt="Settings for ending and extending a timer">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_light.png" width="24%" alt="Home screen in the light theme">
</p>

> **Status:** version 1.0.0 is being tested on real phones and is not on Google Play yet. [Progress](docs/PROGRESS.md) shows what is left.

## What it does

- **Stops playback on time**, with the screen off and in battery-saving sleep, for timers from 1 minute to 12 hours.
- **Fades the volume out first**, then puts it back once everything is quiet. It never raises the volume while something is playing.
- **Shake to add time** when you are still awake, or use the notification, a widget or the app.
- **Warns you with a soft vibration** one minute before the end.
- **Starts itself every night** if you want it to.
- **Fits Android:** Material 3 Expressive, wallpaper colors, light and dark themes, a Quick Settings tile, two widgets, app shortcuts and Live Updates on recent Android versions.
- **Checks itself:** a 10-second test shows whether your player really stops, and how.

It runs on Android 8.0 and newer.

## Good to know

- Some players ignore every polite request to stop. The 10-second test tells you. Turning on the optional notification access usually helps, and it is also needed to stop casting.
- Some phone makers stop background apps aggressively. *Settings → Battery optimization* shows the steps for your phone.
- The fade-out is skipped when an audio output has a fixed volume. Playback still stops.
- *Turn screen off* uses Android's device administrator. After it locks the phone, the next unlock needs your PIN, pattern or password.

## Privacy

Nothing is collected. The app has no internet permission, so it cannot send data anywhere. Read the [privacy policy](PRIVACY.md).

## Build it yourself

You need JDK 21 and the Android SDK on macOS, Linux or Windows.

1. Install the SDK packages once, in Android Studio's SDK Manager or from a terminal:

   ```sh
   sdkmanager "platforms;android-37.1" "build-tools;36.0.0" "platform-tools"
   ```

2. Tell Gradle where the SDK is. Set `ANDROID_HOME`, or create a `local.properties` file with one line:

   ```properties
   sdk.dir=/path/to/Android/sdk
   ```

3. Build the debug app, or install it on a connected phone:

   ```sh
   ./gradlew :app:assembleDebug
   ./gradlew :app:installDebug
   ```

The APK is `app/build/outputs/apk/debug/app-debug.apk`. The debug app has its own package name, so it can sit next to the released one.

## Contribute

Bug reports, translations and code are welcome. Start with [CONTRIBUTING.md](CONTRIBUTING.md). It explains the project layout, the checks to run and how to test on a phone.

| Document | Content |
|---|---|
| [docs/PROGRESS.md](docs/PROGRESS.md) | Current state and what is left before release |
| [docs/DECISIONS.md](docs/DECISIONS.md) | Why things are built the way they are |
| [docs/PLAN.md](docs/PLAN.md) | Architecture and module boundaries |
| [docs/PLAY_STORE_GUIDE.md](docs/PLAY_STORE_GUIDE.md) | How to sign and publish a release |
| [AGENTS.md](AGENTS.md) | The original product brief |

## License

Copyright 2026 The Sleep timer authors. Licensed under the [Apache License 2.0](LICENSE). Third-party notices are in [NOTICE](NOTICE) and in the app under *Settings → Open-source licenses*.
