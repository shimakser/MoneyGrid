package by.shimakser.moneygrid.data.model

import by.shimakser.moneygrid.data.local.entity.GoalEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth

data class ForecastRow(
    val contributionMinor: Long,
    val months: BigDecimal,
    val years: BigDecimal,
    val date: YearMonth,
)

/** Months, years and the landing month for a savings goal. */
object GoalForecast {

    fun parseContributions(text: String): List<Long> =
        text.split(',', ';')
            .mapNotNull { token -> Money.toMinorOrNull(token) }
            .filter { it > 0L }

    fun formatContributions(stored: String): String =
        stored.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .joinToString(", ") { CurrencyFormat.plain(it) }

    fun rows(remainingMinor: Long, contributions: List<Long>, from: YearMonth): List<ForecastRow> {
        val left = remainingMinor.coerceAtLeast(0L)
        return contributions.filter { it > 0L }.map { contribution ->
            val months = if (left == 0L) {
                BigDecimal.ZERO
            } else {
                BigDecimal.valueOf(left).divide(BigDecimal.valueOf(contribution), 4, RoundingMode.HALF_UP)
            }
            val years = months.divide(BigDecimal.valueOf(12), 4, RoundingMode.HALF_UP)
            ForecastRow(
                contributionMinor = contribution,
                months = months,
                years = years,
                date = from.plusMonths(months.toLong()),
            )
        }
    }

    fun rowsFromStored(remainingMinor: Long, stored: String, from: YearMonth): List<ForecastRow> {
        val parsed = parseContributions(formatContributions(stored))
        val contributions = parsed.ifEmpty { parseContributions(formatContributions(GoalEntity.DEFAULT_CONTRIBUTIONS)) }
        return rows(remainingMinor, contributions, from)
    }

    fun number(value: BigDecimal, places: Int): String =
        value.setScale(places, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    fun dateLabel(month: YearMonth): String = "%02d.%d".format(month.monthValue, month.year)
}
