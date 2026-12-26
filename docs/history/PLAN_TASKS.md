# Plans of finished tasks

Dated task plans and environment notes from November and December 2026, moved here from [PLAN.md](../PLAN.md) on December 26 with only the home folder shortened to `$HOME`. They describe the state at that time.

## Scope and current gate

The owner authorized **Phase 6 Release preparation** on November 13. Host release artifacts/audits, baseline-profile and macrobenchmark journeys, clock composition isolation, the phone launcher and the Play/QA handoff are implemented. Real app profiles and targeted connected journeys have evidence; the December migration revisits the dependency-update lint failure from November 20. A release candidate remains gated on final-source measured budgets/profiles, production identity/signing and the pending reliability matrix. Physical surface synchronization and playback reliability evidence remain pending. Runtime checks that were unavailable remain explicitly pending rather than being reported passed. See [PROGRESS.md](../PROGRESS.md) for actual verification and the current handoff, and [DECISIONS.md](../DECISIONS.md) for choices and platform corrections.

The authority is [AGENTS.md](../../AGENTS.md), with all four PNGs in [design](../../design) visually inspected. The PDF duplicates those references. The product priority is reliable playback stopping, followed by safe volume handling, platform-native presentation, accessibility, and low battery use. A disconnected phone does not block host implementation; unavailable runtime checks remain pending.


## Confirmed macOS environment

| Component | Confirmed state |
|---|---|
| Host | macOS, Apple Silicon / arm64 |
| Android SDK | `$HOME/Library/Android/sdk` |
| Installed platforms | 35 revision 2 and **37.0 revision 2** |
| Installed Build Tools | 36.0.0, the AGP 9.5.3 default |
| Platform Tools | 37.0.3, adb outside the default PATH |
| Command-line Tools | 24.0, sdkmanager delegates to Android CLI |
| JDK | Temurin 21.0.13.1 arm64, Java and Kotlin target 17 |
| JDK home | `$HOME/Library/Java/JavaVirtualMachines/ds-temurin-21.jdk/Contents/Home` |
| Emulator / existing image | Android 35 default arm64-v8a. Existing AVD reserved for another project. |
| Gradle | 9.9.4 wrapper, SDK downloads disabled, no global configuration changes |

The SDK path is saved in ignored `local.properties`. For future terminal builds, set the existing JDK for that shell:

```sh
export JAVA_HOME="$(/usr/libexec/java_home -F -v 21)"
export PATH="$JAVA_HOME/bin:$PATH"
```

Use the committed Gradle wrapper. No system Gradle, Android Studio, emulator, or replacement JDK is required to begin host builds. Further SDK/tool installations require owner approval.


## Questions and review boundary

The Stop-button product choice is resolved: cancel the timer and keep playback running. No further product answer is required for Reliability core. Publisher identity, production application ID and signing details must be settled before release configuration; do not invent production credentials or IDs.

Phase 2 Home implementation and host checks are complete. The owner authorized Phase 3 on November 4. PROGRESS, PHASE1_TESTING and PHASE2_TESTING retain the pending runtime evidence and exact phone commands.



## Phase 2 execution

Add idle/running/finished Home, keyboard/TalkBack dial, connected presets, Custom/Nightly sheets, real engine commands and adaptive Expressive motion. Nightly requires a functional scheduler to avoid an inert switch; include that supporting dependency with its sheet. Complete Settings, shake and screen locking remain Phase 3. Render the shake card only while monitoring is actually active. Preserve the pending phone/Doze gates.

## Phase 3 execution (authorized November 4)

Build the complete segmented Settings list and real persistence, permission explanations, warning/extend pickers, existing Nightly/test entry points, appearance and window brightness. Add a force-lock-only device administrator behind explicit system consent, and invoke it after the real stop/restore pipeline with run-generation, call and test guards. Own accelerometer registration and bounded fallback wake leases in the foreground service; keep sensor samples local and test alternating-peak rejection, cooldown and lifecycle policy. Synthetic traces establish algorithm behavior; physical trace tuning remains an explicit device gate.

