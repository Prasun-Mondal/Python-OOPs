package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FinanceConstants
import com.example.data.FinanceFormatters
import com.example.data.local.AssetEntity
import com.example.ui.FinanceUiState
import com.example.ui.components.DeleteIconButton
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.FinanceCard
import com.example.ui.components.FinanceDropdownField
import com.example.ui.components.FinanceInputBox
import com.example.ui.components.KeyValueTrackerRow
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.SectionHeading
import com.example.ui.theme.LocalFinanceColors

@Composable
fun NetWorthTab(
    state: FinanceUiState,
    onAddAsset: (category: String, bank: String, owner: String, amount: Double, note: String) -> Unit,
    onUpdateAssetAmount: (id: Long, amount: Double) -> Unit,
    onDeleteAsset: (Long) -> Unit,
    onCopyPreviousMonth: () -> Unit
) {
    val fc = LocalFinanceColors.current
    val focusManager = LocalFocusManager.current

    // 1. Total Net Worth Card
    FinanceCard {
        Text(
            text = stringResource(R.string.label_total_net_worth),
            style = MaterialTheme.typography.labelMedium,
            color = fc.muted
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = FinanceFormatters.formatInr(state.netWorthTotal),
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 28.sp),
            color = fc.text
        )
        KeyValueTrackerRow(label = "Prasun", value = FinanceFormatters.formatInr(state.netWorthPrasun))
        KeyValueTrackerRow(label = "Bratati", value = FinanceFormatters.formatInr(state.netWorthBratati))

        if (state.copyablePreviousMonthLabel != null) {
            Spacer(modifier = Modifier.height(12.dp))
            SecondaryPillButton(
                text = "Copy holdings from ${state.copyablePreviousMonthLabel}",
                onClick = onCopyPreviousMonth,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("copy_previous_holdings_button")
            )
        }
    }

    // 2. Add Holding Form Card
    var selectedCategory by remember { mutableStateOf(FinanceConstants.ASSET_CATEGORIES.first()) }
    var selectedOwner by remember { mutableStateOf(FinanceConstants.OWNERS.first()) }
    val availableBanks = remember(selectedOwner) { FinanceConstants.banksForOwner(selectedOwner) }
    var selectedBank by remember { mutableStateOf(availableBanks.first()) }
    var amountInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    LaunchedEffect(availableBanks) {
        if (selectedBank !in availableBanks && availableBanks.isNotEmpty()) {
            selectedBank = availableBanks.first()
        }
    }

    val showBankSelector = selectedCategory in FinanceConstants.BANK_ASSET_CATEGORIES

    FinanceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FinanceDropdownField(
                selected = selectedCategory,
                options = FinanceConstants.ASSET_CATEGORIES,
                onSelected = { selectedCategory = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("asset_category_dropdown")
            )
            FinanceDropdownField(
                selected = selectedOwner,
                options = FinanceConstants.OWNERS,
                onSelected = { selectedOwner = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("asset_owner_dropdown")
            )
        }

        if (showBankSelector) {
            Spacer(modifier = Modifier.height(10.dp))
            FinanceDropdownField(
                selected = selectedBank,
                options = availableBanks,
                onSelected = { selectedBank = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("asset_bank_dropdown")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FinanceInputBox(
                value = amountInput,
                onValueChange = { raw ->
                    if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                        amountInput = raw
                    }
                },
                placeholder = stringResource(R.string.hint_current_value),
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("asset_amount_input")
            )
            FinanceInputBox(
                value = noteInput,
                onValueChange = { noteInput = it },
                placeholder = stringResource(R.string.hint_note_optional),
                modifier = Modifier
                    .weight(1f)
                    .testTag("asset_note_input")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        PrimaryActionButton(
            text = stringResource(R.string.action_add_net_worth),
            onClick = {
                val parsed = amountInput.toDoubleOrNull()
                if (parsed != null && parsed >= 0.0) {
                    onAddAsset(
                        selectedCategory,
                        if (showBankSelector) selectedBank else "",
                        selectedOwner,
                        parsed,
                        noteInput
                    )
                    amountInput = ""
                    noteInput = ""
                    focusManager.clearFocus()
                }
            },
            modifier = Modifier.testTag("add_asset_button")
        )
    }

    // 3. By Category Card
    FinanceCard {
        SectionHeading(stringResource(R.string.section_by_category))
        state.netWorthByCategory.forEach { (cat, value) ->
            KeyValueTrackerRow(label = cat, value = FinanceFormatters.formatInr(value))
        }
    }

    // 4. FD by Bank Card
    FinanceCard {
        SectionHeading(stringResource(R.string.section_fd_by_bank))
        if (state.fdByBank.isEmpty()) {
            EmptyPlaceholder(stringResource(R.string.empty_bank_entries))
        } else {
            state.fdByBank.forEach { item ->
                KeyValueTrackerRow(
                    label = item.bankName,
                    value = FinanceFormatters.formatInr(item.total),
                    subtitle = item.ownerSubtitle
                )
            }
        }
    }

    // 5. Savings Bank Account by Bank Card
    FinanceCard {
        SectionHeading(stringResource(R.string.section_sb_by_bank))
        if (state.sbByBank.isEmpty()) {
            EmptyPlaceholder(stringResource(R.string.empty_bank_entries))
        } else {
            state.sbByBank.forEach { item ->
                KeyValueTrackerRow(
                    label = item.bankName,
                    value = FinanceFormatters.formatInr(item.total),
                    subtitle = item.ownerSubtitle
                )
            }
        }
    }

    // 6. Editable Holdings Card
    FinanceCard {
        SectionHeading(stringResource(R.string.section_holdings))
        if (state.monthHoldings.isEmpty()) {
            EmptyPlaceholder(stringResource(R.string.empty_holdings))
        } else {
            state.monthHoldings.forEachIndexed { idx, holding ->
                if (idx > 0) {
                    HorizontalDivider(color = fc.line, thickness = 1.dp)
                }
                EditableHoldingRow(
                    holding = holding,
                    onUpdateAmount = { newAmt -> onUpdateAssetAmount(holding.id, newAmt) },
                    onDelete = { onDeleteAsset(holding.id) }
                )
            }
        }
    }

    // 7. Monthly Net Worth Tracker Card
    FinanceCard {
        SectionHeading(stringResource(R.string.section_monthly_nw_tracker))
        if (state.monthlyNetWorthTracker.isEmpty()) {
            EmptyPlaceholder(stringResource(R.string.empty_monthly_nw))
        } else {
            state.monthlyNetWorthTracker.forEach { item ->
                KeyValueTrackerRow(
                    label = item.label,
                    value = FinanceFormatters.formatInr(item.total),
                    subtitle = item.subtitle
                )
            }
        }
    }
}

@Composable
private fun EditableHoldingRow(
    holding: AssetEntity,
    onUpdateAmount: (Double) -> Unit,
    onDelete: () -> Unit
) {
    val fc = LocalFinanceColors.current
    val focusManager = LocalFocusManager.current
    var textValue by remember(holding.id) {
        mutableStateOf(FinanceFormatters.formatEditableAmount(holding.amount))
    }
    var focused by remember(holding.id) { mutableStateOf(false) }

    LaunchedEffect(holding.amount) {
        if (!focused) {
            textValue = FinanceFormatters.formatEditableAmount(holding.amount)
        }
    }

    fun commit() {
        val parsed = textValue.toDoubleOrNull()
        if (parsed != null && parsed >= 0.0) {
            if (parsed != holding.amount) onUpdateAmount(parsed)
        } else {
            textValue = FinanceFormatters.formatEditableAmount(holding.amount)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = if (holding.bank.isNotBlank()) "${holding.category} · ${holding.bank}" else holding.category,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = fc.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (holding.note.isNotBlank()) "${holding.owner} · ${holding.note}" else holding.owner,
                style = MaterialTheme.typography.bodySmall,
                color = fc.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .width(114.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(fc.field)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            BasicTextField(
                value = textValue,
                onValueChange = { raw ->
                    if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                        textValue = raw
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = fc.text,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End
                ),
                cursorBrush = SolidColor(fc.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        commit()
                        focusManager.clearFocus()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { fs ->
                        if (focused && !fs.isFocused) commit()
                        focused = fs.isFocused
                    }
                    .testTag("holding_amount_${holding.id}")
            )
        }

        DeleteIconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_holding_${holding.id}")
        )
    }
}
