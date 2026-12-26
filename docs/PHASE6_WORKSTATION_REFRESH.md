# Workstation migration and dependency refresh

December 24, 2026 · macOS arm64 · checkout at `445b5eb` plus uncommitted changes

## Environment and scope

The November 19–20 changes are in `71d5ec5` and `445b5eb`. Tracked files were clean at intake. `CODEX_PROMPTS.md` was already untracked. The November ignored evidence folders exist only on the old account. This checkout started without local.properties, Gradle's user cache or those reports. New local logs and metadata are under ignored `build/refresh/`.

The installed JDK is Temurin 21.0.13.1+2 arm64. Platform 35 revision 2, Platform Tools 37.0.3, Command-line Tools 24.0 and the API 35 default arm64-v8a image were present. The initial sandboxed sdkmanager inventory failed to lock the SDK. Listing with access to the SDK confirmed both packages. After approval, the existing sdkmanager delegated to Android CLI and installed only `platforms;android-37.0` revision 2 (preview 0) and `build-tools;36.0.0`. The installed aapt2 reports 2.20-13193326. The ignored SDK path is `/Users/sujal/Library/Android/sdk`. Automatic SDK downloads remain off. No JDK, global Gradle installation, new system image or shell profile change was needed.

## Version audit

Checked 34 original version keys across 63 library entries and 12 plugin aliases, including the separate baseline profile and Roborazzi plugin artifacts and the ktlint CLI. Compared stable versions from [Google Maven](https://maven.google.com/), [Maven Central](https://central.sonatype.com/), publisher releases and the [Compose BOM POM](https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/2026.12.00/compose-bom-2026.12.00.pom). The audit in `build/refresh/audit.txt` retains the original pins, stable versions, BOM selections and direct metadata URLs. See [D071–D074](DECISIONS.md#d071--use-temurin-21-with-java-and-kotlin-output-at-17) for compatibility decisions.

| Dependency | November | December |
|---|---|---|
| [Gradle](https://services.gradle.org/versions/current) | 9.9.1 | 9.9.4 |
| [AGP](https://developer.android.com/build/releases/agp-9-5-0-release-notes) | 9.5.1 | 9.5.3 |
| [Kotlin and compiler plugins](https://kotlinlang.org/docs/releases.html) | 2.4.21 | 2.5.0 |
| [KSP](https://github.com/google/ksp/releases/tag/2.3.16) | 2.3.13 | 2.3.16 |
| [Hilt](https://github.com/google/dagger/releases/tag/dagger-2.61) | 2.60.1 | 2.61 |
| [Compose BOM](https://developer.android.com/develop/ui/compose/bom/bom-mapping) | 2026.09.00 | 2026.12.00, UI/runtime/foundation/animation 1.13.1 |
| [Material 3](https://developer.android.com/jetpack/androidx/releases/compose-material3#1.5.0) | 1.5.0-rc01 | 1.5.0 via BOM |
| [Core](https://developer.android.com/jetpack/androidx/releases/core) | 1.19.1 | 1.20.0 |
| [Activity](https://developer.android.com/jetpack/androidx/releases/activity) | 1.13.0 | 1.13.1 |
| [Lifecycle](https://developer.android.com/jetpack/androidx/releases/lifecycle) | 2.11.0 | 2.11.1 |
| [Navigation 3](https://developer.android.com/jetpack/androidx/releases/navigation3) | 1.2.1 | 1.2.2 |
| [Robolectric](https://github.com/robolectric/robolectric/releases/tag/robolectric-4.18.1) | 4.18 | 4.18.1 |
| [Roborazzi](https://github.com/takahirom/roborazzi/releases/tag/1.84.0) | 1.79.0 | 1.84.0 |
| [Spotless](https://github.com/diffplug/spotless/releases) | 8.11.0 | 8.12.0 |

Unchanged stable releases include SplashScreen 1.2.0, Adaptive 1.3.0, Window 1.5.1, DataStore 1.3.0, Glance 1.2.0, AndroidX Hilt 1.4.0, coroutines 1.11.0, serialization 1.13.0, JUnit 4.13.2, Truth 1.4.5, Turbine 1.2.1, AndroidX Test 1.7.0, Test JUnit 1.3.0, Espresso 3.7.0, UI Automator 2.4.1, Benchmark 1.5.0, ProfileInstaller 1.4.1, detekt 1.23.8, Compose lint 1.6.1 and LeakCanary 2.14. The [new detekt group](https://repo.maven.apache.org/maven2/dev/detekt/detekt-gradle-plugin/maven-metadata.xml) still has only alphas. ktlint stays at 1.8.0 due to the group change in 2.0.0 and the Spotless integration described in D073.

The [official Gradle checksums](https://gradle.org/release-checksums/) match the pinned distribution (`b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b`) and existing bootstrap JAR (`621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`). URL validation remains enabled. The wrapper downloaded and launched 9.9.4 on Temurin 21. The embedded Kotlin DSL reports 2.4.21 independently of the project plugin. The cold `:app:tasks --all` run passed in 7 min 34 s and listed four Compose Preview runfiles tasks, resolving D053. File watching could not start in the sandbox. Gradle continued and stored configuration cache entries.

## Material 3 review

Compared the [1.5.0 sources](https://dl.google.com/dl/android/maven2/androidx/compose/material3/material3-android/1.5.0/material3-android-1.5.0-sources.jar) with rc01 and inspected the four PNGs in design. The relevant slider, sheet, button group, wavy indicator and app bar APIs had already changed before rc01.

- SleepTimerDial and SleepTimerButtons use the library wavy indicator and connected toggle/press shapes. Remove the now unnecessary expressive opt-ins. The app uses neither MaterialShapes nor experimental loading indicators.
- SettingsScreen uses rememberSliderState, passes onValueChange and commits onValueChangeFinished. Top bars use exitUntilCollapsedScrollBehavior without isAtTop. Motion reads MaterialTheme.motionScheme. No deprecated LocalMotionScheme call was present.
- DurationSheet, NightlySheet and ReadinessSheet explicitly allow only Hidden and Expanded. Keep the sheet API opt-in. Material's Back handler supplies progress, cancellation and dismissal. The Compose test rule migration uses the v2 standard dispatcher.

## Results

This section was completed on December 26. The task had stopped before its final checks, and the code was committed as `a6930e6`.

- **The platform had to change once more.** Compose 1.13.1 needs the minor SDK 37.1, so `platforms;android-37.0` from this report no longer builds the app. Install `platforms;android-37.1` ([D075](DECISIONS.md#d075--compile-against-android-17s-minor-sdk-371)). The sheet and annotation-processor changes are explained in [D076](DECISIONS.md#d076--keep-sheet-drafts-in-the-callers-saved-state) and [D077](DECISIONS.md#d077--align-the-annotation-processors-kotlin-metadata-reader).
- Roborazzi 1.84.0 was published a day after the audit and is used.
- `verifyRelease :app:assembleBenchmarkRelease` on the untouched commit, Linux x86-64, JDK 21: 230 of 232 tests passed. The two widget previews differed by one color level from the images recorded on arm64 ([D081](DECISIONS.md#d081--compare-widget-previews-across-processors)). Lint, detekt, formatting, all other image comparisons, the optimized release build and the artifact audit passed.
- The November performance profiles were not regenerated. That needs a phone.

The work that followed is summarized in [PROGRESS.md](PROGRESS.md).
