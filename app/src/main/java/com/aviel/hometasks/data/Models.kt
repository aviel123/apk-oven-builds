package com.aviel.hometasks.data

import com.google.firebase.firestore.Exclude

/** חבר בית — כל מכשיר רושם את עצמו פעם אחת ומעדכן lastSeen */
data class Member(
    @get:Exclude var id: String = "",
    val name: String = "",
    /** תמונת פרופיל — מזהה מסמך באוסף photos */
    val photoId: String = "",
    val joinedAt: Long = 0L,
    val lastSeen: Long = 0L
)

data class Task(
    @get:Exclude var id: String = "",
    val title: String = "",
    val done: Boolean = false,
    /** מזהה החבר שהמשימה שויכה אליו. ריק = לא משויך */
    val assignedTo: String = "",
    /** מועד יעד במילישניות. 0 = ללא מועד */
    val dueAt: Long = 0L,
    /** 1 = קל, 2 = רגיל, 3 = כבד. משפיע על הסטטיסטיקה */
    val weight: Int = 2,
    /** מזהה מסמך התמונה באוסף photos. ריק = אין תמונה */
    val photoId: String = "",
    /** רשומת ההיסטוריה שנוצרה בסימון. נמחקת אם מבטלים. */
    val historyId: String = "",
    /** add / done / done_photo / undone / edit / assign — משמש להתראות */
    val lastAction: String = "",
    val doneBy: String = "",
    val doneAt: Long = 0L,
    val createdBy: String = "",
    val createdAt: Long = 0L,
    val updatedBy: String = ""
)

data class ShoppingItem(
    @get:Exclude var id: String = "",
    val title: String = "",
    /** ריק = לזהות אוטומטית לפי שם המוצר */
    val category: String = "",
    /** לאיזו רשימה הפריט שייך (סופר / בית מרקחת / ...) */
    val listName: String = "סופר",
    val bought: Boolean = false,
    val assignedTo: String = "",
    val lastAction: String = "",
    val boughtBy: String = "",
    val createdBy: String = "",
    val createdAt: Long = 0L,
    val updatedBy: String = ""
)

data class RecurringTask(
    @get:Exclude var id: String = "",
    val title: String = "",
    val intervalDays: Int = 7,
    val assignedTo: String = "",
    val weight: Int = 2,
    val photoId: String = "",
    /** משימה מושהית לא מוצגת כפעילה, אבל לא נמחקת */
    val active: Boolean = true,
    val lastAction: String = "",
    val nextDue: Long = 0L,
    val lastDoneBy: String = "",
    val lastDoneAt: Long = 0L,
    /** המצב לפני הביצוע האחרון — מאפשר לבטל */
    val prevNextDue: Long = 0L,
    val prevLastDoneBy: String = "",
    val prevLastDoneAt: Long = 0L,
    val historyId: String = "",
    val createdBy: String = "",
    val updatedBy: String = ""
)

data class HistoryEntry(
    @get:Exclude var id: String = "",
    val who: String = "",
    val what: String = "",
    val type: String = "",
    val photoId: String = "",
    val weight: Int = 2,
    val at: Long = 0L
)

/** הודעת צ'אט בין בני הזוג */
data class ChatMessage(
    @get:Exclude var id: String = "",
    val who: String = "",
    val text: String = "",
    val at: Long = 0L,
    /** "" / "task" / "shopping" — האם ההודעה כבר הומרה */
    val convertedTo: String = ""
)
