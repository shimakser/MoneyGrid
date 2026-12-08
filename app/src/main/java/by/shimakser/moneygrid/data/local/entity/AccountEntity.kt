package by.shimakser.moneygrid.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import by.shimakser.moneygrid.data.model.AccountType

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType,
    /** ISO currency code, e.g. "BYN", "USD". */
    val currency: String,
    /** Opening balance in minor units, in [currency]. */
    val initialBalanceMinor: Long = 0,
    /** Key into the app's icon set (resolved in the UI layer). */
    val iconKey: String = "wallet",
    /** Hex color like "#FFCA28". */
    val colorHex: String = "#FFCA28",
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val note: String = "",
    /** When true, the balance is part of the "All accounts" total. */
    val includeInTotal: Boolean = true,
    val creditLimitMinor: Long = 0,
    /** Money other people owe on a debt account. Balance is owed minus total debt. */
    val owedMinor: Long = 0,
    val goalMinor: Long = 0,
    val countAsExpense: Boolean = false,
)
