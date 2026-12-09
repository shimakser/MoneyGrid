package by.shimakser.moneygrid.data.model

import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.local.entity.TransactionEntity
import java.time.LocalDate
import java.time.YearMonth

object Period {
    fun key(month: YearMonth): Int = month.year * 100 + month.monthValue

    /**
     * Inclusive epoch-day range of a reporting month.
     * [monthStart] 1 is the calendar month. A later day runs until the day
     * before that date in the next month (15 Oct–14 Nov when the start is 15).
     */
    fun days(month: YearMonth, monthStart: Int = 1): LongRange {
        val day = monthStart.coerceIn(1, 28)
        val start = month.atDay(day.coerceAtMost(month.lengthOfMonth()))
        val end = if (day == 1) month.atEndOfMonth() else start.plusMonths(1).minusDays(1)
        return start.toEpochDay()..end.toEpochDay()
    }
}

/** Pure aggregations shared by the screens. Amounts are minor units. */
object Ledger {

    fun inMonth(tx: TransactionEntity, month: YearMonth, monthStart: Int = 1): Boolean =
        inWindow(tx, Period.days(month, monthStart))

    /** Null window keeps every operation (the "all time" span). */
    fun inWindow(tx: TransactionEntity, window: LongRange?): Boolean =
        window == null || tx.dateEpochDay in window

    /**
     * Magnitude of an expense or income in the base currency.
     * A stored base snapshot (amount2 + currency2) wins over the current rate,
     * so imported rows keep the amount they were entered with.
     */
    fun baseMagnitude(tx: TransactionEntity, rates: List<ExchangeRateEntity>): Long {
        if (tx.currency == Money.BASE_CURRENCY) return tx.amountMinor
        if (tx.type != TransactionType.TRANSFER &&
            tx.currency2 == Money.BASE_CURRENCY &&
            tx.amount2Minor != null
        ) {
            return tx.amount2Minor
        }
        return Rates.toBase(tx.amountMinor, tx.currency, rates)
    }

    fun monthTransactions(txs: List<TransactionEntity>, month: YearMonth): List<TransactionEntity> =
        txs.filter { inMonth(it, month) }

    /** Net flow of one account inside the month, in that account's currency. */
    fun accountFlow(
        accountId: Long,
        txs: List<TransactionEntity>,
        month: YearMonth,
        monthStart: Int = 1,
    ): Long = accountFlow(accountId, txs, Period.days(month, monthStart))

    fun accountFlow(
        accountId: Long,
        txs: List<TransactionEntity>,
        window: LongRange?,
    ): Long {
        var net = 0L
        for (tx in txs) {
            if (!inWindow(tx, window)) continue
            when (tx.type) {
                TransactionType.INCOME -> if (tx.accountId == accountId) net += tx.amountMinor
                TransactionType.EXPENSE -> if (tx.accountId == accountId) net -= tx.amountMinor
                TransactionType.TRANSFER -> {
                    if (tx.accountId == accountId) net -= tx.amountMinor
                    if (tx.toAccountId == accountId) net += tx.amount2Minor ?: tx.amountMinor
                }
            }
        }
        return net
    }

    /** Sum of base-currency magnitudes for a type. Transfers are skipped. */
    fun total(
        txs: List<TransactionEntity>,
        month: YearMonth,
        type: TransactionType,
        rates: List<ExchangeRateEntity>,
        monthStart: Int = 1,
    ): Long = total(txs, Period.days(month, monthStart), type, rates)

    fun total(
        txs: List<TransactionEntity>,
        window: LongRange?,
        type: TransactionType,
        rates: List<ExchangeRateEntity>,
    ): Long {
        if (type == TransactionType.TRANSFER) return 0L
        return txs.sumOf { tx ->
            if (tx.type == type && inWindow(tx, window)) baseMagnitude(tx, rates) else 0L
        }
    }

    /**
     * Totals keyed by category id. A child category is counted on itself and
     * rolled up onto its parent, so the wheel can show parents only.
     */
    fun totalsByCategory(
        txs: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        month: YearMonth,
        type: TransactionType,
        rates: List<ExchangeRateEntity>,
        monthStart: Int = 1,
    ): Map<Long, Long> = totalsByCategory(txs, categories, Period.days(month, monthStart), type, rates)

    fun totalsByCategory(
        txs: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        window: LongRange?,
        type: TransactionType,
        rates: List<ExchangeRateEntity>,
    ): Map<Long, Long> {
        val byId = categories.associateBy { it.id }
        val totals = HashMap<Long, Long>()
        for (tx in txs) {
            if (tx.type != type || !inWindow(tx, window)) continue
            val id = tx.categoryId ?: continue
            val amount = baseMagnitude(tx, rates)
            totals[id] = (totals[id] ?: 0L) + amount
            val parent = byId[id]?.parentId
            if (parent != null) totals[parent] = (totals[parent] ?: 0L) + amount
        }
        return totals
    }

    fun countFor(
        txs: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        month: YearMonth,
        categoryId: Long,
        monthStart: Int = 1,
    ): Int = countFor(txs, categories, Period.days(month, monthStart), categoryId)

    fun countFor(
        txs: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        window: LongRange?,
        categoryId: Long,
    ): Int {
        val childIds = categories.filter { it.parentId == categoryId }.map { it.id }.toSet()
        return txs.count { tx ->
            inWindow(tx, window) && (tx.categoryId == categoryId || tx.categoryId in childIds)
        }
    }

    fun matchesCategory(
        tx: TransactionEntity,
        categoryId: Long?,
        categories: List<CategoryEntity>,
    ): Boolean {
        if (categoryId == null) return true
        val id = tx.categoryId ?: return false
        if (id == categoryId) return true
        return categories.firstOrNull { it.id == id }?.parentId == categoryId
    }

    fun dayOf(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    /**
     * Account balance after every operation on or before [throughEpochDay].
     * ponytail: the opening balance has no date, so it is included in every month.
     */
    fun balanceThrough(
        initialMinor: Long,
        accountId: Long,
        txs: List<TransactionEntity>,
        throughEpochDay: Long,
    ): Long {
        var balance = initialMinor
        for (tx in txs) {
            if (tx.dateEpochDay > throughEpochDay) continue
            when (tx.type) {
                TransactionType.INCOME -> if (tx.accountId == accountId) balance += tx.amountMinor
                TransactionType.EXPENSE -> if (tx.accountId == accountId) balance -= tx.amountMinor
                TransactionType.TRANSFER -> {
                    if (tx.accountId == accountId) balance -= tx.amountMinor
                    if (tx.toAccountId == accountId) balance += tx.amount2Minor ?: tx.amountMinor
                }
            }
        }
        return balance
    }
}
