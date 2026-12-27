package com.sujal.sleeptimer.feature.home

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sujal.sleeptimer.core.designsystem.DialPresentation
import com.sujal.sleeptimer.core.designsystem.SleepTimerAdjustButton
import com.sujal.sleeptimer.core.designsystem.SleepTimerConnectedChoices
import com.sujal.sleeptimer.core.designsystem.SleepTimerDial
import com.sujal.sleeptimer.core.designsystem.SleepTimerIcon
import com.sujal.sleeptimer.core.designsystem.SleepTimerPrimaryAction
import com.sujal.sleeptimer.core.designsystem.SleepTimerSymbol
import com.sujal.sleeptimer.core.designsystem.TimerChoice
import com.sujal.sleeptimer.core.model.StopResult
import com.sujal.sleeptimer.core.model.StopStatus
import com.sujal.sleeptimer.core.model.TimerLimits
import com.sujal.sleeptimer.core.model.TimerPhase
import java.util.Date

@Composable
internal fun HomeDial(
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    liveState: HomeBranchState? = null,
) {
    val current = liveState?.value ?: state
    SideEffect { liveState?.recordRendered(current) }
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { CountdownFormatter(locale) }
    val displaySeconds = countdownSeconds(current.displayMillis)
    val countdown = remember(formatter, displaySeconds) { formatter.format(current.displayMillis) }
    val end = stringResource(R.string.ends_at, DateFormat.getTimeFormat(context).format(Date(current.endWallMillis)))
    val endLabel = when (current.phase) {
        TimerPhase.STOPPING -> stringResource(if (current.cancelling) R.string.canceling_timer else R.string.stopping)
        TimerPhase.DEFERRED -> stringResource(R.string.deferred)
        else -> end
    }
    val spokenMinutes = (current.displayMillis / TimerLimits.MINUTE).toInt().coerceAtLeast(1)
    // TalkBack repeats a changed state of the focused dial, so the last minute must not count seconds.
    val spoken = if (current.running && current.displayMillis < TimerLimits.MINUTE) {
        stringResource(R.string.spoken_under_minute)
    } else {
        pluralStringResource(R.plurals.spoken_minutes, spokenMinutes, spokenMinutes)
    }
    val message = finishedMessage(current.finished)
    SleepTimerDial(
        DialPresentation(
            minutes = (current.durationMillis / TimerLimits.MINUTE).toInt(),
            countdown = countdown,
            endLabel = if (message == null) endLabel else "",
            spokenDuration = message ?: spoken,
            controlLabel = stringResource(
                if (current.running) R.string.remaining_control else R.string.duration_control,
            ),
            increaseLabel = stringResource(R.string.increase_minute),
            decreaseLabel = stringResource(R.string.decrease_minute),
            increaseFiveLabel = stringResource(R.string.increase_five_minutes),
            decreaseFiveLabel = stringResource(R.string.decrease_five_minutes),
            running = current.running, progress = current.progress, message = message,
        ),
        actions.onMinutesChange,
        actions.onSelectionFinished,
        modifier,
    )
}

@Composable
internal fun finishedMessage(result: StopResult?): String? = result?.let {
    stringResource(
        when (it.status) {
            StopStatus.STOPPED -> R.string.finished_stopped
            StopStatus.NOTHING_PLAYING -> R.string.finished_quiet
            StopStatus.INTERRUPTED -> R.string.finished_interrupted
            else -> R.string.finished_failed
        },
    )
}

/** Narrow phones and large text show the number alone. TalkBack always reads the full label. */
@Composable
internal fun presetChoices(): List<TimerChoice> = PRESET_MINUTES.map { minutes ->
    TimerChoice(
        stringResource(R.string.preset, minutes),
        minutes,
        shortLabel = stringResource(R.string.preset_short, minutes),
    )
}

@Composable
internal fun Presets(state: HomeUiState, actions: HomeActions) {
    SleepTimerConnectedChoices(
        presetChoices(),
        setOf((state.durationMillis / TimerLimits.MINUTE).toInt()),
        actions.onPreset,
        stringResource(R.string.more_presets),
    )
}

@Composable
internal fun RunningDetails(state: HomeUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (state.settings.shakeToExtend && state.shakeMonitoringActive) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SleepTimerIcon(
                        SleepTimerSymbol.VIBRATION,
                        null,
                        Modifier.size(24.dp),
                        MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        pluralStringResource(
                            R.plurals.shake_card,
                            (state.settings.extendMillis / TimerLimits.MINUTE).toInt(),
                            (
                                state.settings.extendMillis /
                                    TimerLimits.MINUTE
                                ).toInt(),
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        Pipeline(state)
    }
}

/** What happens at the end, in order. A chevron moves to the next line together with its step. */
@Composable
private fun Pipeline(state: HomeUiState) {
    val steps = buildList {
        val fade = state.settings.fadeMillis / TimerLimits.SECOND
        if (fade > 0) add(stringResource(R.string.pipeline_fade, fade))
        add(stringResource(R.string.pipeline_stop))
        if (state.settings.screenOff && state.screenLockAvailable) add(stringResource(R.string.pipeline_screen))
    }
    FlowRow(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        steps.forEachIndexed { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val color = MaterialTheme.colorScheme.onSurfaceVariant
                if (index > 0) SleepTimerIcon(SleepTimerSymbol.CHEVRON, null, Modifier.size(16.dp), color)
                Text(step, color = color, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
internal fun BottomActions(
    state: HomeUiState,
    actions: HomeActions,
    running: Boolean,
    modifier: Modifier = Modifier,
    liveState: State<HomeUiState>? = null,
) {
    val reduceEnabled by remember(liveState, state.remainingMillis) {
        derivedStateOf { (liveState?.value?.remainingMillis ?: state.remainingMillis) > REDUCE_MILLIS }
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val extension = (state.settings.extendMillis / TimerLimits.MINUTE).toInt()
        val amounts = listOf(REDUCE_MINUTES, extension).map { stringResource(R.string.preset, it) }
        if (running) {
            SleepTimerAdjustButton(
                SleepTimerSymbol.REMOVE,
                amounts.first(),
                stringResource(R.string.reduce, REDUCE_MINUTES),
                pluralStringResource(R.plurals.reduce_description, REDUCE_MINUTES, REDUCE_MINUTES),
                actions.onReduce,
                Modifier.weight(1f),
                enabled = reduceEnabled,
                rowLabels = amounts,
            )
        } else {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                LabeledAction(stringResource(R.string.custom), SleepTimerSymbol.CLOCK, actions.onCustom)
            }
        }
        SleepTimerPrimaryAction(
            running,
            stringResource(if (running) R.string.stop else R.string.start),
            if (running) actions.onStop else actions.onStart,
            modifier,
        )
        if (running) {
            SleepTimerAdjustButton(
                SleepTimerSymbol.ADD,
                amounts.last(),
                stringResource(R.string.extend, extension),
                pluralStringResource(R.plurals.extend_description, extension, extension),
                actions.onExtend,
                Modifier.weight(1f),
                rowLabels = amounts,
            )
        } else {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                LabeledAction(stringResource(R.string.nightly), SleepTimerSymbol.MOON, actions.onNightly)
            }
        }
    }
}

@Composable
private fun LabeledAction(label: String, symbol: SleepTimerSymbol, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilledTonalButton(onClick, Modifier.size(width = 72.dp, height = 56.dp), contentPadding = PaddingValues(0.dp)) {
            SleepTimerIcon(symbol, label, Modifier.size(24.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
