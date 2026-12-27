package com.sujal.sleeptimer.core.playback

import com.sujal.sleeptimer.core.model.Clock
import com.sujal.sleeptimer.core.model.PlaybackBackend
import com.sujal.sleeptimer.core.model.PlaybackObservation

/** Remembers when playback was last observed, so the gap between two songs is not mistaken for silence. */
internal class RecentPlayback(private val backend: PlaybackBackend, private val clock: Clock) :
    PlaybackBackend by backend {
    @Volatile private var observedElapsed: Long? = null

    override fun observe(): PlaybackObservation = backend.observe().also {
        if (it.playing) observedElapsed = clock.elapsedRealtime()
    }

    fun within(millis: Long): Boolean = observedElapsed?.let { clock.elapsedRealtime() - it <= millis } == true
}
