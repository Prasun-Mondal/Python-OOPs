package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.financeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bluebratz_prefs"
)

data class AppPreferences(
    val budget: Double = 0.0,
    val pinHash: String = "",
    val lockUntilMs: Long = 0L,
    val lastBackupMs: Long = 0L,
    val backupSnoozeUntilMs: Long = 0L
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val BUDGET = doublePreferencesKey("budget")
        val PIN_HASH = stringPreferencesKey("bluebratz_pin")
        val LOCK_UNTIL = longPreferencesKey("bluebratz_lock_until")
        val LAST_BACKUP = longPreferencesKey("bluebratz_last_backup")
        val BACKUP_SNOOZE = longPreferencesKey("bluebratz_backup_snooze")
    }

    val preferencesFlow: Flow<AppPreferences> = context.financeDataStore.data.map { prefs ->
        AppPreferences(
            budget = prefs[Keys.BUDGET] ?: 0.0,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            lockUntilMs = prefs[Keys.LOCK_UNTIL] ?: 0L,
            lastBackupMs = prefs[Keys.LAST_BACKUP] ?: 0L,
            backupSnoozeUntilMs = prefs[Keys.BACKUP_SNOOZE] ?: 0L
        )
    }

    suspend fun getSnapshot(): AppPreferences = preferencesFlow.first()

    suspend fun setBudget(amount: Double) {
        context.financeDataStore.edit { it[Keys.BUDGET] = amount.coerceAtLeast(0.0) }
    }

    suspend fun setPin(rawPin: String) {
        val hashed = PinCrypto.createSaltedHash(rawPin)
        context.financeDataStore.edit { it[Keys.PIN_HASH] = hashed }
    }

    suspend fun clearPin() {
        context.financeDataStore.edit {
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.LOCK_UNTIL)
        }
    }

    suspend fun setLockUntil(epochMs: Long) {
        context.financeDataStore.edit { it[Keys.LOCK_UNTIL] = epochMs }
    }

    suspend fun markBackupNow(epochMs: Long = System.currentTimeMillis()) {
        context.financeDataStore.edit { it[Keys.LAST_BACKUP] = epochMs }
    }

    suspend fun snoozeBackupUntil(epochMs: Long) {
        context.financeDataStore.edit { it[Keys.BACKUP_SNOOZE] = epochMs }
    }
}

object PinCrypto {
    private val secureRandom = SecureRandom()

    fun createSaltedHash(pin: String): String {
        val bytes = ByteArray(8)
        secureRandom.nextBytes(bytes)
        val salt = bytes.joinToString("") { "%02x".format(it) }
        return "$salt$${sha256("$salt:$pin")}"
    }

    fun verify(pin: String, stored: String): Boolean {
        val parts = stored.split("$")
        if (parts.size != 2) return false
        val salt = parts[0]
        val expected = parts[1]
        val actual = sha256("$salt:$pin")
        return MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), expected.toByteArray(Charsets.UTF_8))
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
