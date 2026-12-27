package com.sujal.sleeptimer.feature.settings

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.sujal.sleeptimer.core.designsystem.SleepTimerTheme
import com.sujal.sleeptimer.core.model.AppSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun darkSettings() = capture(true)

    @Test fun lightSettings() = capture(false)

    /** The whole list in the state that design/03-settings.png shows. */
    @Test
    @Config(qualifiers = "w390dp-h2160dp-mdpi")
    fun configuredSettingsLikeTheDesign() = capture(
        dark = true,
        name = "configured-dark",
        state = SettingsUiState(
            settings = AppSettings(screenOff = true),
            initialized = true,
            hasAccelerometer = true,
            adminActive = true,
            batteryUnrestricted = true,
            tileAdded = true,
            version = "1.0.0",
        ),
    )

    private fun capture(
        dark: Boolean,
        name: String = if (dark) "dark" else "light",
        state: SettingsUiState = SettingsUiState(initialized = true, hasAccelerometer = true),
    ) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SleepTimerTheme(dynamicColor = false, darkTheme = dark) { SettingsScreen(state, settingsActions(), {}) }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.onRoot().captureRoboImage("src/test/screenshots/settings-$name.png")
    }
}
