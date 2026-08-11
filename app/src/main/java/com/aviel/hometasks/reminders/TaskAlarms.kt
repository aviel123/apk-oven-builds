package com.aviel.hometasks.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * תזכורות מקומיות למשימות עם מועד יעד.
 *
 * כל מכשיר קובע לעצמו את ההתראות מתוך הנתונים המסונכרנים,
 * כך שמשימה משותפת מתריעה אצל שניכם בלי שרת באמצע.
 */
object TaskAlarms {

    const val ACTION = "com.aviel.hometasks.TASK_REMINDER"
    const val EXTRA_TITLE = "title"
    const val EXTRA_ID = "id"
    const val EXTRA_SHARED = "shared"

    private fun manager(context: Context): AlarmManager =
        context.getSystemService(AlarmManager::class.java)

    private fun intentFor(context: Context, taskId: String, title: String, shared: Boolean) =
        PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            Intent(context, ReminderReceiver::class.java)
                .setAction(ACTION)
                .putExtra(EXTRA_ID, taskId)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_SHARED, shared),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun schedule(context: Context, taskId: String, title: String, whenMs: Long, shared: Boolean) {
        if (whenMs <= System.currentTimeMillis()) return
        val pi = intentFor(context, taskId, title, shared)
        val am = manager(context)
        try {
            val exactAllowed =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms()
                else true
            if (exactAllowed) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
            } else {
                // בלי הרשאת שעון מדויק — התראה בחלון של כרבע שעה, עדיף מכלום
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
            }
        } catch (e: SecurityException) {
            Log.e("HomeTasks", "alarm scheduling denied", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
        }
    }

    fun cancel(context: Context, taskId: String) {
        manager(context).cancel(intentFor(context, taskId, "", false))
    }
}
