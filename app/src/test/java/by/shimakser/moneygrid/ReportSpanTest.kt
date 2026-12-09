package by.shimakser.moneygrid

import by.shimakser.moneygrid.data.model.ReportSpan
import by.shimakser.moneygrid.data.model.SpanKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReportSpanTest {

    @Test
    fun shouldUseTheMondayWeekThatContainsTheAnchor() {
        // Given:
        val span = ReportSpan(SpanKind.WEEK, LocalDate.of(2026, 12, 9))

        // When:
        val range = span.epochRange(monthStart = 1, weekStartsOnSunday = false)

        // Then:
        assertEquals(LocalDate.of(2026, 12, 7).toEpochDay(), range?.first)
        assertEquals(LocalDate.of(2026, 12, 13).toEpochDay(), range?.last)
    }

    @Test
    fun shouldKeepAllTimeUnbounded() {
        // When:
        val range = ReportSpan(SpanKind.ALL, LocalDate.of(2026, 12, 9))
            .epochRange(monthStart = 1, weekStartsOnSunday = false)

        // Then:
        assertNull(range)
    }

    @Test
    fun shouldStepAMonthSpanOntoTheNextMonth() {
        // Given:
        val span = ReportSpan(SpanKind.MONTH, LocalDate.of(2026, 12, 9))

        // When:
        val next = span.shift(1, monthStart = 1, weekStartsOnSunday = false)

        // Then:
        assertEquals(LocalDate.of(2027, 1, 1), next.anchor)
        assertEquals(SpanKind.MONTH, next.kind)
    }
}