package com.sujal.sleeptimer.devicetest

import android.os.SystemClock
import androidx.test.uiautomator.UiDevice

/** The app in `tools/testplayer`, seen from outside: Android's own media-session list says whether it is playing. */
internal class TestPlayer(private val device: UiDevice) {
    val playing: Boolean
        get() = device.executeShellCommand("dumpsys media_session").substringAfter("package=$PACKAGE", "")
            .let { STATE.find(it)?.groupValues?.get(1) == PLAYING }

    /** A quiet tone, unless [muted]. Android 14 and newer hide players that are muted (D098). */
    fun play(mode: String, muted: Boolean = false) {
        device.executeShellCommand("am force-stop $PACKAGE")
        device.executeShellCommand(
            "am start -W -n $PACKAGE/.TestPlayerActivity -a $PACKAGE.PLAY --es mode $mode --ez silent $muted",
        )
        waitUntil("the test player to play") { playing }
    }

    /** Returns when the player stopped, on the clock that the timer uses. */
    fun awaitPause(timeout: Long): Long {
        waitUntil("the test player to stop", timeout) { !playing }
        return SystemClock.elapsedRealtime()
    }

    fun close() {
        device.executeShellCommand("am force-stop $PACKAGE")
    }

    companion object {
        const val FOLLOWS_FOCUS = "GOOD"
        const val IGNORES_FOCUS = "IGNORE_FOCUS"
        const val RESUMES_BY_ITSELF = "AUTO_RESUME"
        private const val PACKAGE = "com.sujal.sleeptimer.testplayer"
        private const val PLAYING = "3"

        /** `state=3` up to Android 11, `state=PLAYING(3)` later. */
        private val STATE = Regex("""PlaybackState \{state=(?:[A-Z_]+\()?(\d+)""")
    }
}
