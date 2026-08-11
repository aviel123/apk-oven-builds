package com.aviel.hometasks.location

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.aviel.hometasks.data.Prefs
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

object HomeGeofence {

    const val ID = "home"
    private const val TAG = "HomeTasks"

    private fun client(context: Context): GeofencingClient =
        LocationServices.getGeofencingClient(context.applicationContext)

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, GeofenceReceiver::class.java)
            .setAction(GeofenceReceiver.ACTION)
        return PendingIntent.getBroadcast(
            context, 42, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }

    fun hasForegroundPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasBackgroundPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        else true

    /** רושם geofence סביב הבית. מחזיר false אם אין הרשאות או שהרישום נכשל. */
    fun register(context: Context, onResult: (Boolean, String?) -> Unit = { _, _ -> }) {
        val prefs = Prefs(context)
        if (!prefs.hasHomeLocation) {
            onResult(false, "לא הוגדר מיקום בית")
            return
        }
        if (!hasForegroundPermission(context) || !hasBackgroundPermission(context)) {
            onResult(false, "חסרה הרשאת מיקום")
            return
        }

        val geofence = Geofence.Builder()
            .setRequestId(ID)
            .setCircularRegion(prefs.homeLat, prefs.homeLng, prefs.homeRadius)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
            .setLoiteringDelay(60_000)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofence(geofence)
            .build()

        try {
            client(context).addGeofences(request, pendingIntent(context))
                .addOnSuccessListener {
                    prefs.geofenceEnabled = true
                    onResult(true, null)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "geofence registration failed", e)
                    onResult(false, e.message)
                }
        } catch (e: SecurityException) {
            onResult(false, "הרשאת מיקום נדחתה")
        }
    }

    fun remove(context: Context) {
        try {
            client(context).removeGeofences(pendingIntent(context))
        } catch (e: Throwable) {
            Log.e(TAG, "geofence removal failed", e)
        }
        Prefs(context).geofenceEnabled = false
    }
}
