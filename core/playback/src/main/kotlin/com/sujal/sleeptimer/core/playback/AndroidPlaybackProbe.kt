package com.sujal.sleeptimer.core.playback

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.sujal.sleeptimer.core.model.Clock
import com.sujal.sleeptimer.core.model.Diagnostics
import com.sujal.sleeptimer.core.model.Interruption
import com.sujal.sleeptimer.core.model.OutputRoute
import com.sujal.sleeptimer.core.model.PlaybackObservation
import com.sujal.sleeptimer.core.model.VolumeState

// OEM audio binder failures must fail closed rather than crash the timer.
@Suppress("TooGenericExceptionCaught", "ReturnCount")
internal class AndroidPlaybackProbe(
    private val audio: AudioManager?,
    private val sessions: ActiveMediaSessions,
    private val clock: Clock,
    private val diagnostics: Diagnostics,
) {
    fun observe(): PlaybackObservation {
        val sessionState = sessions.snapshot()
        val manager = audio ?: return PlaybackObservation(
            localPlaying = false,
            remotePlaying = sessionState.remotePlaying,
            interruption = Interruption.UNKNOWN,
            remoteObservable = sessionState.observable,
        )
        return try {
            val playing = manager.isMusicActive
            val usages = manager.activePlaybackConfigurations.map { it.audioAttributes.usage }
            PlaybackObservation(
                localPlaying = playing,
                remotePlaying = sessionState.remotePlaying,
                interruption = interruption(manager, playing, usages),
                volume = volume(manager),
                remoteObservable = sessionState.observable,
                playerListed = usages.any { it in MEDIA_USAGES },
            )
        } catch (error: RuntimeException) {
            diagnostics.record("playback_probe_unavailable_${error.javaClass.simpleName}")
            PlaybackObservation(
                localPlaying = true,
                remotePlaying = sessionState.remotePlaying,
                interruption = Interruption.UNKNOWN,
                remoteObservable = sessionState.observable,
            )
        }
    }

    private fun interruption(manager: AudioManager, musicPlaying: Boolean, usages: List<Int>): Interruption {
        if (manager.mode in CALL_MODES) return Interruption.CALL
        return when {
            usages.any { it in ALARM_USAGES } -> Interruption.ALARM

            usages.any { it in CALL_USAGES } -> Interruption.CALL

            // Without any configuration an alarm could be sounding unseen. Since Android 14 the list leaves out muted
            // players, and newer versions also leave out all players while the music volume is 0, which is where the
            // fade ends. An alarm that can be heard is always listed there, so an empty list is safe (D098). A listed
            // USAGE_UNKNOWN player is ordinary media: it is what a plain MediaPlayer reports (D079).
            musicPlaying && usages.isEmpty() && Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                Interruption.UNKNOWN

            else -> Interruption.NONE
        }
    }

    private fun volume(manager: AudioManager): VolumeState {
        val maximum = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        // Step 0 is mute. A player may pause there and play on when the volume comes back, and newer Android versions
        // stop listing muted players. The fade ends on the first audible step instead (D099).
        val lowest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        } else {
            0
        }
        val minimum = lowest.coerceAtLeast(minOf(1, maximum))
        return VolumeState(
            index = manager.getStreamVolume(AudioManager.STREAM_MUSIC),
            minimum = minimum,
            maximum = maximum,
            fixed = manager.isVolumeFixed,
            route = route(manager),
        )
    }

    /**
     * Identifies the output whose music volume is being read and written. Android keeps one STREAM_MUSIC index per
     * output and applies get/setStreamVolume to the one it routes media to, so this is the media stream's output
     * rather than a claim about one player's private route (D078). Device ids change on reconnection, so even a brief
     * disconnect counts as a different output. An unknown answer skips the fade.
     */
    private fun route(manager: AudioManager): OutputRoute? = try {
        val media = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getAudioDevicesForAttributes(AndroidFocusOwner.MEDIA_ATTRIBUTES)
        } else {
            emptyList()
        }
        if (media.isNotEmpty()) {
            identity("media", media)
        } else {
            // No routing query: any change to the connected outputs counts as a different output.
            identity("connected", manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList())
        }
    } catch (_: RuntimeException) {
        null
    }

    private fun identity(kind: String, devices: List<AudioDeviceInfo>): OutputRoute? =
        devices.map { "${it.type}-${it.id}" }.distinct().sorted().joinToString(",")
            .takeIf { it.isNotEmpty() && it.length <= MAXIMUM_IDENTITY_LENGTH }
            ?.let { OutputRoute("${clock.bootCount()}:$kind:$it") }

    private companion object {
        const val MAXIMUM_IDENTITY_LENGTH = 400
        val CALL_MODES =
            setOf(AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION, AudioManager.MODE_RINGTONE)

        /** A plain MediaPlayer reports USAGE_UNKNOWN (D079). */
        val MEDIA_USAGES =
            setOf(AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_GAME, AudioAttributes.USAGE_UNKNOWN)
        val ALARM_USAGES = setOf(AudioAttributes.USAGE_ALARM, AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
        val CALL_USAGES =
            setOf(AudioAttributes.USAGE_VOICE_COMMUNICATION, AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING)
    }
}
