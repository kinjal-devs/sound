package app.sound.money.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface SoundDao {
    @Query("DELETE FROM wallets")
    suspend fun clearWallets()
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWallets(items: List<WalletEntity>)
    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransactions(items: List<TransactionEntity>)
    @Query("DELETE FROM budgets")
    suspend fun clearBudgets()
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBudgets(items: List<BudgetEntity>)
    @Query("DELETE FROM savings_goals")
    suspend fun clearGoals()
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoals(items: List<SavingsGoalEntity>)
    @Query("SELECT * FROM wallets ORDER BY archived, name")
    suspend fun wallets(): List<WalletEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWallet(wallet: WalletEntity)

    @Query("UPDATE wallets SET name = :name, kind = :kind, openingBalanceMinor = :openingBalanceMinor WHERE id = :id")
    suspend fun updateWallet(id: String, name: String, kind: String, openingBalanceMinor: Long)

    @Query("UPDATE wallets SET archived = 1 WHERE id = :id")
    suspend fun archiveWallet(id: String)

    @Query("SELECT * FROM transactions ORDER BY occurredAtMillis DESC")
    suspend fun transactions(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE occurredAtMillis >= :from AND occurredAtMillis < :to ORDER BY occurredAtMillis DESC")
    suspend fun transactionsBetween(from: Long, to: Long): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(entry: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: String)

    @Query("SELECT * FROM budgets ORDER BY monthKey, category")
    suspend fun allBudgets(): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE monthKey = :month ORDER BY category")
    suspend fun budgetsForMonth(month: String): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteBudget(id: String)

    @Query("SELECT * FROM savings_goals ORDER BY createdAtMillis DESC")
    suspend fun goals(): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoal(goal: SavingsGoalEntity)

    @Query("UPDATE savings_goals SET savedMinor = :savedMinor WHERE id = :id")
    suspend fun updateGoalProgress(id: String, savedMinor: Long)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteGoal(id: String)

    @Transaction
    suspend fun transfer(entry: TransactionEntity) {
        require(entry.type == "TRANSFER")
        require(entry.amountMinor > 0)
        require(!entry.destinationWalletId.isNullOrBlank() && entry.destinationWalletId != entry.walletId)
        insertTransaction(entry)
    }
}
