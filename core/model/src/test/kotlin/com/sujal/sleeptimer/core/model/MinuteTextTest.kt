package com.sujal.sleeptimer.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MinuteTextTest {
    @Test fun theWaitEndsJustAfterTheMinuteChanges() {
        val remaining = 24 * TimerLimits.MINUTE + 18 * TimerLimits.SECOND
        val later = remaining - checkNotNull(millisUntilNextMinute(remaining))

        assertThat(remaining / TimerLimits.MINUTE).isEqualTo(24)
        assertThat((later + 1) / TimerLimits.MINUTE).isEqualTo(24)
        assertThat(later / TimerLimits.MINUTE).isEqualTo(23)
    }

    @Test fun aWholeMinuteStillGetsItsOwnText() {
        assertThat(millisUntilNextMinute(TimerLimits.MINUTE)).isEqualTo(1)
    }

    @Test fun theLastMinuteNeedsNoMoreUpdates() {
        assertThat(millisUntilNextMinute(TimerLimits.MINUTE - 1)).isNull()
        assertThat(millisUntilNextMinute(0)).isNull()
        assertThat(millisUntilNextMinute(-5)).isNull()
    }
}
