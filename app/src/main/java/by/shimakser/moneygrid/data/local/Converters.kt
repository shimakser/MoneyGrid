package by.shimakser.moneygrid.data.local

import androidx.room.TypeConverter
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.TransactionType

/** Stores enums as their stable name string. Dates are stored as epoch-day Longs directly. */
class Converters {
    @TypeConverter fun accountTypeToString(v: AccountType): String = v.name
    @TypeConverter fun stringToAccountType(v: String): AccountType = AccountType.valueOf(v)

    @TypeConverter fun transactionTypeToString(v: TransactionType): String = v.name
    @TypeConverter fun stringToTransactionType(v: String): TransactionType = TransactionType.valueOf(v)

    @TypeConverter fun categoryTypeToString(v: CategoryType): String = v.name
    @TypeConverter fun stringToCategoryType(v: String): CategoryType = CategoryType.valueOf(v)
}
