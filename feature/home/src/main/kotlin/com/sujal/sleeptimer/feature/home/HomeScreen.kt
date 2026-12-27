package com.sujal.sleeptimer.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sujal.sleeptimer.core.designsystem.SleepTimerHomeTopAppBar
import com.sujal.sleeptimer.core.designsystem.SleepTimerIcon
import com.sujal.sleeptimer.core.designsystem.SleepTimerSymbol

@Composable
fun HomeScreen(
    state: HomeUiState,
    actions: HomeActions,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    posture: Posture = currentWindowAdaptiveInfoV2().windowPosture,
    liveState: State<HomeUiState>? = null,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { SleepTimerHomeTopAppBar(onSettingsClick, showSettings = !state.running) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!state.initialized) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val announcement = timerAnnouncement(state, liveState)
            val pane = Modifier.semantics { announcement?.let { paneTitle = it } }
            HomeContent(state, actions, posture, pane.fillMaxSize().padding(padding), liveState)
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    actions: HomeActions,
    posture: Posture,
    modifier: Modifier = Modifier,
    liveState: State<HomeUiState>? = null,
) {
    var windowPosition by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(modifier.onGloballyPositioned { windowPosition = it.positionInWindow() }) {
        val panes = posture.hingeList.firstNotNullOfOrNull {
            hingePanes(Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()), windowPosition, it)
        }
        val wide =
            maxWidth >= EXPANDED_WIDTH.dp ||
                (maxHeight < COMPACT_HEIGHT.dp && maxWidth >= 480.dp && !posture.isTabletop)
        val largeText = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
        val dialSize = dialSize(wide, largeText, maxWidth, maxHeight)
        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        SharedTransitionLayout(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = state,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
                label = "timer-state",
                contentKey = { it.running },
            ) { branch ->
                val running = branch.running
                val branchLive = remember(branch.runId, liveState) {
                    liveState?.let { HomeBranchState(branch, it) }
                }
                val dialModifier = Modifier.sharedBounds(
                    rememberSharedContentState("timer-dial"),
                    this,
                    boundsTransform = { _, _ -> spatial },
                    resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
                )
                val primaryModifier = Modifier.sharedBounds(
                    rememberSharedContentState("primary-action"),
                    this,
                    boundsTransform = { _, _ -> spatial },
                )
                val current = if (running == state.running) Modifier else Modifier.clearAndSetSemantics {}
                val content = current.fillMaxWidth().verticalScroll(rememberScrollState())
                    .bodyHeight(wide, largeText, maxHeight).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                if (panes == null) {
                    HomePanels(
                        branch,
                        actions,
                        running,
                        wide,
                        content,
                        Modifier.size(dialSize).then(dialModifier),
                        primaryModifier,
                        branchLive,
                        controlsInset(maxWidth),
                    )
                } else {
                    HingeHomePanels(branch, actions, running, panes, current, primaryModifier, dialModifier, branchLive)
                }
            }
        }
    }
}

/** The chip and the sheet it opens always agree on whether something needs fixing. */
@Composable
internal fun readinessLabel(state: HomeUiState): String = if (state.needsAttention) {
    pluralStringResource(R.plurals.needs_fix, state.criticalCount, state.criticalCount)
} else {
    stringResource(R.string.ready)
}

@Composable
internal fun StatusChips(state: HomeUiState, actions: HomeActions) {
    val border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = MaterialTheme.colorScheme.outline)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(
            onClick = actions.onReadiness,
            label = {
                Text(readinessLabel(state))
            },
            leadingIcon = {
                SleepTimerIcon(
                    if (state.needsAttention) SleepTimerSymbol.WARNING else SleepTimerSymbol.CHECK,
                    null,
                    Modifier.size(18.dp),
                    MaterialTheme.colorScheme.primary,
                )
            },
            border = border,
        )
        AssistChip(
            onClick = actions.onTest,
            label = { Text(stringResource(R.string.test)) },
            leadingIcon = {
                SleepTimerIcon(SleepTimerSymbol.TIMER, null, Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
            },
            border = border,
        )
    }
}

