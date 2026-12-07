package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FinanceConstants
import com.example.data.FinanceFormatters
import com.example.ui.FinanceUiState
import com.example.ui.components.DeleteIconButton
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.FinanceCard
import com.example.ui.components.FinanceDropdownField
import com.example.ui.components.FinanceInputBox
import com.example.ui.components.KeyValueTrackerRow
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SectionHeading
import com.example.ui.theme.LocalFinanceColors

@Composable
fun IncomeTab(
    state: FinanceUiState,
    onAddIncome: (amount: Double, owner: String, note: String, date: String) -> Unit,
    onDeleteIncome: (Long) -> Unit,
    onIncomeDateChange: (String) -> Unit
) {
    val fc = LocalFinanceColors.current
    val focusManager = LocalFocusManager.current

    // 1. Income Stats Card (2x2)
    FinanceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StatCell(
                label = stringResource(R.string.label_income),
                value = FinanceFormatters.formatInr(state.monthIncomeTotal),
                modifier = Modifier.weight(1f)
            )
            StatCell(
                label = stringResource(R.string.label_balance_after_expenses),
                value = FinanceFormatters.formatInr(state.incomeBalance),
                valueColor = if (state.incomeBalance < 0) fc.danger else fc.text,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StatCell(
                label = "PRASUN",
                value = FinanceFormatters.formatInr(state.incomePrasun),
                smallValue = true,
                modifier = Modifier.weight(1f)
            )
            StatCell(
                label = "BRATATI",
                value = FinanceFormatters.formatInr(state.incomeBratati),
                smallValue = true,
                modifier = Modifier.weight(1f)
            )
        }
    }

    // 2. Add Income Card
    var amountInput by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf(FinanceConstants.OWNERS.first()) }
    var sourceInput by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    FinanceCard {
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
                placeholder = stringResource(R.string.hint_amount),
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("income_amount_input")
            )
            FinanceDropdownField(
                selected = owner,
                options = FinanceConstants.OWNERS,
                onSelected = { owner = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("income_owner_dropdown")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FinanceInputBox(
                value = sourceInput,
                onValueChange = { sourceInput = it },
                placeholder = stringResource(R.string.hint_source_optional),
                modifier = Modifier
                    .weight(1f)
                    .testTag("income_source_input")
            )
            DatePickerFieldButton(
                dateYmd = state.incomeFormDate,
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .weight(1f)
                    .testTag("income_date_field")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        PrimaryActionButton(
            text = stringResource(R.string.action_add_income),
            onClick = {
                val parsed = amountInput.toDoubleOrNull()
                if (parsed != null && parsed > 0.0) {
                    onAddIncome(parsed, owner, sourceInput, state.incomeFormDate)
                    amountInput = ""
                    sourceInput = ""
                    focusManager.clearFocus()
                }
            },
            modifier = Modifier.testTag("add_income_button")
        )
    }

    if (showDatePicker) {
        ClampedDatePickerDialog(
            initialYmd = state.incomeFormDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { picked ->
                onIncomeDateChange(picked)
                showDatePicker = false
            }
        )
    }

    // 3. Recent Income Card
    FinanceCard {
        SectionHeading(stringResource(R.string.section_recent_income))
        if (state.recentIncomes.isEmpty()) {
            EmptyPlaceholder(stringResource(R.string.empty_income))
        } else {
            state.recentIncomes.forEachIndexed { idx, inc ->
                if (idx > 0) {
                    HorizontalDivider(color = fc.line, thickness = 1.dp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = if (inc.note.isNotBlank()) "${inc.owner} · ${inc.note}" else inc.owner,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = fc.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = inc.date,
                            style = MaterialTheme.typography.bodySmall,
                            color = fc.muted
                        )
                    }
                    Text(
                        text = FinanceFormatters.formatInr(inc.amount),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = fc.text
                    )
                    DeleteIconButton(
                        onClick = { onDeleteIncome(inc.id) },
                        modifier = Modifier.testTag("delete_income_${inc.id}")
                    )
                }
            }
        }
    }

    // 4. Monthly Income Tracker Card
    FinanceCard {
        SectionHeading(stringResource(R.string.section_monthly_income_tracker))
        if (state.monthlyIncomeTracker.isEmpty()) {
            EmptyPlaceholder(stringResource(R.string.empty_monthly_income))
        } else {
            state.monthlyIncomeTracker.forEach { item ->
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
private fun StatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    smallValue: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color? = null
) {
    val fc = LocalFinanceColors.current
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fc.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = if (smallValue) 18.sp else 20.sp
            ),
            color = valueColor ?: fc.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
