package by.shimakser.moneygrid.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A savings target on the Planning screen. The gathered amount is the sum of
 * the linked accounts, not a balance stored here.
 * [contributions] is a comma-separated list of monthly deposits in minor units.
 */
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetMinor: Long,
    val currency: String,
    val contributions: String = DEFAULT_CONTRIBUTIONS,
) {
    companion object {
        const val DEFAULT_CONTRIBUTIONS: String = "100000,150000,200000,250000,300000"
    }
}
