package com.aviel.hometasks.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * מטמון מקומי של המשימות הפתוחות, כדי שהווידג'ט יוכל להציג משהו
 * מיד בלי להמתין לרשת. נכתב על ידי SyncService בכל שינוי ב-Firestore.
 */
object TaskCache {

    data class Item(
        val id: String,
        val title: String,
        val assignee: String,
        val assigneeId: String = ""
    )

    private const val KEY = "widget_tasks"
    private const val KEY_SHOPPING = "cached_shopping"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("hometasks", Context.MODE_PRIVATE)

    fun save(context: Context, items: List<Item>) {
        val arr = JSONArray()
        items.take(50).forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("assignee", item.assignee)
                    .put("assigneeId", item.assigneeId)
            )
        }
        prefs(context).edit().putString(KEY, arr.toString()).apply()
    }

    /** רשימת הקניות שטרם נקנו — משמשת את התזכורת ביציאה מהבית */
    fun saveShopping(context: Context, titles: List<String>) {
        val arr = JSONArray()
        titles.take(60).forEach { arr.put(it) }
        prefs(context).edit().putString(KEY_SHOPPING, arr.toString()).apply()
    }

    fun loadShopping(context: Context): List<String> = try {
        val raw = prefs(context).getString(KEY_SHOPPING, null) ?: return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { arr.getString(it) }
    } catch (e: Throwable) {
        emptyList()
    }

    fun load(context: Context): List<Item> = try {
        val raw = prefs(context).getString(KEY, null) ?: return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Item(
                o.optString("id"),
                o.optString("title"),
                o.optString("assignee"),
                o.optString("assigneeId")
            )
        }
    } catch (e: Throwable) {
        emptyList()
    }
}
