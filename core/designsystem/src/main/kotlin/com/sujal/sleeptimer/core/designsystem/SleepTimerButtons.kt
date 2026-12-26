package com.sujal.sleeptimer.core.designsystem

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Connected buttons of equal width. The label size follows [height], as in the Material button sizes. TalkBack reads
 * them as radio buttons, or as checkboxes when [several] can be on.
 */
@Composable
fun SleepTimerConnectedChoices(
    choices: List<TimerChoice>,
    selected: Set<Int>,
    onSelect: (Int) -> Unit,
    moreDescription: String,
    modifier: Modifier = Modifier,
    spacing: Dp = ButtonGroupDefaults.ConnectedSpaceBetween,
    height: Dp = 56.dp,
    several: Boolean = false,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val style = ButtonDefaults.textStyleFor(height)
        val room = (maxWidth - spacing * (choices.size - 1)) / choices.size - CHOICE_PADDING * 2
        val fits = choices.all { fitsOneLine(it.label, style, room) }
        val shown = if (fits) choices else choices.map { it.copy(label = it.shortLabel) }
        val role = if (several) Role.Checkbox else Role.RadioButton
        ConnectedChoices(shown, selected, onSelect, moreDescription, spacing, height, style, role)
    }
}

@Composable
private fun fitsOneLine(text: String, style: TextStyle, room: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    return measurer.measure(text, style, softWrap = false).size.width <= with(LocalDensity.current) { room.toPx() }
}

@Composable
private fun ConnectedChoices(
    choices: List<TimerChoice>,
    selected: Set<Int>,
    onSelect: (Int) -> Unit,
    moreDescription: String,
    spacing: Dp,
    height: Dp,
    textStyle: TextStyle,
    role: Role,
) {
    ButtonGroup(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        overflowIndicator = { menu ->
            IconButton(onClick = menu::show, modifier = Modifier.size(48.dp)) {
                SleepTimerIcon(SleepTimerSymbol.MORE, moreDescription)
            }
        },
    ) {
        choices.forEachIndexed { index, choice ->
            customItem(
                buttonGroupContent = {
                    val interactions = remember { MutableInteractionSource() }
                    val shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        choices.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    FilledTonalToggleButton(
                        checked = choice.value in selected,
                        onCheckedChange = { onSelect(choice.value) },
                        modifier = Modifier.weight(1f).animateWidth(interactions).heightIn(min = height)
                            .semantics {
                                contentDescription = choice.description
                                this.role = role
                            },
                        shapes = shapes,
                        interactionSource = interactions,
                        contentPadding = PaddingValues(horizontal = CHOICE_PADDING, vertical = 8.dp),
                        colors = FilledTonalToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) { Text(choice.label, textAlign = TextAlign.Center, style = textStyle) }
                },
                menuContent = { menu ->
                    DropdownMenuItem(text = { Text(choice.label) }, onClick = {
                        onSelect(choice.value)
                        menu.dismiss()
                    })
                },
            )
        }
    }
}

private val CHOICE_PADDING = 8.dp

/**
 * A wide pill with a sign and an amount. [signedLabel] replaces both where they don't fit side by side. Pills of one
 * row get the same [rowLabels], so that all of them show an icon, or none does.
 */
@Composable
fun SleepTimerAdjustButton(
    symbol: SleepTimerSymbol,
    label: String,
    signedLabel: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    rowLabels: List<String> = listOf(label),
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp).semantics { contentDescription = description },
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        BoxWithConstraints(Modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            val style = MaterialTheme.typography.titleMedium
            if (rowLabels.all { fitsOneLine(it, style, maxWidth - ADJUST_ICON - ADJUST_GAP) }) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ADJUST_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SleepTimerIcon(symbol, null, Modifier.size(ADJUST_ICON))
                    Text(label, style = style, maxLines = 1)
                }
            } else {
                Text(signedLabel, textAlign = TextAlign.Center)
            }
        }
    }
}

private val ADJUST_ICON = 24.dp
private val ADJUST_GAP = 8.dp

@Composable
fun SleepTimerPrimaryAction(
    running: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.size(96.dp),
        enabled = enabled,
        shapes = ButtonDefaults.shapes(shape = RoundedCornerShape(28.dp), pressedShape = RoundedCornerShape(40.dp)),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        contentPadding = PaddingValues(0.dp),
    ) {
        SleepTimerIcon(if (running) SleepTimerSymbol.STOP else SleepTimerSymbol.PLAY, label, Modifier.size(40.dp))
    }
}
