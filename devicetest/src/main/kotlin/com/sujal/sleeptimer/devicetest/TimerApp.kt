package com.sujal.sleeptimer.devicetest

import android.os.Build
import android.os.SystemClock
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.time.LocalTime
import java.util.Locale

/** The app, used the way a person uses it. It has its own test package, so an installed Sleep timer stays untouched. */
internal class TimerApp(private val device: UiDevice) {
    val timerRunning: Boolean
        get() = device.executeShellCommand("dumpsys activity services $PACKAGE").contains("TimerService}")

    /** Starts from an empty app with the access that a user would give it. */
    fun open() {
        erase()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            device.executeShellCommand("cmd appops set $PACKAGE SCHEDULE_EXACT_ALARM allow")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            device.executeShellCommand("pm grant $PACKAGE android.permission.POST_NOTIFICATIONS")
        }
        device.executeShellCommand("am start -W -n $PACKAGE/com.sujal.sleeptimer.MainActivity")
        device.find(By.desc("Start").enabled(true))
    }

    fun runTenSecondTest() = device.click(By.text("10 s test"))

    fun awaitText(text: String) {
        device.find(By.text(text))
    }

    /** Returns the span in which the timer started: between the tap and the running screen. */
    fun startOneMinuteTimer(): LongRange {
        device.click(By.desc("Custom"))
        device.typeOneMinute()
        val before = SystemClock.elapsedRealtime()
        device.click(By.text("Start"))
        device.find(By.desc("Stop"))
        return before..SystemClock.elapsedRealtime()
    }

    fun stopTimer() = device.click(By.desc("Stop"))

    fun scheduleOneNightlyMinuteAt(time: LocalTime) {
        device.click(By.desc("Nightly"))
        device.click(By.text("Start automatically"))
        device.click(By.text("Type the time"))
        // The hour is focused and selected. Its second digit moves the focus to the minutes.
        device.find(By.desc("for hour"))
        device.executeShellCommand("input text %02d".format(Locale.ROOT, time.hour))
        device.find(By.desc("for minutes"))
        device.executeShellCommand("input text %02d".format(Locale.ROOT, time.minute))
        val sheet = device.find(By.scrollable(true).hasDescendant(By.text("Nightly schedule")))
        sheet.scrollUntil(Direction.DOWN, Until.hasObject(By.text("Custom")))
        device.click(By.text("Custom"))
        device.typeOneMinute()
        sheet.scrollUntil(Direction.DOWN, Until.hasObject(By.text("Save")))
        device.click(By.text("Save"))
        device.find(By.desc("Start").enabled(true))
    }

    /** The process ends without any clean-up, like after a crash or when Android needs the memory. */
    fun kill() {
        device.executeShellCommand("am crash $PACKAGE")
    }

    fun erase() {
        device.executeShellCommand("pm clear $PACKAGE")
    }
}

/** Fills the last two fields on the screen, hours and minutes. */
private fun UiDevice.typeOneMinute() {
    waitUntil("the hours and minutes") { findObjects(By.clazz(FIELD)).size >= 2 }
    val (hours, minutes) = findObjects(By.clazz(FIELD)).takeLast(2)
    hours.text = "0"
    minutes.text = "1"
}

private fun UiDevice.find(selector: BySelector): UiObject2 =
    checkNotNull(wait(Until.findObject(By.copy(selector).pkg(PACKAGE)), WAIT)) {
        "$selector is not on the screen. The phone must be unlocked, in English, and show no other dialog."
    }

private fun UiDevice.click(selector: BySelector) {
    repeat(ATTEMPTS) { attempt ->
        try {
            return find(selector).click()
        } catch (stale: StaleObjectException) {
            if (attempt == ATTEMPTS - 1) throw stale
        }
    }
}

private const val PACKAGE = BuildConfig.TARGET_PACKAGE
private const val FIELD = "android.widget.EditText"
private const val ATTEMPTS = 3
