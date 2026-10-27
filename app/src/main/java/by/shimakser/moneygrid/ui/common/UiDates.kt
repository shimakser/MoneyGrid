package by.shimakser.moneygrid.ui.common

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
