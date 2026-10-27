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
            .addMigrations(MIGRATION_2_3)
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
}
