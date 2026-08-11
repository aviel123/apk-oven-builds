package com.aviel.hometasks.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.aviel.hometasks.data.Prefs
import com.aviel.hometasks.data.TaskCache
import com.aviel.hometasks.notify.Notifier
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

/**
 * מגיב לכניסה ויציאה מאזור הבית.
 * יציאה → תזכורת עם רשימת הקניות. כניסה → סיכום המשימות הפתוחות.
 */
class GeofenceReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION = "com.aviel.hometasks.GEOFENCE"
    }


    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) {
            Log.e("HomeTasks", "geofence error ${event.errorCode}")
            return
        }

        val prefs = Prefs(context)

        when (event.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_EXIT -> {
                prefs.atHome = false
                val shopping = TaskCache.loadShopping(context)
                if (shopping.isNotEmpty()) {
                    Notifier.showList(
                        context,
                        title = "יצאת מהבית — רשימת קניות",
                        lines = shopping,
                        summary = "${shopping.size} פריטים ברשימה"
                    )
                }
            }

            Geofence.GEOFENCE_TRANSITION_ENTER -> {
                prefs.atHome = true
                val tasks = TaskCache.load(context).map { it.title }
                if (tasks.isNotEmpty()) {
                    Notifier.showList(
                        context,
                        title = "הגעת הביתה",
                        lines = tasks,
                        summary = "${tasks.size} משימות ממתינות"
                    )
                }
            }
        }
    }
}
