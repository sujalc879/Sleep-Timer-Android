package com.sujal.sleeptimer.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sujal.sleeptimer.core.designsystem.SegmentedSettingsCard
import com.sujal.sleeptimer.core.designsystem.SleepTimerIcon
import com.sujal.sleeptimer.core.designsystem.SleepTimerSymbol
import com.sujal.sleeptimer.core.model.StopStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadinessSheet(state: HomeUiState, onDismiss: () -> Unit, onFix: (ReadinessFix) -> Unit) {
    if (state.interrupted) ClearResultNotification()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                readinessLabel(state),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 14.dp).semantics { heading() },
            )
            val checks = readinessChecks(state)
            checks.forEachIndexed { index, check ->
                SegmentedSettingsCard(first = index == 0, last = index == checks.lastIndex) {
                    ReadinessRow(check) { onFix(check.fix) }
                }
            }
        }
    }
}

private enum class Readiness { GOOD, OPTIONAL, CRITICAL }

private class ReadinessCheck(
    val fix: ReadinessFix,
    val symbol: SleepTimerSymbol,
    val title: Int,
    val status: Int,
    val readiness: Readiness,
)

/** What the chip counts comes first, then the regular checks in a stable order. */
private fun readinessChecks(state: HomeUiState): List<ReadinessCheck> = listOfNotNull(
    critical(ReadinessFix.BATTERY, R.string.timer_interrupted, R.string.timer_interrupted_help)
        .takeIf { state.interrupted },
    critical(ReadinessFix.RUNTIME, R.string.runtime_attention, R.string.runtime_attention_help)
        .takeIf { state.degradedReason != null && state.exactAlarmsAllowed },
    critical(ReadinessFix.ADMIN, R.string.admin_revoked, R.string.admin_revoked_help)
        .takeIf { state.settings.screenOffAdminRevoked },
    ReadinessCheck(
        ReadinessFix.EXACT,
        SleepTimerSymbol.CLOCK,
        R.string.exact_alarms,
        if (state.exactAlarmsAllowed) R.string.allowed else R.string.exact_alarms_off,
        if (state.exactAlarmsAllowed) Readiness.GOOD else Readiness.CRITICAL,
    ),
    optional(
        ReadinessFix.NOTIFICATIONS,
        SleepTimerSymbol.NOTIFICATIONS,
        R.string.notifications,
        state.notificationsAllowed,
        R.string.on to R.string.notifications_off,
    ),
    optional(
        ReadinessFix.BATTERY,
        SleepTimerSymbol.BATTERY,
        R.string.battery,
        state.batteryUnrestricted,
        R.string.unrestricted to R.string.battery_optimized,
    ),
    optional(
        ReadinessFix.SESSIONS,
        SleepTimerSymbol.SHIELD,
        R.string.notification_access,
        state.notificationAccess,
        R.string.on to R.string.notification_access_off,
    ),
    lastTest(state.lastTest?.status),
)

private fun critical(fix: ReadinessFix, title: Int, help: Int) =
    ReadinessCheck(fix, SleepTimerSymbol.WARNING, title, help, Readiness.CRITICAL)

private fun optional(fix: ReadinessFix, symbol: SleepTimerSymbol, title: Int, good: Boolean, status: Pair<Int, Int>) =
    ReadinessCheck(
        fix,
        symbol,
        title,
        if (good) status.first else status.second,
        if (good) Readiness.GOOD else Readiness.OPTIONAL,
    )

private fun lastTest(status: StopStatus?) = ReadinessCheck(
    ReadinessFix.TEST,
    SleepTimerSymbol.TIMER,
    R.string.last_test,
    when (status) {
        null -> R.string.test_not_run
        StopStatus.STOPPED -> R.string.test_stopped
        StopStatus.NOTHING_PLAYING -> R.string.finished_quiet
        else -> R.string.test_failed
    },
    if (status == StopStatus.STOPPED) Readiness.GOOD else Readiness.OPTIONAL,
)

@Composable
private fun ReadinessRow(check: ReadinessCheck, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        leadingContent = { SleepTimerIcon(check.symbol, null) },
        trailingContent = when (check.readiness) {
            Readiness.GOOD -> {
                { SleepTimerIcon(SleepTimerSymbol.CHECK, null, tint = MaterialTheme.colorScheme.primary) }
            }

            Readiness.CRITICAL -> {
                { SleepTimerIcon(SleepTimerSymbol.WARNING, null, tint = MaterialTheme.colorScheme.error) }
            }

            Readiness.OPTIONAL -> null
        },
        supportingContent = { Text(stringResource(check.status)) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) { Text(stringResource(check.title)) }
}
