package by.shimakser.moneygrid.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A planned amount for a month.
 *
 * - Expense limit / income expectation: [categoryId] set.
 * - Savings plan for a savings account: [accountId] set.
 * - [periodYearMonth] is like 202610; null means the plan repeats every month.
 */
@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("categoryId"), Index("accountId")],
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val expectedAmountMinor: Long,
    val currency: String,
    val periodYearMonth: Int? = null,
)
