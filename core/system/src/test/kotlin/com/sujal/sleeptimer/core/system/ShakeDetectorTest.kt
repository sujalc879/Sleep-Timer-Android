package com.sujal.sleeptimer.core.system

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import org.junit.Test

class ShakeDetectorTest {
    @Test fun syntheticAlternatingPeaksTriggerOnceAndRespectCooldown() {
        val detector = ShakeDetector()
        assertThat(detector.sample(0, 0f, 0f, GRAVITY)).isFalse()
        val shakes = (100L..3_500L step 100).filter { time ->
            detector.sample(time, if (time % 200 == 0L) -25f else 25f, 0f, GRAVITY)
        }
        // The third push completes a shake. Nothing counts for the next three seconds, then three new pushes do.
        assertThat(shakes).containsExactly(300L, 3_500L).inOrder()
    }

    @Test fun syntheticBedRollGravityAndUnidirectionalMovementDoNotTrigger() {
        val detector = ShakeDetector()
        for (time in 0L..10_000L step 20) {
            val x = kotlin.math.sin(time / 1_000.0).toFloat() * 3f
            assertThat(detector.sample(time, x, 0f, GRAVITY)).isFalse()
        }
        assertThat(detector.sample(10_100, 25f, 0f, GRAVITY)).isFalse()
        assertThat(detector.sample(10_200, 28f, 0f, GRAVITY)).isFalse()
        assertThat(detector.sample(10_300, 31f, 0f, GRAVITY)).isFalse()
    }

    @Test fun oldOrSparsePeaksCannotAccumulate() {
        val detector = ShakeDetector()
        detector.sample(0, 0f, 0f, GRAVITY)
        assertThat(detector.sample(100, 25f, 0f, GRAVITY)).isFalse()
        assertThat(detector.sample(200, -25f, 0f, GRAVITY)).isFalse()
        assertThat(detector.sample(1_500, 25f, 0f, GRAVITY)).isFalse()
        assertThat(detector.sample(1_400, -25f, 0f, GRAVITY)).isFalse()
    }

    @Test fun slowStrongAndGentleShakesAreRecognizedAtEverySensorSpeed() {
        for (periodMillis in listOf(5L, 10L, 20L)) {
            for (hertz in listOf(2f, 2.5f, 3f, 4f, 5f, 6f, 7f)) {
                for (strength in listOf(13f, 20f, 25f, 40f)) {
                    val shakes = detections(periodMillis, 2_500) { seconds ->
                        val swing = if (seconds < 0.5f) 0f else strength * sin(TURN * hertz * (seconds - 0.5f))
                        // Along a tilted axis, as a hand would.
                        floatArrayOf(0.8f * swing, 0.5f * swing, GRAVITY + 0.33f * swing)
                    }
                    assertWithMessage("$hertz Hz, $strength m/s², every $periodMillis ms").that(shakes).isEqualTo(1)
                }
            }
        }
    }

    @Test fun rollingOverOnABouncyMattressIsNotAShake() {
        for (degrees in listOf(45f, 90f, 180f)) {
            for (rollSeconds in listOf(0.35f, 0.5f, 0.8f, 1.5f)) {
                for (bounce in listOf(3f, 6f, 8f)) {
                    val shakes = detections(20, 4_000) { seconds ->
                        val turned = ((seconds - 0.5f) / rollSeconds).coerceIn(0f, 1f)
                        val angle = Math.toRadians(degrees.toDouble()).toFloat() * (turned - sin(TURN * turned) / TURN)
                        val after = (seconds - 0.5f - rollSeconds).coerceAtLeast(0f)
                        val swing = bounce * exp(-2.5f * after) * sin(TURN * 3 * after)
                        floatArrayOf(GRAVITY * sin(angle), 0.2f * swing, GRAVITY * cos(angle) + swing)
                    }
                    assertWithMessage("$degrees° in $rollSeconds s, $bounce m/s² bounce").that(shakes).isEqualTo(0)
                }
            }
        }
    }

    @Test fun puttingThePhoneDownIsNotAShake() {
        for (contact in listOf(15f, 30f, 60f)) {
            val shakes = detections(20, 2_000) { seconds ->
                val hits = listOf(0.5f to contact, 0.62f to 0.4f * contact).sumOf { (at, peak) ->
                    val since = seconds - at
                    if (since < 0) 0.0 else (peak * exp(-60 * since) * cos(TURN * 35 * since)).toDouble()
                }
                floatArrayOf(0f, 0f, GRAVITY + hits.toFloat())
            }
            assertWithMessage("$contact m/s² contact").that(shakes).isEqualTo(0)
        }
    }

    private fun detections(periodMillis: Long, durationMillis: Long, motion: (Float) -> FloatArray): Int {
        val detector = ShakeDetector()
        return (0..durationMillis step periodMillis).count { time ->
            val (x, y, z) = motion(time / 1_000f)
            detector.sample(time, x, y, z)
        }
    }

    @Test fun longRunsBatchAWakeUpSensorOnlyWhileTheScreenIsOff() {
        assertThat(shakeBatchMillis(wakeUp = true, interactive = false, SHAKE_FINAL_WINDOW + 1)).isGreaterThan(0)
        assertThat(shakeBatchMillis(wakeUp = true, interactive = false, SHAKE_FINAL_WINDOW)).isEqualTo(0)
        assertThat(shakeBatchMillis(wakeUp = true, interactive = true, SHAKE_FINAL_WINDOW + 1)).isEqualTo(0)
        assertThat(shakeBatchMillis(wakeUp = false, interactive = false, SHAKE_FINAL_WINDOW + 1)).isEqualTo(0)
    }

    @Test fun ordinarySensorNeedsInteractiveScreenOrFinalWindow() {
        assertThat(shouldMonitorShake(true, false, false, SHAKE_FINAL_WINDOW + 1)).isFalse()
        assertThat(shouldMonitorShake(true, false, false, SHAKE_FINAL_WINDOW)).isTrue()
        assertThat(shouldMonitorShake(true, false, true, SHAKE_FINAL_WINDOW + 1)).isTrue()
        assertThat(shouldMonitorShake(true, true, false, SHAKE_FINAL_WINDOW + 1)).isTrue()
        assertThat(shouldMonitorShake(false, true, true, SHAKE_FINAL_WINDOW)).isFalse()
        assertThat(shouldMonitorShake(true, true, true, 0)).isFalse()
    }

    private companion object {
        const val GRAVITY = 9.81f
        const val TURN = (2 * Math.PI).toFloat()
    }
}
