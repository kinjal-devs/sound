package app.sound.money.domain

/**
 * Amounts are stored as integer minor units (paise for INR) to avoid floating-point
 * rounding in financial calculations.
 */
data class LedgerEntry(
    val id: Long,
    val occurredAtMillis: Long,
    val type: String,
    val amountMinor: Long,
    val category: String,
    val walletId: String,
    val destinationWalletId: String? = null
) {
    init {
        require(amountMinor > 0) { "Amount must be positive" }
        require(walletId.isNotBlank()) { "Source wallet is required" }
        require(type in setOf(INCOME, EXPENSE, TRANSFER)) { "Unsupported entry type" }
        if (type == TRANSFER) {
            require(!destinationWalletId.isNullOrBlank()) { "Destination wallet is required" }
            require(destinationWalletId != walletId) { "A transfer needs two different wallets" }
        } else {
            require(destinationWalletId == null) { "Only transfers have a destination wallet" }
        }
    }

    companion object {
        const val INCOME = "INCOME"
        const val EXPENSE = "EXPENSE"
        const val TRANSFER = "TRANSFER"
    }
}

data class CashFlowReport(
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netMinor: Long,
    val categoryExpensesMinor: Map<String, Long>
)

object MoneyMath {
    fun walletBalance(openingBalanceMinor: Long, walletId: String, entries: Iterable<LedgerEntry>): Long {
        require(walletId.isNotBlank())
        return entries.fold(openingBalanceMinor) { balance, entry ->
            when {
                entry.type == LedgerEntry.INCOME && entry.walletId == walletId ->
                    Math.addExact(balance, entry.amountMinor)
                entry.type == LedgerEntry.EXPENSE && entry.walletId == walletId ->
                    Math.subtractExact(balance, entry.amountMinor)
                entry.type == LedgerEntry.TRANSFER && entry.walletId == walletId ->
                    Math.subtractExact(balance, entry.amountMinor)
                entry.type == LedgerEntry.TRANSFER && entry.destinationWalletId == walletId ->
                    Math.addExact(balance, entry.amountMinor)
                else -> balance
            }
        }
    }

    fun report(entries: Iterable<LedgerEntry>, fromInclusive: Long, toExclusive: Long): CashFlowReport {
        require(fromInclusive <= toExclusive)
        val selected = entries.filter { it.occurredAtMillis >= fromInclusive && it.occurredAtMillis < toExclusive }
        val income = selected.filter { it.type == LedgerEntry.INCOME }.sumOf { it.amountMinor }
        val expenses = selected.filter { it.type == LedgerEntry.EXPENSE }
        val expenseTotal = expenses.sumOf { it.amountMinor }
        val byCategory = expenses.groupBy { it.category }
            .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
            .toSortedMap()
        return CashFlowReport(income, expenseTotal, Math.subtractExact(income, expenseTotal), byCategory)
    }
}
