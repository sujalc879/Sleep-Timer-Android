package com.sujal.sleeptimer.feature.home

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.sujal.sleeptimer.core.designsystem.SleepTimerTheme
import com.sujal.sleeptimer.core.model.TimerLimits
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h780dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeSheetScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun nightlyDark() = capture("nightly-dark", true) { NightlySheet(homeFixture(), {}, {}, {}) }

    @Test fun customLight() = capture("custom-light", false) { DurationSheet(TimerLimits.DEFAULT_DURATION, {}) {} }

    @Test fun readinessNeedsAttentionLight() = capture("readiness-light", false) {
        ReadinessSheet(homeFixture().copy(exactAlarmsAllowed = false, batteryUnrestricted = true), {}) {}
    }

    private fun capture(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { SleepTimerTheme(dynamicColor = false, darkTheme = dark, content = content) }
        rule.waitForIdle()
        rule.onNode(isDialog()).captureRoboImage("src/test/screenshots/sheets/$name.png")
    }
}
