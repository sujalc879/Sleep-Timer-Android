package com.sujal.sleeptimer.core.system

import kotlin.math.sqrt

/**
 * Recognizes three strong pushes in alternating directions within [WINDOW], at any sensor rate. A push counts once
 * however long it lasts, so slow, sleepy shakes work too. Uses sensor timestamps, never wall time.
 */
class ShakeDetector {
    private val gravity = FloatArray(AXES)
    private val push = FloatArray(AXES)
    private val pushTimes = ArrayDeque<Long>(PUSHES)
    private var lastSample: Long? = null
    private var quietUntil = Long.MIN_VALUE

    fun sample(timeMillis: Long, x: Float, y: Float, z: Float): Boolean {
        val elapsed = lastSample?.let { timeMillis - it }
        lastSample = timeMillis
        if (elapsed == null || elapsed !in 1..MAXIMUM_GAP) {
            restart(x, y, z)
            return false
        }
        // A time constant instead of a fixed factor: sensors may deliver faster than requested.
        val keep = GRAVITY_TIME / (GRAVITY_TIME + elapsed)
        val linearX = removeGravity(0, x, keep)
        val linearY = removeGravity(1, y, keep)
        val linearZ = removeGravity(2, z, keep)
        val strength = sqrt(linearX * linearX + linearY * linearY + linearZ * linearZ)
        return strength >= THRESHOLD && timeMillis >= quietUntil &&
            pushed(timeMillis, linearX / strength, linearY / strength, linearZ / strength)
    }

    /** The direction is a unit vector. Returns true for the push that completes a shake. */
    private fun pushed(time: Long, x: Float, y: Float, z: Float): Boolean {
        while (pushTimes.isNotEmpty() && time - pushTimes.first() > WINDOW) pushTimes.removeFirst()
        val samePush = pushTimes.isNotEmpty() &&
            (time - pushTimes.last() < MINIMUM_SPACING || x * push[0] + y * push[1] + z * push[2] > OPPOSITE)
        if (samePush) return false
        push[0] = x
        push[1] = y
        push[2] = z
        pushTimes.addLast(time)
        val shaken = pushTimes.size == PUSHES
        if (shaken) {
            pushTimes.clear()
            quietUntil = time + COOLDOWN
        }
        return shaken
    }

    private fun removeGravity(axis: Int, value: Float, keep: Float): Float {
        gravity[axis] = keep * gravity[axis] + (1 - keep) * value
        return value - gravity[axis]
    }

    private fun restart(x: Float, y: Float, z: Float) {
        gravity[0] = x
        gravity[1] = y
        gravity[2] = z
        pushTimes.clear()
    }

    private companion object {
        const val AXES = 3
        const val PUSHES = 3

        /** Peak acceleration without gravity, in m/s². Final tuning needs recordings from real phones (D086). */
        const val THRESHOLD = 11.5f

        /** Cosine between two pushes; anything above it points roughly the same way. */
        const val OPPOSITE = -0.35f
        const val GRAVITY_TIME = 200f
        const val MINIMUM_SPACING = 80L
        const val WINDOW = 1_200L
        const val COOLDOWN = 3_000L
        const val MAXIMUM_GAP = 500L
    }
}

fun shouldMonitorShake(enabled: Boolean, wakeUp: Boolean, interactive: Boolean, remaining: Long): Boolean =
    enabled && remaining > 0 && (wakeUp || interactive || remaining <= SHAKE_FINAL_WINDOW)

/**
 * How long a wake-up sensor may collect samples before it wakes the processor. A long run with the screen off does not
 * need an answer within milliseconds; the final minutes and a lit screen do.
 */
fun shakeBatchMillis(wakeUp: Boolean, interactive: Boolean, remaining: Long): Int =
    if (wakeUp && !interactive && remaining > SHAKE_FINAL_WINDOW) SHAKE_BATCH else 0

const val SHAKE_FINAL_WINDOW = 300_000L
private const val SHAKE_BATCH = 2_000
