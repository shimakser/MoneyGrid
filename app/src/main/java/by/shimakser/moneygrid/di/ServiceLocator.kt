package by.shimakser.moneygrid.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import by.shimakser.moneygrid.data.local.MoneyGridDatabase
import by.shimakser.moneygrid.data.repository.MoneyRepository
import by.shimakser.moneygrid.data.settings.SettingsStore

/**
 * Minimal manual dependency container. Good enough while the app is small; can
 * be replaced by Hilt later without touching call sites much (they only read
 * [repository]).
 */
object ServiceLocator {

    private lateinit var appContext: Context

    lateinit var settings: SettingsStore
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
        settings = SettingsStore(appContext)
    }

    fun context(): Context = appContext

    val database: MoneyGridDatabase by lazy {
        Room.databaseBuilder(appContext, MoneyGridDatabase::class.java, MoneyGridDatabase.NAME)
            .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    val repository: MoneyRepository by lazy { MoneyRepository(database) }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS plans (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    type TEXT NOT NULL,
                    title TEXT NOT NULL,
                    amountMinor INTEGER NOT NULL,
                    currency TEXT NOT NULL,
                    categoryId INTEGER,
                    periodKey INTEGER NOT NULL,
                    note TEXT,
                    done INTEGER NOT NULL
                )
                """.trimIndent(),
            )
        }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS goals (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    targetMinor INTEGER NOT NULL,
                    currency TEXT NOT NULL,
                    contributions TEXT NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS goal_accounts (
                    goalId INTEGER NOT NULL,
                    accountId INTEGER NOT NULL,
                    PRIMARY KEY(goalId, accountId),
                    FOREIGN KEY(goalId) REFERENCES goals(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_goal_accounts_accountId ON goal_accounts(accountId)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS month_rates (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    periodKey INTEGER NOT NULL,
                    currency TEXT NOT NULL,
                    bynPerUnit REAL NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_month_rates_periodKey_currency ON month_rates(periodKey, currency)",
            )
        }
    }

    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE categories ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE categories ADD COLUMN currency TEXT NOT NULL DEFAULT 'BYN'")
        }
    }

    private val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE accounts ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE accounts ADD COLUMN includeInTotal INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE accounts ADD COLUMN creditLimitMinor INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE accounts ADD COLUMN owedMinor INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE accounts ADD COLUMN goalMinor INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE accounts ADD COLUMN countAsExpense INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE accounts SET includeInTotal = 0 WHERE type != 'REGULAR'")
            db.execSQL("UPDATE accounts SET countAsExpense = 1 WHERE type = 'DEBT'")
        }
    }
}
