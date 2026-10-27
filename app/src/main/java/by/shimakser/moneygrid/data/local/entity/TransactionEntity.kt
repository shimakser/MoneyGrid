package by.shimakser.moneygrid.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import by.shimakser.moneygrid.data.model.TransactionType

/**
 * A single operation.
 *
 * - EXPENSE: [accountId] spends [amountMinor] [currency]; [categoryId] set.
 * - INCOME: [accountId] receives [amountMinor] [currency]; [categoryId] set.
 * - TRANSFER: [accountId] sends [amountMinor] [currency] and [toAccountId]
 *   receives [amount2Minor] [currency2]. For same-currency transfers the two
 *   amounts are equal; for cross-currency they differ (as in 1Money's CSV).
 */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["toAccountId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("accountId"),
        Index("toAccountId"),
        Index("categoryId"),
        Index("dateEpochDay"),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    /** Day of the operation as epoch day (LocalDate.toEpochDay()). */
    val dateEpochDay: Long,
    val accountId: Long,
    val amountMinor: Long,
    val currency: String,
    val toAccountId: Long? = null,
    val amount2Minor: Long? = null,
    val currency2: String? = null,
    val categoryId: Long? = null,
    val note: String? = null,
    val tags: String? = null,
)
