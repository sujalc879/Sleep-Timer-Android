package com.sujal.sleeptimer.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sujal.sleeptimer.core.designsystem.SegmentedSettingsCard
import com.sujal.sleeptimer.core.designsystem.SleepTimerIcon
import com.sujal.sleeptimer.core.designsystem.SleepTimerSymbol

/** [control] is a slider or button group below the row. It brings its own space, so the row keeps to its text. */
@Composable
internal fun SettingRow(
    title: String,
    icon: SleepTimerSymbol,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    titleColor: Color = LocalContentColor.current,
    control: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val click = if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier
    val stack = onClick != null && LocalDensity.current.fontScale >= LARGE_FONT
    val size = if (control == null) Modifier.heightIn(min = 72.dp) else Modifier
    Column(
        modifier.then(click).fillMaxWidth().then(size).padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            SleepTimerIcon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(title, color = titleColor, style = MaterialTheme.typography.bodyLarge)
                if (supporting != null) {
                    Text(
                        supporting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!stack) trailing()
        }
        if (stack) {
            Row(
                Modifier.padding(start = 40.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { trailing() }
        }
        control?.let { Box(Modifier.padding(start = 40.dp, top = 4.dp)) { it() } }
    }
}

@Composable
internal fun SettingValue(value: String) {
    Text(
        value,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
internal fun SettingSwitch(
    title: Int,
    supporting: Int,
    icon: SleepTimerSymbol,
    checked: Boolean,
    change: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    last: Boolean = false,
) {
    SegmentedSettingsCard(first, last, modifier.toggleable(checked, role = Role.Switch, onValueChange = change)) {
        SettingRow(stringResource(title), icon, supporting = stringResource(supporting), trailing = {
            Switch(checked, null)
        })
    }
}

@Composable
internal fun SettingLink(
    title: Int,
    icon: SleepTimerSymbol,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    last: Boolean = false,
    supporting: String? = null,
    value: String? = null,
    mark: SettingMark? = null,
    enabled: Boolean = true,
    titleColor: Color = LocalContentColor.current,
) {
    SegmentedSettingsCard(first, last, modifier) {
        SettingRow(
            stringResource(title),
            icon,
            supporting = supporting,
            onClick = onClick,
            enabled = enabled,
            titleColor = titleColor,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    value?.let { SettingValue(it) }
                    when (mark) {
                        SettingMark.DONE ->
                            SleepTimerIcon(SleepTimerSymbol.CHECK, null, tint = MaterialTheme.colorScheme.primary)

                        SettingMark.PICKER ->
                            SleepTimerIcon(
                                SleepTimerSymbol.CHEVRON,
                                null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                        null -> Unit
                    }
                }
            },
        )
    }
}

/** The icon after a value: the setup is finished, or a tap opens a list to choose from. */
internal enum class SettingMark { DONE, PICKER }

private const val DISABLED_ALPHA = 0.38f

private const val LARGE_FONT = 1.5f
