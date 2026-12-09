package by.shimakser.moneygrid

import by.shimakser.moneygrid.data.local.entity.TransactionEntity
import by.shimakser.moneygrid.data.model.AnalysisMath
import by.shimakser.moneygrid.data.model.GoalForecast
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class GoalForecastTest {

    @Test
    fun shouldLandOnTheMonthFromTheSheet() {
        // Given:
        val remaining = 1_290_000L
        val from = YearMonth.of(2026, 12)

        // When:
        val rows = GoalForecast.rows(remaining, listOf(100_000L, 150_000L, 300_000L), from)

        // Then:
        assertEquals("12.9", GoalForecast.number(rows[0].months, 2))
        assertEquals("1.075", GoalForecast.number(rows[0].years, 3))
        assertEquals(YearMonth.of(2027, 12), rows[0].date)
        assertEquals("08.2027", GoalForecast.dateLabel(rows[1].date))
        assertEquals("04.2027", GoalForecast.dateLabel(rows[2].date))
    }

    @Test
    fun shouldReportZeroMonthsWhenTheGoalIsAlreadyMet() {
        // When:
        val rows = GoalForecast.rows(0L, listOf(100_000L), YearMonth.of(2026, 12))

        // Then:
        assertEquals(0, rows[0].months.signum())
        assertEquals(YearMonth.of(2026, 12), rows[0].date)
    }

    @Test
    fun shouldDivideBynByTheMonthlyDollarRate() {
        // When:
        val usd = AnalysisMath.usdMinor(702_616L, 2.82)

        // Then:
        assertEquals(249_155L, usd)
        assertNull(AnalysisMath.usdMinor(100L, null))
    }

    @Test
    fun shouldKeepParentIncomeOutOfItsSubcategories() {
        // Given:
        val totals = mapOf(1L to 300L, 2L to 100L, 3L to 150L)

        // When:
        val parent = AnalysisMath.directShare(totals, 1L, listOf(2L, 3L))
        val child = AnalysisMath.directShare(totals, 2L, emptyList())

        // Then:
        assertEquals(50L, parent)
        assertEquals(100L, child)
    }

    @Test
    fun shouldAverageOnlyMonthsThatHaveData() {
        // When:
        val average = AnalysisMath.average(listOf(10L, 0L, 20L), listOf(true, false, true))

        // Then:
        assertEquals(15L, average)
        assertNull(AnalysisMath.average(listOf(10L), listOf(false)))
    }

    @Test
    fun shouldKeepCardBalanceBeforeALaterTransfer() {
        // Given:
        val expense = tx(TransactionType.EXPENSE, day = 10, amount = 30)
        val transfer = tx(TransactionType.TRANSFER, day = 12, amount = 10)
        val income = tx(TransactionType.INCOME, day = 20, amount = 5)

        // When:
        val beforeTransfer = Ledger.balanceThrough(100L, 1L, listOf(expense, transfer, income), 11)
        val afterIncome = Ledger.balanceThrough(100L, 1L, listOf(expense, transfer, income), 20)

        // Then:
        assertEquals(70L, beforeTransfer)
        assertEquals(65L, afterIncome)
    }

    private fun tx(type: TransactionType, day: Long, amount: Long) = TransactionEntity(
        type = type,
        dateEpochDay = day,
        accountId = 1L,
        amountMinor = amount,
        currency = "USD",
        toAccountId = if (type == TransactionType.TRANSFER) 2L else null,
    )
}
