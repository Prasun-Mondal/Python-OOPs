package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.data.SpendingRange
import com.example.ui.CategoryBreakdownItem
import com.example.ui.FinanceUiState
import com.example.ui.components.DeleteIconButton
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.FinanceCard
import com.example.ui.components.FinanceDropdownField
import com.example.ui.components.FinanceInputBox
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SectionHeading
import com.example.ui.theme.DonutPalette
import com.example.ui.theme.LocalFinanceColors
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

@Composable
fun ExpensesTab(
    state: FinanceUiState,
    onBudgetChange: (Double) -> Unit,
    onAddExpense: (amount: Double, category: String, note: String, date: String) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onExpenseDateChange: (String) -> Unit,
    onRangeChange: (SpendingRange) -> Unit
) {
    val fc = LocalFinanceColors.current
    val focusManager = LocalFocusManager.current

    var budgetText by remember {
        mutableStateOf(if (state.budget > 0.0) FinanceFormatters.formatEditableAmount(state.budget) else "")
    }
    var budgetFocused by remember { mutableStateOf(false) }

    LaunchedEffect(state.budget) {
        if (!budgetFocused) {
            budgetText = if (state.budget > 0.0) FinanceFormatters.formatEditableAmount(state.budget) else ""
        }
    }

    // 1. Summary Card
    FinanceCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Left after expenses
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = stringResource(
                        if (state.isOverIncome) R.string.over_income_by else R.string.left_after_expenses
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = fc.muted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (state.hasMonthIncome) {
                        FinanceFormatters.formatInr(abs(state.leftAfterExpenses))
                    } else {
                        "—"
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    color = if (state.isOverIncome) fc.danger else fc.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (state.hasMonthIncome && !state.isOverIncome) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = fc.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = when {
                            !state.hasMonthIncome -> stringResource(R.string.add_income_to_track)
                            state.isOverIncome -> stringResource(R.string.spending_exceeds_income)
                            else -> "(${state.savedPercent}% saved)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (state.isOverIncome) fc.danger else fc.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            VerticalDivider(
                modifier = Modifier.fillMaxHeight(),
                thickness = 1.dp,
                color = fc.line
            )

            // Today
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.label_today),
                    style = MaterialTheme.typography.labelMedium,
                    color = fc.muted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = FinanceFormatters.formatInr(state.todayExpenseTotal),
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 22.sp),
                        color = fc.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = stringResource(R.string.cd_today_calendar),
                        tint = fc.text,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 14.dp),
            thickness = 1.dp,
            color = fc.line
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Monthly budget inline input
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccountBalanceWallet,
                    contentDescription = stringResource(R.string.cd_monthly_budget),
                    tint = fc.muted,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_monthly_budget),
                        style = MaterialTheme.typography.labelMedium,
                        color = fc.muted,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (budgetText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.hint_set_budget),
                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 18.sp),
                                color = fc.muted
                            )
                        }
                        BasicTextField(
                            value = budgetText,
                            onValueChange = { raw ->
                                if (raw.isEmpty() || raw.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                    budgetText = raw
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 18.sp,
                                color = fc.text
                            ),
                            cursorBrush = SolidColor(fc.accent),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    onBudgetChange(budgetText.toDoubleOrNull() ?: 0.0)
                                    focusManager.clearFocus()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { focusState ->
                                    if (budgetFocused && !focusState.isFocused) {
                                        onBudgetChange(budgetText.toDoubleOrNull() ?: 0.0)
                                    }
                                    budgetFocused = focusState.isFocused
                                }
                                .testTag("monthly_budget_input")
                        )
                    }
                }
            }

            VerticalDivider(
                modifier = Modifier.fillMaxHeight(),
                thickness = 1.dp,
                color = fc.line
            )

            // Month total
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BarChart,
                    contentDescription = stringResource(R.string.cd_month_total),
                    tint = fc.muted,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_month_total),
                        style = MaterialTheme.typography.labelMedium,
                        color = fc.muted,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = FinanceFormatters.formatInr(state.monthExpenseTotal),
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 18.sp),
                        color = fc.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val animatedProgress by animateFloatAsState(
            targetValue = state.budgetProgress,
            animationSpec = tween(durationMillis = 350),
            label = "budgetBar"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(fc.line)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (state.isOverBudget) fc.danger else fc.accent)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = state.budgetNote,
            style = MaterialTheme.typography.bodyMedium,
            color = if (state.isOverBudget) fc.danger else fc.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }

    // 2. Add Expense Form Card
    var amountInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(FinanceConstants.EXPENSE_CATEGORIES.first()) }
    var noteInput by remember { mutableStateOf("") }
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
                leadingText = "₹",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("expense_amount_input")
            )
            FinanceDropdownField(
                selected = selectedCategory,
                options = FinanceConstants.EXPENSE_CATEGORIES,
                onSelected = { selectedCategory = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("expense_category_dropdown")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FinanceInputBox(
                value = noteInput,
                onValueChange = { noteInput = it },
                placeholder = stringResource(R.string.hint_note_optional),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = fc.muted,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("expense_note_input")
            )
            DatePickerFieldButton(
                dateYmd = state.expenseFormDate,
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .weight(1f)
                    .testTag("expense_date_field")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        PrimaryActionButton(
            text = stringResource(R.string.action_add_expense),
            onClick = {
                val parsed = amountInput.toDoubleOrNull()
                if (parsed != null && parsed > 0.0) {
                    onAddExpense(parsed, selectedCategory, noteInput, state.expenseFormDate)
                    amountInput = ""
                    noteInput = ""
                    focusManager.clearFocus()
                }
            },
            modifier = Modifier.testTag("add_expense_button")
        )
    }

    if (showDatePicker) {
        ClampedDatePickerDialog(
            initialYmd = state.expenseFormDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { picked ->
                onExpenseDateChange(picked)
                showDatePicker = false
            }
        )
    }

    // 3. Spending by Category Card
    val rangeLabels = mapOf(
        SpendingRange.TODAY to stringResource(R.string.range_today),
        SpendingRange.WEEK to stringResource(R.string.range_week),
        SpendingRange.MONTH to stringResource(R.string.range_month),
        SpendingRange.ALL to stringResource(R.string.range_all)
    )
    FinanceCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PieChart,
                    contentDescription = stringResource(R.string.cd_spending_chart),
                    tint = fc.muted,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.section_spending_by_category),
                    style = MaterialTheme.typography.titleSmall,
                    color = fc.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FinanceDropdownField(
                selected = rangeLabels[state.spendingRange] ?: "",
                options = SpendingRange.entries.map { rangeLabels[it] ?: "" },
                onSelected = { label ->
                    val chosen = rangeLabels.entries.firstOrNull { it.value == label }?.key
                    if (chosen != null) onRangeChange(chosen)
                },
                compact = true,
                modifier = Modifier.testTag("spending_range_dropdown")
            )
        }

        if (state.categoryBreakdown.isEmpty()) {
            EmptyPlaceholder(stringResource(R.string.empty_spending_period))
        } else {
            SpendingDonutSection(
                items = state.categoryBreakdown,
                total = state.categoryBreakdownTotal
            )
        }
    }

    // 4. Recent Expenses Card
    FinanceCard {
        SectionHeading(stringResource(R.string.section_recent))
        if (state.recentExpenses.isEmpty()) {
            EmptyPlaceholder(stringResource(R.string.empty_expenses))
        } else {
            state.recentExpenses.forEachIndexed { idx, expense ->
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
                            text = if (expense.note.isNotBlank()) {
                                "${expense.category} · ${expense.note}"
                            } else {
                                expense.category
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = fc.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = expense.date,
                            style = MaterialTheme.typography.bodySmall,
                            color = fc.muted
                        )
                    }
                    Text(
                        text = FinanceFormatters.formatInr(expense.amount),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = fc.text
                    )
                    DeleteIconButton(
                        onClick = { onDeleteExpense(expense.id) },
                        modifier = Modifier.testTag("delete_expense_${expense.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun SpendingDonutSection(
    items: List<CategoryBreakdownItem>,
    total: Double
) {
    val fc = LocalFinanceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(144.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(144.dp)) {
                val strokeWidth = 24.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                val arcSize = Size(diameter, diameter)
                var startAngle = -90f
                items.forEach { item ->
                    val sweep = if (total > 0.0) ((item.amount / total) * 360.0).toFloat() else 0f
                    drawArc(
                        color = DonutPalette[item.colorIndex % DonutPalette.size],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.label_total),
                    style = MaterialTheme.typography.labelSmall,
                    color = fc.muted
                )
                Text(
                    text = FinanceFormatters.formatInrWhole(total),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = fc.text,
                    maxLines = 1
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(DonutPalette[item.colorIndex % DonutPalette.size])
                        )
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.bodyMedium,
                            color = fc.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = FinanceFormatters.formatInr(item.amount),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = fc.text
                        )
                        Text(
                            text = "${item.percentage}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = fc.muted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DatePickerFieldButton(
    dateYmd: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fc = LocalFinanceColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(fc.field)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Schedule,
            contentDescription = null,
            tint = fc.muted,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = dateYmd,
            style = MaterialTheme.typography.bodyLarge,
            color = fc.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClampedDatePickerDialog(
    initialYmd: String,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val (y, m, d) = FinanceFormatters.parseYmd(initialYmd)
    val initialUtcMillis = remember(initialYmd) {
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d)
        }.timeInMillis
    }
    val maxUtcMillis = remember {
        val (my, mm, md) = FinanceFormatters.parseYmd(FinanceFormatters.maxDateYmd())
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(my, mm - 1, md, 23, 59, 59)
        }.timeInMillis
    }

    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialUtcMillis,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= maxUtcMillis
        }
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val chosen = pickerState.selectedDateMillis
                    if (chosen != null) {
                        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = chosen
                        }
                        onDateSelected(
                            FinanceFormatters.formatYmd(
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH) + 1,
                                cal.get(Calendar.DAY_OF_MONTH)
                            )
                        )
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(stringResource(R.string.action_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    ) {
        DatePicker(state = pickerState)
    }
}
