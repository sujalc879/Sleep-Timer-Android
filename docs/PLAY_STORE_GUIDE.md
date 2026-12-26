# Publish Sleep timer on Google Play

A checklist for the app's owner, from the last test to the public release. Everything in the repository is ready. The steps below need your account, your key or your phone, so nobody else can do them.

Facts about Google Play were checked in December 2026. Play Console changes often: if a page looks different, follow the Console.

## 1. Decide three things first

| Decision | Good to know |
|---|---|
| App ID `com.sujal.sleeptimer` | It can **never** change after the first upload |
| Developer name and support email | Both are public on Google Play. Use an address you are happy to publish |
| License | The project uses Apache-2.0. Changing it is easy now and hard once other people have contributed |

## 2. Test on your phone

First let the phone test itself. Turn the screen lock off for these ten minutes, connect the phone with USB, and run:

```sh
./gradlew :devicetest:connectedBenchmarkReleaseAndroidTest
```

- [ ] All tests passed. They use a separate copy of the app and a test player, so your settings stay as they are.

Then install the app and do the short list, which needs a person. The [manual test plan](MANUAL_TEST_PLAN.md) has the exact steps and more cases.

- [ ] Play music, start a **2-minute** timer, turn the screen off. It fades out and stops on time, and the volume comes back afterwards.
- [ ] The same with Bluetooth headphones.
- [ ] *Settings → Run a 10-second test* with each app you use at night, for example Spotify, YouTube Music, YouTube and Chrome.
- [ ] Shake the phone while a timer runs: it adds 10 minutes. Turning over in bed does not.
- [ ] A call during the last minute: nothing is stopped while you talk.
- [ ] An alarm at the same time as the end of the timer: the alarm keeps ringing.
- [ ] One full night with the *Nightly schedule*.
- [ ] Quick Settings tile, both widgets and the shortcuts.

Do not publish while one of these fails. *Settings → Share diagnostics* helps to find out why.

## 3. Create your upload key

Do this once. The commands in steps 3 and 4 are for the macOS terminal (zsh). Choose the project's Java first:

```sh
export JAVA_HOME="$(/usr/libexec/java_home -F -v 21)"
```

Then create the key, outside the project folder:

```sh
"$JAVA_HOME/bin/keytool" -genkeypair -v -keystore "$HOME/sleep-timer-upload.jks" -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Keep the file and its password in two safe places, for example a password manager and an offline backup. Never add them to Git, and never paste the password into a chat. With Play App Signing, Google can reset a lost upload key, but that takes days.

## 4. Build the signed app

The version is in `gradle.properties`. Every upload needs a higher `sleepTimer.versionCode`.

Run this from the project folder, in the same terminal. The password stays out of your shell history:

```sh
export SLEEP_TIMER_STORE_FILE="$HOME/sleep-timer-upload.jks"
export SLEEP_TIMER_KEY_ALIAS=upload
read -rs "SLEEP_TIMER_STORE_PASSWORD?Keystore password: "
export SLEEP_TIMER_STORE_PASSWORD
export SLEEP_TIMER_KEY_PASSWORD="$SLEEP_TIMER_STORE_PASSWORD"
./gradlew verifyDistributionArtifacts
```

This runs every test, builds the app, and checks its signature, permissions and contents. The result is `app/build/outputs/bundle/release/app-release.aab`. Keep a copy of `app/build/outputs/mapping/release/mapping.txt` for each version you publish. It makes crash reports readable.

If the build says that the platform `android-37.1` is missing, install it once:

```sh
"$HOME/Library/Android/sdk/cmdline-tools/latest/bin/sdkmanager" "platforms;android-37.1"
```

## 5. Create the app in Play Console

You need a developer account: a one-time US$25 fee and an identity check. Then choose *Create app*: name **Sleep timer**, English (United States), *App*, *Free*.

Accept *Play App Signing* with the first upload. Google registers the package name for Android developer verification automatically. Check for a confirmation on the Console's home page.

## 6. Store listing

Everything is in [`fastlane/metadata/android/en-US`](../fastlane/metadata/android/en-US).

| Field in Play Console | File |
|---|---|
| App name | `title.txt` |
| Short description | `short_description.txt` |
| Full description | `full_description.txt` |
| App icon | `images/icon.png` |
| Feature graphic | `images/featureGraphic.png` |
| Phone screenshots | `images/phoneScreenshots/`, in their numbered order |
| Release notes | `changelogs/1.txt` |

Category: *Tools*. Contact: your support email. After a visual change to the app, refresh the images with `./gradlew :app:recordRoborazziDebug`.

## 7. App content forms

*Policy and programs → App content.* Answers that match this app:

| Form | Answer |
|---|---|
| Privacy policy | `https://github.com/sujalc879/Sleep-Timer-Android/blob/main/PRIVACY.md` (public once this work is on `main`) |
| Ads | No ads |
| App access | All functionality is available without special access |
| Content rating | Answer the questionnaire with "no" to violence, sexual content, language, drugs, gambling, user interaction, location sharing and purchases |
| Target audience | 18 and over is the simplest. Any group under 13 brings in the Families policy |
| Data safety | Does the app collect or share user data? **No** |
| Government, financial, news | No |
| Health apps | Every app must complete this form. This app stops media. It does not track, measure or improve sleep, so choose that it has **no health features**. If a reviewer disagrees, declare *Sleep Management* |
| Foreground service | *Special use*. Texts and the video script are in [PLAY_SUBMISSION.md](PLAY_SUBMISSION.md#foreground-service-declaration) |
| Exact alarms | Text in [PLAY_SUBMISSION.md](PLAY_SUBMISSION.md#exact-alarms-and-other-permissions), if the Console asks |

The foreground service form asks for a description, what happens if the work is delayed or interrupted, and a **video link**. Record the video on your phone with the version you upload, and add it to YouTube as *unlisted*.

## 8. Test with other people

1. **Internal testing** first: upload the bundle, add your own address, install the app from Google Play and repeat step 2. This is the first time you run the exact app your users get.
2. **Closed testing.** Personal developer accounts created after November 13, 2023 need at least **12 testers who stay opted in for 14 days in a row** before Google allows a public release. Ask a few more than 12, in case someone leaves.
3. Then choose *Apply for production* and describe what your testers found and what you changed.

Text you can send to testers:

> Thanks for testing Sleep timer! Please stay in the test for 14 days. Use it when you fall asleep with music or a video. Did it stop on time? Did the volume come back? If something went wrong, open Settings → Share diagnostics and send it to me with your phone model and the player you used.

## 9. Release

Google does not offer a staged rollout for the *first* public release. It goes to everyone in the countries you choose. To start small, choose one or two countries and add the rest after a week without problems.

For updates, use 1 % → 10 % → 50 % → 100 %. Wait at least a day between steps and look at *Quality → Android vitals* first: crashes, ANRs and excessive wake locks. Stop the rollout if any of them rises, or if someone reports a timer that did not stop or a sudden loud volume.

After the release:

- [ ] Create a GitHub release with the same version and the text from the changelog.
- [ ] Add the Google Play link to the README.
- [ ] In the repository settings on GitHub, turn on *Private vulnerability reporting*, so [SECURITY.md](../SECURITY.md) works.

## F-Droid (optional)

The app has no proprietary dependencies and no internet access, and the listing already uses the layout F-Droid reads. To be included, open a request at [fdroid/rfp](https://gitlab.com/fdroid/rfp/-/issues) after you have tagged the first release. F-Droid builds and signs the app itself, so a phone cannot switch between the F-Droid and Google Play versions without uninstalling first.
