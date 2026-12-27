package com.sujal.sleeptimer.core.playback

import com.sujal.sleeptimer.core.model.Clock
import com.sujal.sleeptimer.core.model.Diagnostics
import com.sujal.sleeptimer.core.model.EffectToken
import com.sujal.sleeptimer.core.model.FocusResult
import com.sujal.sleeptimer.core.model.Interruption
import com.sujal.sleeptimer.core.model.PlaybackObservation
import com.sujal.sleeptimer.core.model.StopMethod
import com.sujal.sleeptimer.core.model.StopResult
import com.sujal.sleeptimer.core.model.StopStatus
import com.sujal.sleeptimer.core.model.TimerLimits
import com.sujal.sleeptimer.core.model.TimerRun
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

@Suppress("ReturnCount") // Stop escalating immediately at every verified/deferred/cancelled boundary.
internal class PlaybackStopper(
    private val backend: RecentPlayback,
    private val clock: Clock,
    private val diagnostics: Diagnostics,
) {
    suspend fun stop(run: TimerRun, token: EffectToken): StopResult {
        val probe = Probe(backend)
        val initial = awaitNextTrack(run, token, probe)
        if (!token.isValid()) return result(StopStatus.CANCELLED)
        if (initial.mustDefer) return result(StopStatus.DEFERRED, detail = "Call or alarm in progress")
        if (probe.ended(initial)) {
            val detail = if (initial.remoteObservable) {
                "Nothing playing"
            } else {
                "No local playback; remote playback unverified"
            }
            return result(StopStatus.NOTHING_PLAYING, detail = detail)
        }
        val attempt = Attempt(clock.elapsedRealtime())
        diagnostics.record("playback_attempt_late_ms:${attempt.startedElapsed - run.endElapsed}")
        val stopped = attemptPipeline(run, token, probe, attempt)
        diagnostics.record(
            "playback_verification:${stopped.status}:late_ms=${clock.elapsedRealtime() - run.endElapsed}",
        )
        if (stopped.status != StopStatus.STOPPED || backend.isInteractive()) return stopped
        return watchdog(token, probe, attempt, stopped)
    }

    /**
     * Nothing sounds between two songs, during "Up next", or just after a call. If something played shortly before,
     * wait for it to come back, so that a timer ending in such a gap still stops the next song. Waking the phone ends
     * the wait: whatever starts then was started by the user.
     */
    private suspend fun awaitNextTrack(run: TimerRun, token: EffectToken, probe: Probe): PlaybackObservation {
        val expected = run.deferredUntilElapsed != null || backend.within(RECENT_PLAYBACK)
        val asleep = !backend.isInteractive()
        val started = clock.elapsedRealtime()
        var observation = probe.read()
        if (!expected || !probe.ended(observation)) return observation
        while (probe.ended(observation) && !observation.mustDefer && clock.elapsedRealtime() - started < TRACK_GAP) {
            if (!token.isValid() || (asleep && backend.isInteractive())) break
            delay(POLL_INTERVAL)
            observation = probe.read()
        }
        diagnostics.record("playback_gap_ms:${clock.elapsedRealtime() - started}")
        return observation
    }

    private suspend fun attemptPipeline(
        run: TimerRun,
        token: EffectToken,
        probe: Probe,
        attempt: Attempt,
    ): StopResult {
        val paused = token.guarded { if (!probe.read().mustDefer) backend.pauseSessions() else false } == true
        if (paused) {
            attempt.method = StopMethod.MEDIA_SESSION
            verificationResult(waitForInactive(token, probe), attempt)?.let { return it }
        }
        tryFocus(run, token, probe, attempt)?.let { return it }
        return tryKeys(token, probe, attempt)
    }

    private suspend fun tryFocus(run: TimerRun, token: EffectToken, probe: Probe, attempt: Attempt): StopResult? {
        val beforeFocus = probe.read()
        if (beforeFocus.mustDefer) return result(StopStatus.DEFERRED, attempt)
        if (probe.ended(beforeFocus)) return result(StopStatus.STOPPED, attempt)
        if (canRequestFocus(beforeFocus, run)) {
            val focus = token.guarded {
                val current = probe.read()
                if (canRequestFocus(current, run) && !probe.ended(current)) {
                    backend.requestFocus(run.id)
                } else {
                    FocusResult.FAILED
                }
            } ?: return result(StopStatus.CANCELLED)
            diagnostics.record("audio_focus_${focus.name.lowercase()}")
            if (focus != FocusResult.FAILED) {
                attempt.method = StopMethod.AUDIO_FOCUS
                verificationResult(waitForInactive(token, probe, run.id), attempt)?.let { return it }
            }
        }
        return null
    }

    private fun canRequestFocus(observation: PlaybackObservation, run: TimerRun): Boolean {
        val observable = observation.localPlaying || observation.playerListed || observation.remoteObservable
        return observation.interruption == Interruption.NONE && observable && backend.canControlAudio(run)
    }

    private suspend fun tryKeys(token: EffectToken, probe: Probe, attempt: Attempt): StopResult {
        repeat(KEY_ATTEMPTS) {
            val beforeKey = probe.read()
            if (!token.isValid()) return result(StopStatus.CANCELLED)
            if (beforeKey.mustDefer) return result(StopStatus.DEFERRED, attempt)
            if (probe.ended(beforeKey)) return result(StopStatus.STOPPED, attempt)
            token.guarded { if (!probe.read().mustDefer) backend.dispatchPause() }
            attempt.method = StopMethod.MEDIA_KEY
            verificationResult(waitForInactive(token, probe, lastStep = true), attempt)?.let { return it }
        }
        return result(StopStatus.FAILED, attempt, "Playback could not be confirmed stopped")
    }

    /**
     * Silence alone does not prove that a player obeyed: a loading stream is silent too, and goes on by itself. While
     * Android still lists a running player, the next step is tried. After the [lastStep], silence has to be enough,
     * because some apps keep an empty audio track running (D101).
     */
    private suspend fun waitForInactive(
        token: EffectToken,
        probe: Probe,
        focusOwner: String? = null,
        lastStep: Boolean = false,
    ): Verification {
        val deadline = clock.elapsedRealtime() + VERIFICATION_WINDOW
        while (token.isValid()) {
            currentCoroutineContext().ensureActive()
            val observation = probe.read()
            if (observation.mustDefer) return Verification.DEFERRED
            if (probe.ended(observation)) return Verification.INACTIVE
            if (focusOwner != null && backend.focusResult(focusOwner) == FocusResult.FAILED) return Verification.ACTIVE
            val remaining = deadline - clock.elapsedRealtime()
            if (remaining <= 0) {
                return if (lastStep && probe.silent(observation)) Verification.INACTIVE else Verification.ACTIVE
            }
            delay(minOf(POLL_INTERVAL, remaining))
        }
        return Verification.CANCELLED
    }

    private suspend fun watchdog(token: EffectToken, probe: Probe, attempt: Attempt, stopped: StopResult): StopResult {
        val deadline = clock.elapsedRealtime() + WATCHDOG_WINDOW
        while (token.isValid() && !backend.isInteractive() && clock.elapsedRealtime() < deadline) {
            currentCoroutineContext().ensureActive()
            val observation = probe.read()
            if (observation.mustDefer) return result(StopStatus.DEFERRED, attempt)
            if (!probe.silent(observation)) {
                token.guarded {
                    if (!backend.isInteractive() && !probe.read().mustDefer) backend.pauseSessions()
                }
                token.guarded {
                    val current = probe.read()
                    if (!backend.isInteractive() && !current.mustDefer &&
                        !probe.silent(current)
                    ) {
                        backend.dispatchPause()
                    }
                }
            }
            delay(minOf(POLL_INTERVAL, deadline - clock.elapsedRealtime()).coerceAtLeast(1))
        }
        if (!token.isValid()) return result(StopStatus.CANCELLED)
        val final = probe.read()
        if (final.mustDefer) return result(StopStatus.DEFERRED, attempt)
        return if (probe.silent(final)) {
            stopped
        } else {
            result(StopStatus.FAILED, attempt, "Playback resumed or remote state became unavailable")
        }
    }

    private fun verificationResult(verification: Verification, attempt: Attempt): StopResult? = when (verification) {
        Verification.INACTIVE -> result(StopStatus.STOPPED, attempt)
        Verification.DEFERRED -> result(StopStatus.DEFERRED, attempt)
        Verification.CANCELLED -> result(StopStatus.CANCELLED)
        Verification.ACTIVE -> null
    }

    private fun result(status: StopStatus, attempt: Attempt? = null, detail: String = ""): StopResult = StopResult(
        status = status,
        method = attempt?.method?.takeIf { status == StopStatus.STOPPED } ?: StopMethod.NONE,
        completedElapsed = clock.elapsedRealtime(),
        firstAttemptElapsed = attempt?.startedElapsed,
        detail = detail,
    )

    /** The last method tried, so a player that stops just after its verification window is credited correctly. */
    private class Attempt(val startedElapsed: Long) {
        var method = StopMethod.NONE
    }

    private class Probe(private val backend: RecentPlayback) {
        private var observedRemote = false

        fun read(): PlaybackObservation = backend.observe().also { observedRemote = observedRemote || it.remotePlaying }

        fun silent(observation: PlaybackObservation): Boolean =
            !observation.playing && (!observedRemote || observation.remoteObservable)

        /** Silent, and no player is left that could go on by itself. */
        fun ended(observation: PlaybackObservation): Boolean = silent(observation) && !observation.playerListed
    }

    private enum class Verification { INACTIVE, ACTIVE, DEFERRED, CANCELLED }

    private companion object {
        const val POLL_INTERVAL = 250L
        const val VERIFICATION_WINDOW = 3 * TimerLimits.SECOND
        const val WATCHDOG_WINDOW = 30 * TimerLimits.SECOND

        /** Long enough for the pause between two videos, short enough to finish quietly after a manual pause. */
        const val TRACK_GAP = 15 * TimerLimits.SECOND

        /** Covers the engine's observation one minute before the end. */
        const val RECENT_PLAYBACK = 90 * TimerLimits.SECOND
        const val KEY_ATTEMPTS = 2
    }
}
