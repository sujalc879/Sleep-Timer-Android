package com.sujal.sleeptimer.feature.home

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.NotificationManager.IMPORTANCE_LOW
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.google.common.truth.Truth.assertThat
import com.sujal.sleeptimer.core.designsystem.R
import com.sujal.sleeptimer.core.designsystem.SleepTimerTheme
import com.sujal.sleeptimer.core.model.FadeStatus
import com.sujal.sleeptimer.core.model.StopMethod
import com.sujal.sleeptimer.core.model.StopResult
import com.sujal.sleeptimer.core.model.StopStatus
import com.sujal.sleeptimer.core.timer.TimerNotificationIds
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w390dp-h844dp-mdpi")
class TestDialogsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun theResultNamesTheMethodAndReportsTheFadeHonestly() {
        var result by mutableStateOf(
            StopResult(StopStatus.STOPPED, StopMethod.AUDIO_FOCUS, isTest = true, fade = FadeStatus.COMPLETED),
        )
        rule.setContent {
            SleepTimerTheme(dynamicColor = false) { TestDialogs(false, {}, {}, true, {}, result) }
        }
        rule.onNodeWithText("Your player stopped").assertIsDisplayed()
        rule.onNodeWithText("Stopped using audio focus.").assertIsDisplayed()
        rule.onNodeWithText("The volume faded out first.").assertIsDisplayed()
        rule.onNodeWithText(CAST_LIMIT).assertDoesNotExist()

        rule.runOnIdle { result = result.copy(fade = FadeStatus.UNAVAILABLE, localOnly = true) }
        rule.onNodeWithText("The fade-out was skipped because this audio output doesn't allow it.").assertIsDisplayed()
        rule.onNodeWithText("The volume faded out first.").assertDoesNotExist()
        rule.onNodeWithText(CAST_LIMIT).assertIsDisplayed()

        rule.runOnIdle { result = result.copy(status = StopStatus.FAILED) }
        rule.onNodeWithText("Your player is still playing").assertIsDisplayed()
        rule.onNodeWithText("Stopped using audio focus.").assertDoesNotExist()
        rule.onNodeWithText(CAST_LIMIT).assertDoesNotExist()
    }

    @Test fun showingTheResultRemovesItsNotification() {
        val manager = rule.activity.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("results", "Results", IMPORTANCE_LOW))
        val notification = Notification.Builder(rule.activity, "results").setSmallIcon(R.drawable.ic_timer).build()
        listOf(TimerNotificationIds.RUNNING, TimerNotificationIds.RESULT).forEach { manager.notify(it, notification) }

        rule.setContent {
            SleepTimerTheme(dynamicColor = false) {
                TestDialogs(false, {}, {}, true, {}, StopResult(StopStatus.STOPPED, isTest = true))
            }
        }
        rule.waitForIdle()

        assertThat(manager.activeNotifications.map { it.id }).containsExactly(TimerNotificationIds.RUNNING)
    }

    private companion object {
        const val CAST_LIMIT = "Casting to another device can only be checked with notification access."
    }
}
