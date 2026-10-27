package by.shimakser.moneygrid.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import by.shimakser.moneygrid.data.settings.AppSettings
import java.util.Calendar

object ReminderScheduler {

    fun apply(context: Context, settings: AppSettings) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pending(context)
        if (!settings.notificationsEnabled) {
            alarmManager.cancel(pending)
            return
        }
        val trigger = nextTrigger(settings.notificationMinutes)
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            trigger,
            AlarmManager.INTERVAL_DAY,
            pending,
        )
    }

    private fun nextTrigger(minutesOfDay: Int): Long {
        val hour = (minutesOfDay / 60).coerceIn(0, 23)
        val minute = (minutesOfDay % 60).coerceIn(0, 59)
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis
    }

    private fun pending(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private const val REQUEST = 42
}
