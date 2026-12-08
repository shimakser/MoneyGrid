package by.shimakser.moneygrid.ui.screens.overview

import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.MoneyFormatStyle
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal object OverviewMath {

    fun dayAverageMinor(total: Long, days: Int): Long {
        if (days <= 0) return 0L
        return (total + days / 2) / days
    }

    /** Seven rounded day-averages: total / (days / 7) after the day chip's cent rounding. */
    fun weekAverageMinor(total: Long, days: Int): Long = dayAverageMinor(total, days) * 7

    fun percentOf(amount: Long, total: Long): Int {
        if (total <= 0L) return 0
        return ((amount * 100.0) / total).roundToInt()
    }

    /** Named rows to keep before a More row. Null means show every category. */
    fun namedCategoryLimit(count: Int): Int? = if (count > 4) 3 else null

    fun axisLabels(
        dates: List<LocalDate>,
        weekStart: DayOfWeek,
        monthTag: (LocalDate) -> String,
    ): List<String?> {
        if (dates.isEmpty()) return emptyList()
        val last = dates.lastIndex
        return dates.mapIndexed { index, date ->
            val edge = index == 0 || index == last
            val weekTick = date.dayOfWeek == weekStart
            when {
                edge -> "${date.dayOfMonth} ${monthTag(date)}"
                weekTick -> date.dayOfMonth.toString()
                else -> null
            }
        }
    }

    fun visibleLabelIndices(spans: List<LabelSpan>, gap: Float = 4f): List<Int> {
        if (spans.isEmpty()) return emptyList()
        if (spans.size == 1) return listOf(spans.first().index)
        val last = spans.last()
        val kept = mutableListOf(spans.first().index)
        var right = spans.first().right
        for (span in spans.subList(1, spans.lastIndex)) {
            if (span.left >= right + gap && span.right + gap <= last.left) {
                kept.add(span.index)
                right = span.right
            }
        }
        kept.add(last.index)
        return kept
    }

    fun niceAxis(maxMinor: Long): Long {
        if (maxMinor <= 0L) return 100L
        val major = maxMinor / 100.0
        val exponent = floor(log10(major)).toInt()
        val magnitude = 10.0.pow(exponent)
        val fraction = major / magnitude
        val nice = when {
            fraction <= 1.0 -> 1.0
            fraction <= 1.5 -> 1.5
            fraction <= 2.0 -> 2.0
            fraction <= 2.5 -> 2.5
            fraction <= 3.0 -> 3.0
            fraction <= 4.0 -> 4.0
            fraction <= 5.0 -> 5.0
            fraction <= 7.5 -> 7.5
            else -> 10.0
        }
        val raw = (nice * magnitude * 100.0).roundToLong()
        return raw.coerceAtLeast(maxMinor).coerceAtLeast(1L)
    }

    fun axisTick(minor: Long, currency: String): String {
        if (minor % 100L != 0L) return CurrencyFormat.format(minor, currency)
        val whole = Money.format(minor).substringBefore('.')
        val sign = CurrencyFormat.symbol(currency)
        return when (CurrencyFormat.activeStyle) {
            MoneyFormatStyle.SIGN_AMOUNT_SYMBOL -> "$whole $sign"
            else -> "$sign $whole"
        }
    }
}

internal data class LabelSpan(val index: Int, val left: Float, val right: Float)
