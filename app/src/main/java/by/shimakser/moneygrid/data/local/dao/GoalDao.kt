package by.shimakser.moneygrid.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import by.shimakser.moneygrid.data.local.entity.GoalAccountEntity
import by.shimakser.moneygrid.data.local.entity.GoalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY id")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal_accounts")
    fun observeLinks(): Flow<List<GoalAccountEntity>>

    @Insert
    suspend fun insert(goal: GoalEntity): Long

    @Update
    suspend fun update(goal: GoalEntity)

    @Delete
    suspend fun delete(goal: GoalEntity)

    @Query("DELETE FROM goal_accounts WHERE goalId = :goalId")
    suspend fun clearLinks(goalId: Long)

    @Insert
    suspend fun insertLinks(links: List<GoalAccountEntity>)
}
