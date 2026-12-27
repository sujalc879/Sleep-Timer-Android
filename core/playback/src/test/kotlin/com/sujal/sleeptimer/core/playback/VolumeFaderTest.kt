package com.sujal.sleeptimer.core.playback

import com.google.common.truth.Truth.assertThat
import com.sujal.sleeptimer.core.model.AppSettings
import com.sujal.sleeptimer.core.model.FadeStatus
import com.sujal.sleeptimer.core.model.Interruption
import com.sujal.sleeptimer.core.model.OutputRoute
import com.sujal.sleeptimer.core.model.StopStatus
import com.sujal.sleeptimer.core.model.TimerLimits
import com.sujal.sleeptimer.core.model.VolumeRecord
import kotlinx.coroutines.test.runTest
import org.junit.Test

class VolumeFaderTest {
    @Test
    fun fadePersistsBookkeepingBeforeWritingAndOnlyDecreasesToMinimum() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        val records = mutableListOf<VolumeRecord?>()
        val outcome = fixture.coordinator.fade(
            fixture.run(duration = FADE_DURATION),
            AppSettings(fadeMillis = FADE_DURATION),
            fixture.token,
        ) { record ->
            if (records.isEmpty()) assertThat(fixture.backend.writes).isEmpty()
            records += record
        }

