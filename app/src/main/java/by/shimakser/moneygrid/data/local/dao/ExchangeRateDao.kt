package by.shimakser.moneygrid.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExchangeRateDao {
    @Query("SELECT * FROM exchange_rates")
    fun observeAll(): Flow<List<ExchangeRateEntity>>

    /** Latest known rate for a base→quote pair, if any. */
    @Query(
        "SELECT * FROM exchange_rates WHERE baseCurrency = :base AND quoteCurrency = :quote " +
            "ORDER BY dateEpochDay DESC LIMIT 1"
    )
    suspend fun latest(base: String, quote: String): ExchangeRateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rates: List<ExchangeRateEntity>): List<Long>
}
