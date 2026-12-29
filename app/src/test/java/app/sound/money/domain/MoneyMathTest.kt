package app.sound.money.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MoneyMathTest {
    @Test fun transferMovesMoneyWithoutChangingCombinedWealth() {
        val transfer = LedgerEntry(1, 10, LedgerEntry.TRANSFER, 200_00, "Transfer", "cash", "bank")
        val cash = MoneyMath.walletBalance(500_00, "cash", listOf(transfer))
        val bank = MoneyMath.walletBalance(1_000_00, "bank", listOf(transfer))
        assertEquals(300_00L, cash)
        assertEquals(1_200_00L, bank)
        assertEquals(1_500_00L, cash + bank)
    }

    @Test fun transfersAreExcludedFromIncomeAndExpenseReports() {
        val entries = listOf(
            LedgerEntry(1, 10, LedgerEntry.INCOME, 1_000_00, "Salary", "bank"),
            LedgerEntry(2, 20, LedgerEntry.EXPENSE, 250_00, "Food", "cash"),
            LedgerEntry(3, 30, LedgerEntry.TRANSFER, 400_00, "Transfer", "cash", "bank")
        )
        val report = MoneyMath.report(entries, 0, 100)
        assertEquals(1_000_00L, report.incomeMinor)
        assertEquals(250_00L, report.expenseMinor)
        assertEquals(750_00L, report.netMinor)
        assertEquals(250_00L, report.categoryExpensesMinor["Food"])
    }

    @Test fun reportUsesHalfOpenDateRange() {
        val entries = listOf(
            LedgerEntry(1, 10, LedgerEntry.INCOME, 100, "Salary", "bank"),
            LedgerEntry(2, 20, LedgerEntry.INCOME, 200, "Salary", "bank")
        )
        assertEquals(100L, MoneyMath.report(entries, 10, 20).incomeMinor)
    }

    @Test fun transferCannotTargetSameWallet() {
        assertThrows(IllegalArgumentException::class.java) {
            LedgerEntry(1, 1, LedgerEntry.TRANSFER, 100, "Transfer", "cash", "cash")
        }
    }

    @Test fun rejectsZeroOrNegativeAmounts() {
        assertThrows(IllegalArgumentException::class.java) {
            LedgerEntry(1, 1, LedgerEntry.EXPENSE, 0, "Food", "cash")
        }
    }
}
