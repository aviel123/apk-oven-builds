package com.aviel.hometasks.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aviel.hometasks.notify.Notifier

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TaskAlarms.ACTION) return
        val title = intent.getStringExtra(TaskAlarms.EXTRA_TITLE) ?: return
        val shared = intent.getBooleanExtra(TaskAlarms.EXTRA_SHARED, false)
        Notifier.showReminder(
            context,
            title = if (shared) "הגיע הזמן — משותף" else "הגיע הזמן",
            text = title
        )
    }
}
