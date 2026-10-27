package by.shimakser.moneygrid.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Exchange rate used to convert account balances into the base currency for
 * the header total and "Мои финансы". [rate] is how many [quoteCurrency] units
 * equal one [baseCurrency] unit on [dateEpochDay].
 */
@Entity(
    tableName = "exchange_rates",
    indices = [Index(value = ["baseCurrency", "quoteCurrency", "dateEpochDay"], unique = true)],
)
data class ExchangeRateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val baseCurrency: String,
    val quoteCurrency: String,
    val rate: Double,
    val dateEpochDay: Long,
)
