package by.shimakser.moneygrid

import android.app.Application
import by.shimakser.moneygrid.data.backup.DataTools
import by.shimakser.moneygrid.data.local.DatabaseSeeder
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.reminder.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MoneyGridApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
        // Populate default categories and demo data on first launch.
        appScope.launch {
            DatabaseSeeder.seedIfEmpty(ServiceLocator.database)
            DataTools.ensureDailyBackup(this@MoneyGridApplication)
            ReminderScheduler.apply(this@MoneyGridApplication, ServiceLocator.settings.current)
        }
    }
}
