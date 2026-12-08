package by.shimakser.moneygrid

import by.shimakser.moneygrid.ui.screens.overview.LabelSpan
import by.shimakser.moneygrid.ui.screens.overview.OverviewMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class OverviewMathTest {

    @Test
    fun shouldMatchTheNovemberAverages() {
        // Given:
        val total = 562_733L
        val days = 30

        // When:
        val day = OverviewMath.dayAverageMinor(total, days)
        val week = OverviewMath.weekAverageMinor(total, days)

        // Then:
        assertEquals(18_758L, day)
        assertEquals(131_306L, week)
    }

    @Test
    fun shouldRoundCategoryPercentsToTheNearestWholeNumber() {
        // Given:
        val total = 562_733L

        // When:
        val payment = OverviewMath.percentOf(162_519L, total)
        val taxes = OverviewMath.percentOf(126_412L, total)
        val food = OverviewMath.percentOf(101_893L, total)
        val rest = OverviewMath.percentOf(171_909L, total)

        // Then:
        assertEquals(29, payment)
        assertEquals(22, taxes)
        assertEquals(18, food)
        assertEquals(31, rest)
    }

    @Test
    fun shouldHideMoreUntilAFifthCategoryAppears() {
        // When:
        val none = OverviewMath.namedCategoryLimit(0)
        val four = OverviewMath.namedCategoryLimit(4)
        val five = OverviewMath.namedCategoryLimit(5)

        // Then:
        assertNull(none)
        assertNull(four)
        assertEquals(3, five)
    }

    @Test
    fun shouldTreatAnEmptyMonthAsZero() {
        // When:
        val day = OverviewMath.dayAverageMinor(500L, 0)
        val week = OverviewMath.weekAverageMinor(500L, 0)
        val percent = OverviewMath.percentOf(10L, 0L)

        // Then:
        assertEquals(0L, day)
        assertEquals(0L, week)
        assertEquals(0, percent)
    }

    @Test
    fun shouldLabelTheFirstDayEachWeekStartAndTheLastDay() {
        // Given:
        val november = (1..30).map { LocalDate.of(2026, 11, it) }

        // When:
        val labels = OverviewMath.axisLabels(november, DayOfWeek.MONDAY) { "nov" }

        // Then:
        assertEquals("1 nov", labels[0])
        assertEquals("2", labels[1])
        assertEquals(null, labels[2])
        assertEquals("9", labels[8])
        assertEquals("16", labels[15])
        assertEquals("23", labels[22])
        assertEquals("30 nov", labels[29])
        assertEquals(6, labels.count { it != null })
    }

    @Test
    fun shouldDropAWeekLabelThatCollidesWithTheMonthEnds() {
        // Given:
        val spans = listOf(
            LabelSpan(0, 0f, 36f),
            LabelSpan(1, 8f, 18f),
            LabelSpan(8, 64f, 76f),
            LabelSpan(15, 120f, 140f),
            LabelSpan(22, 180f, 200f),
            LabelSpan(29, 230f, 270f),
        )

        // When:
        val visible = OverviewMath.visibleLabelIndices(spans)

        // Then:
        assertEquals(listOf(0, 8, 15, 22, 29), visible)
    }

    @Test
    fun shouldRoundTheChartAxisToANiceCeiling() {
        // When:
        val axis = OverviewMath.niceAxis(140_000L)

        // Then:
        assertEquals(150_000L, axis)
        assertEquals("р. 1,500", OverviewMath.axisTick(axis, "BYN"))
        assertEquals("р. 750", OverviewMath.axisTick(axis / 2, "BYN"))
    }
}
