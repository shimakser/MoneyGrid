package by.shimakser.moneygrid.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import by.shimakser.moneygrid.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE periodYearMonth = :yearMonth OR periodYearMonth IS NULL")
    fun observeForMonth(yearMonth: Int): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId AND periodYearMonth = :yearMonth LIMIT 1")
    suspend fun findByCategoryAndMonth(categoryId: Long, yearMonth: Int): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE accountId = :accountId AND periodYearMonth = :yearMonth LIMIT 1")
    suspend fun findByAccountAndMonth(accountId: Long, yearMonth: Int): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: BudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(budgets: List<BudgetEntity>): List<Long>

    @Update
    suspend fun update(budget: BudgetEntity)

    @Delete
    suspend fun delete(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE periodYearMonth = :yearMonth")
    suspend fun deleteForMonth(yearMonth: Int)
}
