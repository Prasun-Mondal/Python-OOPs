package com.example.data

import com.example.data.local.AssetEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.IncomeEntity
import org.json.JSONArray
import org.json.JSONObject

data class ParsedBackup(
    val budget: Double,
    val expenses: List<ExpenseEntity>,
    val incomes: List<IncomeEntity>,
    val assets: List<AssetEntity>
)

data class RestoreSummary(
    val success: Boolean,
    val message: String,
    val addedExpenses: Int = 0,
    val addedIncomes: Int = 0,
    val addedAssets: Int = 0,
    val skipped: Int = 0
)

object BackupCodec {
    private val CSV_HEADER = listOf("type", "date", "month", "category", "bank", "owner", "note", "amount")
    private val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val MONTH_REGEX = Regex("^\\d{4}-\\d{2}$")

    fun buildBackupJson(
        budget: Double,
        expenses: List<ExpenseEntity>,
        incomes: List<IncomeEntity>,
        assets: List<AssetEntity>
    ): String {
        val root = JSONObject()
        root.put("app", "bluebratz")
        root.put("version", 1)
        root.put("exportedAt", FinanceFormatters.isoUtcNow())

        val data = JSONObject()
        data.put("budget", budget)

        val expArr = JSONArray()
        expenses.forEach { e ->
            expArr.put(JSONObject().apply {
                put("id", e.id)
                put("amount", e.amount)
                put("cat", e.category)
                put("note", e.note)
                put("date", e.date)
            })
        }
        data.put("expenses", expArr)

        val incArr = JSONArray()
        incomes.forEach { i ->
            incArr.put(JSONObject().apply {
                put("id", i.id)
                put("amount", i.amount)
                put("owner", i.owner)
                put("note", i.note)
                put("date", i.date)
            })
        }
        data.put("incomes", incArr)

        val astArr = JSONArray()
        assets.forEach { a ->
            astArr.put(JSONObject().apply {
                put("id", a.id)
                put("month", a.month)
                put("cat", a.category)
                put("bank", a.bank)
                put("owner", a.owner)
                put("note", a.note)
                put("amount", a.amount)
            })
        }
        data.put("assets", astArr)

        root.put("data", data)
        return root.toString(2)
    }

