package by.shimakser.moneygrid.data.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Money is stored as [Long] minor units (e.g. kopeks/cents) to avoid floating
 * point errors. We assume a scale of 2 decimal places, which covers BYN, USD,
 * EUR, RUB and the other currencies 1Money exports. A per-currency scale can be
 * introduced later if an exotic currency (e.g. JPY with 0 decimals) is needed.
 */
object Money {

    const val SCALE: Int = 2
    const val BASE_CURRENCY: String = "BYN"

    private val MINOR_PER_MAJOR: Long = run {
        var v = 1L
        repeat(SCALE) { v *= 10 }
        v
    }

    /** Parse a decimal string like "1234.56" into minor units (123456). */
    fun toMinor(major: BigDecimal): Long =
        major.movePointRight(SCALE).setScale(0, RoundingMode.HALF_UP).toLong()

    fun toMinorOrNull(text: String): Long? =
        text.trim().replace(',', '.').toBigDecimalOrNull()?.let(::toMinor)

    fun toMajor(minor: Long): BigDecimal =
        BigDecimal.valueOf(minor).movePointLeft(SCALE)

    /** Format minor units as a grouped decimal, optionally with a currency suffix. */
    fun format(minor: Long, currency: String? = null): String {
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ','
            decimalSeparator = '.'
        }
        val pattern = "#,##0." + "0".repeat(SCALE)
        val formatted = DecimalFormat(pattern, symbols).format(toMajor(minor))
        return if (currency == null) formatted else "$formatted $currency"
    }

    private fun String.toBigDecimalOrNull(): BigDecimal? =
        try {
            BigDecimal(this)
        } catch (_: NumberFormatException) {
            null
        }
}
