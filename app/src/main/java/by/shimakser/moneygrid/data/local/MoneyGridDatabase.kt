package by.shimakser.moneygrid.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import by.shimakser.moneygrid.data.local.dao.AccountDao
import by.shimakser.moneygrid.data.local.dao.BudgetDao
import by.shimakser.moneygrid.data.local.dao.CategoryDao
import by.shimakser.moneygrid.data.local.dao.ExchangeRateDao
import by.shimakser.moneygrid.data.local.dao.GoalDao
import by.shimakser.moneygrid.data.local.dao.MonthRateDao
import by.shimakser.moneygrid.data.local.dao.PlanDao
import by.shimakser.moneygrid.data.local.dao.TransactionDao
import by.shimakser.moneygrid.data.local.entity.AccountEntity
import by.shimakser.moneygrid.data.local.entity.BudgetEntity
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.local.entity.GoalAccountEntity
import by.shimakser.moneygrid.data.local.entity.GoalEntity
import by.shimakser.moneygrid.data.local.entity.MonthRateEntity
import by.shimakser.moneygrid.data.local.entity.PlanEntity
import by.shimakser.moneygrid.data.local.entity.TransactionEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        ExchangeRateEntity::class,
        PlanEntity::class,
        GoalEntity::class,
        GoalAccountEntity::class,
        MonthRateEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class MoneyGridDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun exchangeRateDao(): ExchangeRateDao
    abstract fun planDao(): PlanDao
    abstract fun goalDao(): GoalDao
    abstract fun monthRateDao(): MonthRateDao

    companion object {
        const val NAME = "moneygrid.db"
    }
}
