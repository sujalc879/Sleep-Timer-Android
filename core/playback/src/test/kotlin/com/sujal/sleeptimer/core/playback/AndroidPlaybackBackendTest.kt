package com.sujal.sleeptimer.core.playback

import android.app.Application
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import com.google.common.collect.ImmutableList
import com.google.common.truth.Truth.assertThat
import com.sujal.sleeptimer.core.model.AppSettings
import com.sujal.sleeptimer.core.model.Clock
import com.sujal.sleeptimer.core.model.Diagnostics
import com.sujal.sleeptimer.core.model.EffectGate
import com.sujal.sleeptimer.core.model.FadeStatus
import com.sujal.sleeptimer.core.model.FocusResult
import com.sujal.sleeptimer.core.model.Interruption
import com.sujal.sleeptimer.core.model.RuntimeCapabilities
import com.sujal.sleeptimer.core.model.StartSource
import com.sujal.sleeptimer.core.model.StopMethod
import com.sujal.sleeptimer.core.model.TimerRun
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.AudioDeviceInfoBuilder
import org.robolectric.shadows.ShadowAudioManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], application = Application::class)
@OptIn(ExperimentalCoroutinesApi::class)
class AndroidPlaybackBackendTest {
    private lateinit var audio: AudioManager
    private lateinit var shadowAudio: ShadowAudioManager
    private lateinit var capabilities: RuntimeCapabilities
    private lateinit var backend: AndroidPlaybackBackend

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        audio = context.getSystemService(AudioManager::class.java)
        shadowAudio = shadowOf(audio)
        capabilities = RuntimeCapabilities()
        backend = AndroidPlaybackBackend(context, capabilities, TestClock, Diagnostics {})
    }

    @Test
    fun missingForegroundCapabilityRejectsFocusAndVolumeWrites() {
        assertThat(backend.canControlAudio(run())).isFalse()
        assertThat(backend.requestFocus("run")).isEqualTo(FocusResult.FAILED)
        assertThrows(IllegalStateException::class.java) { backend.setVolume(FADED_INDEX) }
        assertThat(shadowAudio.lastAudioFocusRequest).isNull()
    }

    @Test
    fun foregroundStreamWriteChangesMusicOnly() {
        capabilities.foregroundServiceActive = true
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, ORIGINAL_INDEX, 0)
        val alarmBefore = audio.getStreamVolume(AudioManager.STREAM_ALARM)

        backend.setVolume(FADED_INDEX)

        assertThat(audio.getStreamVolume(AudioManager.STREAM_MUSIC)).isEqualTo(FADED_INDEX)
        assertThat(audio.getStreamVolume(AudioManager.STREAM_ALARM)).isEqualTo(alarmBefore)
        assertThat(backend.canControlAudio(run().copy(hasWhileInUse = false))).isTrue()
    }

    @Test
    fun probeDetectsCallAndAlarmWithoutPhoneStatePermission() {
        shadowAudio.setIsMusicActive(true)
        shadowAudio.setActivePlaybackConfigurationsFor(
            listOf(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()),
        )
        assertThat(backend.observe().interruption).isEqualTo(Interruption.ALARM)

        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        assertThat(backend.observe().interruption).isEqualTo(Interruption.CALL)
    }

    @Test
    @Config(sdk = [26, 33])
    fun missingPlaybackMetadataIsUnknownRatherThanFocusSafe() {
        shadowAudio.setIsMusicActive(true)
        shadowAudio.setActivePlaybackConfigurationsFor(emptyList())
        val observation = backend.observe()

        assertThat(observation.interruption).isEqualTo(Interruption.UNKNOWN)
        assertThat(observation.remoteObservable).isFalse()
        assertThat(observation.remotePlaying).isFalse()
    }

    @Test
    @Config(sdk = [34, 35, 37])
    fun anEmptyListMeansNoAudibleAlarmOnceAndroidHidesMutedPlayers() {
        shadowAudio.setIsMusicActive(true)
        shadowAudio.setActivePlaybackConfigurationsFor(emptyList())

        assertThat(backend.observe().interruption).isEqualTo(Interruption.NONE)
    }

    @Test
    fun aSilentPlayerThatIsStillRunningIsReported() {
        shadowAudio.setIsMusicActive(false)
        shadowAudio.setActivePlaybackConfigurationsFor(listOf(AndroidFocusOwner.MEDIA_ATTRIBUTES))
        assertThat(backend.observe().localPlaying).isFalse()
        assertThat(backend.observe().playerListed).isTrue()

        shadowAudio.setActivePlaybackConfigurationsFor(
            listOf(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()),
        )
        assertThat(backend.observe().playerListed).isFalse()
    }

    @Test
    fun aPlayerWithoutAudioAttributesIsOrdinaryMedia() {
        capabilities.foregroundServiceActive = true
        shadowAudio.setIsMusicActive(true)
        shadowAudio.setActivePlaybackConfigurationsFor(listOf(AudioAttributes.Builder().build()))

        assertThat(backend.observe().interruption).isEqualTo(Interruption.NONE)

        shadowAudio.setActivePlaybackConfigurationsFor(
            listOf(
                AudioAttributes.Builder().build(),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            ),
        )
        assertThat(backend.observe().interruption).isEqualTo(Interruption.ALARM)
    }

    @Test
    fun theFadeEndsOnTheFirstAudibleStepInsteadOfMuting() {
        shadowAudio.setStreamMinVolume(0)

        assertThat(backend.observe().volume?.minimum).isEqualTo(1)
    }

    @Test
    @Config(sdk = [28, 35])
    fun aHigherMinimumOfThePhoneIsRespected() {
        shadowAudio.setStreamMinVolume(2)

        assertThat(backend.observe().volume?.minimum).isEqualTo(2)
    }

    @Test
    fun pauseKeyIsAlwaysDownThenUpAndNeverToggle() {
        backend.dispatchPause()

        val keys = shadowAudio.dispatchedMediaKeyEvents
        assertThat(keys.map { it.keyCode }).containsExactly(KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_PAUSE)
        assertThat(keys.map { it.action }).containsExactly(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).inOrder()
    }

    @Test
    fun staleFocusCleanupCannotAbandonNewOwner() {
        capabilities.foregroundServiceActive = true
        shadowAudio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        backend.requestFocus("old-run")
        val oldRequest = shadowAudio.lastAudioFocusRequest.audioFocusRequest
        backend.requestFocus("new-run")
        val newRequest = shadowAudio.lastAudioFocusRequest.audioFocusRequest

        backend.abandonFocus("old-run")

        assertThat(shadowAudio.lastAbandonedAudioFocusRequest).isSameInstanceAs(oldRequest)
        assertThat(backend.focusResult("new-run")).isEqualTo(FocusResult.GRANTED)
        backend.abandonFocus("new-run")
        assertThat(shadowAudio.lastAbandonedAudioFocusRequest).isSameInstanceAs(newRequest)
    }

    @Test
    @Config(sdk = [35, 37])
    fun mediaRouteIsKnownOnAPhoneWithSeveralOutputsAndFollowsOnlyTheMediaOutput() {
        val speaker = output(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        val headphones = output(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        shadowAudio.setOutputDevices(listOf(output(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE), speaker))
        shadowAudio.setAudioDevicesForAttributes(AndroidFocusOwner.MEDIA_ATTRIBUTES, ImmutableList.of(speaker))
        val onSpeaker = backend.observe().volume?.route
        assertThat(onSpeaker).isNotNull()

        shadowAudio.setOutputDevices(listOf(output(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE), speaker, headphones))
        assertThat(backend.observe().volume?.route).isEqualTo(onSpeaker)

        shadowAudio.setAudioDevicesForAttributes(AndroidFocusOwner.MEDIA_ATTRIBUTES, ImmutableList.of(headphones))
        assertThat(backend.observe().volume?.route).isNotEqualTo(onSpeaker)
    }

    @Test
    @Config(sdk = [26, 31])
    fun beforeTheRoutingQueryAnyChangeOfConnectedOutputsIsADifferentRoute() {
        val speaker = output(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        shadowAudio.setOutputDevices(listOf(output(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE), speaker))
        val alone = backend.observe().volume?.route
        assertThat(alone).isNotNull()
        assertThat(backend.observe().volume?.route).isEqualTo(alone)

        val headset = output(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        shadowAudio.setOutputDevices(listOf(output(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE), speaker, headset))
        assertThat(backend.observe().volume?.route).isNotEqualTo(alone)
    }

    @Test
    @Config(sdk = [26, 35])
    fun noReportedOutputLeavesTheRouteUnknown() {
        shadowAudio.setOutputDevices(emptyList())

        assertThat(backend.observe().volume?.route).isNull()
    }

    /** The configuration nearly every phone has: several outputs and no notification access. */
    @Test
    @Config(sdk = [26, 31, 35, 37])
    fun defaultPhoneFadesTheRealMusicStreamAndRestoresItOnlyAfterSilence() = runTest {
        val clock = object : Clock by TestClock {
            override fun elapsedRealtime(): Long = testScheduler.currentTime
        }
        capabilities.foregroundServiceActive = true
        capabilities.foregroundServiceHasWhileInUse = true
        val speaker = output(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        shadowAudio.setOutputDevices(listOf(output(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE), speaker))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shadowAudio.setAudioDevicesForAttributes(AndroidFocusOwner.MEDIA_ATTRIBUTES, ImmutableList.of(speaker))
        }
        shadowAudio.setIsMusicActive(true)
        shadowAudio.setActivePlaybackConfigurationsFor(listOf(AndroidFocusOwner.MEDIA_ATTRIBUTES))
        shadowAudio.setStreamMinVolume(0)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, ORIGINAL_INDEX, 0)
        val context = ApplicationProvider.getApplicationContext<Application>()
        val coordinator = PlaybackCoordinator(
            AndroidPlaybackBackend(context, capabilities, clock, Diagnostics {}),
            clock,
            Diagnostics {},
            StandardTestDispatcher(testScheduler),
        )
        val token = EffectGate().next()
        val run = run().copy(endElapsed = FADE_MILLIS)

        val faded = coordinator.fade(run, AppSettings(fadeMillis = FADE_MILLIS), token) {}

        assertThat(coordinator.observe().remoteObservable).isFalse()
        assertThat(faded.status).isEqualTo(FadeStatus.COMPLETED)
        assertThat(audio.getStreamVolume(AudioManager.STREAM_MUSIC)).isEqualTo(1)

        // A player that mutes itself is not listed since Android 14, although it is still playing (D098).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            shadowAudio.setActivePlaybackConfigurationsFor(emptyList())
        }
        shadowAudio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        launch {
            delay(PLAYER_REACTION)
            shadowAudio.setIsMusicActive(false)
            shadowAudio.setActivePlaybackConfigurationsFor(emptyList())
        }
        val stoppedAt = testScheduler.currentTime + PLAYER_REACTION
        val result = coordinator.stop(run.copy(fade = faded.record), AppSettings(), token) {}

        assertThat(result.method).isEqualTo(StopMethod.AUDIO_FOCUS)
        assertThat(audio.getStreamVolume(AudioManager.STREAM_MUSIC)).isEqualTo(ORIGINAL_INDEX)
        assertThat(testScheduler.currentTime - stoppedAt).isAtLeast(SILENCE_BEFORE_RESTORE)
    }

    private fun output(type: Int): AudioDeviceInfo = AudioDeviceInfoBuilder.newBuilder().setType(type).build()

    private fun run(): TimerRun = TimerRun(
        id = "run",
        startedElapsed = 0,
        endElapsed = 60_000,
        totalDurationMillis = 60_000,
        source = StartSource.ACTIVITY,
        hasWhileInUse = true,
    )

    private object TestClock : Clock {
        override fun elapsedRealtime(): Long = 0
        override fun wallTimeMillis(): Long = 0
        override fun bootCount(): Int = 1
    }

    private companion object {
        const val ORIGINAL_INDEX = 6
        const val FADED_INDEX = 2
        const val FADE_MILLIS = 15_000L
        const val SILENCE_BEFORE_RESTORE = 2_500L
        const val PLAYER_REACTION = 400L
    }
}
