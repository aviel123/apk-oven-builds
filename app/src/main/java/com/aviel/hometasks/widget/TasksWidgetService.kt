package com.aviel.hometasks.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.aviel.hometasks.R
import android.content.res.Configuration
import com.aviel.hometasks.data.TaskCache
import com.aviel.hometasks.ui.MemberColors

class TasksWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        TasksFactory(applicationContext)
}

private class TasksFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<TaskCache.Item> = emptyList()

    override fun onCreate() {
        items = TaskCache.load(context)
    }

    override fun onDataSetChanged() {
        items = TaskCache.load(context)
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = items[position]
        val views = RemoteViews(context.packageName, R.layout.widget_task_item)
        views.setTextViewText(R.id.item_title, item.title)

        if (item.assignee.isEmpty()) {
            views.setViewVisibility(R.id.item_assignee, android.view.View.GONE)
        } else {
            views.setViewVisibility(R.id.item_assignee, android.view.View.VISIBLE)
            views.setTextViewText(R.id.item_assignee, item.assignee)
            // אותו צבע שיש לאדם הזה בתוך האפליקציה
            val dark = (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            views.setTextColor(
                R.id.item_assignee,
                MemberColors.argb(item.assigneeId, dark)
            )
        }

        views.setOnClickFillInIntent(
            R.id.item_root,
            Intent()
                .putExtra(TasksWidgetProvider.EXTRA_TASK_ID, item.id)
                .putExtra(TasksWidgetProvider.EXTRA_TASK_TITLE, item.title)
        )
        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = items[position].id.hashCode().toLong()
    override fun hasStableIds(): Boolean = true
}
