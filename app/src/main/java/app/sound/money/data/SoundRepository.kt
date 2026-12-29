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
            val legacyBudget = legacyPreferences.getString("budget", "0")?.toDoubleOrNull() ?: 0.0
            if (legacyBudget > 0) {
                val month = java.time.YearMonth.now().toString()
                dao.putBudget(BudgetEntity("legacy-overall-$month", month, "Overall", (legacyBudget * 100).toLong()))
            }
            val legacyGoal = legacyPreferences.getString("goal", "")?.trim().orEmpty()
            val legacyTarget = legacyPreferences.getString("target", "0")?.toDoubleOrNull() ?: 0.0
            if (legacyGoal.isNotBlank() && legacyTarget > 0 && dao.goals().isEmpty()) {
                dao.insertGoal(SavingsGoalEntity("legacy-goal", legacyGoal, (legacyTarget * 100).toLong()))
            }
        }
        legacyPreferences.edit().putBoolean("room_migration_v1_complete", true).apply()
    }

    suspend fun wallets() = dao.wallets()

    suspend fun encryptedBackup(passphrase: String): ByteArray {
        val root = org.json.JSONObject().put("format", "sound-backup").put("version", 1)
        val wa = org.json.JSONArray()
        dao.wallets().forEach { w -> wa.put(org.json.JSONObject().put("id",w.id).put("name",w.name).put("kind",w.kind).put("opening",w.openingBalanceMinor).put("currency",w.currencyCode).put("archived",w.archived).put("created",w.createdAtMillis)) }
        val ta = org.json.JSONArray()
        dao.transactions().forEach { t -> ta.put(org.json.JSONObject().put("id",t.id).put("title",t.title).put("amount",t.amountMinor).put("type",t.type).put("category",t.category).put("wallet",t.walletId).put("destination",t.destinationWalletId).put("at",t.occurredAtMillis).put("note",t.note)) }
        val ba = org.json.JSONArray()
        dao.allBudgets().forEach { b -> ba.put(org.json.JSONObject().put("id",b.id).put("month",b.monthKey).put("category",b.category).put("limit",b.limitMinor)) }
        val ga = org.json.JSONArray()
        dao.goals().forEach { g -> ga.put(org.json.JSONObject().put("id",g.id).put("name",g.name).put("target",g.targetMinor).put("saved",g.savedMinor).put("created",g.createdAtMillis)) }
        root.put("wallets",wa).put("transactions",ta).put("budgets",ba).put("goals",ga)
        return app.sound.money.backup.BackupCrypto.encrypt(root.toString().toByteArray(Charsets.UTF_8), passphrase)
    }

    suspend fun restoreEncryptedBackup(encrypted: ByteArray, passphrase: String) {
        val root = org.json.JSONObject(String(app.sound.money.backup.BackupCrypto.decrypt(encrypted, passphrase), Charsets.UTF_8))
        require(root.optString("format") == "sound-backup" && root.optInt("version") == 1) { "Unsupported backup file" }
        val wallets = mutableListOf<WalletEntity>()
        val entries = mutableListOf<TransactionEntity>()
        val budgets = mutableListOf<BudgetEntity>()
        val goals = mutableListOf<SavingsGoalEntity>()
        val wa = root.getJSONArray("wallets")
        for (i in 0 until wa.length()) {
            val o = wa.getJSONObject(i)
            wallets += WalletEntity(o.getString("id"),o.getString("name"),o.optString("kind","CASH"),o.optLong("opening"),o.optString("currency","INR"),o.optBoolean("archived"),o.optLong("created"))
        }
        val ta = root.getJSONArray("transactions")
        for (i in 0 until ta.length()) {
            val o = ta.getJSONObject(i)
            val type = o.getString("type")
            val dest = if (o.isNull("destination")) null else o.getString("destination")
            require(type in setOf("INCOME","EXPENSE","TRANSFER") && o.getLong("amount") > 0)
            require(wallets.any { it.id == o.getString("wallet") })
            if (type == "TRANSFER") require(dest != null && wallets.any { it.id == dest })
            entries += TransactionEntity(o.getString("id"),o.getString("title"),o.getLong("amount"),type,o.optString("category","Other"),o.getString("wallet"),dest,o.optLong("at"),o.optString("note"))
        }
        val ba = root.getJSONArray("budgets")
        for (i in 0 until ba.length()) {
            val o = ba.getJSONObject(i)
            require(o.getLong("limit") > 0)
            budgets += BudgetEntity(o.getString("id"),o.getString("month"),o.getString("category"),o.getLong("limit"))
        }
        val ga = root.getJSONArray("goals")
        for (i in 0 until ga.length()) {
            val o = ga.getJSONObject(i)
            require(o.getLong("target") > 0 && o.optLong("saved") >= 0)
            goals += SavingsGoalEntity(o.getString("id"),o.getString("name"),o.getLong("target"),o.optLong("saved"),o.optLong("created"))
        }
        require(wallets.isNotEmpty()) { "Backup has no wallets" }
        database.withTransaction {
            dao.clearTransactions(); dao.clearWallets(); dao.clearBudgets(); dao.clearGoals()
            dao.insertWallets(wallets)
            if (entries.isNotEmpty()) dao.insertTransactions(entries)
            if (budgets.isNotEmpty()) dao.insertBudgets(budgets)
            if (goals.isNotEmpty()) dao.insertGoals(goals)
        }
    }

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
    suspend fun deleteBudget(id: String) = dao.deleteBudget(id)

    suspend fun setBudget(month: String, category: String, limitMinor: Long) {
        require(month.matches(Regex("\\d{4}-\\d{2}")) && category.isNotBlank() && limitMinor > 0)
        dao.putBudget(BudgetEntity("$month:$category", month, category, limitMinor))
    }
}
