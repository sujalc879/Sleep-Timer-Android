# Playback safety and platform limits

`AndroidPlaybackBackend` uses only public AudioManager and MediaSession APIs. `PlaybackCoordinator` delegates to a cancellable stop pipeline and volume controller using the engine's elapsed clock and effect generation. The engine must hold the scoped wake lease while these effects use coroutine delays to wait for elapsed deadlines.

The optional `MediaSessionBridge` is a notification-listener binding used solely to obtain active media controllers. It does not inspect or persist notification content. Without access, local focus/PAUSE stopping still works; unknown cast state is never reported as verified remote cessation. An initially silent run reports no known local playback rather than claiming a successful cast stop.

## When the volume may fade

Android keeps one music volume per audio output, and `getStreamVolume`/`setStreamVolume` act on the output that media is routed to. A fade is safe when the volume that is read, lowered and restored belongs to the same output. It does not have to know which output a third-party player prefers (D078).

- **API 33 and newer:** the output is identified with `getAudioDevicesForAttributes(media)`, the public query of the routing that those volume calls use.
- **API 26–32, or an empty answer:** the set of connected outputs is used. Any change counts as a different output.
- Device ids change when an output reconnects, so a short disconnect counts too. The identity is checked before and after every write.

Since Android 14, the list of active players leaves out muted ones, and since Android 16 QPR1 all of them while the music volume is 0. An empty list therefore means that no alarm can be heard, not that something is hidden (D098).

The fade is skipped when the volume is fixed or already at its lowest, during calls and alarms, while something is cast, and when Android does not grant audio control. The reason is in the diagnostics as `fade_skipped:<reason>`, and the 10-second test shows it. Skipping the fade never skips the stop.

## Gaps between songs

Nothing sounds between two songs, during "Up next", or just after a call. If something played within the last 90 seconds, or a call had delayed the stop, the pipeline waits up to 15 seconds for the next song and stops it (D096). A fade that would start in such a gap starts with the next song.

## Silent, but still running

A stream that is loading makes no sound for a while, and then goes on. After media sessions and audio focus, the pipeline therefore accepts silence only when Android lists no running media player. Otherwise it sends the pause key. The volume waits for 11.5 seconds of silence instead of 2.5 while such a player is listed (D101).

## Execution guarantees and boundaries

- Mutations run within the engine's effect gate; invalidating a generation prevents subsequent stale writes.
- Every automatic increase requires an unchanged output and volume, no call or alarm, continued silence for 1 second plus 1.5 seconds of settling, and the original persisted expiry. Current foreground audio capability is rechecked in the native setter.
- Only explicit user cancellation/extension permits a one-second ramp while media continues, capped at the captured original index and using the same route/user guards.
- Focus is owned by run ID. Stale cleanup cannot abandon a newer run's request. Focus is abandoned before automatic restoration, because a player can resume on abandonment.
- A screen-off watchdog pauses resumed playback for at most 30 seconds and ends on screen interaction. Calls/alarms defer. No PLAY_PAUSE key is used.
- The fade ends at step 1, or at the phone's own minimum if that is higher. It never mutes: a player may pause at volume 0 and play on when the volume returns (D099).
- The 2-minute restoration expiry is never renewed by process recreation. Expired/ambiguous restoration is dropped.

Verified sources:

- [AudioManager routing prediction and volume APIs](https://developer.android.com/reference/android/media/AudioManager).
- [AudioPlaybackConfiguration routing limitation](https://developer.android.com/reference/android/media/AudioPlaybackConfiguration#getAudioDeviceInfo()).
- [MediaSessionManager listener access](https://developer.android.com/reference/android/media/session/MediaSessionManager#getActiveSessions(android.content.ComponentName)).
- [Android 17 background audio hardening](https://developer.android.com/about/versions/17/changes/bg-audio).

Signatures were additionally checked in the installed API 37 SDK's `android-stubs-src.jar`. API 37 behavior still requires an Android 17 runtime test; compiling against that SDK is not runtime evidence.
