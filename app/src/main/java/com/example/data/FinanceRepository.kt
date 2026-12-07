package com.example.data

import com.example.data.local.AppPreferences
import com.example.data.local.AssetEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FinanceDao
import com.example.data.local.IncomeEntity
import com.example.data.local.PreferencesManager
import kotlinx.coroutines.flow.Flow

class FinanceRepository(
    private val dao: FinanceDao,
    private val preferencesManager: PreferencesManager
) {
    val expensesFlow: Flow<List<ExpenseEntity>> = dao.observeExpenses()
    val incomesFlow: Flow<List<IncomeEntity>> = dao.observeIncomes()
    val assetsFlow: Flow<List<AssetEntity>> = dao.observeAssets()
    val preferencesFlow: Flow<AppPreferences> = preferencesManager.preferencesFlow

    suspend fun addExpense(amount: Double, category: String, note: String, date: String) {
        dao.insertExpense(
            ExpenseEntity(
                amount = amount,
                category = category,
                note = note.trim(),
                date = date
            )
        )
    }

    suspend fun deleteExpense(id: Long) = dao.deleteExpense(id)

    suspend fun addIncome(amount: Double, owner: String, note: String, date: String) {
        dao.insertIncome(
            IncomeEntity(
                amount = amount,
                owner = owner,
                note = note.trim(),
                date = date
            )
        )
    }

    suspend fun deleteIncome(id: Long) = dao.deleteIncome(id)

    suspend fun addAsset(
        month: String,
        category: String,
        bank: String,
        owner: String,
        note: String,
        amount: Double
    ) {
        dao.insertAsset(
            AssetEntity(
                month = month,
                category = category,
                bank = if (category in FinanceConstants.BANK_ASSET_CATEGORIES) bank else "",
                owner = owner,
                note = note.trim(),
                amount = amount
            )
        )
    }

    suspend fun updateAssetAmount(id: Long, amount: Double) = dao.updateAssetAmount(id, amount)

    suspend fun deleteAsset(id: Long) = dao.deleteAsset(id)

    suspend fun copyAssetsFromMonth(sourceMonth: String, targetMonth: String) {
        val current = dao.getAllAssetsSnapshot()
        val toCopy = current.filter { it.month == sourceMonth }
        if (toCopy.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.insertAssets(
            toCopy.mapIndexed { idx, a ->
                a.copy(id = 0L, month = targetMonth, createdAt = now + idx)
            }
        )
    }

    suspend fun setBudget(amount: Double) = preferencesManager.setBudget(amount)

    suspend fun setPin(rawPin: String) = preferencesManager.setPin(rawPin)

    suspend fun clearPin() = preferencesManager.clearPin()

    suspend fun setLockUntil(epochMs: Long) = preferencesManager.setLockUntil(epochMs)

    suspend fun markBackupNow() = preferencesManager.markBackupNow()

    suspend fun snoozeBackupForOneDay() {
        preferencesManager.snoozeBackupUntil(System.currentTimeMillis() + FinanceConstants.DAY_MS)
    }

    suspend fun getPreferencesSnapshot(): AppPreferences = preferencesManager.getSnapshot()

    suspend fun buildBackupJson(): String {
        val prefs = preferencesManager.getSnapshot()
        val expenses = dao.getAllExpensesSnapshot()
        val incomes = dao.getAllIncomesSnapshot()
        val assets = dao.getAllAssetsSnapshot()
        return BackupCodec.buildBackupJson(prefs.budget, expenses, incomes, assets)
    }

    suspend fun restoreFromText(text: String): RestoreSummary {
        val parsedResult = BackupCodec.parseBackupText(text)
        val parsed = parsedResult.getOrElse { err ->
            return RestoreSummary(false, err.message ?: "Couldn’t read that backup.")
        }

        val existingExpenses = dao.getAllExpensesSnapshot()
        val existingIncomes = dao.getAllIncomesSnapshot()
        val existingAssets = dao.getAllAssetsSnapshot()

        val expKeys = existingExpenses.map { ExpenseKey(it.date, it.category, it.note, it.amount) }.toMutableSet()
        val incKeys = existingIncomes.map { IncomeKey(it.date, it.owner, it.note, it.amount) }.toMutableSet()
        val astKeys = existingAssets.map { AssetKey(it.month, it.category, it.bank, it.owner, it.note, it.amount) }.toMutableSet()

        val newExpenses = mutableListOf<ExpenseEntity>()
        val newIncomes = mutableListOf<IncomeEntity>()
        val newAssets = mutableListOf<AssetEntity>()
        var skipped = 0

        parsed.expenses.forEach { e ->
            val key = ExpenseKey(e.date, e.category, e.note, e.amount)
            if (expKeys.add(key)) newExpenses.add(e) else skipped++
        }
        parsed.incomes.forEach { i ->
            val key = IncomeKey(i.date, i.owner, i.note, i.amount)
            if (incKeys.add(key)) newIncomes.add(i) else skipped++
        }
        parsed.assets.forEach { a ->
            val key = AssetKey(a.month, a.category, a.bank, a.owner, a.note, a.amount)
            if (astKeys.add(key)) newAssets.add(a) else skipped++
        }

        if (newExpenses.isNotEmpty()) dao.insertExpenses(newExpenses)
        if (newIncomes.isNotEmpty()) dao.insertIncomes(newIncomes)
        if (newAssets.isNotEmpty()) dao.insertAssets(newAssets)
        if (parsed.budget > 0.0) preferencesManager.setBudget(parsed.budget)

        val skipSuffix = if (skipped > 0) " ($skipped already present, skipped)" else ""
        val message = "Restored ${newExpenses.size} expenses, ${newIncomes.size} income entries, ${newAssets.size} holdings$skipSuffix."
        return RestoreSummary(
            success = true,
            message = message,
            addedExpenses = newExpenses.size,
            addedIncomes = newIncomes.size,
            addedAssets = newAssets.size,
            skipped = skipped
        )
    }

    private data class ExpenseKey(val date: String, val cat: String, val note: String, val amount: Double)
    private data class IncomeKey(val date: String, val owner: String, val note: String, val amount: Double)
    private data class AssetKey(
        val month: String,
        val cat: String,
        val bank: String,
        val owner: String,
        val note: String,
        val amount: Double
    )
}