        assertThat(outcome.aborted).isFalse()
        assertThat(outcome.record?.originalIndex).isEqualTo(PlaybackFixture.ORIGINAL_VOLUME)
        assertThat(outcome.record?.lastWrittenIndex).isEqualTo(PlaybackFixture.MINIMUM_VOLUME)
        assertThat(fixture.backend.writes.map { it.index }).isInOrder(descendingOrder)
        assertThat(fixture.backend.writes.last().index).isEqualTo(PlaybackFixture.MINIMUM_VOLUME)
        assertThat(records.filterNotNull().last().lastWrittenIndex).isEqualTo(PlaybackFixture.MINIMUM_VOLUME)
    }

    @Test
    fun aFadeThatWouldStartBetweenTwoSongsStartsWithTheNextOne() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        fixture.playsExceptBetween(0, FADE_DURATION / 3)

        val outcome = fixture.coordinator.fade(
            fixture.run(FADE_DURATION),
            AppSettings(fadeMillis = FADE_DURATION),
            fixture.token,
        ) {}

        assertThat(outcome.status).isEqualTo(FadeStatus.COMPLETED)
        assertThat(fixture.backend.writes.all { it.playing }).isTrue()
        assertThat(fixture.backend.volumeIndex).isEqualTo(PlaybackFixture.MINIMUM_VOLUME)
        assertThat(fixture.clock.elapsedRealtime()).isEqualTo(PlaybackFixture.BASE_ELAPSED + FADE_DURATION)
    }

    @Test
    fun aGapBetweenTwoSongsDoesNotEndTheFade() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        fixture.playsExceptBetween(FADE_DURATION / 4, FADE_DURATION / 2)

        val outcome = fixture.coordinator.fade(
            fixture.run(FADE_DURATION),
            AppSettings(fadeMillis = FADE_DURATION),
            fixture.token,
        ) {}

        assertThat(outcome.status).isEqualTo(FadeStatus.COMPLETED)
        assertThat(fixture.backend.volumeIndex).isEqualTo(PlaybackFixture.MINIMUM_VOLUME)
        assertThat(outcome.record?.restoreAllowed).isTrue()
    }

    private fun PlaybackFixture.playsExceptBetween(from: Long, until: Long) {
        val start = clock.elapsedRealtime()
        backend.observeHook = { it.playing = clock.elapsedRealtime() - start !in from until until }
    }

    @Test
    fun staleEffectCannotWriteEvenIfInvalidatedAfterPersistence() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        fixture.coordinator.fade(fixture.run(FADE_DURATION), AppSettings(), fixture.token) { record ->
            if (record?.intendedIndex != null) fixture.gate.invalidate()
        }

        assertThat(fixture.backend.writes).isEmpty()
    }

    @Test
    fun mismatchedReadbackAbortsWithoutUpwardCorrection() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        fixture.backend.volumeAction = { _, _ -> }
        val outcome = fixture.coordinator.fade(fixture.run(FADE_DURATION), AppSettings(), fixture.token) {}

        assertThat(outcome.aborted).isTrue()
        assertThat(outcome.record?.restoreAllowed).isFalse()
        assertThat(fixture.backend.writes).hasSize(1)
        assertThat(fixture.backend.writes.single().index).isLessThan(PlaybackFixture.ORIGINAL_VOLUME)
    }

    @Test
    fun routeChangeDuringFadeDisablesRestoration() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        fixture.backend.volumeAction = { backend, index ->
            backend.volumeIndex = index
            backend.route = OutputRoute("different-output")
        }
        val outcome = fixture.coordinator.fade(fixture.run(FADE_DURATION), AppSettings(), fixture.token) {}

        assertThat(outcome.aborted).isTrue()
        assertThat(outcome.record?.restoreAllowed).isFalse()
        assertThat(fixture.backend.writes).hasSize(1)
    }

    @Test
    fun anIneligibleOutputSkipsTheFadeAndSaysWhy() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        val cases = listOf<Triple<String, FadeStatus, FakePlaybackBackend.() -> Unit>>(
            Triple("unknown_output", FadeStatus.UNAVAILABLE) { route = null },
            Triple("fixed_volume", FadeStatus.UNAVAILABLE) { fixed = true },
            Triple("no_audio_control", FadeStatus.UNAVAILABLE) { canControl = false },
            Triple("call_or_alarm", FadeStatus.UNAVAILABLE) { interruption = Interruption.ALARM },
            Triple("remote_playing", FadeStatus.UNAVAILABLE) { remotePlaying = true },
            Triple("nothing_playing", FadeStatus.NOT_NEEDED) { playing = false },
            Triple("already_lowest", FadeStatus.NOT_NEEDED) { volumeIndex = PlaybackFixture.MINIMUM_VOLUME },
        )
        cases.forEach { (reason, status, change) ->
            fixture.backend.reset()
            fixture.backend.change()
            val outcome = fixture.coordinator.fade(fixture.run(), AppSettings(), fixture.token) {}
            assertThat(outcome.record).isNull()
            assertThat(outcome.status).isEqualTo(status)
            assertThat(fixture.diagnostics.last()).isEqualTo("fade_skipped:$reason")
        }
        assertThat(fixture.backend.writes).isEmpty()
    }

    @Test
    fun fadeAndRestoreDoNotNeedNotificationAccess() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        fixture.backend.remoteObservable = false
        val run = fixture.run(FADE_DURATION)
        val faded = fixture.coordinator.fade(run, AppSettings(), fixture.token) {}

        assertThat(faded.status).isEqualTo(FadeStatus.COMPLETED)
        assertThat(fixture.backend.volumeIndex).isEqualTo(PlaybackFixture.MINIMUM_VOLUME)

        val result = fixture.coordinator.stop(run.copy(fade = faded.record), AppSettings(), fixture.token) {}

        assertThat(result.status).isEqualTo(StopStatus.STOPPED)
        assertThat(result.localOnly).isTrue()
        assertThat(fixture.backend.volumeIndex).isEqualTo(PlaybackFixture.ORIGINAL_VOLUME)
        assertThat(fixture.backend.writes.last().playing).isFalse()
    }

    @Test
    fun restoredFadeNeverRecapturesAlreadyReducedVolumeAsOriginal() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        val originalRecord = fixture.record()
        fixture.backend.volumeIndex = originalRecord.lastWrittenIndex
        val outcome = fixture.coordinator.fade(fixture.run(fade = originalRecord), AppSettings(), fixture.token) {}

        assertThat(outcome.record).isEqualTo(originalRecord)
        assertThat(fixture.backend.writes).isEmpty()
    }

    /** The sound of a loading stream can come back at any moment, so the volume waits longer (D101). */
    @Test
    fun theVolumeComesBackLaterWhileASilentPlayerIsStillRunning() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        val record = fixture.record()
        fixture.backend.volumeIndex = record.lastWrittenIndex
        fixture.backend.listed = true
        fixture.backend.keyAction = { it.playing = false }

        fixture.coordinator.stop(fixture.run(fade = record), AppSettings(), fixture.token) {}

        val restored = fixture.backend.writes.single()
        assertThat(restored.index).isEqualTo(record.originalIndex)
        assertThat(restored.elapsed - PlaybackFixture.BASE_ELAPSED).isAtLeast(LISTED_SETTLE_MILLIS)
    }

    @Test
    fun automaticRestoreRequiresSilenceAndSettlingAndNeverWritesWhilePlaying() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        val record = fixture.record()
        fixture.backend.volumeIndex = record.lastWrittenIndex
        fixture.backend.playing = false
        val result = fixture.coordinator.stop(fixture.run(fade = record), AppSettings(), fixture.token) {}

        assertThat(result.status).isEqualTo(StopStatus.NOTHING_PLAYING)
        assertThat(fixture.backend.writes.single().index).isEqualTo(record.originalIndex)
        assertThat(fixture.backend.writes.single().playing).isFalse()
        assertThat(fixture.backend.writes.single().elapsed - PlaybackFixture.BASE_ELAPSED).isAtLeast(SETTLE_MILLIS)
        assertThat(fixture.backend.abandonedAt.single()).isLessThan(fixture.backend.writes.single().elapsed)
    }

    @Test
    fun changedUserVolumeOrExpiredRecordCannotRestore() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        fixture.backend.playing = false
        fixture.backend.volumeIndex = PlaybackFixture.FADED_VOLUME + 1
        assertThat(fixture.coordinator.recoverFade(fixture.record(), fixture.token, false)).isFalse()
        fixture.backend.volumeIndex = PlaybackFixture.FADED_VOLUME
        val expired = fixture.record().copy(expiresElapsed = fixture.clock.elapsedRealtime())
        assertThat(fixture.coordinator.recoverFade(expired, fixture.token, true)).isFalse()
        assertThat(fixture.backend.writes).isEmpty()
    }

    @Test
    fun explicitCancellationRampsGentlyWhilePlayingButNeverAboveOriginal() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        val record = fixture.record()
        fixture.backend.volumeIndex = record.lastWrittenIndex
        val restored = fixture.coordinator.recoverFade(record, fixture.token, allowWhilePlaying = true)

        assertThat(restored).isTrue()
        assertThat(fixture.backend.writes.last().index).isEqualTo(record.originalIndex)
        assertThat(fixture.backend.writes.all { it.index <= record.originalIndex }).isTrue()
        assertThat(fixture.backend.writes.last().elapsed - PlaybackFixture.BASE_ELAPSED).isAtLeast(TimerLimits.SECOND)
    }

    @Test
    fun callOrChangedOutputDuringCancellationPreventsVolumeIncrease() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        fixture.backend.volumeIndex = PlaybackFixture.FADED_VOLUME
        fixture.backend.interruption = Interruption.CALL
        assertThat(fixture.coordinator.recoverFade(fixture.record(), fixture.token, true)).isFalse()
        fixture.backend.interruption = Interruption.NONE
        fixture.backend.route = OutputRoute("different-output")
        assertThat(fixture.coordinator.recoverFade(fixture.record(), fixture.token, true)).isFalse()
        assertThat(fixture.backend.writes).isEmpty()
    }

    @Test
    fun interruptionBetweenSavingAndApplyingAStepStillRecoversTheOriginalVolume() = runTest {
        listOf(true, false).forEach { applied ->
            val fixture = PlaybackFixture(testScheduler)
            var saved: VolumeRecord? = null
            if (applied) {
                // The process dies after the write but before anything else is saved.
                fixture.backend.volumeAction = { backend, index ->
                    backend.volumeIndex = index
                    fixture.gate.invalidate()
                }
            }
            fixture.coordinator.fade(fixture.run(FADE_DURATION), AppSettings(), fixture.token) { record ->
                saved = record
                if (!applied && record?.intendedIndex != null) fixture.gate.invalidate()
            }
            assertThat(saved?.intendedIndex).isNotNull()
            assertThat(fixture.backend.writes).hasSize(if (applied) 1 else 0)

            fixture.backend.volumeAction = { backend, index -> backend.volumeIndex = index }
            val recovered = fixture.coordinator.recoverFade(checkNotNull(saved), fixture.gate.next(), true)

            assertThat(recovered).isTrue()
            assertThat(fixture.backend.volumeIndex).isEqualTo(PlaybackFixture.ORIGINAL_VOLUME)
        }
    }

    @Test
    fun aUserVolumeChangeAfterTheFadeIsNeverOverwritten() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        var saved: VolumeRecord? = null
        fixture.coordinator.fade(fixture.run(FADE_DURATION), AppSettings(), fixture.token) { saved = it }
        assertThat(saved?.intendedIndex).isNull()
        fixture.backend.playing = false
        fixture.backend.volumeIndex = PlaybackFixture.MINIMUM_VOLUME + 1

        assertThat(fixture.coordinator.recoverFade(checkNotNull(saved), fixture.token, false)).isFalse()
        assertThat(fixture.backend.volumeIndex).isEqualTo(PlaybackFixture.MINIMUM_VOLUME + 1)
    }

    @Test
    fun losingNotificationAccessMidFadeDoesNotStrandALoweredVolume() = runTest {
        val fixture = PlaybackFixture(testScheduler)
        fixture.backend.volumeIndex = PlaybackFixture.FADED_VOLUME
        fixture.backend.remoteObservable = false

        assertThat(fixture.coordinator.recoverFade(fixture.record(), fixture.token, true)).isTrue()
        assertThat(fixture.backend.volumeIndex).isEqualTo(PlaybackFixture.ORIGINAL_VOLUME)
    }

    private companion object {
        const val FADE_DURATION = 5 * TimerLimits.SECOND
        const val SETTLE_MILLIS = 2_500L
        const val LISTED_SETTLE_MILLIS = 10_000L
        val descendingOrder = Comparator<Int> { first, second -> second.compareTo(first) }
    }
}
