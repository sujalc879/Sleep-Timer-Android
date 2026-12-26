package com.sujal.sleeptimer.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.sujal.sleeptimer.core.model.FadeStatus
import com.sujal.sleeptimer.core.model.StopMethod
import com.sujal.sleeptimer.core.model.StopResult
import com.sujal.sleeptimer.core.model.StopStatus
import com.sujal.sleeptimer.core.timer.TimerNotificationIds

@Composable
internal fun TestDialogs(
    testIntro: Boolean,
    onIntroDismiss: () -> Unit,
    onStartTest: () -> Unit,
    testResult: Boolean,
    onResultDismiss: () -> Unit,
    lastResult: StopResult?,
) {
    Box {
        if (testIntro) {
            AlertDialog(
                onDismissRequest = onIntroDismiss,
                title = { Text(stringResource(R.string.test_title)) },
                text = { Text(stringResource(R.string.test_intro)) },
                confirmButton = { TextButton(onClick = onStartTest) { Text(stringResource(R.string.test_start)) } },
                dismissButton = { TextButton(onClick = onIntroDismiss) { Text(stringResource(R.string.cancel)) } },
            )
        }
        if (testResult) {
            ClearResultNotification()
            AlertDialog(
                onDismissRequest = onResultDismiss,
                title = { Text(stringResource(testTitle(lastResult))) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        testDetails(lastResult).forEach { Text(stringResource(it)) }
                    }
                },
                confirmButton = { TextButton(onClick = onResultDismiss) { Text(stringResource(R.string.done)) } },
            )
        }
    }
}

/** The screen already says it, so the same result must not wait in the notification shade as well. */
@Composable
internal fun ClearResultNotification() {
    val context = LocalContext.current
    LaunchedEffect(context) { NotificationManagerCompat.from(context).cancel(TimerNotificationIds.RESULT) }
}

private fun testTitle(result: StopResult?): Int = when (result?.status) {
    StopStatus.STOPPED -> R.string.test_stopped
    StopStatus.NOTHING_PLAYING -> R.string.finished_quiet
    StopStatus.INTERRUPTED -> R.string.finished_interrupted
    else -> R.string.test_failed
}

private fun testDetails(result: StopResult?): List<Int> = when (result?.status) {
    StopStatus.STOPPED -> stoppedDetails(result)
    StopStatus.NOTHING_PLAYING -> listOf(R.string.test_intro)
    else -> listOf(R.string.test_fix)
}

/** One sentence each: how playback stopped, what the fade did, and what could not be checked. */
private fun stoppedDetails(result: StopResult): List<Int> = listOfNotNull(
    when (result.method) {
        StopMethod.MEDIA_SESSION -> R.string.test_method_session
        StopMethod.AUDIO_FOCUS -> R.string.test_method_focus
        StopMethod.MEDIA_KEY -> R.string.test_method_key
        StopMethod.NONE -> R.string.test_method_none
    },
    when (result.fade) {
        FadeStatus.COMPLETED -> R.string.test_fade_completed
        FadeStatus.INTERRUPTED -> R.string.test_fade_interrupted
        FadeStatus.UNAVAILABLE -> R.string.test_fade_unavailable
        FadeStatus.NOT_NEEDED, null -> null
    },
    R.string.test_local_only.takeIf { result.localOnly },
)
