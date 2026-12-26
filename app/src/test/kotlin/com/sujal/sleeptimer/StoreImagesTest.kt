package com.sujal.sleeptimer

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.github.takahirom.roborazzi.captureRoboImage
import com.sujal.sleeptimer.core.designsystem.DialPresentation
import com.sujal.sleeptimer.core.designsystem.SleepTimerDial
import com.sujal.sleeptimer.core.designsystem.SleepTimerTheme
import com.sujal.sleeptimer.core.model.AppSettings
import com.sujal.sleeptimer.core.model.TimerLimits
import com.sujal.sleeptimer.core.model.TimerPhase
import com.sujal.sleeptimer.feature.home.HomeActions
import com.sujal.sleeptimer.feature.home.HomeScreen
import com.sujal.sleeptimer.feature.home.HomeUiState
import com.sujal.sleeptimer.feature.settings.SettingsActions
import com.sujal.sleeptimer.feature.settings.SettingsScreen
import com.sujal.sleeptimer.feature.settings.SettingsUiState
import java.io.File
import java.time.Instant
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the Google Play listing from the app's own screens and icon, so it always shows the real app. Update the
 * files with `./gradlew :app:recordRoborazziDebug`; the release check compares them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w432dp-h768dp-400dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreImagesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val home = HomeUiState(
        initialized = true,
        exactAlarmsAllowed = true,
        notificationsAllowed = true,
        batteryUnrestricted = true,
        shakeMonitoringActive = true,
        screenLockAvailable = true,
        settings = AppSettings(screenOff = true),
        endWallMillis = Instant.parse("2026-11-04T23:42:00Z").toEpochMilli(),
    )

    @Before fun fixedPresentationEnvironment() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Settings.System.putString(rule.activity.contentResolver, Settings.System.TIME_12_24, "12")
        rule.mainClock.autoAdvance = false
    }

    @Test fun timer() = screenshot("1_timer", dark = true) { HomeScreen(home, homeActions, {}) }

    @Test fun running() = screenshot("2_running", dark = true) {
        HomeScreen(
            home.copy(
                runId = "store",
                phase = TimerPhase.RUNNING,
                remainingMillis = REMAINING,
                progress = REMAINING.toFloat() / TimerLimits.DEFAULT_DURATION,
            ),
            homeActions,
            {},
        )
    }

    @Test fun settings() = screenshot("3_settings", dark = true) { ConfiguredSettings() }

    @Test fun light() = screenshot("4_light", dark = false) { HomeScreen(home, homeActions, {}) }

    @Test fun reliability() = screenshot("5_reliability", dark = false, scrollTo = "Reliability") {
        ConfiguredSettings()
    }

    @Test
    @Config(qualifiers = "w1024dp-h500dp-mdpi")
    fun featureGraphic() {
        val icon = launcherIcon(FEATURE_ICON).asImageBitmap()
        capture("featureGraphic", dark = true) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Image(icon, null, Modifier.size(80.dp).clip(CircleShape))
                    Text("Sleep timer", style = MaterialTheme.typography.displayMedium)
                    Text(
                        "Fades out and stops your music while you fall asleep",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                SleepTimerDial(
                    DialPresentation(
                        minutes = 30,
                        countdown = "24:18",
                        endLabel = "Ends at 11:42 PM",
                        spokenDuration = "",
                        controlLabel = "",
                        increaseLabel = "",
                        decreaseLabel = "",
                        increaseFiveLabel = "",
                        decreaseFiveLabel = "",
                        running = true,
                        progress = REMAINING.toFloat() / TimerLimits.DEFAULT_DURATION,
                    ),
                    {},
                    {},
                    Modifier.size(340.dp),
                )
            }
        }
    }

    /** Google Play rounds the corners itself, so the icon fills the whole square. */
    @Test fun icon() = launcherIcon(ICON).captureRoboImage("$IMAGES/icon.png")

    private fun screenshot(name: String, dark: Boolean, scrollTo: String? = null, content: @Composable () -> Unit) =
        capture("phoneScreenshots/$name", dark, scrollTo, content)

    private fun capture(name: String, dark: Boolean, scrollTo: String? = null, content: @Composable () -> Unit) {
        rule.runOnUiThread { rule.activity.enableEdgeToEdge() }
        rule.setContent {
            SleepTimerTheme(dynamicColor = false, darkTheme = dark) {
                Surface(color = MaterialTheme.colorScheme.surface, content = content)
            }
        }
        // Leave the room a phone's status bar takes.
        val density = rule.activity.resources.displayMetrics.density
        val bars = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (STATUS_BAR * density).toInt(), 0, 0))
            .build()
        rule.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(rule.activity.window.decorView, bars) }
        rule.mainClock.advanceTimeByFrame()
        // The wave of the running ring starts at full height and settles.
        rule.mainClock.advanceTimeBy(WAVE_SETTLE_MILLIS)
        if (scrollTo != null) scrollToTop(scrollTo)
        rule.onRoot().captureRoboImage("$IMAGES/$name.png")
        dropAlpha(File("$IMAGES/$name.png"))
    }

    /** Puts a section title right below the app bar. */
    private fun scrollToTop(title: String) {
        rule.mainClock.autoAdvance = true
        val list = rule.onNode(hasScrollToIndexAction())
        val top = generateSequence(0) { it + 1 }.first { index ->
            list.performScrollToIndex(index)
            rule.onAllNodesWithText(title).fetchSemanticsNodes().any()
        }
        // The title is at the bottom edge now. Scrolling to its own index moves it to the top.
        generateSequence(top) { it + 1 }.first { index ->
            list.performScrollToIndex(index)
            val position = rule.onNodeWithText(title).fetchSemanticsNode().positionInRoot.y
            position < rule.activity.resources.displayMetrics.heightPixels / 3
        }
    }

    /** Screenshots and the feature graphic must not have an alpha channel. */
    private fun dropAlpha(file: File) {
        if (!file.exists() || file.readBytes()[PNG_COLOR_TYPE].toInt() != RGB_WITH_ALPHA) return
        val image = BitmapFactory.decodeFile(file.path)
        image.setHasAlpha(false)
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun launcherIcon(size: Int): Bitmap {
        val icon = rule.activity.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        // Launchers show the middle 72 dp of the 108 dp layers.
        val hidden = size / 4
        val bounds = Rect(-hidden, -hidden, size + hidden, size + hidden)
        for (layer in listOf(icon.background, icon.foreground)) {
            layer.bounds = bounds
            layer.draw(Canvas(bitmap))
        }
        return bitmap
    }

    @Composable
    private fun ConfiguredSettings() = SettingsScreen(
        SettingsUiState(
            settings = AppSettings(screenOff = true, nightlyEnabled = true),
            initialized = true,
            hasAccelerometer = true,
            adminActive = true,
            batteryUnrestricted = true,
            tileAdded = true,
        ),
        SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}),
        {},
    )

    private companion object {
        const val IMAGES = "../fastlane/metadata/android/en-US/images"
        const val REMAINING = (24 * 60 + 18) * TimerLimits.SECOND
        const val STATUS_BAR = 24
        const val WAVE_SETTLE_MILLIS = 2_000L
        const val ICON = 512
        const val FEATURE_ICON = 160
        const val PNG_COLOR_TYPE = 25
        const val RGB_WITH_ALPHA = 6
        val homeActions = HomeActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}