private const val COMPACT_HEIGHT = 480

@Composable
private fun HomePanels(
    state: HomeUiState,
    actions: HomeActions,
    running: Boolean,
    wide: Boolean,
    modifier: Modifier = Modifier,
    dialModifier: Modifier = Modifier,
    primaryModifier: Modifier = Modifier,
    liveState: HomeBranchState? = null,
    controlsInset: Dp = 0.dp,
) {
    if (wide) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            if (!running) StatusChips(state, actions)
            WidePanes(state, actions, running, Modifier.weight(1f), dialModifier, primaryModifier, liveState)
        }
    } else {
        // Three groups share the spare height and scroll only when a short window or large text needs it.
        Column(
            modifier,
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val controls = Modifier.padding(horizontal = controlsInset)
            if (running) Spacer(Modifier) else StatusChips(state, actions)
            Column(
                Modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HomeDial(state, actions, dialModifier, liveState)
                if (running) Box(controls) { RunningDetails(state) }
            }
            Column(controls, verticalArrangement = Arrangement.spacedBy(28.dp)) {
                if (!running) Presets(state, actions)
                BottomActions(state, actions, running, primaryModifier, liveState)
            }
        }
    }
}

/** The dial beside its controls, on one line. Both stay together in the middle of a tablet instead of spreading out. */
@Composable
private fun WidePanes(
    state: HomeUiState,
    actions: HomeActions,
    running: Boolean,
    modifier: Modifier = Modifier,
    dialModifier: Modifier = Modifier,
    primaryModifier: Modifier = Modifier,
    liveState: HomeBranchState? = null,
) {
    Row(
        modifier.widthIn(max = 960.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            HomeDial(
                state,
                actions,
                Modifier.size(minOf(306.dp, maxWidth, maxHeight)).then(dialModifier),
                liveState,
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            PaneControls(state, actions, running, primaryModifier = primaryModifier, liveState = liveState)
        }
    }
}

/** The controls of a wide or folded window, close enough together for one thumb. */
@Composable
internal fun PaneControls(
    state: HomeUiState,
    actions: HomeActions,
    running: Boolean,
    modifier: Modifier = Modifier,
    primaryModifier: Modifier = Modifier,
    liveState: HomeBranchState? = null,
) {
    Column(modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (running) RunningDetails(state) else Presets(state, actions)
        BottomActions(state, actions, running, primaryModifier, liveState)
    }
}

private const val EXPANDED_WIDTH = 600
private const val COMFORTABLE_WIDTH = 360

/** The design insets the controls 8 dp further than the title. Narrow phones need that room for labels. */
private fun controlsInset(width: Dp): Dp = if (width >= COMFORTABLE_WIDTH.dp) 8.dp else 0.dp

private const val LARGE_FONT_SCALE = 1.5f

/** Two panes fill the window. One column may grow past it and scroll. */
private fun Modifier.bodyHeight(wide: Boolean, largeText: Boolean, height: Dp): Modifier = when {
    !wide -> heightIn(min = height)
    largeText -> height(maxOf(height, 600.dp))
    else -> height(height)
}

private const val DIAL_WIDTH_FRACTION = 0.75f
private const val DIAL_HEIGHT_FRACTION = 0.42f

private fun dialSize(wide: Boolean, largeText: Boolean, width: Dp, height: Dp): Dp = when {
    wide -> minOf(306.dp, (width - 56.dp) / 2)

    // Very large text needs the full width inside the ring, and the screen scrolls then anyway.
    largeText -> minOf(width - 32.dp, 320.dp)

    // Shrinks with the height left by the system bars, so Start stays visible on small phones (AGENTS.md section 7).
    else -> minOf(width * DIAL_WIDTH_FRACTION, height * DIAL_HEIGHT_FRACTION, 320.dp).coerceAtLeast(200.dp)
}
