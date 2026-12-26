package com.sujal.sleeptimer.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sujal.sleeptimer.core.designsystem.SegmentedSettingsCard
import com.sujal.sleeptimer.core.designsystem.SleepTimerSymbol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Google Play requires the privacy policy inside the app; the licenses require their notices with it (D082). */
internal fun LazyListScope.aboutSettings(state: SettingsUiState, actions: SettingsActions) {
    item { SectionTitle(R.string.about) }
    item {
        SettingLink(
            R.string.privacy,
            SleepTimerSymbol.SHIELD,
            actions.privacy,
            first = true,
            supporting = stringResource(R.string.privacy_support),
        )
    }
    item {
        SettingLink(
            R.string.source,
            SleepTimerSymbol.CODE,
            actions.source,
            supporting = stringResource(R.string.source_support),
        )
    }
    item { SettingLink(R.string.licenses, SleepTimerSymbol.DOCUMENT, actions.licenses) }
    item {
        SegmentedSettingsCard(first = false, last = true, Modifier.semantics(mergeDescendants = true) {}) {
            SettingRow(stringResource(R.string.version), SleepTimerSymbol.MOON, trailing = {
                Text(
                    state.version,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            })
        }
    }
}

@Composable
internal fun SettingsDocument(title: String, paragraphs: List<String>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                paragraphs.forEach { Text(it) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_done)) } },
    )
}

@Composable
internal fun licenseParagraphs(): List<String> {
    val resources = LocalResources.current
    return produceState(emptyList<String>(), resources) {
        value = withContext(Dispatchers.IO) {
            // One paragraph per line, so each wraps to the dialog's width.
            resources.openRawResource(R.raw.open_source_licenses).bufferedReader().use { it.readLines() }
        }
    }.value
}
