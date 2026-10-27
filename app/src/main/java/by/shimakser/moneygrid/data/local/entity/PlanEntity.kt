package by.shimakser.moneygrid.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import by.shimakser.moneygrid.data.model.TransactionType

/** A planned income or expense that is not yet a real operation. */
@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    val title: String,
    val amountMinor: Long,
    val currency: String,
    val categoryId: Long? = null,
    val periodKey: Int,
    val note: String? = null,
    val done: Boolean = false,
)
