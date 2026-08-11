package com.aviel.hometasks.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.aviel.hometasks.MainActivity
import com.aviel.hometasks.R

object Notifier {

    const val CH_CHANGES = "changes"
    const val CH_SYNC = "sync"
    const val CH_LOCATION = "location"
    const val CH_REMINDER = "reminder"

    /** קבוצות התראות — כל קבוצה נערמת תחת שורת סיכום אחת */
    const val GROUP_ACTIVITY = "com.aviel.hometasks.ACTIVITY"
    const val GROUP_CHAT = "com.aviel.hometasks.CHAT"

    private const val SUMMARY_ACTIVITY = 9001
    private const val SUMMARY_CHAT = 9002

    private var counter = 100

    /** השורות האחרונות בכל קבוצה, לבניית הסיכום */
    private val lines = mutableMapOf<String, MutableList<String>>()

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_CHANGES, "עדכונים מבני הבית", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "התראה כשמישהו מוסיף, מסמן או שולח הודעה" }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_SYNC, "סנכרון ברקע", NotificationManager.IMPORTANCE_MIN)
                .apply { setShowBadge(false) }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_LOCATION, "תזכורות לפי מיקום", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "רשימת קניות ביציאה מהבית, משימות בכניסה" }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_REMINDER, "תזכורות למשימות", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "התראה כשמגיע מועד היעד של משימה" }
        )
    }

    private fun openApp(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun manager(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    private fun summaryIdFor(group: String) =
        if (group == GROUP_CHAT) SUMMARY_CHAT else SUMMARY_ACTIVITY

    private fun summaryTitleFor(group: String, count: Int) =
        if (group == GROUP_CHAT) "$count הודעות חדשות" else "$count עדכונים בבית"

    /**
     * התראה בודדת שנערמת תחת קבוצה, יחד עם שורת סיכום.
     * במקום חמש התראות נפרדות מקבלים ערימה אחת עם "5 עדכונים בבית".
     */
    fun show(ctx: Context, title: String, text: String, group: String = GROUP_ACTIVITY) {
        val bucket = lines.getOrPut(group) { mutableListOf() }
        bucket.add(text)
        if (bucket.size > 20) bucket.removeAt(0)

        val child = NotificationCompat.Builder(ctx, CH_CHANGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(group)
            .build()

        val style = NotificationCompat.InboxStyle()
        bucket.takeLast(6).forEach { style.addLine(it) }
        if (bucket.size > 6) style.setSummaryText("ועוד ${bucket.size - 6}")

        val summary = NotificationCompat.Builder(ctx, CH_CHANGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(summaryTitleFor(group, bucket.size))
            .setStyle(style)
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .setGroup(group)
            .setGroupSummary(true)
            .build()

        try {
            val nm = manager(ctx)
            nm.notify(counter++, child)
            nm.notify(summaryIdFor(group), summary)
        } catch (_: SecurityException) {
        }
    }

    /** מנקה קבוצה שלמה — נקרא כשנכנסים למסך הרלוונטי */
    fun clearGroup(ctx: Context, group: String) {
        lines[group]?.clear()
        try {
            manager(ctx).cancel(summaryIdFor(group))
        } catch (_: SecurityException) {
        }
    }

    fun clearAll(ctx: Context) {
        lines.clear()
        try {
            val nm = manager(ctx)
            nm.cancel(SUMMARY_ACTIVITY)
            nm.cancel(SUMMARY_CHAT)
        } catch (_: SecurityException) {
        }
    }

    /** תזכורת למועד יעד */
    fun showReminder(ctx: Context, title: String, text: String) {
        val n = NotificationCompat.Builder(ctx, CH_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openApp(ctx))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try {
            manager(ctx).notify(counter++, n)
        } catch (_: SecurityException) {
        }
    }

    /** התראה עם רשימה פתוחה — לרשימת קניות ביציאה מהבית */
    fun showList(ctx: Context, title: String, lines: List<String>, summary: String) {
        val style = NotificationCompat.InboxStyle().setSummaryText(summary)
        lines.take(12).forEach { style.addLine("• $it") }
        if (lines.size > 12) style.addLine("ועוד ${lines.size - 12}…")

        val n = NotificationCompat.Builder(ctx, CH_LOCATION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(style)
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try {
            manager(ctx).notify(counter++, n)
        } catch (_: SecurityException) {
        }
    }

    fun ongoing(ctx: Context): Notification =
        NotificationCompat.Builder(ctx, CH_SYNC)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("הבית שלנו")
            .setContentText("מסונכרן")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openApp(ctx))
            .build()
}
