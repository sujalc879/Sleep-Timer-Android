package com.sujal.sleeptimer

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.google.common.truth.Truth.assertThat
import com.sujal.sleeptimer.core.model.AppSettings
import com.sujal.sleeptimer.core.model.ThemeMode
import com.sujal.sleeptimer.feature.settings.SettingsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "notnight")
class SleepTimerRootTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun systemBarsFollowTheChosenThemeInsteadOfTheSystem() {
        val dark = mutableListOf<Boolean>()
        var theme by mutableStateOf(ThemeMode.SYSTEM)
        rule.setContent {
            SleepTimerRoot(
                state = SettingsUiState(AppSettings(theme = theme), initialized = true),
                onRefresh = {},
                homeContent = { _, _, _ -> },
                settingsContent = { _, _, _ -> },
                appearance = WindowAppearance(rule.activity.window),
                onReady = {},
                onDarkTheme = { dark += it },
            )
        }
        rule.runOnIdle { theme = ThemeMode.DARK }
        rule.runOnIdle { theme = ThemeMode.LIGHT }
        rule.waitForIdle()

        assertThat(dark).containsExactly(false, true, false).inOrder()
    }
}
