package by.shimakser.moneygrid

import android.app.Application
import by.shimakser.moneygrid.data.backup.DataTools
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
        appScope.launch {
            DataTools.ensureDailyBackup(this@MoneyGridApplication)
            ReminderScheduler.apply(this@MoneyGridApplication, ServiceLocator.settings.current)
        }
    }
}
