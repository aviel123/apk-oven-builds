package com.aviel.hometasks.ui

import android.graphics.Bitmap

/** מטמון תמונות בזיכרון, משותף לתמונות ביצוע ולתמונות פרופיל */
internal object PhotoCache {
    private val cache = mutableMapOf<String, Bitmap>()

    fun get(id: String): Bitmap? = cache[id]

    fun put(id: String, bmp: Bitmap) {
        if (cache.size > 60) cache.clear()
        cache[id] = bmp
    }

    fun drop(id: String) {
        cache.remove(id)
    }
}
