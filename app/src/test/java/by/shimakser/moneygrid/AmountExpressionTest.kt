package by.shimakser.moneygrid

import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.ui.entry.AmountExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class AmountExpressionTest {

    @Test
    fun evaluatesLeftToRight() {
        assertEquals(BigDecimal("15.00"), AmountExpression.evaluate("12+3"))
        assertEquals(BigDecimal("7.50"), AmountExpression.evaluate("10-2.50"))
        assertEquals(BigDecimal("16.00"), AmountExpression.evaluate("8*2"))
        assertEquals(BigDecimal("2.50"), AmountExpression.evaluate("10/4"))
    }

    @Test
    fun dropsTrailingOperatorAndRejectsEmptyOrZero() {
        assertEquals(BigDecimal("5.00"), AmountExpression.evaluate("5+"))
        assertNull(AmountExpression.evaluate(""))
        assertNull(AmountExpression.evaluate("0"))
        assertNull(AmountExpression.evaluate("10/0"))
    }

    @Test
    fun convertsUsdToBaseWithStoredRate() {
        val rates = listOf(
            ExchangeRateEntity(
                baseCurrency = "BYN",
                quoteCurrency = "USD",
                rate = 0.30,
                dateEpochDay = 0,
            ),
        )
        // $100.00 → 333.33 BYN
        assertEquals(33333L, Rates.toBase(10_000L, "USD", rates))
        assertEquals(10_000L, Rates.fromBase(33333L, "USD", rates))
    }
}
