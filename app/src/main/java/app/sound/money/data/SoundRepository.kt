package app.sound.money.data

import android.content.SharedPreferences
import androidx.room.withTransaction
import org.json.JSONArray
import java.util.UUID

class SoundRepository(
    private val database: SoundDatabase,
    private val legacyPreferences: SharedPreferences
) {
    private val dao = database.soundDao()

    suspend fun initializeAndMigrateLegacyData() {
        if (legacyPreferences.getBoolean("room_migration_v1_complete", false)) return
        database.withTransaction {
            if (dao.wallets().isEmpty()) {
                dao.insertWallet(WalletEntity(id = "legacy-cash", name = "Cash", kind = "CASH"))
            }
            if (dao.transactions().isEmpty()) {
                val raw = legacyPreferences.getString("transactions", "[]") ?: "[]"
                val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
                for (i in 0 until arr.length()) {
                    val item = runCatching { arr.getJSONObject(i) }.getOrNull() ?: continue
                    val type = item.optString("type", "EXPENSE")
                    val amount = item.optLong("cents", 0)
                    if (amount <= 0 || type !in setOf("INCOME", "EXPENSE")) continue
                    dao.insertTransaction(
                        TransactionEntity(
                            id = item.optLong("id", System.currentTimeMillis() + i).toString(),
                            title = item.optString("title", "Transaction"),
                            amountMinor = amount,
                            type = type,
                            category = item.optString("category", "Other"),
                            walletId = "legacy-cash",
                            occurredAtMillis = item.optLong("id", System.currentTimeMillis())
                        )
                    )
                }
            }
        }
        legacyPreferences.edit().putBoolean("room_migration_v1_complete", true).apply()
    }

    suspend fun wallets() = dao.wallets()
    suspend fun transactions() = dao.transactions()
    suspend fun addWallet(name: String, kind: String, openingBalanceMinor: Long) {
        require(name.isNotBlank() && openingBalanceMinor >= 0)
        dao.insertWallet(WalletEntity(UUID.randomUUID().toString(), name.trim(), kind, openingBalanceMinor))
    }
    suspend fun addIncome(title: String, amountMinor: Long, category: String, walletId: String, at: Long = System.currentTimeMillis()) {
        addEntry(title, amountMinor, "INCOME", category, walletId, null, at)
    }
    suspend fun addExpense(title: String, amountMinor: Long, category: String, walletId: String, at: Long = System.currentTimeMillis()) {
        addEntry(title, amountMinor, "EXPENSE", category, walletId, null, at)
    }
    suspend fun transfer(title: String, amountMinor: Long, fromWalletId: String, toWalletId: String, at: Long = System.currentTimeMillis()) {
        require(amountMinor > 0 && fromWalletId != toWalletId)
        val wallets = dao.wallets().map { it.id }.toSet()
        require(fromWalletId in wallets && toWalletId in wallets)
        addEntry(title.ifBlank { "Transfer" }, amountMinor, "TRANSFER", "Transfer", fromWalletId, toWalletId, at)
    }
    private suspend fun addEntry(title: String, amountMinor: Long, type: String, category: String, walletId: String, destination: String?, at: Long) {
        require(title.isNotBlank() && amountMinor > 0 && walletId.isNotBlank())
        dao.insertTransaction(TransactionEntity(UUID.randomUUID().toString(), title.trim(), amountMinor, type, category, walletId, destination, at))
    }
    suspend fun deleteTransaction(id: String) = dao.deleteTransaction(id)
    suspend fun goals() = dao.goals()
    suspend fun addGoal(name: String, targetMinor: Long) {
        require(name.isNotBlank() && targetMinor > 0)
        dao.insertGoal(SavingsGoalEntity(UUID.randomUUID().toString(), name.trim(), targetMinor))
    }
    suspend fun setGoalProgress(id: String, savedMinor: Long) {
        require(savedMinor >= 0)
        dao.updateGoalProgress(id, savedMinor)
    }
    suspend fun deleteGoal(id: String) = dao.deleteGoal(id)
    suspend fun budgets(month: String) = dao.budgetsForMonth(month)
    suspend fun setBudget(month: String, category: String, limitMinor: Long) {
        require(month.matches(Regex("\\d{4}-\\d{2}")) && category.isNotBlank() && limitMinor > 0)
        dao.putBudget(BudgetEntity("$month:$category", month, category, limitMinor))
    }
}
