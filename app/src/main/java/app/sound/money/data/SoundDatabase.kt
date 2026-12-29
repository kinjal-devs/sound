package app.sound.money.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [WalletEntity::class, TransactionEntity::class, BudgetEntity::class, SavingsGoalEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SoundDatabase : RoomDatabase() {
    abstract fun soundDao(): SoundDao
}
