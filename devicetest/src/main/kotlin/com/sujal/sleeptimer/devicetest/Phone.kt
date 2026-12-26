package com.sujal.sleeptimer.devicetest

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice

/** The parts of the phone that a sleep timer deals with: screen, Doze and music volume. */
internal class Phone(private val device: UiDevice) {
    private val audio = InstrumentationRegistry.getInstrumentation().context
        .getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val clockFormat = device.executeShellCommand("settings get system $CLOCK_FORMAT").trim()

    val musicVolume: Int get() = audio.getStreamVolume(AudioManager.STREAM_MUSIC)

    /** Android 17 ignores volume changes from apps in the background, so the shell sets it. */
    fun setMusicVolume(level: Int) {
        val command = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "cmd media_session" else "media"
        device.executeShellCommand("$command volume --stream ${AudioManager.STREAM_MUSIC} --set $level")
        waitUntil("the music volume to be $level") { musicVolume == level }
    }

    /** Screen off, on battery, and in Doze where the image supports it. */
    fun sleep() {
        device.sleep()
        device.executeShellCommand("dumpsys battery unplug")
        device.executeShellCommand("dumpsys deviceidle force-idle")
    }

    fun wake() {
        device.executeShellCommand("dumpsys deviceidle unforce")
        device.executeShellCommand("dumpsys battery reset")
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
    }

    /** The app's time fields then take a plain hour from 0 to 23. */
    fun useTwentyFourHourClock() {
        device.executeShellCommand("settings put system $CLOCK_FORMAT 24")
    }

    fun restoreClockFormat() {
        val command = if (clockFormat == "null") "delete" else "put"
        val value = if (clockFormat == "null") "" else clockFormat
        device.executeShellCommand("settings $command system $CLOCK_FORMAT $value")
    }

    private companion object {
        const val CLOCK_FORMAT = "time_12_24"
    }
}

internal fun waitUntil(what: String, timeout: Long = WAIT, condition: () -> Boolean) {
    val end = SystemClock.elapsedRealtime() + timeout
    while (!condition()) {
        check(SystemClock.elapsedRealtime() < end) { "Waited ${timeout / MILLIS_PER_SECOND} s for $what" }
        SystemClock.sleep(POLL)
    }
}

/** Long enough for an emulator without hardware acceleration. A phone never needs it. */
internal const val WAIT = 60_000L
private const val POLL = 200L
private const val MILLIS_PER_SECOND = 1_000
