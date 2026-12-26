# Progress

Updated December 26, 2026. Older entries are in the [archive](history/PROGRESS_ARCHIVE.md).

## Where the project stands

Every feature in the [brief](../AGENTS.md) is implemented, and the release version 1.0.0 builds. What is left needs a real phone, or the owner's Google Play account and signing key. **The app is not published, and it should not be until the phone checks below have passed.**

| Phase | State |
|---|---|
| 0–5 Foundation, reliability core, Home, Settings, system surfaces, hardening | Implemented and tested on the computer |
| 6 Release | Release build, store listing, open-source files and guides are ready. Open: phone checks, final performance measurements, signing, upload |

## Continue here

The results below are from before the last design and accessibility changes. Still to do, in this order:

1. Run the complete gate again: `./gradlew formatAll verifyRelease :app:assembleBenchmarkRelease --continue`. Its last run found a lint error and one outdated picture. Both are fixed and were checked on their own, but the whole gate has not run since. Then update the numbers below.
2. Run the device tests, `./gradlew :devicetest:connectedBenchmarkReleaseAndroidTest`, on Android 17 and on a phone. On an Android 15 emulator all seven passed. The nightly test was extended afterwards: it now also expects the player to stop. That version has only been compiled, and no test has run on Android 17 yet.
3. Bring the branch into `main`. The privacy-policy link for Google Play needs it.
4. The owner's steps P1–P5 below.

## Verified on December 26

`./gradlew formatAll verifyDistributionArtifacts` on Linux x86-64 with JDK 21 **passed**. It includes everything that `verifyRelease` checks:

| Check | Result |
|---|---|
| Unit and Android host tests | 308 passed, none failed or skipped |
| Android Lint (debug and release), detekt, ktlint | Passed |
| Image comparisons of the screens and the store listing | Passed |
| Optimized release build (R8), APK and App Bundle | Built. APK 3.2 MB, bundle 6.8 MB |
| The signing steps of the [Google Play guide](PLAY_STORE_GUIDE.md) | Work, proven with a temporary key that was deleted afterwards. The real upload key is still to be made (P5) |
| Audit of the finished app | Passed, unsigned and signed: permissions, no debug code, 16 KB alignment, constructors that libraries need |

On emulators: Android 8.0 with fade and stop, extend and stop during a fade, a player that ignores audio focus, a gap between two songs, a killed process with the screen off, an app update during a timer, screen locking, cold starts from the launcher and shortcuts, and the notification. The optimized release build passed its own 10-second test there, with both widgets and the tile. On an Android 15 emulator, the optimized build passed the same test and a 1-minute timer with the screen off and Android's default permissions. Details are in the [manual test plan](MANUAL_TEST_PLAN.md#emulator-evidence-december-2526). An emulator is not evidence for real players, Bluetooth, battery managers or performance.

## What changed on December 25 and 26

Problems that would have reached users, all fixed with a test:

- The fade-out never ran on a normal phone ([D078](DECISIONS.md#d078--fade-the-output-that-the-music-volume-belongs-to)).
- A timer that ended between two songs, or right after a call, let the next song play all night ([D096](DECISIONS.md#d096--a-gap-between-two-songs-is-not-silence)).
- A cold start on a slow phone could crash the app and lose the timer ([D088](DECISIONS.md#d088--start-the-service-without-a-deadline-while-the-app-is-visible)).
- Slow, strong shakes were not recognized ([D086](DECISIONS.md#d086--count-a-shake-by-pushes-at-any-sensor-rate)).
- Reopening the app from Recents could start a new timer ([D092](DECISIONS.md#d092--an-old-launch-never-starts-a-timer)).
- On new Android versions, a complete fade would have disabled the app's most widely supported way to stop a player ([D098](DECISIONS.md#d098--muted-players-are-missing-from-androids-list)).
- Both widgets stayed empty in the optimized release build ([D097](DECISIONS.md#d097--keep-constructors-that-old-libraries-create-by-reflection)).
- Settings showed "+ %1$d min" instead of "Extend by", and three more wrong texts ([D089](DECISIONS.md#d089--resource-names-are-unique-across-modules)).
- The Start button was off screen on small phones, one repeat day was cut off in the Nightly sheet, and the one-minute warning stayed silent when *Vibrate on tap* was off.

New: an About section with the privacy policy, license notices and version, TalkBack announcements, the Google Play listing with images made from the app, a contributor guide, issue templates and CI.

## Differences from the design

Home and Settings were compared with the pictures at three times their size ([D100](DECISIONS.md#d100--measure-the-design-instead-of-estimating-it)). These differences are intended:

| Difference | Reason |
|---|---|
| Title 24 sp instead of 22, countdown 72 sp instead of 68 while idle, 24 dp corners in Settings instead of 28 | The brief gives these numbers |
| A small gap at 12 o'clock between the arc and the track | The brief asks for gaps, as in Material 3 |
| Rounded icon shapes, square inner ends of the slider | Material Symbols Rounded and the Material slider |
| Values in Settings end 16 dp from the edge, like the switches. In the picture they end at 8 dp | Material's row padding |
| The main buttons sit 16 dp lower | The picture has no navigation bar, which takes that room on a phone |
| More rows: diagnostics, screen-lock access, About | Additions from the brief, and what Google Play and the licenses require |
| Wallpaper colors | The purple in the pictures is an example |

## Open before the release

| ID | What | Who |
|---|---|---|
| P1 | The short phone list in the [Google Play guide](PLAY_STORE_GUIDE.md#2-test-on-your-phone): real players, screen off, Bluetooth, a call, an alarm, one night | Owner's phone |
| P2 | Shake sensitivity and warning strength, judged in the hand | Owner's phone |
| P3 | [R01–R04](RELEASE_TESTING.md#evidence-gates): regenerate the startup profile on the final code, then measure startup and frames. The last numbers are from November: 442 ms median cold start, and frame overruns that were not yet resolved | Phone with USB |
| P4 | [R05, R07, R08](RELEASE_TESTING.md#evidence-gates): battery overnight, the signed build, Android 17 rules, 16 KB memory pages, other manufacturers | Phones or emulators with those versions |
| P5 | Developer name, support email, upload key, Play Console forms, foreground-service video, 12 testers for 14 days | Owner |

## Known limits

- Without notification access, casting to another device can neither be stopped nor checked.
- With the screen off, most phones notice a shake only in the last five minutes, because a motion sensor that can wake the phone is rare.
- A force-stopped app cannot stop anything. The app explains this the next time it is opened; before Android 15 it cannot always tell.
- On Android 17, a timer that starts by itself at night may not change the volume. It stops playback with the pause key, or through notification access.

## Work on the project

```sh
./gradlew formatAll verifyFoundation   # while developing
./gradlew verifyRelease                # everything CI checks
./scripts/run-phone.sh                 # macOS: build, install and open on a connected phone
```

JDK 21, SDK platform 37.1 and Build Tools 36.0.0 are required. A Mac that was set up before December 25 needs the platform once: `sdkmanager "platforms;android-37.1"`.
