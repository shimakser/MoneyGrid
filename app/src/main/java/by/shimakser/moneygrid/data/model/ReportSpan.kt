package by.shimakser.moneygrid.data.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class SpanKind { MONTH, WEEK, YEAR, DAY, ALL, RANGE }

/**
 * What Categories, Transactions, Budget and Overview are looking at.
 * [anchor] is the date the chevrons move. A custom [RANGE] also stores [from] and [to].
 */
data class ReportSpan(
    val kind: SpanKind = SpanKind.MONTH,
    val anchor: LocalDate = LocalDate.now(),
    val from: LocalDate? = null,
    val to: LocalDate? = null,
) {
    fun month(): YearMonth = YearMonth.from(anchor)

    /** Null means every stored operation. */
    fun epochRange(monthStart: Int, weekStartsOnSunday: Boolean): LongRange? = when (kind) {
        SpanKind.MONTH -> Period.days(month(), monthStart)
        SpanKind.WEEK -> {
            val start = weekStart(anchor, weekStartsOnSunday)
            start.toEpochDay()..start.plusDays(6).toEpochDay()
        }
        SpanKind.YEAR -> {
            val first = Period.days(YearMonth.of(anchor.year, 1), monthStart).first
            val last = Period.days(YearMonth.of(anchor.year, 12), monthStart).last
            first..last
        }
        SpanKind.DAY -> anchor.toEpochDay()..anchor.toEpochDay()
        SpanKind.ALL -> null
        SpanKind.RANGE -> {
            val start = from ?: anchor
            val end = to ?: start
            minOf(start, end).toEpochDay()..maxOf(start, end).toEpochDay()
        }
    }

    fun shift(delta: Long, monthStart: Int, weekStartsOnSunday: Boolean): ReportSpan = when (kind) {
        SpanKind.MONTH -> {
            val next = month().plusMonths(delta)
            copy(anchor = next.atDay(1))
        }
        SpanKind.WEEK -> copy(anchor = weekStart(anchor, weekStartsOnSunday).plusWeeks(delta))
        SpanKind.YEAR -> copy(anchor = anchor.plusYears(delta))
        SpanKind.DAY -> copy(anchor = anchor.plusDays(delta))
        SpanKind.ALL -> this
        SpanKind.RANGE -> {
            val start = from ?: anchor
            val end = to ?: start
            val length = ChronoUnit.DAYS.between(minOf(start, end), maxOf(start, end)) + 1
            val days = length * delta
            copy(anchor = anchor.plusDays(days), from = start.plusDays(days), to = end.plusDays(days))
        }
    }

    fun isBeforeToday(monthStart: Int, weekStartsOnSunday: Boolean, today: LocalDate = LocalDate.now()): Boolean {
        val range = epochRange(monthStart, weekStartsOnSunday) ?: return false
        return range.last < today.toEpochDay()
    }

    companion object {
        fun weekStart(date: LocalDate, sunday: Boolean): LocalDate {
            val target = if (sunday) DayOfWeek.SUNDAY else DayOfWeek.MONDAY
            val diff = (date.dayOfWeek.value - target.value + 7) % 7
            return date.minusDays(diff.toLong())
        }
    }
}
