package by.shimakser.moneygrid.data.model

import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import kotlin.math.roundToLong

/**
 * Converts minor units between the base currency and others.
 *
 * A stored rate is "quote units per 1 base unit": rate 0.30 for BYN→USD means
 * 1 BYN = 0.30 USD, so USD→BYN divides by that rate.
 */
object Rates {

    fun toBase(amountMinor: Long, currency: String, rates: List<ExchangeRateEntity>): Long {
        if (currency == Money.BASE_CURRENCY) return amountMinor
        val direct = latest(rates, Money.BASE_CURRENCY, currency)
        if (direct != null && direct != 0.0) return (amountMinor / direct).roundToLong()
        val inverse = latest(rates, currency, Money.BASE_CURRENCY)
        if (inverse != null) return (amountMinor * inverse).roundToLong()
        return amountMinor
    }

    /** Convert [amountMinor] from [from] into [to]. The rate table is anchored on BYN. */
    fun convert(amountMinor: Long, from: String, to: String, rates: List<ExchangeRateEntity>): Long {
        if (from == to) return amountMinor
        return fromBase(toBase(amountMinor, from, rates), to, rates)
    }

    fun fromBase(baseMinor: Long, currency: String, rates: List<ExchangeRateEntity>): Long {
        if (currency == Money.BASE_CURRENCY) return baseMinor
        val direct = latest(rates, Money.BASE_CURRENCY, currency)
        if (direct != null) return (baseMinor * direct).roundToLong()
        val inverse = latest(rates, currency, Money.BASE_CURRENCY)
        if (inverse != null && inverse != 0.0) return (baseMinor / inverse).roundToLong()
        return baseMinor
    }

    private fun latest(rates: List<ExchangeRateEntity>, base: String, quote: String): Double? =
        rates.filter { it.baseCurrency == base && it.quoteCurrency == quote }
            .maxByOrNull { it.dateEpochDay }
            ?.rate
}
