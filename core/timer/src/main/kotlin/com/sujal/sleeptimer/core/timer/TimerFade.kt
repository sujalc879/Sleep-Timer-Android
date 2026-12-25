package com.sujal.sleeptimer.core.timer

import com.sujal.sleeptimer.core.model.AppSettings
import com.sujal.sleeptimer.core.model.EffectToken
import com.sujal.sleeptimer.core.model.FadeStatus
import kotlinx.coroutines.CancellationException

/** Returns how the fade ended, or null when the user turned it off. */
@Suppress("TooGenericExceptionCaught") // A rejected fade must still reach the deadline stop.
internal suspend fun EngineRuntime.fadeBeforeStop(
    runId: String,
    activeSettings: AppSettings,
    currentToken: EffectToken,
): FadeStatus? = try {
    if (activeSettings.fadeMillis > 0) {
        playback.fade(currentRun(runId), activeSettings, currentToken) { record(runId, currentToken, it) }.status
    } else {
        null
    }
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    diagnostics.record("fade skipped safely: ${error.javaClass.simpleName}")
    FadeStatus.UNAVAILABLE
}
