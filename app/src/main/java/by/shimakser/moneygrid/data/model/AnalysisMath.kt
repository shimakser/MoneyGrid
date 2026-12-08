package by.shimakser.moneygrid.data.model

import kotlin.math.roundToLong

/** Conversions and averages for the yearly analysis table. */
object AnalysisMath {

    /** BYN minor units divided by "BYN for 1 USD". Null when the month has no rate. */
    fun usdMinor(bynMinor: Long, bynPerUsd: Double?): Long? {
        if (bynPerUsd == null || bynPerUsd == 0.0) return null
        return (bynMinor.toDouble() / bynPerUsd).roundToLong()
    }

    /** Average of [values] over the positions where [active] is true. */
    fun average(values: List<Long>, active: List<Boolean>): Long? {
        var sum = 0L
        var count = 0
        for (index in values.indices) {
            if (active.getOrNull(index) != true) continue
            sum += values[index]
            count += 1
        }
        if (count == 0) return null
        return sum / count
    }
}
