package by.shimakser.moneygrid.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * How many BYN one unit of [currency] cost in the reporting month.
 * [periodKey] is year * 100 + month. The analysis screen divides BYN totals by this rate.
 */
@Entity(
    tableName = "month_rates",
    indices = [Index(value = ["periodKey", "currency"], unique = true)],
)
data class MonthRateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val periodKey: Int,
    val currency: String,
    val bynPerUnit: Double,
)
