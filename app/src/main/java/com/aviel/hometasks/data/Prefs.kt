package com.aviel.hometasks.data

import android.content.Context
import java.util.UUID

class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("hometasks", Context.MODE_PRIVATE)

    /**
     * מזהה ייחודי וקבוע. נוצר פעם אחת, אבל ניתן לשחזור:
     * בהתקנה מחדש אפשר לבחור זהות קיימת מהבית ולהחזיר את כל ההיסטוריה.
     */
    var userId: String
        get() {
            sp.getString("userId", null)?.let { return it }
            val id = UUID.randomUUID().toString().replace("-", "").take(12)
            sp.edit().putString("userId", id).apply()
            return id
        }
        set(v) { sp.edit().putString("userId", v).apply() }

    var userName: String
        get() = sp.getString("userName", "") ?: ""
        set(v) { sp.edit().putString("userName", v.trim()).apply() }

    var household: String
        get() = sp.getString("household", "") ?: ""
        set(v) { sp.edit().putString("household", v.trim().uppercase()).apply() }

    /** "system" / "light" / "dark" */
    var themeMode: String
        get() = sp.getString("themeMode", "system") ?: "system"
        set(v) { sp.edit().putString("themeMode", v).apply() }

    /** צבעים לפי טפט המכשיר (Material You), אנדרואיד 12 ומעלה */
    var dynamicColor: Boolean
        get() = sp.getBoolean("dynamicColor", false)
        set(v) { sp.edit().putBoolean("dynamicColor", v).apply() }

    /** חותמת הזמן של ההודעה האחרונה שנקראה בצ'אט */
    var chatSeenAt: Long
        get() = sp.getLong("chatSeenAt", 0L)
        set(v) { sp.edit().putLong("chatSeenAt", v).apply() }

    // ---------- מיקום הבית (geofence) ----------

    /** נשמר כ-bits כדי לא לאבד דיוק כמו ב-Float */
    var homeLat: Double
        get() = java.lang.Double.longBitsToDouble(sp.getLong("homeLat", 0L))
        set(v) { sp.edit().putLong("homeLat", java.lang.Double.doubleToRawLongBits(v)).apply() }

    var homeLng: Double
        get() = java.lang.Double.longBitsToDouble(sp.getLong("homeLng", 0L))
        set(v) { sp.edit().putLong("homeLng", java.lang.Double.doubleToRawLongBits(v)).apply() }

    var homeRadius: Float
        get() = sp.getFloat("homeRadius", 150f)
        set(v) { sp.edit().putFloat("homeRadius", v).apply() }

    var geofenceEnabled: Boolean
        get() = sp.getBoolean("geofenceEnabled", false)
        set(v) { sp.edit().putBoolean("geofenceEnabled", v).apply() }

    /** המצב האחרון שדווח על ידי ה-geofence */
    var atHome: Boolean
        get() = sp.getBoolean("atHome", true)
        set(v) { sp.edit().putBoolean("atHome", v).apply() }

    val hasHomeLocation: Boolean
        get() = homeLat != 0.0 || homeLng != 0.0

    val isConfigured: Boolean
        get() = household.isNotEmpty() && userName.isNotEmpty()

    fun reset() {
        sp.edit().remove("household").remove("userName").apply()
    }
}
