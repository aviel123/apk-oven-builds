package com.aviel.hometasks.notify

/**
 * מה פתוח מול המשתמש כרגע.
 * SyncService רץ באותו תהליך, ולכן יכול לבדוק את זה לפני שהוא מקפיץ התראה —
 * אין טעם להתריע על הודעה שקוראים בדיוק עכשיו.
 */
object AppPresence {
    @Volatile
    var chatOpen: Boolean = false

    @Volatile
    var appInForeground: Boolean = false
}
