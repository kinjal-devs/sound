package app.sound.money.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String = "CASH",
    val openingBalanceMinor: Long = 0,
    val currencyCode: String = "INR",
    val archived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "transactions", indices = [Index("occurredAtMillis"), Index("walletId"), Index("destinationWalletId")])
data class TransactionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amountMinor: Long,
    val type: String,
    val category: String,
    val walletId: String,
    val destinationWalletId: String? = null,
    val occurredAtMillis: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Entity(tableName = "budgets", indices = [Index(value = ["monthKey", "category"], unique = true)])
data class BudgetEntity(
    @PrimaryKey val id: String,
    val monthKey: String,
    val category: String,
    val limitMinor: Long
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetMinor: Long,
    val savedMinor: Long = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)
