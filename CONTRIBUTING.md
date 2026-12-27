# Contributing to Sleep timer

Thank you for helping. This page has what you need for a first contribution.

## Report a problem

Open an issue and choose *Bug report*. The most useful details are your phone model, your Android version, the player app, and whether *Settings → Run a 10-second test* works. *Share diagnostics* on the same screen adds a short list of timer events. It contains no player names or media details, but please read it before you post it.

For security problems, follow [SECURITY.md](SECURITY.md) instead.

## Translate the app

The app is in English today. To add a language, copy the English `strings.xml` files into a `values-<language>` folder next to each one, for example `values-hi` for Hindi, and translate the texts. You will find them in:

- `app/src/main/res/values/`
- `core/designsystem/src/main/res/values/`
- `core/playback/src/main/res/values/`
- `core/system/src/main/res/values/`
- `feature/home/src/main/res/values/`
- `feature/settings/src/main/res/values/`
- `surface/notification/src/main/res/values/`
- `surface/tile/src/main/res/values/`
- `surface/widget/src/main/res/values/`

Translate every text, because the release check reports missing ones. Keep placeholders such as `%1$s`, and add every plural form your language needs. Android's language settings pick up the new language by themselves.

## Change the code

1. Set up the build as described in the [README](README.md#build-it-yourself).
2. For anything bigger than a small fix, open an issue first so we can agree on the approach.
3. Create a branch, make one logical change per commit, and add a test that fails without your change.
4. Format and run the checks:

   ```sh
   ./gradlew formatAll
   ./gradlew verifyFoundation
   ```

5. Open a pull request. CI runs the complete gate, `./gradlew verifyRelease`, which also compares screenshots, builds the optimized release and checks its permissions. It needs Python 3.9 or newer.

If a change alters a screen on purpose, record new reference images, look at each one and include them in the pull request:

```sh
./gradlew :feature:home:recordRoborazziDebug :feature:settings:recordRoborazziDebug :app:recordRoborazziDebug
```

### Where things are

| Module | Content |
|---|---|
| `core:model` | Timer states, settings and interfaces in plain Kotlin |
| `core:timer` | The timer engine and its foreground service. The only code that changes timer state |
| `core:playback` | Stopping players, fading and restoring the volume |
| `core:system` | Alarms, wake locks, shake detection, vibration, screen lock |
| `core:data` | Saved settings and the timer snapshot |
| `core:designsystem` | Theme, dial, buttons and icons |
| `feature:home`, `feature:settings` | The two screens |
| `surface:notification`, `surface:tile`, `surface:widget` | Everything outside the app |
| `tools:testplayer` | A small player that behaves well, ignores focus or resumes by itself |
| `devicetest` | Tests that stop a real player on a phone or emulator |
| `baselineprofile`, `benchmark` | Startup profile and performance tests on a phone |

[docs/PLAN.md](docs/PLAN.md) describes how they work together, and [docs/DECISIONS.md](docs/DECISIONS.md) records why.

### Rules that keep the app safe

- **Never raise the volume while something is playing**, except to undo a fade that the user just canceled or extended.
- **Never request audio focus or send a pause during a call or a ringing alarm.**
- Use `SystemClock.elapsedRealtime()` through the `Clock` interface for deadlines. `delay()` stops while the phone sleeps.
- Every wake lock needs a timeout and a release in `finally`.
- No internet permission, ads, analytics or proprietary libraries. The release check rejects unexpected permissions.
- Put every text in resources, with plurals. Use Material color roles instead of fixed colors.
- Check that an Android API exists on API 26, or guard it.

### Test on a phone or emulator

Changes to the timer, playback or alarms need the device tests. Connect a phone or start an emulator that is set to English and has no screen lock, stop any music, and run:

```sh
./gradlew :devicetest:connectedBenchmarkReleaseAndroidTest
```

It installs the optimized app under its own name, *Sleep timer benchmark*, and a small test player that plays a very quiet tone. An installed Sleep timer and its settings stay untouched. In about ten minutes it checks the fade, difficult players, a timer with the screen off, the death of the process, and the nightly start. Slow emulators need more patience: add `-Pandroid.testInstrumentationRunnerArguments.allowedLatenessMillis=20000`.

Real players, Bluetooth, calls and alarms need a person. [docs/MANUAL_TEST_PLAN.md](docs/MANUAL_TEST_PLAN.md) has the exact steps. Please only report what you actually observed.

## License

By contributing, you agree that your work is licensed under the [Apache License 2.0](LICENSE), like the rest of the project. Please be kind and assume good intentions.
