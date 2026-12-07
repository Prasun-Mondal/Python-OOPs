package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppTab
import com.example.data.FinanceConstants
import com.example.data.FinanceFormatters
import com.example.data.FinanceRepository
import com.example.data.SpendingRange
import com.example.data.local.AppPreferences
import com.example.data.local.AssetEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FinanceDatabase
import com.example.data.local.IncomeEntity
import com.example.data.local.PinCrypto
import com.example.data.local.PreferencesManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class CategoryBreakdownItem(
    val category: String,
    val amount: Double,
    val percentage: Int,
    val colorIndex: Int
)

data class BankBreakdownItem(
    val bankName: String,
    val total: Double,
    val ownerSubtitle: String
)

data class MonthlyIncomeItem(
    val monthKey: String,
    val label: String,
    val total: Double,
    val subtitle: String
)

data class MonthlyNetWorthItem(
    val monthKey: String,
    val label: String,
    val total: Double,
    val subtitle: String
)

enum class PinFlowMode {
    NONE,
    SPLASH_ONLY,
    UNLOCK,
    SET_NEW,
    SET_CONFIRM,
    CHANGE_VERIFY_CURRENT,
    CHANGE_NEW,
    CHANGE_CONFIRM,
    REMOVE_VERIFY_CURRENT
}

data class PinOverlayState(
    val visible: Boolean = true,
    val closing: Boolean = false,
    val mode: PinFlowMode = PinFlowMode.SPLASH_ONLY,
    val subtitle: String = "A calm place for your money.",
    val errorMessage: String = "",
    val enteredDigits: String = "",
    val cancelable: Boolean = false,
    val shakeCounter: Int = 0,
    val lockoutSecondsRemaining: Int = 0
)

