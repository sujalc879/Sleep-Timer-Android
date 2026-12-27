package com.sujal.sleeptimer.core.playback

import com.sujal.sleeptimer.core.model.AppSettings
import com.sujal.sleeptimer.core.model.Clock
import com.sujal.sleeptimer.core.model.Diagnostics
import com.sujal.sleeptimer.core.model.EffectToken
import com.sujal.sleeptimer.core.model.FadeOutcome
import com.sujal.sleeptimer.core.model.FadeStatus
import com.sujal.sleeptimer.core.model.Interruption
import com.sujal.sleeptimer.core.model.PlaybackBackend
import com.sujal.sleeptimer.core.model.PlaybackObservation
import com.sujal.sleeptimer.core.model.TimerLimits
import com.sujal.sleeptimer.core.model.TimerRun
import com.sujal.sleeptimer.core.model.VolumeRecord
import com.sujal.sleeptimer.core.model.VolumeState
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

@Suppress("ReturnCount") // Safety guards abort volume writes immediately.
internal class VolumeFader(
    private val backend: PlaybackBackend,
    private val clock: Clock,
    private val diagnostics: Diagnostics,
) {
    suspend fun fade(
        run: TimerRun,
        settings: AppSettings,
        token: EffectToken,
        onRecord: suspend (VolumeRecord?) -> Unit,
    ): FadeOutcome {
        // A stored record means an earlier fade was cut short. Never recapture its lowered volume as the original.
        run.fade?.let { return FadeOutcome(it, FadeStatus.INTERRUPTED) }
        val observation = awaitPlayback(run, token)
        val duration = minOf(
            settings.fadeMillis,
            run.endElapsed - clock.elapsedRealtime(),
            if (run.isTest) TEST_FADE_CAP else TimerLimits.MINUTE,
        )
        blocker(run, token, observation, duration)?.let { blocker ->
            diagnostics.record("fade_skipped:${blocker.name.lowercase()}")
            return FadeOutcome(null, blocker.status)
        }
        val initial = checkNotNull(observation.volume)
        val started = clock.elapsedRealtime()
        val deadline = started + duration
        var record = VolumeRecord(
            originalIndex = initial.index,
            minimumIndex = initial.minimum,
            lastWrittenIndex = initial.index,
            route = checkNotNull(initial.route),
            capturedElapsed = started,
            expiresElapsed = run.endElapsed + TimerLimits.RESTORE_WINDOW,
        )
        onRecord(record)
        diagnostics.record("fade_started:steps=${initial.index - initial.minimum}")
        while (token.isValid()) {
            currentCoroutineContext().ensureActive()
            val now = clock.elapsedRealtime()
            val progress = ((now - started).toDouble() / duration).coerceIn(0.0, 1.0)
            val remaining = 1.0 - progress
            val next = initial.minimum + ((initial.index - initial.minimum) * remaining * remaining).roundToInt()
            if (next != record.lastWrittenIndex) {
                val advanced = advanceFade(record, next, token, onRecord)
                if (advanced.aborted) return advanced
                record = checkNotNull(advanced.record)
                // Nothing is pending once the lowest step is verified, so only this exact value may be restored.
                if (next == record.minimumIndex) onRecord(record)
            }
            if (now >= deadline) {
                diagnostics.record("fade_completed")
                return FadeOutcome(record)
            }
            delay(minOf(POLL_INTERVAL, deadline - now))
        }
        return FadeOutcome(record, FadeStatus.INTERRUPTED)
    }

    /** Between two songs nothing plays for a moment. The fade then starts with the next one, in the remaining time. */
    private suspend fun awaitPlayback(run: TimerRun, token: EffectToken): PlaybackObservation {
        var observation = backend.observe()
        while (token.isValid() && !observation.playing && !observation.mustDefer) {
            val remaining = run.endElapsed - clock.elapsedRealtime()
            if (remaining <= 0) break
            delay(minOf(POLL_INTERVAL, remaining))
            observation = backend.observe()
        }
        return observation
    }

    private suspend fun advanceFade(
        record: VolumeRecord,
        next: Int,
        token: EffectToken,
        onRecord: suspend (VolumeRecord?) -> Unit,
    ): FadeOutcome {
        val before = backend.observe()
        // Silence is no reason to stop: it is usually the gap before the next song, which must not start loud.
        if (!matches(record, before) || before.interruption != Interruption.NONE) {
            val invalidated = record.copy(restoreAllowed = matches(record, before))
            onRecord(invalidated)
            diagnostics.record("fade_aborted_observation_changed")
            return FadeOutcome(invalidated, FadeStatus.INTERRUPTED)
        }
        val prepared = record.copy(intendedIndex = next)
        // Persist original route/index and the intended write before touching the shared stream.
        onRecord(prepared)
        val changed = writeChecked(record, next, token, allowPlaying = true)
        if (!changed) {
            val aborted = prepared.copy(restoreAllowed = false)
            if (token.isValid()) onRecord(aborted)
            diagnostics.record("fade_aborted_write_or_readback")
            return FadeOutcome(aborted, FadeStatus.INTERRUPTED)
        }
        return FadeOutcome(record.copy(lastWrittenIndex = next))
    }

    suspend fun restoreWhenQuiet(record: VolumeRecord, token: EffectToken): Boolean {
        if (!validRecord(record)) return false
        var quietSince: Long? = null
        while (token.isValid() && clock.elapsedRealtime() < record.expiresElapsed) {
            currentCoroutineContext().ensureActive()
            val observation = backend.observe()
            if (!matches(record, observation)) {
                diagnostics.record("restore_dropped_route_or_user_volume_changed")
                return false
            }
            if (observation.playing || observation.interruption != Interruption.NONE) {
                quietSince = null
            } else {
                val now = clock.elapsedRealtime()
                if (quietSince == null) quietSince = now
                // A player that is still running may only be loading, so its silence has to last longer (D101).
                val settling = if (observation.playerListed) LISTED_CONFIRMATION else QUIET_CONFIRMATION
                if (now - quietSince >= settling + PLAYER_SETTLING) {
                    val restored = writeChecked(record, record.originalIndex, token, allowPlaying = false)
                    diagnostics.record(if (restored) "volume_restored_safely" else "restore_rejected")
                    return restored
                }
            }
            delay(minOf(POLL_INTERVAL, record.expiresElapsed - clock.elapsedRealtime()).coerceAtLeast(1))
        }
        diagnostics.record("restore_expired_or_cancelled")
        return false
    }

    suspend fun rampCancellation(record: VolumeRecord, token: EffectToken): Boolean {
        if (!validRecord(record)) return false
        // The saved step may or may not have reached the stream, so ramp from the value it really has.
        val observed = backend.observe()
        if (!matches(record, observed)) return false
        val from = checkNotNull(observed.volume).index
        val started = clock.elapsedRealtime()
        var current = record.copy(lastWrittenIndex = from, intendedIndex = null)
        while (token.isValid() && clock.elapsedRealtime() < record.expiresElapsed) {
            currentCoroutineContext().ensureActive()
            val progress = ((clock.elapsedRealtime() - started).toDouble() / CANCELLATION_RAMP).coerceIn(0.0, 1.0)
            val next = from + ((record.originalIndex - from) * progress).toInt()
            if (next != current.lastWrittenIndex) {
                if (!writeChecked(current, next, token, allowPlaying = true)) return false
                current = current.copy(lastWrittenIndex = next)
            }
            if (progress >= 1.0) return true
            delay(RAMP_INTERVAL)
        }
        return false
    }

    /** Null when lowering the volume is safe. Notification access is not needed for the local stream (D078). */
    private fun blocker(
        run: TimerRun,
        token: EffectToken,
        observation: PlaybackObservation,
        duration: Long,
    ): Blocker? = when {
        !token.isValid() -> Blocker.SUPERSEDED
        observation.interruption != Interruption.NONE -> Blocker.CALL_OR_ALARM
        !observation.localPlaying -> Blocker.NOTHING_PLAYING
        duration <= 0 -> Blocker.NO_TIME_LEFT
        observation.remotePlaying -> Blocker.REMOTE_PLAYING
        !backend.canControlAudio(run) -> Blocker.NO_AUDIO_CONTROL
        else -> observation.volume.blocker()
    }

    private fun VolumeState?.blocker(): Blocker? = when {
        this == null || minimum < 0 || index > maximum -> Blocker.VOLUME_UNAVAILABLE
        fixed -> Blocker.FIXED_VOLUME
        route == null -> Blocker.UNKNOWN_OUTPUT
        index <= minimum -> Blocker.ALREADY_LOWEST
        else -> null
    }

    private fun validRecord(record: VolumeRecord): Boolean =
        record.restoreAllowed && record.minimumIndex >= 0 && record.lastWrittenIndex >= record.minimumIndex &&
            record.originalIndex >= record.lastWrittenIndex && clock.elapsedRealtime() < record.expiresElapsed

    private fun matches(record: VolumeRecord, observation: PlaybackObservation): Boolean =
        observation.volume?.let { volume ->
            !volume.fixed && volume.route == record.route && record.originalIndex <= volume.maximum &&
                (volume.index == record.lastWrittenIndex || volume.index == record.intendedIndex)
        } == true

    @Suppress("TooGenericExceptionCaught") // OEM binder rejection is a failed write, never an upward correction.
    private fun writeChecked(previous: VolumeRecord, target: Int, token: EffectToken, allowPlaying: Boolean): Boolean =
        token.guarded {
            val observation = backend.observe()
            val targetAllowed =
                target in previous.minimumIndex..previous.originalIndex && (allowPlaying || !observation.playing)
            val safe = matches(previous, observation) && observation.interruption == Interruption.NONE && targetAllowed
            if (!safe) {
                false
            } else {
                try {
                    backend.setVolume(target)
                    val readback = backend.observe()
                    readback.volume?.let { it.route == previous.route && it.index == target } == true
                } catch (error: CancellationException) {
                    throw error
                } catch (error: RuntimeException) {
                    diagnostics.record("volume_write_rejected_${error.javaClass.simpleName}")
                    false
                }
            }
        } == true

    /** The name is the local diagnostics code; the status is what the 10-second test tells the user. */
    private enum class Blocker(val status: FadeStatus) {
        SUPERSEDED(FadeStatus.INTERRUPTED),
        NO_TIME_LEFT(FadeStatus.NOT_NEEDED),
        NOTHING_PLAYING(FadeStatus.NOT_NEEDED),
        ALREADY_LOWEST(FadeStatus.NOT_NEEDED),
        CALL_OR_ALARM(FadeStatus.UNAVAILABLE),
        REMOTE_PLAYING(FadeStatus.UNAVAILABLE),
        NO_AUDIO_CONTROL(FadeStatus.UNAVAILABLE),
        VOLUME_UNAVAILABLE(FadeStatus.UNAVAILABLE),
        FIXED_VOLUME(FadeStatus.UNAVAILABLE),
        UNKNOWN_OUTPUT(FadeStatus.UNAVAILABLE),
    }

    private companion object {
        const val POLL_INTERVAL = 250L
        const val RAMP_INTERVAL = 50L
        const val TEST_FADE_CAP = 5 * TimerLimits.SECOND
        const val QUIET_CONFIRMATION = TimerLimits.SECOND
        const val LISTED_CONFIRMATION = 10 * TimerLimits.SECOND
        const val PLAYER_SETTLING = 1_500L
        const val CANCELLATION_RAMP = TimerLimits.SECOND
    }
}
