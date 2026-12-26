package com.sujal.sleeptimer.core.timer

import android.app.Application
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.sujal.sleeptimer.core.model.Diagnostics
import com.sujal.sleeptimer.core.model.RuntimeCapabilities
import com.sujal.sleeptimer.core.model.StopResult
import com.sujal.sleeptimer.core.model.TimerLimits
import com.sujal.sleeptimer.core.model.TimerUiState
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], application = Application::class)
class TimerGatewayTest {
    private val context = StartRecorder(ApplicationProvider.getApplicationContext())
    private val capabilities = RuntimeCapabilities()

    @Test fun aVisibleAppStartsWithoutTheForegroundDeadline() = runTest {
        capabilities.activityVisible = true

        assertThat(gateway().startFromVisibleActivity(TimerLimits.MINUTE)).isTrue()

        assertThat(context.starts).containsExactly(PLAIN)
    }

    @Test fun aRefusedPlainStartStillReachesTheForegroundService() = runTest {
        capabilities.activityVisible = true
        for (refusal in listOf(IllegalStateException("app is in background"), SecurityException("denied"), null)) {
            context.starts.clear()
            context.plainStart = { refusal?.let { throw it } }

            assertThat(gateway().testFromVisibleActivity()).isTrue()

            assertThat(context.starts).containsExactly(PLAIN, FOREGROUND).inOrder()
        }
    }

    @Test fun anAlarmWithoutAVisibleActivityUsesAForegroundStart() = runTest {
        assertThat(gateway().ensureForeground()).isTrue()

        assertThat(context.starts).containsExactly(FOREGROUND)
    }

    @Test fun aHiddenActivityOrInvalidDurationStartsNothing() = runTest {
        val gateway = gateway()
        assertThat(gateway.startFromVisibleActivity(TimerLimits.MINUTE)).isFalse()
        capabilities.activityVisible = true
        assertThat(gateway.startFromVisibleActivity(TimerLimits.MINUTE - 1)).isFalse()

        assertThat(context.starts).isEmpty()
    }

    private fun TestScope.gateway() =
        TimerGateway(context, fixture().engine, capabilities, SilentNotifications, Diagnostics {}, backgroundScope)

    private companion object {
        const val PLAIN = "startService"
        const val FOREGROUND = "startForegroundService"
    }

    private class StartRecorder(base: Context) : ContextWrapper(base) {
        val starts = mutableListOf<String>()
        var plainStart: (Intent) -> ComponentName? = { it.component }

        override fun startService(service: Intent): ComponentName? {
            starts += PLAIN
            return plainStart(service)
        }

        override fun startForegroundService(service: Intent): ComponentName? {
            starts += FOREGROUND
            return service.component
        }
    }

    private object SilentNotifications : TimerNotifications {
        override fun foreground(state: TimerUiState): Notification = Notification()
        override fun refresh(state: TimerUiState, stateChanged: Boolean) = Unit
        override fun completed(result: StopResult) = Unit
        override fun interrupted() = Unit
        override fun dismissed(runId: String, revision: Long) = Unit
    }
}
