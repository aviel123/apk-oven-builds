package com.aviel.hometasks.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.aviel.hometasks.MainActivity
import com.aviel.hometasks.R
import com.aviel.hometasks.data.Prefs
import com.aviel.hometasks.data.Repo
import com.aviel.hometasks.notify.SyncService

class TasksWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id -> render(context, manager, id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_DONE -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                val title = intent.getStringExtra(EXTRA_TASK_TITLE) ?: ""
                val prefs = Prefs(context)
                if (prefs.isConfigured) {
                    Repo(prefs.household, prefs.userId).markTaskDoneById(taskId, title)
                }
            }
            ACTION_REFRESH -> {
                try {
                    SyncService.start(context)
                } catch (e: Throwable) {
                    // אנדרואיד עשוי לחסום הפעלת שירות מהרקע — לא קריטי
                }
                refresh(context)
            }
        }
    }

    private fun render(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_tasks)

        // פתיחת האפליקציה בלחיצה על הכותרת
        views.setOnClickPendingIntent(
            R.id.widget_header,
            PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )

        // הוספה מהירה — פותח את האפליקציה ישירות על גיליון ההוספה
        views.setOnClickPendingIntent(
            R.id.widget_add,
            PendingIntent.getActivity(
                context, 3,
                Intent(context, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_OPEN_ADD, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )

        // רענון
        views.setOnClickPendingIntent(
            R.id.widget_refresh,
            PendingIntent.getBroadcast(
                context, 1,
                Intent(context, TasksWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )

        // רשימת המשימות
        val serviceIntent = Intent(context, TasksWidgetService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        views.setRemoteAdapter(R.id.widget_list, serviceIntent)
        views.setEmptyView(R.id.widget_list, R.id.widget_empty)

        // תבנית ללחיצה על פריט ברשימה
        views.setPendingIntentTemplate(
            R.id.widget_list,
            PendingIntent.getBroadcast(
                context, 2,
                Intent(context, TasksWidgetProvider::class.java).setAction(ACTION_DONE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
        )

        manager.updateAppWidget(widgetId, views)
        manager.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_list)
    }

    companion object {
        const val ACTION_DONE = "com.aviel.hometasks.WIDGET_DONE"
        const val ACTION_REFRESH = "com.aviel.hometasks.WIDGET_REFRESH"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TASK_TITLE = "task_title"

        /** קריאה מ-SyncService בכל שינוי בנתונים */
        fun refresh(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, TasksWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
                context.sendBroadcast(
                    Intent(context, TasksWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                )
            } catch (e: Throwable) {
                // אין ווידג'טים או שהמערכת חסמה — מתעלמים
            }
        }
    }
}
