package com.sujal.sleeptimer.devicetest

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.google.common.truth.Truth.assertThat
import java.time.LocalTime
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The optimized app against a real player. Run it on a phone or emulator that is set to English, has no screen lock,
 * and plays nothing else. It takes about ten minutes.
 */
@RunWith(AndroidJUnit4::class)
class StopPlaybackTest {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val phone = Phone(device)
    private val player = TestPlayer(device)
    private val app = TimerApp(device)

    /** Slow emulators need more, for example 20000. */
    private val allowedLateness =
        InstrumentationRegistry.getArguments().getString("allowedLatenessMillis")?.toLong() ?: LATENESS

    /** The schedule must be filled in before it is due, which takes minutes on a slow emulator. */
    private val nightlyDelay = NIGHTLY_DELAY + allowedLateness / LATENESS_PER_EXTRA_MINUTE

    @Before fun prepare() {
        phone.wake()
        phone.setMusicVolume(VOLUME)
    }

    @After fun cleanUp() {
        phone.wake()
        phone.restoreClockFormat()
        app.erase()
        player.close()
        phone.setMusicVolume(VOLUME)
    }

    @Test fun anOrdinaryPlayerFadesOutStopsAndGetsItsVolumeBack() {
        player.play(TestPlayer.FOLLOWS_FOCUS)
        app.open()
        app.runTenSecondTest()

        app.awaitText("Your player stopped")
        app.awaitText("Stopped using audio focus.")
        app.awaitText("The volume faded out first.")
        assertThat(player.playing).isFalse()
        waitUntil("the volume to come back") { phone.musicVolume == VOLUME }
    }

    @Test fun aPlayerThatIgnoresAudioFocusIsPausedWithTheMediaKey() {
        player.play(TestPlayer.IGNORES_FOCUS)
        app.open()
        app.runTenSecondTest()

        app.awaitText("Your player stopped")
        app.awaitText("Stopped using the media pause command.")
        assertThat(player.playing).isFalse()
    }

    /** Android 14 and newer don't report a muted player, although it is still playing (D098). */
    @Test fun aMutedPlayerIsStoppedToo() {
        player.play(TestPlayer.FOLLOWS_FOCUS, muted = true)
        app.open()
        app.runTenSecondTest()

        app.awaitText("Your player stopped")
        app.awaitText("Stopped using audio focus.")
        assertThat(player.playing).isFalse()
    }

    @Test fun withTheScreenOffThePlayerStopsOnTimeAndCannotResumeByItself() {
        player.play(TestPlayer.RESUMES_BY_ITSELF)
        app.open()
        val started = app.startOneMinuteTimer()
        phone.sleep()

        assertStoppedOnTime(started)
        SystemClock.sleep(WATCHDOG)
        assertThat(player.playing).isFalse()
        waitUntil("the volume to come back") { phone.musicVolume == VOLUME }
    }

    @Test fun theTimerSurvivesTheDeathOfItsProcess() {
        player.play(TestPlayer.FOLLOWS_FOCUS)
        app.open()
        val started = app.startOneMinuteTimer()
        phone.sleep()
        app.kill()

        assertStoppedOnTime(started)
    }

    @Test fun stoppingTheTimerDuringTheFadeKeepsTheMusicAndItsVolume() {
        player.play(TestPlayer.FOLLOWS_FOCUS)
        app.open()
        val started = app.startOneMinuteTimer()
        waitUntil("the fade to start", MINUTE + allowedLateness) { phone.musicVolume < VOLUME }
        app.stopTimer()

        waitUntil("the volume to come back") { phone.musicVolume == VOLUME }
        SystemClock.sleep((started.last + MINUTE + allowedLateness - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        assertThat(player.playing).isTrue()
    }

    /**
     * Android lets a closed app start its service only from an exact alarm. On Android 17 such a timer may neither
     * change the volume nor request audio focus, so it has to stop the player in another way.
     */
    @Test fun theNightlyTimerStartsWhileTheAppIsClosedAndStopsThePlayer() {
        phone.useTwentyFourHourClock()
        app.open()
        app.scheduleOneNightlyMinuteAt(LocalTime.now().plusMinutes(nightlyDelay))
        player.play(TestPlayer.FOLLOWS_FOCUS)
        device.pressHome()
        app.kill()
        phone.sleep()
        assertThat(app.timerRunning).isFalse()

        val before = SystemClock.elapsedRealtime()
        waitUntil("the nightly start", nightlyDelay * MINUTE + allowedLateness) { app.timerRunning }
        assertStoppedOnTime(before..SystemClock.elapsedRealtime())
        waitUntil("the volume to come back") { phone.musicVolume == VOLUME }
    }

    private fun assertStoppedOnTime(started: LongRange) {
        val stopped = player.awaitPause(MINUTE + allowedLateness + WAIT)
        assertThat(stopped).isAtLeast(started.first + MINUTE)
        assertThat(stopped).isAtMost(started.last + MINUTE + allowedLateness)
    }

    private companion object {
        const val VOLUME = 5
        const val MINUTE = 60_000L
        const val LATENESS = 2_000L
        const val WATCHDOG = 30_000L
        const val NIGHTLY_DELAY = 2L
        const val LATENESS_PER_EXTRA_MINUTE = 5_000L
    }
}
