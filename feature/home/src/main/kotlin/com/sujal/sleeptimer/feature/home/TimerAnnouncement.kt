package com.sujal.sleeptimer.feature.home

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.sujal.sleeptimer.core.model.TimerLimits
import com.sujal.sleeptimer.core.model.TimerPhase
import java.util.Date

/**
 * The pane title that TalkBack announces once for a start, an extension, the last minute and the end. It depends on
 * those events only, so the ticking countdown stays silent.
 */
@Composable
internal fun timerAnnouncement(state: HomeUiState, liveState: State<HomeUiState>?): String? {
    val lastMinute by remember(state, liveState) {
        derivedStateOf { (liveState?.value ?: state).remainingMillis <= TimerLimits.MINUTE }
    }
    val finished by remember(state, liveState) { derivedStateOf { (liveState?.value ?: state).finished } }
    val context = LocalContext.current
    // The deadline identifies a start or an extension. Its wall time is read once, not on every tick.
    val end = remember(state.runId, state.endElapsedMillis, context) {
        DateFormat.getTimeFormat(context).format(Date((liveState?.value ?: state).endWallMillis))
    }
    return when {
        !state.running -> finishedMessage(finished)
        state.phase == TimerPhase.STOPPING && state.cancelling -> stringResource(R.string.canceling_timer)
        state.phase == TimerPhase.STOPPING -> stringResource(R.string.stopping)
        state.phase == TimerPhase.DEFERRED -> stringResource(R.string.deferred)
        lastMinute -> stringResource(R.string.spoken_under_minute)
        else -> stringResource(R.string.announce_running, end)
    }
}