The tile/widget Add rows require real components. Include a functioning tile and pin-capable dial widget as supporting dependencies now; full surfaces, presets widget, promotion, previews and shortcuts remain Phase 4. Keep no inert Add actions. Check Android APIs against official documentation and pinned library sources. Verify settings interactions, persistence, policy and engine safeguards, then run all required host checks and existing screenshot comparisons. Do not claim pending Spotify/Doze, physical sensor, admin/PIN, DND or Android 17 gates passed.

## Phase 4 execution (authorized November 5)

Complete Android surfaces from design/04-android-surfaces.png: promote eligible notifications on 36.1+ with the existing silent countdown fallback; finish the reactive tile and both Glance widgets, including native host countdown, minute-only ring renders, responsive layout, generated/static previews and theme/accessibility. Add adaptive monochrome icons and validated static shortcuts. All mutations remain serialized engine commands; shortcut replacement Undo must restore a still-valid previous deadline without allowing stale actions to affect another run.

Refresh surfaces for real run/settings changes, wall-clock/zone/locale/theme changes and process restoration. Keep dismissal suppression durable enough for controller recreation, isolate widget/notification failures and avoid polling widgets each second. Use official documentation and pinned source APIs. Test adapters, action identities, widget layouts/previews and stale replacement behavior; run required checks and existing image comparisons. Do not install SDK/JDK/emulator components or wait for a phone. Record unavailable API 36.1/37 promotion and WIU/device synchronization checks as pending.


## Phase 5 execution (authorized November 12)

Read the full brief and all four design PNGs, then audit the existing recovery/resource ownership tests rather than replacing the engine. Add the specified local diagnostics share action in Settings Reliability, expose only the bounded internal event buffer and relative elapsed times, and keep sharing user initiated. Keep export generation in memory; no network, storage permission, app metadata or device identifier is needed.

Complete dial Page Up/Down and ±5-minute accessibility actions with localized labels. Exercise narrow/large-font, RTL/pseudo-locales, landscape and tabletop presentation, fixing any reproduced layout or hinge issue. Audit process/reboot/late-stop and call/alarm resource safety; add regressions for actual gaps. Check OEM guidance coverage and pin currently verified dependency versions.

Create docs/MANUAL_TEST_PLAN.md with stable case IDs covering every §6 bullet, explicit expected results, host test references and pending physical-device status. Include real-player/Doze, volume/route, call/alarm, DND, sensor, permission, surface, recovery and API/OEM procedures with cleanup for reversible adb changes. No SDK/JDK/emulator install is authorized. Run required quality and image checks; use a connected phone only when available and preserve active user timers. Record unmeasured device gates honestly and stop before release/performance work.


## Phase 6 execution (authorized November 13)

Retain the existing toolchain and recheck pinned dependency metadata. First build the optimized unsigned release APK/AAB and inspect R8 output, merged permissions/components, shipped native binaries and package size. Use generated library consumer rules and manifest retention; add only keep rules justified by an actual reflection boundary or shrinker failure. Configure optional secret-only signing inputs with fail-fast validation; do not create a keystore or publish an artifact.

Implement connected-device baseline-profile generation and cold-start/frame-timing macrobenchmarks against an optimized, profileable benchmark variant. Cover Home startup, Settings/scrolling, dial drag, visible countdown/wave, extension and cancellation; close the timer in cleanup. Keep all benchmark/profile libraries out of production runtime dependencies. No fake baseline profile or invented timing result is acceptable. An absent device does not block host compilation, release assembly or artifact auditing.

Add a repeatable host artifact check for forbidden permissions/debug tooling and 16 KB native ELF/ZIP alignment, distinguishing binary inspection from runtime compatibility. Document measured artifact sizes separately from Play split/download estimates. Complete PLAY_SUBMISSION.md with special-use FGS/exact-alarm rationale, video script, consent/disclosure/privacy copy, signing/versioning/rollout/screenshot plans and explicit pending owner/QA inputs. Add release test commands, preserve every unresolved manual case, run debug quality/image checks plus release lint/assembly, and report the exact install-and-launch commands for the owner's phone. Phase 6 is not complete until its device/performance/profile gates have actual evidence.


## Phase 6 connected-device continuation (November 13)

