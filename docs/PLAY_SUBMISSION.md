# Google Play declarations

The texts and facts that Google asks for, ready to paste. The [publishing guide](PLAY_STORE_GUIDE.md) says when each one is needed. Nothing here has been submitted or approved yet. Compare every statement with the version you upload.

## Foreground service declaration

*Play Console → App content → Foreground service permissions.* The type is **special use**: `FOREGROUND_SERVICE_SPECIAL_USE`.

**What the feature does**

> Sleep timer is a countdown that pauses the media playing on the phone when it ends, so music or video does not play all night. The user starts it in the app, or with a tap on a widget, shortcut, Quick Settings tile or notification. The user can also schedule a daily start time. While it runs, an ongoing notification shows the end time and has buttons to extend and to stop. The service keeps the deadline, listens for a shake that extends the timer, gives a short warning vibration, lowers the volume, pauses the player and then ends itself.

**What happens if the work is deferred or interrupted**

> The media would keep playing while the user is asleep. That drains the battery, can wake the user or others, and defeats the only purpose of the app. The work cannot be deferred, because it has to happen at the moment the user chose.

**Why no other type fits**

> The app plays no media itself, so mediaPlayback does not apply. It does not transfer data, use the location, microphone or camera, or connect to devices. The timer can run for up to 12 hours, which is longer than a short service may run.

**Video script** (one to two minutes, recorded on the phone with the version you upload, *unlisted* on YouTube):

1. Play music in any player. Open Sleep timer, choose a short time and press Start. Show the notification with the end time and its two buttons.
2. Go to the home screen. Tap *+10 min* in the notification and show the new end time.
3. Tap *Stop* in the notification. The timer ends and the music keeps playing.
4. Start a 1-minute timer, turn the screen off and wait. The music fades out and stops. Turn the screen on and show that the notification is gone.
5. Show *Settings → Nightly schedule* as the optional automatic start.

## Exact alarms and other permissions

**`SCHEDULE_EXACT_ALARM`**

> Stopping playback at the time the user chose is the app's core function. One exact alarm opens the final minute, in which the app warns, fades and stops. A second one protects an unfinished timer. Without the permission the app still works, but it has to keep the processor awake for the whole timer, and it says so. The nightly schedule needs the permission. The app asks for it in context and does not use `USE_EXACT_ALARM`.

| Permission | Why |
|---|---|
| `POST_NOTIFICATIONS` | The running timer and its buttons. Asked after the first start. The timer works without it |
| `POST_PROMOTED_NOTIFICATIONS` | Live Updates on Android versions that support them |
| `RECEIVE_BOOT_COMPLETED` | Sets the nightly schedule again after a restart |
| `WAKE_LOCK`, `VIBRATE` | The final minute, and the warning before the end |
| `MODIFY_AUDIO_SETTINGS` | Lowers the music volume to its lowest step, and restores it |
| `ACCESS_NETWORK_STATE` | Declared by a widget library. The app has no internet permission and never uses it |
| Notification access (optional) | Pauses the player directly. See below |
| Device administrator, only `force-lock` (optional) | Locks the screen after playback stops. See below |

Not used: `INTERNET`, `USE_EXACT_ALARM`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, accessibility services, location, microphone, phone state. `scripts/verify_release.py` checks the finished app for unexpected permissions on every release build.

## Disclosures shown in the app

Both features are off until the user has read the explanation and agreed in Android's own screen.

- **Screen lock:** "After the timer locks your phone, the next unlock needs your PIN, pattern or password instead of fingerprint or face." The app also explains how to remove the administrator before uninstalling.
- **Notification access:** "Optional notification access lets Sleep timer pause active media sessions directly, including supported cast players. It does not read or store notification content."

## Privacy and data safety

The policy is [PRIVACY.md](../PRIVACY.md). The app shows the same text under *Settings → Privacy policy*, and a test keeps the two equal.

Data safety form: **no data collected, no data shared.** Settings, motion readings and media sessions are used on the phone only. *Share diagnostics* opens Android's share sheet and sends nothing by itself: the user reads the text, chooses the app and sends it. Google does not count a transfer that the user starts and expects as sharing. Check the [current definitions](https://support.google.com/googleplay/android-developer/answer/10787469) when you fill in the form.

## Technical requirements

| Requirement | State |
|---|---|
| Target API level 36 or higher ([rule](https://support.google.com/googleplay/android-developer/answer/11926878)) | Targets 37 |
| 16 KB memory pages ([guide](https://developer.android.com/guide/practices/page-sizes)) | All native libraries in the APK and the bundle are aligned to 16 KB, checked on every release build. Running on a 16 KB device is still to be tested |
| 64-bit | Included |
| Download size | The optimized APK is about 3.2 MB with all processor types. Google Play delivers less |
| Signing | Play App Signing with your own upload key |

## Rollout

The first production release goes to everyone in the countries you choose. Use a staged rollout for updates: 1 % → 10 % → 50 % → 100 %, with at least one day between steps. Stop it when crashes, ANRs or excessive wake locks rise in Android vitals, or when somebody reports a timer that did not stop, or sudden loud volume. A fix always needs a higher version code.
