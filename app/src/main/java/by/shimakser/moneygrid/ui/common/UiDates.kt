package by.shimakser.moneygrid.ui.common

import by.shimakser.moneygrid.data.model.ReportSpan
import by.shimakser.moneygrid.data.model.SpanKind
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

object UiDates {

    private val monthUpper = listOf(
        "ЯНВАРЬ", "ФЕВРАЛЬ", "МАРТ", "АПРЕЛЬ", "МАЙ", "ИЮНЬ",
        "ИЮЛЬ", "АВГУСТ", "СЕНТЯБРЬ", "ОКТЯБРЬ", "НОЯБРЬ", "ДЕКАБРЬ",
    )
    private val monthGenitive = listOf(
        "ЯНВАРЯ", "ФЕВРАЛЯ", "МАРТА", "АПРЕЛЯ", "МАЯ", "ИЮНЯ",
        "ИЮЛЯ", "АВГУСТА", "СЕНТЯБРЯ", "ОКТЯБРЯ", "НОЯБРЯ", "ДЕКАБРЯ",
    )
    private val monthShort = listOf(
        "янв.", "февр.", "мар.", "апр.", "мая", "июн.",
        "июл.", "авг.", "сент.", "окт.", "нояб.", "дек.",
    )
    private val weekdays = listOf(
        "ПОНЕДЕЛЬНИК", "ВТОРНИК", "СРЕДА", "ЧЕТВЕРГ", "ПЯТНИЦА", "СУББОТА", "ВОСКРЕСЕНЬЕ",
    )
    private val monthUpperEn = listOf(
        "JANUARY", "FEBRUARY", "MARCH", "APRIL", "MAY", "JUNE",
        "JULY", "AUGUST", "SEPTEMBER", "OCTOBER", "NOVEMBER", "DECEMBER",
    )
    private val monthShortEn = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )
    private val weekdaysEn = listOf(
        "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY",
    )

    fun spanLabel(span: ReportSpan, english: Boolean, monthStart: Int, weekSunday: Boolean): String {
        val range = span.epochRange(monthStart, weekSunday)
        return when (span.kind) {
            SpanKind.MONTH -> monthLabel(span.month(), english, ((range?.last ?: 0) - (range?.first ?: 0) + 1).toInt())
            SpanKind.WEEK -> {
                val start = ReportSpan.weekStart(span.anchor, weekSunday)
                weekSpan(start, start.plusDays(6), english)
            }
            SpanKind.YEAR -> if (english) "Year ${span.anchor.year}" else "${span.anchor.year} год"
            SpanKind.DAY -> prettyDay(span.anchor, english)
            SpanKind.ALL -> if (english) "All time" else "Всё время"
            SpanKind.RANGE -> {
                val start = span.from ?: span.anchor
                val end = span.to ?: start
                weekSpan(minOf(start, end), maxOf(start, end), english)
            }
        }
    }

    fun prettyMonth(month: YearMonth, english: Boolean): String {
        val raw = if (english) monthUpperEn[month.monthValue - 1] else monthUpper[month.monthValue - 1]
        val name = raw.lowercase().replaceFirstChar { it.titlecase() }
        return "$name ${month.year}"
    }

    fun prettyDay(date: LocalDate, english: Boolean): String {
        val month = prettyMonth(YearMonth.from(date), english).substringBeforeLast(' ')
        return if (english) "$month ${date.dayOfMonth}" else "${date.dayOfMonth} $month ${date.year}"
    }

    fun weekSpan(start: LocalDate, end: LocalDate, english: Boolean): String {
        val left = monthShort(YearMonth.from(start), english)
        val right = monthShort(YearMonth.from(end), english)
        return if (start.month == end.month && start.year == end.year) {
            "${start.dayOfMonth} – ${end.dayOfMonth} $right"
        } else {
            "${start.dayOfMonth} $left – ${end.dayOfMonth} $right"
        }
    }

    fun monthLabel(month: YearMonth, english: Boolean = false, dayCount: Int = month.lengthOfMonth()): String {
        val name = if (english) monthUpperEn[month.monthValue - 1] else monthUpper[month.monthValue - 1]
        return "$dayCount $name ${month.year}"
    }

    fun monthName(month: YearMonth): String = monthUpper[month.monthValue - 1]

    fun monthShort(month: YearMonth, english: Boolean): String =
        if (english) monthShortEn[month.monthValue - 1] else monthShort[month.monthValue - 1].trimEnd('.')

    fun dayHeading(date: LocalDate, today: LocalDate, english: Boolean = false): Pair<String, String> {
        val relative = when {
            date == today -> if (english) "TODAY" else "СЕГОДНЯ"
            date == today.minusDays(1) -> if (english) "YESTERDAY" else "ВЧЕРА"
            english -> weekdaysEn[date.dayOfWeek.value - 1]
            else -> weekdays[date.dayOfWeek.value - 1]
        }
        val line = if (english) {
            "${monthUpperEn[date.monthValue - 1]} ${date.year}"
        } else {
            "${monthGenitive[date.monthValue - 1]} ${date.year}"
        }
        return relative to line
    }

    fun entryDate(date: LocalDate, today: LocalDate, english: Boolean = false): String {
        val prefix = when {
            date == today -> if (english) "Today, " else "Сегодня, "
            date == today.minusDays(1) -> if (english) "Yesterday, " else "Вчера, "
            else -> ""
        }
        val month = if (english) monthShortEn[date.monthValue - 1] else monthShort[date.monthValue - 1]
        val suffix = if (english) "" else " г."
        return "$prefix${date.dayOfMonth} $month ${date.year}$suffix"
    }

    fun backupStamp(time: LocalDateTime, english: Boolean): String {
        val month = if (english) {
            monthShortEn[time.monthValue - 1]
        } else {
            monthGenitive[time.monthValue - 1].lowercase()
        }
        val suffix = if (english) "" else " г."
        val minute = time.minute.toString().padStart(2, '0')
        return "${time.dayOfMonth} $month ${time.year}$suffix ${time.hour}:$minute"
    }
}