The Moto g54 / Android 15 is now authorized. Confirm no normal-app timer is active, preserve the owner's untracked PHONE_COMMANDS.md, and use only the isolated benchmark package for profile/measurement journeys. Record locale/font/power/temperature/thermal state before collection. Collect real startup/navigation/running profiles, rebuild optimized artifacts, run startup/frame benchmarks and inspect actual reports/traces. Charging/thermal conditions qualify the evidence; do not silently change system power settings to manufacture a result.

First correct the frame setup's missing explicit killProcess call: the previous handoff described a fresh launch for each iteration, but the source only pressed Home. Then format/build/check, collect profiles on the connected phone and fix any reproduced journey/runtime failures. Keep profile-generation claims separate from measured performance. At completion leave benchmark timers/services stopped, install/open the normal debug build only if it has no active timer, update progress with observed results and give the exact phone command. Signing/identity, Android 17 and untested reliability cases remain open.

## Phase 6 smoke-test correction (November 14)

The resumed 10-second playback test exposed repeated stop attempts when an alarm delivery announced an already-ready service. Separate the idempotent execution-ready signal from a full reconciliation, preserving the active effect and alarm plan when execution is already allowed. Keep real service loss/restart, permission and time-change reconciliation behavior. Add a regression with playback verification suspended while duplicate readiness/alarm messages arrive; then rerun host verification and the controlled physical test. Preserve the November 13 performance reports as measurements of that earlier source, not evidence of later changes.

## Phase 6 frame-cost investigation (November 14)

Inspect the retained Perfetto frames, main/render thread slices and the pinned Material 3 implementation before changing presentation. Reuse the trace processor already shipped in the Benchmark dependency; no SDK/JDK/global tool installation is needed. Preserve the normal app and any user timer. Separate steady wave rendering from start/extend/cancel interactions and compare the same isolated benchmark journeys under recorded device conditions. Keep the supplied Material 3 component and design/motion behavior; record the measured cause and target only that work. Run host quality/image checks after changes, then actual frame measurements, retain failures/raw samples, clean up the isolated target and give the phone launch command. Unmeasured release gates remain open.

## Phase 6 countdown allocation reduction (November 16)

Capture a current-source mixed interaction baseline on the isolated benchmark app. Replace per-update NumberFormat factories with a dial-owned, locale-keyed formatter; cache the visible string by rounded countdown seconds. Keep hour formatting lazy, preserve exact digit/padding/rounding behavior, and retain live end-time/time-format handling. Verify repeated hour-boundary formatting, locale changes in composition and all established images. Run complete host/release checks and the same physical interaction benchmark after the change. Report allocation removal separately from measured frame outcomes; do not attribute the earlier drops to formatting without evidence. Preserve the normal app's timer/settings and update it only when idle.

## Phase 6 notification intent reuse (November 17)

The retained control trace shows repeated synchronous system calls while rebuilding the running notification. Capture a fresh mixed-journey baseline, then reuse the app-opening PendingIntent and a bounded pair of run/extension-specific action tokens. Continue rebuilding the revision-bearing dismissal token and notification content. Preserve immediate foreground promotion, command delivery IDs, run-bound stale-action rejection and synchronous notification ordering; introduce no asynchronous posting race. Verify changed Extend by values and replacement-run identities against retained old action tokens. Run full host/release/image checks, repeat the unchanged five-iteration benchmark and classify measured frames plus main-thread binder work around controls. Keep remaining notification-post/render costs and unresolved budgets explicit; clean up only owned benchmark/analysis resources and preserve the normal app's timer/settings.

The connected follow-up recovered installation using the existing SDK's non-streaming mode. Apply that one flag to scripts/run-phone.sh so the owner's repeatable command matches the successful normal-app deployment. Preserve its pre-build device checks, data-replacing install and no-permission/no-timer behavior. Check shell syntax, full host verification and the actual helper install/open path; no app source or benchmark journey changes are needed.

## Phase 6 transient cancellation notifications (November 19)

Cancellation durably enters STOPPING with a CANCELLED result before cleanup returns to Idle. When there is no fade record, this transition has no volume recovery to present; avoid replacing the ongoing notification just before the service removes it. Preserve updates for real expiry and cancellation with fade recovery, and label cancellation truthfully as Canceling timer in the notification/Home status. Move the existing cancellation predicate into the pure model as a shared extension, preserving its exact logic and serialized schema. Do not introduce asynchronous notification posting or change engine/foreground lifetimes. Verify ordinary cancellation, fade recovery, natural expiry and UI copy; run full host/image/release checks and the unchanged physical before/after benchmark. Keep final performance/reliability gates open and preserve the owner's data/timer. Leave the new edits uncommitted for review.

