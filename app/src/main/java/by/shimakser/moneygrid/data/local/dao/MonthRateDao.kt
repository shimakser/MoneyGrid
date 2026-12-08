package by.shimakser.moneygrid.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import by.shimakser.moneygrid.data.local.entity.MonthRateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MonthRateDao {
    @Query("SELECT * FROM month_rates")
    fun observeAll(): Flow<List<MonthRateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rate: MonthRateEntity): Long

    @Query("DELETE FROM month_rates WHERE periodKey = :periodKey AND currency = :currency")
    suspend fun delete(periodKey: Int, currency: String)
}
