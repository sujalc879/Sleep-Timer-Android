package com.sujal.sleeptimer.core.timer

import android.app.Application
import android.content.Intent
import android.os.Bundle
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RepeatedLaunchTest {
    private val tap = Intent(SurfaceIntents.WIDGET_LAST)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    @Test fun aFreshTapCounts() {
        assertThat(SurfaceIntents.isRepeatedLaunch(tap, null)).isFalse()
    }

    @Test fun reopeningFromRecentsDoesNotRepeatAnOldTap() {
        val fromRecents = Intent(tap).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)

        assertThat(SurfaceIntents.isRepeatedLaunch(fromRecents, null)).isTrue()
    }

    @Test fun recreatingTheActivityDoesNotRepeatAnOldTap() {
        assertThat(SurfaceIntents.isRepeatedLaunch(tap, Bundle())).isTrue()
    }
}