    fun parseBackupText(rawText: String): Result<ParsedBackup> {
        val trimmed = rawText.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("This doesn’t look like a Bluebratz backup file."))
        }

        return try {
            if (trimmed.startsWith("{")) {
                parseJson(trimmed)
            } else {
                parseCsv(trimmed)
            }
        } catch (_: Exception) {
            Result.failure(IllegalArgumentException("Couldn’t read that backup."))
        }
    }

    private fun parseJson(text: String): Result<ParsedBackup> {
        val root = JSONObject(text)
        if (root.optString("app") != "bluebratz" || !root.has("data")) {
            return Result.failure(IllegalArgumentException("This doesn’t look like a Bluebratz backup file."))
        }
        val data = root.optJSONObject("data")
            ?: return Result.failure(IllegalArgumentException("This doesn’t look like a Bluebratz backup file."))

        val budget = data.optDouble("budget", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
        val expenses = mutableListOf<ExpenseEntity>()
        val expArr = data.optJSONArray("expenses")
        if (expArr != null) {
            for (idx in 0 until expArr.length()) {
                val obj = expArr.optJSONObject(idx) ?: continue
                val amount = readNumber(obj, "amount") ?: continue
                val date = obj.optString("date").trim()
                val cat = obj.optString("cat").trim()
                val note = obj.optString("note").trim()
                if (amount >= 0.0 && DATE_REGEX.matches(date) && cat.isNotEmpty()) {
                    expenses.add(ExpenseEntity(amount = amount, category = cat, note = note, date = date))
                }
            }
        }

        val incomes = mutableListOf<IncomeEntity>()
        val incArr = data.optJSONArray("incomes")
        if (incArr != null) {
            for (idx in 0 until incArr.length()) {
                val obj = incArr.optJSONObject(idx) ?: continue
                val amount = readNumber(obj, "amount") ?: continue
                val date = obj.optString("date").trim()
                val owner = obj.optString("owner").trim()
                val note = obj.optString("note").trim()
                if (amount >= 0.0 && DATE_REGEX.matches(date) && owner in FinanceConstants.OWNERS) {
                    incomes.add(IncomeEntity(amount = amount, owner = owner, note = note, date = date))
                }
            }
        }

        val assets = mutableListOf<AssetEntity>()
        val astArr = data.optJSONArray("assets")
        if (astArr != null) {
            for (idx in 0 until astArr.length()) {
                val obj = astArr.optJSONObject(idx) ?: continue
                val amount = readNumber(obj, "amount") ?: continue
                val month = obj.optString("month").trim()
                val cat = obj.optString("cat").trim()
                val bank = FinanceConstants.normalizeBank(obj.optString("bank"))
                val owner = obj.optString("owner").trim()
                val note = obj.optString("note").trim()
                if (amount >= 0.0 && MONTH_REGEX.matches(month) && owner in FinanceConstants.OWNERS && cat.isNotEmpty()) {
                    assets.add(
                        AssetEntity(
                            month = month,
                            category = cat,
                            bank = bank,
                            owner = owner,
                            note = note,
                            amount = amount
                        )
                    )
                }
            }
        }

        return Result.success(ParsedBackup(budget, expenses, incomes, assets))
    }

    private fun readNumber(obj: JSONObject, key: String): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.get(key)
        return when (raw) {
            is Number -> raw.toDouble().takeIf { !it.isNaN() }
            is String -> raw.toDoubleOrNull()?.takeIf { !it.isNaN() }
            else -> null
        }
    }

    private fun parseCsv(text: String): Result<ParsedBackup> {
        val rows = parseCsvRows(text)
        if (rows.isEmpty() || rows.first() != CSV_HEADER) {
            return Result.failure(IllegalArgumentException("This doesn’t look like a Bluebratz backup file."))
        }
        var budget = 0.0
        val expenses = mutableListOf<ExpenseEntity>()
        val incomes = mutableListOf<IncomeEntity>()
        val assets = mutableListOf<AssetEntity>()

        rows.drop(1).forEach { r ->
            if (r.size < 8) return@forEach
            val type = r[0].trim()
            val date = r[1].trim()
            val month = r[2].trim()
            val cat = r[3].trim()
            val bank = FinanceConstants.normalizeBank(r[4])
            val owner = r[5].trim()
            val note = r[6].trim()
            val amount = r[7].trim().toDoubleOrNull() ?: return@forEach
            if (amount.isNaN() || amount < 0.0) return@forEach

            when (type) {
                "budget" -> if (amount > 0.0) budget = amount
                "expense" -> if (DATE_REGEX.matches(date) && cat.isNotEmpty()) {
                    expenses.add(ExpenseEntity(amount = amount, category = cat, note = note, date = date))
                }
                "income" -> if (DATE_REGEX.matches(date) && owner in FinanceConstants.OWNERS) {
                    incomes.add(IncomeEntity(amount = amount, owner = owner, note = note, date = date))
                }
                "holding" -> if (MONTH_REGEX.matches(month) && owner in FinanceConstants.OWNERS && cat.isNotEmpty()) {
                    assets.add(
                        AssetEntity(
                            month = month,
                            category = cat,
                            bank = bank,
                            owner = owner,
                            note = note,
                            amount = amount
                        )
                    )
                }
            }
        }
        return Result.success(ParsedBackup(budget, expenses, incomes, assets))
    }

    private fun parseCsvRows(input: String): List<List<String>> {
        val out = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        row.add(field.toString())
                        field.clear()
                    }
                    '\n', '\r' -> {
                        if (c == '\r' && i + 1 < input.length && input[i + 1] == '\n') i++
                        row.add(field.toString())
                        field.clear()
                        if (row.size > 1 || row.firstOrNull().orEmpty().isNotEmpty()) {
                            out.add(row.toList())
                        }
                        row.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }
        row.add(field.toString())
        if (row.size > 1 || row.firstOrNull().orEmpty().isNotEmpty()) {
            out.add(row.toList())
        }
        return out
    }
}