## Phase 6 benchmark recovery and frame sample audit (November 19)

Make the instrumentation fixture cancel a persisted isolated timer after bringing its activity to the foreground, both before journeys and during final cleanup. Validate the exact benchmark package before any fixture mutation; never clear normal app data or touch an owner timer. Add physical regressions for a timer left by force-stop, cleanup after leaving the app, repeated cleanup and rejection of the normal package. Keep the measured frame interactions and five-iteration count unchanged; run complete host/release checks and the real recovery tests, then a fresh interaction benchmark with inspection instrumentation closed. Inspect the retained oversized first frame sample against the pinned Benchmark implementation and measured trace window; retain raw results and record the actual cause or remaining uncertainty. Preserve existing profiles and performance history; no frame-budget pass from fixture work alone. Clean up owned phone resources, update progress and leave changes uncommitted.

## Phase 6 control-phase cost audit (November 19)

Inspect the retained validation-6874826c2c main/render-thread slices and synchronous IPC around the recorded control drops, checking platform transaction identities against the installed API source/library. Separate required foreground-service cleanup from avoidable presentation work. Choose a bounded change only after the trace/source evidence supports it, record the choice before implementation, preserve design/motion and timer reliability, and verify the full host/image/release suite plus unchanged physical benchmark where the phone is available. Keep raw/capture-window distinctions and uncommitted work intact; clean up only owned test resources and return the normal app to idle.

The retained cancellation frame reopens the readiness check-circle XML during recomposition. Retain lazily loaded Material Symbol ImageVectors for the SleepTimerTheme composition/configuration, bounded by the existing symbol enum, using the public Compose vector loader and normal Material Icon painter/tint behavior. Reset the cache when resources/theme/configuration change; preserve painterResource fallback outside the theme. Reuse existing screenshot references for a dark/running/light idle transition regression. Preserve current APKs as the baseline, run the full checks, then a fresh unchanged five-iteration before/after pair and inspect XML parses as well as frame outcomes. Do not infer that eliminating one parse fixes all layout/render waits.

## Phase 6 Home transition state investigation (November 20)

Check whether the outgoing AnimatedContent branch reads the incoming mode's layout and live dial state. First reproduce it with a manually advanced transition test, including a clock tick before cancellation. If confirmed, retain each branch's own layout and last rendered clock for its exit, preserving shared bounds, expressive motion and hidden outgoing accessibility semantics. Derive the clock-free layout from the same collected UI State with structural equality so clocks and layout cannot come from separately scheduled flows. Verify active clock/reduce-boundary updates without whole-screen recomposition, interrupted transitions and same-mode run replacement. Preserve baseline APKs, run full host/image/release verification without changing references, and compare the unchanged physical five-iteration journey. Keep all raw results, record correctness separately from performance, clean up owned phone resources and leave edits uncommitted.

## Phase 6 workstation migration and dependency refresh (December 24, 2026)

Verify the new macOS account, SDK inventory and committed November work. Use the installed Temurin 21 for Gradle and compilation while keeping Java and Kotlin output at 17. Check AGP's SDK table and request approval before adding the missing platform and Build Tools. Keep automatic SDK downloads off, leave unrelated AVDs alone and use only new evidence from this checkout. Update the phone launcher and command paths while preserving device selection, data and existing timers.

Audit the wrapper checksum, every catalog coordinate and the Compose BOM against stable publisher metadata. Check the six Material 3 call sites against 1.5 sources, including sheet expansion, saved state and back handling. Exercise the former Compose Preview task failure and API 36/37 host tests. Run the full host, image, lint, release and benchmark assembly checks, inspect any image differences against the PNGs and retain failed attempts separately. On an authorized idle phone, check signing compatibility before normal delivery and use only the isolated target for the controlled 10-second test. Defer profile regeneration and performance measurements to the final performance task. Keep unmeasured gates open and leave edits uncommitted.
