package com.example.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.FinanceUiState
import com.example.ui.components.FinanceCard
import com.example.ui.components.FinanceInputBox
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.SectionHeading
import com.example.ui.theme.LocalFinanceColors

@Composable
fun MoreTab(
    state: FinanceUiState,
    onExportBackup: () -> Unit,
    onPickRestoreFile: () -> Unit,
    onRestoreFromText: (String) -> Unit,
    onSetOrChangePin: () -> Unit,
    onRemovePin: () -> Unit
) {
    val fc = LocalFinanceColors.current
    val focusManager = LocalFocusManager.current
    var pasteText by remember { mutableStateOf("") }

    // 1. Backup & Restore Card
    FinanceCard(modifier = Modifier.padding(top = 12.dp)) {
        SectionHeading(stringResource(R.string.section_backup_restore))

        Text(
            text = stringResource(R.string.backup_description),
            style = MaterialTheme.typography.bodyMedium,
            color = fc.muted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = state.lastBackupLabel,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = fc.text
        )

        Spacer(modifier = Modifier.height(14.dp))

        PrimaryActionButton(
            text = stringResource(R.string.action_backup_download),
            onClick = onExportBackup,
            showPlus = false,
            modifier = Modifier.testTag("export_backup_button")
        )

        Spacer(modifier = Modifier.height(10.dp))

        SecondaryPillButton(
            text = stringResource(R.string.action_restore_file),
            onClick = onPickRestoreFile,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("restore_file_button")
        )

        Spacer(modifier = Modifier.height(10.dp))

        FinanceInputBox(
            value = pasteText,
            onValueChange = { pasteText = it },
            placeholder = stringResource(R.string.hint_paste_backup),
            singleLine = false,
            minHeight = 96,
            modifier = Modifier.testTag("restore_paste_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        SecondaryPillButton(
            text = stringResource(R.string.action_restore_paste),
            onClick = {
                onRestoreFromText(pasteText)
                if (pasteText.isNotBlank()) {
                    pasteText = ""
                    focusManager.clearFocus()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("restore_paste_button")
        )

        if (state.backupStatusMessage.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = state.backupStatusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = fc.accent,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_status_message")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.restore_note),
            style = MaterialTheme.typography.bodySmall,
            color = fc.muted
        )
    }

    // 2. Security Card
    FinanceCard {
        SectionHeading(stringResource(R.string.section_security))

        Text(
            text = stringResource(R.string.pin_description),
            style = MaterialTheme.typography.bodyMedium,
            color = fc.muted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                state.pinSavedToastActive -> stringResource(R.string.pin_status_saved)
                state.isPinEnabled -> stringResource(R.string.pin_status_on)
                else -> stringResource(R.string.pin_status_off)
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (state.pinSavedToastActive) fc.accent else fc.text,
            modifier = Modifier.testTag("pin_status_label")
        )

        Spacer(modifier = Modifier.height(14.dp))

        SecondaryPillButton(
            text = stringResource(
                if (state.isPinEnabled) R.string.action_change_pin else R.string.action_set_pin
            ),
            onClick = onSetOrChangePin,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("set_or_change_pin_button")
        )

        if (state.isPinEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            SecondaryPillButton(
                text = stringResource(R.string.action_remove_pin),
                onClick = onRemovePin,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remove_pin_button")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.pin_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = fc.muted
        )
    }
}