data class FinanceUiState(
    val selectedTab: AppTab = AppTab.EXPENSES,
    val selectedMonth: String = FinanceFormatters.currentMonthYm(),
    val selectedMonthLabel: String = FinanceFormatters.longMonthLabel(FinanceFormatters.currentMonthYm()),
    val spendingRange: SpendingRange = SpendingRange.MONTH,

    // Expenses tab
    val budget: Double = 0.0,
    val todayExpenseTotal: Double = 0.0,
    val monthExpenseTotal: Double = 0.0,
    val monthIncomeTotal: Double = 0.0,
    val leftAfterExpenses: Double = 0.0,
    val hasMonthIncome: Boolean = false,
    val isOverIncome: Boolean = false,
    val savedPercent: Int = 0,
    val budgetProgress: Float = 0f,
    val isOverBudget: Boolean = false,
    val budgetNote: String = "Set a budget to track progress",
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val categoryBreakdownTotal: Double = 0.0,
    val recentExpenses: List<ExpenseEntity> = emptyList(),

    // Income tab
    val incomeBalance: Double = 0.0,
    val incomePrasun: Double = 0.0,
    val incomeBratati: Double = 0.0,
    val recentIncomes: List<IncomeEntity> = emptyList(),
    val monthlyIncomeTracker: List<MonthlyIncomeItem> = emptyList(),

    // Net worth tab
    val netWorthTotal: Double = 0.0,
    val netWorthPrasun: Double = 0.0,
    val netWorthBratati: Double = 0.0,
    val copyablePreviousMonth: String? = null,
    val copyablePreviousMonthLabel: String? = null,
    val netWorthByCategory: List<Pair<String, Double>> = emptyList(),
    val fdByBank: List<BankBreakdownItem> = emptyList(),
    val sbByBank: List<BankBreakdownItem> = emptyList(),
    val monthHoldings: List<AssetEntity> = emptyList(),
    val monthlyNetWorthTracker: List<MonthlyNetWorthItem> = emptyList(),

    // Backup & security
    val isBackupDue: Boolean = false,
    val backupDueMessage: String = "",
    val lastBackupLabel: String = "No backup yet",
    val backupStatusMessage: String = "",
    val isPinEnabled: Boolean = false,
    val pinSavedToastActive: Boolean = false,

    // Form date sync defaults
    val expenseFormDate: String = FinanceFormatters.todayYmd(),
    val incomeFormDate: String = FinanceFormatters.todayYmd()
)

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = FinanceRepository(
        dao = FinanceDatabase.getInstance(application).financeDao(),
        preferencesManager = PreferencesManager(application)
    )

    private val _selectedTab = MutableStateFlow(AppTab.EXPENSES)
    private val _selectedMonth = MutableStateFlow(FinanceFormatters.currentMonthYm())
    private val _spendingRange = MutableStateFlow(SpendingRange.MONTH)
    private val _backupStatusMessage = MutableStateFlow("")
    private val _pinSavedBanner = MutableStateFlow(false)
    private val _expenseFormDate = MutableStateFlow(FinanceFormatters.todayYmd())
    private val _incomeFormDate = MutableStateFlow(FinanceFormatters.todayYmd())
    private val _ticker = MutableStateFlow(System.currentTimeMillis())

    private val _pinState = MutableStateFlow(PinOverlayState())
    val pinState: StateFlow<PinOverlayState> = _pinState.asStateFlow()

    private var pendingNewPin: String = ""
    private var failedAttempts: Int = 0
    private var lockoutJob: Job? = null
    private var splashJob: Job? = null
    private var lastBackgroundedAt: Long = 0L

    private data class CoreInputs(
        val expenses: List<ExpenseEntity>,
        val incomes: List<IncomeEntity>,
        val assets: List<AssetEntity>,
        val prefs: AppPreferences
    )

    private data class UiControls(
        val tab: AppTab,
        val month: String,
        val range: SpendingRange,
        val backupMessage: String,
        val pinSavedBanner: Boolean
    )

    private data class FormDatesAndTime(
        val expenseDate: String,
        val incomeDate: String,
        val nowMs: Long
    )

    val uiState: StateFlow<FinanceUiState> = combine(
        combine(
            repository.expensesFlow,
            repository.incomesFlow,
            repository.assetsFlow,
            repository.preferencesFlow
        ) { expenses, incomes, assets, prefs ->
            CoreInputs(expenses, incomes, assets, prefs)
        },
        combine(
            _selectedTab,
            _selectedMonth,
            _spendingRange,
            _backupStatusMessage,
            _pinSavedBanner
        ) { tab, month, range, msg, pinSaved ->
            UiControls(tab, month, range, msg, pinSaved)
        },
        combine(
            _expenseFormDate,
            _incomeFormDate,
            _ticker
        ) { expDate, incDate, nowMs ->
            FormDatesAndTime(expDate, incDate, nowMs)
        }
    ) { core, controls, dates ->
        computeUiState(core, controls, dates)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FinanceUiState()
    )

    init {
        viewModelScope.launch {
            val prefs = repository.preferencesFlow.first()
            startInitialLockOrSplash(prefs)
        }
    }

    private fun startInitialLockOrSplash(prefs: AppPreferences) {
        if (prefs.pinHash.isEmpty()) {
            _pinState.value = PinOverlayState(
                visible = true,
                closing = false,
                mode = PinFlowMode.SPLASH_ONLY,
                subtitle = "A calm place for your money."
            )
            splashJob?.cancel()
            splashJob = viewModelScope.launch {
                delay(1_150)
                triggerCloseOverlay()
            }
        } else {
            openPinUnlock(prefs.lockUntilMs)
        }
    }

    fun onAppBackgrounded() {
        lastBackgroundedAt = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        _ticker.value = System.currentTimeMillis()
        val elapsed = System.currentTimeMillis() - lastBackgroundedAt
        if (lastBackgroundedAt > 0L && elapsed > FinanceConstants.BACKGROUND_RELOCK_MS) {
            viewModelScope.launch {
                val prefs = repository.getPreferencesSnapshot()
                if (prefs.pinHash.isNotEmpty() && !_pinState.value.visible) {
                    openPinUnlock(prefs.lockUntilMs)
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectMonth(ym: String) {
        val clamped = FinanceFormatters.clampMonth(ym)
        _selectedMonth.value = clamped
        val defaultDate = FinanceFormatters.defaultDateForMonth(clamped)
        _expenseFormDate.value = defaultDate
        _incomeFormDate.value = defaultDate
    }

    fun setExpenseFormDate(ymd: String) {
        _expenseFormDate.value = ymd
    }

    fun setIncomeFormDate(ymd: String) {
        _incomeFormDate.value = ymd
    }

    fun setSpendingRange(range: SpendingRange) {
        _spendingRange.value = range
    }

    fun setBudget(amount: Double) {
        viewModelScope.launch {
            repository.setBudget(amount)
        }
    }

    fun addExpense(amount: Double, category: String, note: String, date: String) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            repository.addExpense(amount, category, note, date.ifBlank { FinanceFormatters.todayYmd() })
        }
    }

    fun deleteExpense(id: Long) {
        viewModelScope.launch {
            repository.deleteExpense(id)
        }
    }

    fun addIncome(amount: Double, owner: String, note: String, date: String) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            repository.addIncome(amount, owner, note, date.ifBlank { FinanceFormatters.todayYmd() })
        }
    }

    fun deleteIncome(id: Long) {
        viewModelScope.launch {
            repository.deleteIncome(id)
        }
    }

    fun addAsset(category: String, bank: String, owner: String, amount: Double, note: String) {
        if (amount < 0.0) return
        val month = _selectedMonth.value
        viewModelScope.launch {
            repository.addAsset(month, category, bank, owner, note, amount)
        }
    }

    fun updateAssetAmount(id: Long, amount: Double) {
        if (amount < 0.0) return
        viewModelScope.launch {
            repository.updateAssetAmount(id, amount)
        }
    }

    fun deleteAsset(id: Long) {
        viewModelScope.launch {
            repository.deleteAsset(id)
        }
    }

    fun copyHoldingsFromPreviousMonth() {
        val prev = uiState.value.copyablePreviousMonth ?: return
        val target = _selectedMonth.value
        viewModelScope.launch {
            repository.copyAssetsFromMonth(prev, target)
        }
    }

    suspend fun buildBackupJson(): String = repository.buildBackupJson()

    fun onBackupSaved(statusText: String = "Backup saved") {
        viewModelScope.launch {
            repository.markBackupNow()
            _backupStatusMessage.value = statusText
            _ticker.value = System.currentTimeMillis()
        }
    }

    fun setBackupMessage(message: String) {
        _backupStatusMessage.value = message
    }

    fun snoozeBackupReminder() {
        viewModelScope.launch {
            repository.snoozeBackupForOneDay()
            _ticker.value = System.currentTimeMillis()
        }
    }

    fun restoreFromText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            _backupStatusMessage.value = "Paste the backup text first."
            return
        }
        viewModelScope.launch {
            val result = repository.restoreFromText(trimmed)
            _backupStatusMessage.value = result.message
        }
    }

    // --- PIN Lock Flows ---

    fun startSetOrChangePinFlow() {
        viewModelScope.launch {
            val prefs = repository.getPreferencesSnapshot()
            failedAttempts = 0
            pendingNewPin = ""
            if (prefs.pinHash.isEmpty()) {
                _pinState.value = PinOverlayState(
                    visible = true,
                    closing = false,
                    mode = PinFlowMode.SET_NEW,
                    subtitle = "Create a 4-digit PIN",
                    cancelable = true
                )
            } else {
                startVerifyFlow(PinFlowMode.CHANGE_VERIFY_CURRENT, "Enter current PIN", cancelable = true, prefs.lockUntilMs)
            }
        }
    }

    fun startRemovePinFlow() {
        viewModelScope.launch {
            val prefs = repository.getPreferencesSnapshot()
            if (prefs.pinHash.isEmpty()) return@launch
            failedAttempts = 0
            startVerifyFlow(PinFlowMode.REMOVE_VERIFY_CURRENT, "Enter current PIN", cancelable = true, prefs.lockUntilMs)
        }
    }

    private fun openPinUnlock(lockUntilMs: Long) {
        failedAttempts = 0
        startVerifyFlow(PinFlowMode.UNLOCK, "Enter your PIN", cancelable = false, lockUntilMs)
    }

    private fun startVerifyFlow(
        mode: PinFlowMode,
        subtitle: String,
        cancelable: Boolean,
        lockUntilMs: Long
    ) {
        val remainingMs = lockUntilMs - System.currentTimeMillis()
        _pinState.value = PinOverlayState(
            visible = true,
            closing = false,
            mode = mode,
            subtitle = if (remainingMs > 0) "Too many attempts" else subtitle,
            errorMessage = if (remainingMs > 0) "Try again in ${((remainingMs + 999) / 1000)}s" else "",
            enteredDigits = "",
            cancelable = cancelable,
            lockoutSecondsRemaining = if (remainingMs > 0) ((remainingMs + 999) / 1000).toInt() else 0
        )
        if (remainingMs > 0) {
            startLockoutCountdown(lockUntilMs, subtitle)
        }
    }

    private fun startLockoutCountdown(lockUntilMs: Long, resumeSubtitle: String) {
        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            while (true) {
                val leftMs = lockUntilMs - System.currentTimeMillis()
                if (leftMs <= 0L) {
                    _pinState.update {
                        it.copy(
                            lockoutSecondsRemaining = 0,
                            subtitle = resumeSubtitle,
                            errorMessage = ""
                        )
                    }
                    break
                }
                val secs = ((leftMs + 999L) / 1000L).toInt()
                _pinState.update {
                    it.copy(
                        lockoutSecondsRemaining = secs,
                        subtitle = "Too many attempts",
                        errorMessage = "Try again in ${secs}s"
                    )
                }
                delay(500L)
            }
        }
    }

    fun onPinKeyPress(key: String) {
        val state = _pinState.value
        if (!state.visible || state.closing || state.mode == PinFlowMode.SPLASH_ONLY || state.mode == PinFlowMode.NONE) {
            return
        }
        if (key == "c") {
            if (state.cancelable) {
                lockoutJob?.cancel()
                triggerCloseOverlay()
            }
            return
        }
        if (state.lockoutSecondsRemaining > 0) return

        if (key == "b") {
            _pinState.update {
                it.copy(
                    enteredDigits = it.enteredDigits.dropLast(1),
                    errorMessage = ""
                )
            }
            return
        }

        if (key.length == 1 && key[0].isDigit() && state.enteredDigits.length < 4) {
            val nextDigits = state.enteredDigits + key
            _pinState.update { it.copy(enteredDigits = nextDigits, errorMessage = "") }
            if (nextDigits.length == 4) {
                viewModelScope.launch {
                    delay(120L)
                    handleCompletedPin(nextDigits)
                }
            }
        }
    }

    private suspend fun handleCompletedPin(digits: String) {
        val current = _pinState.value
        when (current.mode) {
            PinFlowMode.UNLOCK,
            PinFlowMode.CHANGE_VERIFY_CURRENT,
            PinFlowMode.REMOVE_VERIFY_CURRENT -> {
                val prefs = repository.getPreferencesSnapshot()
                if (PinCrypto.verify(digits, prefs.pinHash)) {
                    failedAttempts = 0
                    when (current.mode) {
                        PinFlowMode.UNLOCK -> triggerCloseOverlay()
                        PinFlowMode.CHANGE_VERIFY_CURRENT -> {
                            _pinState.update {
                                it.copy(
                                    mode = PinFlowMode.CHANGE_NEW,
                                    subtitle = "Enter new PIN",
                                    errorMessage = "",
                                    enteredDigits = ""
                                )
                            }
                        }
                        PinFlowMode.REMOVE_VERIFY_CURRENT -> {
                            repository.clearPin()
                            triggerCloseOverlay()
                        }
                        else -> Unit
                    }
                } else {
                    failedAttempts++
                    if (failedAttempts >= 5) {
                        failedAttempts = 0
                        val until = System.currentTimeMillis() + FinanceConstants.PIN_LOCKOUT_MS
                        repository.setLockUntil(until)
                        val resumeSub = if (current.mode == PinFlowMode.UNLOCK) "Enter your PIN" else "Enter current PIN"
                        _pinState.update {
                            it.copy(
                                enteredDigits = "",
                                shakeCounter = it.shakeCounter + 1
                            )
                        }
                        startLockoutCountdown(until, resumeSub)
                    } else {
                        _pinState.update {
                            it.copy(
                                enteredDigits = "",
                                errorMessage = "Wrong PIN",
                                shakeCounter = it.shakeCounter + 1
                            )
                        }
                    }
                }
            }

            PinFlowMode.SET_NEW -> {
                pendingNewPin = digits
                _pinState.update {
                    it.copy(
                        mode = PinFlowMode.SET_CONFIRM,
                        subtitle = "Confirm PIN",
                        errorMessage = "",
                        enteredDigits = ""
                    )
                }
            }

            PinFlowMode.CHANGE_NEW -> {
                pendingNewPin = digits
                _pinState.update {
                    it.copy(
                        mode = PinFlowMode.CHANGE_CONFIRM,
                        subtitle = "Confirm PIN",
                        errorMessage = "",
                        enteredDigits = ""
                    )
                }
            }

            PinFlowMode.SET_CONFIRM, PinFlowMode.CHANGE_CONFIRM -> {
                if (digits == pendingNewPin) {
                    repository.setPin(digits)
                    pendingNewPin = ""
                    triggerCloseOverlay()
                    _pinSavedBanner.value = true
                    viewModelScope.launch {
                        delay(1_800L)
                        _pinSavedBanner.value = false
                    }
                } else {
                    pendingNewPin = ""
                    val retryMode = if (current.mode == PinFlowMode.CHANGE_CONFIRM) {
                        PinFlowMode.CHANGE_NEW
                    } else {
                        PinFlowMode.SET_NEW
                    }
                    val retrySub = if (retryMode == PinFlowMode.CHANGE_NEW) {
                        "Enter new PIN"
                    } else {
                        "Create a 4-digit PIN"
                    }
                    _pinState.update {
                        it.copy(
                            mode = retryMode,
                            subtitle = retrySub,
                            errorMessage = "PINs didn’t match. Try again.",
                            enteredDigits = "",
                            shakeCounter = it.shakeCounter + 1
                        )
                    }
                }
            }

            PinFlowMode.SPLASH_ONLY, PinFlowMode.NONE -> Unit
        }
    }

    private fun triggerCloseOverlay() {
        _pinState.update { it.copy(closing = true, enteredDigits = "", errorMessage = "") }
        viewModelScope.launch {
            delay(650L)
            _pinState.value = PinOverlayState(
                visible = false,
                closing = false,
                mode = PinFlowMode.NONE
            )
        }
    }

    private fun computeUiState(
        core: CoreInputs,
        controls: UiControls,
        dates: FormDatesAndTime
    ): FinanceUiState {
        val nowYmd = FinanceFormatters.todayYmd()
        val weekStartYmd = FinanceFormatters.daysAgoYmd(6)
        val selMonth = controls.month
        val budget = core.prefs.budget

        val monthExpenses = core.expenses.filter { it.date.startsWith(selMonth) }
            .sortedWith(compareByDescending<ExpenseEntity> { it.date }.thenByDescending { it.id })
        val todayTotal = core.expenses.filter { it.date == nowYmd }.sumOf { it.amount }
        val monthExpenseTotal = monthExpenses.sumOf { it.amount }

        val monthIncomes = core.incomes.filter { it.date.startsWith(selMonth) }
            .sortedWith(compareByDescending<IncomeEntity> { it.date }.thenByDescending { it.id })
        val monthIncomeTotal = monthIncomes.sumOf { it.amount }
        val leftAfterExpenses = monthIncomeTotal - monthExpenseTotal
        val hasMonthIncome = monthIncomeTotal > 0.0
        val isOverIncome = hasMonthIncome && leftAfterExpenses < 0.0
        val savedPercent = if (hasMonthIncome && leftAfterExpenses >= 0.0) {
            ((leftAfterExpenses / monthIncomeTotal) * 100.0).roundToInt()
        } else 0

        val budgetProgress = if (budget > 0.0) {
            (monthExpenseTotal / budget).toFloat().coerceIn(0f, 1f)
        } else 0f
        val isOverBudget = budget > 0.0 && monthExpenseTotal > budget
        val budgetNote = when {
            budget <= 0.0 -> "Set a budget to track progress"
            isOverBudget -> "Over budget by ${FinanceFormatters.formatInr(monthExpenseTotal - budget)}"
            else -> "${FinanceFormatters.formatInr(budget - monthExpenseTotal)} left of budget"
        }

        val inRangeExpenses = when (controls.range) {
            SpendingRange.TODAY -> core.expenses.filter { it.date == nowYmd }
            SpendingRange.WEEK -> core.expenses.filter { it.date >= weekStartYmd && it.date <= nowYmd }
            SpendingRange.MONTH -> monthExpenses
            SpendingRange.ALL -> core.expenses
        }
        val catGrouped = inRangeExpenses.groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
        val catTotal = catGrouped.sumOf { it.value }
        val categoryBreakdown = catGrouped.mapIndexed { idx, (cat, amt) ->
            CategoryBreakdownItem(
                category = cat,
                amount = amt,
                percentage = if (catTotal > 0.0) ((amt / catTotal) * 100.0).roundToInt() else 0,
                colorIndex = idx % FinanceConstants.DONUT_COLOR_HEX.size
            )
        }

        // Income calculations
        val incomePrasun = monthIncomes.filter { it.owner == "Prasun" }.sumOf { it.amount }
        val incomeBratati = monthIncomes.filter { it.owner == "Bratati" }.sumOf { it.amount }

        val incomeMonths = core.incomes.map { it.date.take(7) }.distinct().sortedDescending()
        val monthlyIncomeTracker = incomeMonths.map { k ->
            val mIncomes = core.incomes.filter { it.date.startsWith(k) }
            val tot = mIncomes.sumOf { it.amount }
            val spent = core.expenses.filter { it.date.startsWith(k) }.sumOf { it.amount }
            val ownerParts = FinanceConstants.OWNERS.joinToString(" · ") { o ->
                "$o ${FinanceFormatters.formatInr(mIncomes.filter { it.owner == o }.sumOf { it.amount })}"
            }
            val sub = "$ownerParts — Spent ${FinanceFormatters.formatInr(spent)} · Saved ${FinanceFormatters.formatInr(tot - spent)}"
            MonthlyIncomeItem(
                monthKey = k,
                label = FinanceFormatters.shortMonthLabel(k),
                total = tot,
                subtitle = sub
            )
        }

        // Net worth calculations
        val monthAssets = core.assets.filter { it.month == selMonth }
        val prevAssetMonth = core.assets.map { it.month }.distinct().filter { it < selMonth }.maxOrNull()
        val copyablePrevMonth = if (monthAssets.isEmpty() && prevAssetMonth != null) prevAssetMonth else null

        val nwTotal = monthAssets.sumOf { it.amount }
        val nwPrasun = monthAssets.filter { it.owner == "Prasun" }.sumOf { it.amount }
        val nwBratati = monthAssets.filter { it.owner == "Bratati" }.sumOf { it.amount }

        val nwByCat = FinanceConstants.ASSET_CATEGORIES.map { cat ->
            cat to monthAssets.filter { it.category == cat }.sumOf { it.amount }
        }

        fun buildBankBreakdown(category: String): List<BankBreakdownItem> {
            return FinanceConstants.BANKS.mapNotNull { bankDef ->
                val matching = monthAssets.filter { it.category == category && it.bank == bankDef.name }
                if (matching.isEmpty()) return@mapNotNull null
                val ownerSub = FinanceConstants.OWNERS
                    .filter { owner -> matching.any { it.owner == owner } }
                    .joinToString(" · ") { owner ->
                        "$owner ${FinanceFormatters.formatInr(matching.filter { it.owner == owner }.sumOf { it.amount })}"
                    }
                BankBreakdownItem(
                    bankName = bankDef.name,
                    total = matching.sumOf { it.amount },
                    ownerSubtitle = ownerSub
                )
            }
        }

        val fdByBank = buildBankBreakdown("FD")
        val sbByBank = buildBankBreakdown("Savings bank account")

        val nwHistMap = linkedMapOf<String, Triple<Double, Double, Double>>()
        val assetMonthsAsc = core.assets.map { it.month }.distinct().sorted()
        assetMonthsAsc.forEach { m ->
            val mList = core.assets.filter { it.month == m }
            val tot = mList.sumOf { it.amount }
            val p = mList.filter { it.owner == "Prasun" }.sumOf { it.amount }
            val b = mList.filter { it.owner == "Bratati" }.sumOf { it.amount }
            nwHistMap[m] = Triple(tot, p, b)
        }

        val monthlyNwTracker = assetMonthsAsc.reversed().map { k ->
            val (tot, p, b) = nwHistMap[k]!!
            val idx = assetMonthsAsc.indexOf(k)
            val prev = if (idx > 0) nwHistMap[assetMonthsAsc[idx - 1]] else null
            val changePrefix = if (prev != null) {
                val delta = tot - prev.first
                val sign = if (delta >= 0.0) "+" else "\u2212"
                "Change $sign${FinanceFormatters.formatInr(abs(delta))} — "
            } else ""
            MonthlyNetWorthItem(
                monthKey = k,
                label = FinanceFormatters.shortMonthLabel(k),
                total = tot,
                subtitle = "${changePrefix}Prasun ${FinanceFormatters.formatInr(p)} · Bratati ${FinanceFormatters.formatInr(b)}"
            )
        }

        // Backup due calculation
        val hasAnyData = core.expenses.isNotEmpty() || core.incomes.isNotEmpty() || core.assets.isNotEmpty()
        val lastBk = core.prefs.lastBackupMs
        val isBackupDue = hasAnyData &&
            (dates.nowMs - lastBk >= FinanceConstants.WEEK_MS) &&
            (dates.nowMs > core.prefs.backupSnoozeUntilMs)
        val backupDueMsg = if (lastBk > 0L) {
            val daysAgo = ((dates.nowMs - lastBk) / FinanceConstants.DAY_MS).coerceAtLeast(0L)
            "Last backup was $daysAgo days ago. Save a copy in case of data loss or an app crash."
        } else {
            "You haven’t backed up yet. Save a copy in case of data loss or an app crash."
        }
        val lastBackupLabel = if (lastBk > 0L) {
            "Last backup: ${FinanceFormatters.formatTimestamp(lastBk)}"
        } else {
            "No backup yet"
        }

        return FinanceUiState(
            selectedTab = controls.tab,
            selectedMonth = selMonth,
            selectedMonthLabel = FinanceFormatters.longMonthLabel(selMonth),
            spendingRange = controls.range,
            budget = budget,
            todayExpenseTotal = todayTotal,
            monthExpenseTotal = monthExpenseTotal,
            monthIncomeTotal = monthIncomeTotal,
            leftAfterExpenses = leftAfterExpenses,
            hasMonthIncome = hasMonthIncome,
            isOverIncome = isOverIncome,
            savedPercent = savedPercent,
            budgetProgress = budgetProgress,
            isOverBudget = isOverBudget,
            budgetNote = budgetNote,
            categoryBreakdown = categoryBreakdown,
            categoryBreakdownTotal = catTotal,
            recentExpenses = monthExpenses,
            incomeBalance = leftAfterExpenses,
            incomePrasun = incomePrasun,
            incomeBratati = incomeBratati,
            recentIncomes = monthIncomes,
            monthlyIncomeTracker = monthlyIncomeTracker,
            netWorthTotal = nwTotal,
            netWorthPrasun = nwPrasun,
            netWorthBratati = nwBratati,
            copyablePreviousMonth = copyablePrevMonth,
            copyablePreviousMonthLabel = copyablePrevMonth?.let { FinanceFormatters.shortMonthLabel(it) },
            netWorthByCategory = nwByCat,
            fdByBank = fdByBank,
            sbByBank = sbByBank,
            monthHoldings = monthAssets,
            monthlyNetWorthTracker = monthlyNwTracker,
            isBackupDue = isBackupDue,
            backupDueMessage = backupDueMsg,
            lastBackupLabel = lastBackupLabel,
            backupStatusMessage = controls.backupMessage,
            isPinEnabled = core.prefs.pinHash.isNotEmpty(),
            pinSavedToastActive = controls.pinSavedBanner,
            expenseFormDate = dates.expenseDate,
            incomeFormDate = dates.incomeDate
        )
    }
}
