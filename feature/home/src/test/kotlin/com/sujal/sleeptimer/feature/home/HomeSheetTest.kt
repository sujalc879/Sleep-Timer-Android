package com.sujal.sleeptimer.feature.home

import android.app.Application
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.google.common.truth.Truth.assertThat
import com.sujal.sleeptimer.core.designsystem.SleepTimerTheme
import com.sujal.sleeptimer.core.model.TimerLimits
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w390dp-h844dp-mdpi")
class HomeSheetTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val restoration = StateRestorationTester(rule)
    private val handle = SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)

    @Test fun customRestoresBothDurationFields() {
        showSheet { dismiss -> DurationSheet(TimerLimits.DEFAULT_DURATION, dismiss) {} }
        rule.onNodeWithText("Hours").performTextReplacement("2")
        rule.onNodeWithText("Minutes").performTextReplacement("17")
        restoreAndCancelBack()
        rule.onNodeWithText("Hours").assertTextContains("2")
        rule.onNodeWithText("Minutes").assertTextContains("17")
        commitBack()
    }

    @Test fun nightlyRestoresTheUnsavedScheduleSwitch() {
        showSheet { dismiss -> NightlySheet(homeFixture(), dismiss, {}, {}) }
        rule.onNodeWithText("Start automatically").performClick()
        restoreAndCancelBack()
        rule.onNodeWithText("Start automatically").assertIsOn()
        commitBack()
    }

    @Test fun readinessRestoresWithItsChecksVisible() {
        showSheet { dismiss -> ReadinessSheet(homeFixture(), dismiss) {} }
        restoreAndCancelBack()
        rule.onNodeWithText("Exact alarms").assertIsDisplayed()
        commitBack()
    }

    @Test fun everyRepeatDayIsVisibleOnACommonPhone() = assertAllDaysVisible(rows = 1)

    @Test
    @Config(qualifiers = "w360dp-h780dp-mdpi")
    fun everyRepeatDayIsVisibleOnANarrowPhone() = assertAllDaysVisible(rows = 1)

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun theSmallestPhoneGetsTwoRowsOfRepeatDays() = assertAllDaysVisible(rows = 2)

    private fun assertAllDaysVisible(rows: Int) {
        showSheet { dismiss -> NightlySheet(homeFixture(), dismiss, {}, {}) }
        val width = rule.activity.resources.configuration.screenWidthDp
        val days = DayOfWeek.entries.map { day ->
            rule.onNodeWithContentDescription(day.getDisplayName(TextStyle.FULL, Locale.US)).performScrollTo()
                .assertIsDisplayed().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
                .fetchSemanticsNode()
        }
        days.forEach { day ->
            // The button group rounds its widths, which can add one pixel.
            assertThat(day.boundsInWindow.left).isAtLeast(16f)
            assertThat(day.boundsInWindow.right).isAtMost(width - 15f)
            assertThat(day.touchBoundsInRoot.width).isAtLeast(48f)
        }
        // Scrolling moves the rows vertically, so count them by their first column.
        assertThat(days.count { it.boundsInWindow.left == 16f }).isEqualTo(rows)
    }

    @Test fun theWeekStartsOnTheDayTheLocaleUses() {
        assertThat(weekFrom(DayOfWeek.SUNDAY)).containsExactly(
            DayOfWeek.SUNDAY,
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
        ).inOrder()
        assertThat(weekFrom(DayOfWeek.MONDAY)).isEqualTo(DayOfWeek.entries)
    }

    @Test fun readinessNamesTheProblemAndOffersItsFix() {
        val fixes = mutableListOf<ReadinessFix>()
        showSheet { dismiss -> ReadinessSheet(homeFixture().copy(exactAlarmsAllowed = false), dismiss, fixes::add) }
        rule.onNodeWithText("1 thing to fix").assertIsDisplayed()
        rule.onNodeWithText("Ready to stop playback").assertDoesNotExist()
        rule.onNodeWithText("Exact alarms").performScrollTo().performClick()
        rule.onNodeWithText("Last test result").performScrollTo().performClick()
        assertThat(fixes).containsExactly(ReadinessFix.EXACT, ReadinessFix.TEST).inOrder()
    }

    private fun showSheet(content: @Composable (onDismiss: () -> Unit) -> Unit) {
        var visible by mutableStateOf(true)
        restoration.setContent {
            SleepTimerTheme(dynamicColor = false) {
                if (visible) content { visible = false }
            }
        }
        assertFullyExpanded()
    }

    private fun assertFullyExpanded() {
        // The M3 drag handle offers Expand or Collapse when a partial anchor is available.
        rule.onNode(handle).assertIsDisplayed()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Expand))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Collapse))
    }

    private fun restoreAndCancelBack() {
        restoration.emulateSavedInstanceStateRestore()
        assertFullyExpanded()
        val dispatcher = beginBack()
        rule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        assertFullyExpanded()
    }

    private fun commitBack() {
        val dispatcher = beginBack()
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.onNode(handle).assertDoesNotExist()
    }

    private fun beginBack() = rule.runOnIdle {
        val dispatcher = (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher
        dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT))
        dispatcher.dispatchOnBackProgressed(BackEventCompat(80f, 0f, 0.5f, BackEventCompat.EDGE_LEFT))
        dispatcher
    }
}
