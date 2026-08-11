package com.aviel.hometasks.data

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.TimeUnit

class Repo(private val household: String, private val me: String) {

    /** me = מזהה ייחודי קבוע (Prefs.userId), לא שם תצוגה */

    private val db = FirebaseFirestore.getInstance()

    private fun col(name: String): CollectionReference =
        db.collection("households").document(household).collection(name)

    // ---------- חברי הבית (הגישור בין המכשירים) ----------

    /** רושם את המכשיר הזה כחבר בבית ומעדכן שהוא פעיל */
    fun registerMember(name: String) {
        col("members").document(me).set(
            mapOf(
                "name" to name,
                "joinedAt" to System.currentTimeMillis(),
                "lastSeen" to System.currentTimeMillis()
            ),
            com.google.firebase.firestore.SetOptions.merge()
        ).addOnFailureListener { e ->
            Diagnostics.report("רישום כחבר בית נכשל", e)
        }.addOnSuccessListener {
            Diagnostics.lastError = null
        }
    }

    /** שמירת תמונת פרופיל */
    fun setMyPhoto(base64: String, onDone: (Boolean) -> Unit = {}) {
        col("photos").add(
            mapOf("data" to base64, "by" to me, "at" to System.currentTimeMillis())
        ).addOnSuccessListener { ref ->
            col("members").document(me).set(
                mapOf("photoId" to ref.id),
                com.google.firebase.firestore.SetOptions.merge()
            )
            onDone(true)
        }.addOnFailureListener { e ->
            Diagnostics.report("שמירת התמונה נכשלה", e)
            onDone(false)
        }
    }

    fun clearMyPhoto() {
        col("members").document(me).set(
            mapOf("photoId" to ""),
            com.google.firebase.firestore.SetOptions.merge()
        )
    }

    /** מפה של מזהה → שם תצוגה, מתעדכנת בזמן אמת */
    fun memberNames(): Flow<Map<String, String>> = callbackFlow {
        val reg = col("members").addSnapshotListener { snap, err ->
            if (err != null) Diagnostics.report("קריאת חברי הבית נכשלה", err)
            if (snap == null) return@addSnapshotListener
            trySend(snap.documents.associate { d -> d.id to (d.getString("name") ?: "?") })
        }
        awaitClose { reg.remove() }
    }

    /** מחיקת רשומת היסטוריה בודדת — תיקון ידני של רישום שגוי */
    fun deleteHistoryEntry(id: String) {
        col("history").document(id).delete()
            .addOnFailureListener { e -> Diagnostics.report("מחיקת הרשומה נכשלה", e) }
    }

    /** קריאה חד-פעמית — משמשת את שחזור הזהות לפני שמצטרפים */
    fun fetchMembersOnce(onResult: (List<Member>) -> Unit) {
        col("members").get()
            .addOnSuccessListener { snap ->
                onResult(snap.documents.mapNotNull { d ->
                    d.toObject(Member::class.java)?.also { it.id = d.id }
                })
            }
            .addOnFailureListener { e ->
                Diagnostics.report("קריאת חברי הבית נכשלה", e)
                onResult(emptyList())
            }
    }

    fun members(): Flow<List<Member>> = listen<Member>(
        "members",
        setId = { m, id -> m.id = id },
        sort = { list -> list.sortedBy { it.joinedAt } }
    )

    // ---------- שם המשפחה / הבית ----------

    /** נשמר ב-meta/info כדי לא לדרוש שינוי ב-Rules */
    fun houseName(): Flow<String> = callbackFlow {
        val reg = col("meta").document("info").addSnapshotListener { snap, err ->
            if (err != null) Diagnostics.report("קריאת שם הבית נכשלה", err)
            trySend(snap?.getString("name") ?: "")
        }
        awaitClose { reg.remove() }
    }

    fun setHouseName(name: String) {
        col("meta").document("info").set(
            mapOf("name" to name),
            com.google.firebase.firestore.SetOptions.merge()
        ).addOnFailureListener { e -> Diagnostics.report("שמירת שם הבית נכשלה", e) }
    }

    /** שינוי שם התצוגה שלי — המזהה נשאר אותו מזהה */
    fun setMyName(name: String) {
        col("members").document(me).set(
            mapOf("name" to name),
            com.google.firebase.firestore.SetOptions.merge()
        ).addOnFailureListener { e -> Diagnostics.report("שמירת השם נכשלה", e) }
    }

    // ---------- generic ----------

    private inline fun <reified T : Any> listen(
        name: String,
        crossinline setId: (T, String) -> Unit,
        crossinline sort: (List<T>) -> List<T>
    ): Flow<List<T>> = callbackFlow {
        val reg = col(name).addSnapshotListener { snap, err ->
            if (err != null) Diagnostics.report("קריאה מ-$name נכשלה", err)
            if (snap == null) return@addSnapshotListener
            val list = snap.documents.mapNotNull { d ->
                d.toObject(T::class.java)?.also { setId(it, d.id) }
            }
            trySend(sort(list))
        }
        awaitClose { reg.remove() }
    }

    fun delete(collection: String, id: String) {
        col(collection).document(id).delete()
    }

    // ---------- tasks ----------

    fun tasks(): Flow<List<Task>> = listen<Task>(
        "tasks",
        setId = { t, id -> t.id = id },
        sort = { list -> list.sortedWith(compareBy({ it.done }, { -it.createdAt })) }
    )

    fun addTask(
        title: String,
        assignedTo: String = "",
        dueAt: Long = 0L,
        weight: Int = 2
    ) {
        col("tasks").add(
            Task(
                title = title,
                assignedTo = assignedTo,
                dueAt = dueAt,
                weight = weight,
                lastAction = "add",
                createdBy = me,
                createdAt = System.currentTimeMillis(),
                updatedBy = me
            )
        )
    }

    /** עריכת כותרת ו/או שיוך. משימות לא נמחקות — רק נערכות. */
    fun updateTask(
        id: String,
        title: String? = null,
        assignedTo: String? = null,
        dueAt: Long? = null,
        weight: Int? = null
    ) {
        val fields = mutableMapOf<String, Any>("updatedBy" to me)
        title?.let { fields["title"] = it }
        assignedTo?.let { fields["assignedTo"] = it }
        dueAt?.let { fields["dueAt"] = it }
        weight?.let { fields["weight"] = it }
        fields["lastAction"] = when {
            assignedTo != null && title == null -> "assign"
            dueAt != null && title == null -> "schedule"
            else -> "edit"
        }
        col("tasks").document(id).update(fields)
            .addOnFailureListener { e -> Diagnostics.report("עדכון המשימה נכשל", e) }
    }

    fun toggleTask(t: Task) {
        if (t.done) {
            undoTaskCompletion(t.id)
            return
        }
        col("tasks").document(t.id).update(
            mapOf(
                "done" to true,
                "doneBy" to me,
                "doneAt" to System.currentTimeMillis(),
                "lastAction" to "done",
                "updatedBy" to me
            )
        )
        logHistoryTracked("משימה", t.title, t.weight) { historyId ->
            col("tasks").document(t.id).update("historyId", historyId)
        }
    }

    /**
     * ביטול סימון. קורא את המסמך העדכני כדי לתפוס את historyId
     * גם אם הוא נכתב אחרי שהמסך צילם את המשימה.
     */
    fun undoTaskCompletion(taskId: String) {
        val doc = col("tasks").document(taskId)
        doc.get()
            .addOnFailureListener { e -> Diagnostics.report("ביטול הסימון נכשל", e) }
            .addOnSuccessListener { d ->
            val historyId = d.getString("historyId").orEmpty()
            if (historyId.isNotEmpty()) {
                col("history").document(historyId).delete()
                    .addOnFailureListener { e ->
                        Diagnostics.report("מחיקת רשומת ההיסטוריה נכשלה", e)
                    }
            } else {
                // רשומות ישנות מלפני התיקון — מחיקה לפי התאמה אחרונה
                deleteRecentHistoryFallback("משימה", d.getString("title").orEmpty())
            }
            doc.update(
                mapOf(
                    "done" to false,
                    "doneBy" to "",
                    "doneAt" to 0L,
                    "historyId" to "",
                    "photoId" to "",
                    "lastAction" to "undone",
                    "updatedBy" to me
                )
            )
        }
    }

    /**
     * גיבוי לרשומות שנוצרו לפני שהתחלנו לשמור historyId.
     * לא מסננים לפי מי ביצע — כי מי שמבטל אינו בהכרח מי שסימן.
     */
    private fun deleteRecentHistoryFallback(type: String, what: String) {
        if (what.isBlank()) return
        col("history")
            .whereEqualTo("type", type)
            .whereEqualTo("what", what)
            .get()
            .addOnSuccessListener { snap ->
                val newest = snap.documents.maxByOrNull { it.getLong("at") ?: 0L }
                if (newest == null) {
                    Diagnostics.report("לא נמצאה רשומת היסטוריה למחיקה", null)
                    return@addOnSuccessListener
                }
                newest.reference.delete()
                    .addOnFailureListener { e ->
                        Diagnostics.report("מחיקת רשומת ההיסטוריה נכשלה", e)
                    }
            }
            .addOnFailureListener { e ->
                Diagnostics.report("חיפוש רשומת ההיסטוריה נכשל", e)
            }
    }

    /** סימון כבוצע לפי מזהה בלבד — משמש את הווידג'ט */
    fun markTaskDoneById(id: String, title: String) {
        val now = System.currentTimeMillis()
        col("tasks").document(id).update(
            mapOf(
                "done" to true,
                "doneBy" to me,
                "doneAt" to now,
                "lastAction" to "done",
                "updatedBy" to me
            )
        ).addOnFailureListener { e -> Diagnostics.report("סימון המשימה נכשל", e) }
        logHistory("משימה", title)
    }

    // ---------- shopping ----------

    fun shopping(): Flow<List<ShoppingItem>> = listen<ShoppingItem>(
        "shopping",
        setId = { s, id -> s.id = id },
        sort = { list -> list.sortedWith(compareBy({ it.bought }, { -it.createdAt })) }
    )

    fun addShopping(
        title: String,
        assignedTo: String = "",
        category: String = "",
        listName: String = "סופר"
    ) {
        col("shopping").add(
            ShoppingItem(
                title = title,
                category = category,
                listName = listName,
                assignedTo = assignedTo,
                lastAction = "add",
                createdBy = me,
                createdAt = System.currentTimeMillis(),
                updatedBy = me
            )
        )
    }

    fun toggleShopping(s: ShoppingItem) {
        if (s.bought) {
            undoShoppingPurchase(s.id)
            return
        }
        col("shopping").document(s.id).update(
            mapOf(
                "bought" to true,
                "boughtBy" to me,
                "lastAction" to "bought",
                "updatedBy" to me
            )
        )
        logHistoryTracked("קנייה", s.title, 1) { historyId ->
            col("shopping").document(s.id).update("historyId", historyId)
        }
    }

    fun undoShoppingPurchase(itemId: String) {
        val doc = col("shopping").document(itemId)
        doc.get().addOnSuccessListener { d ->
            val historyId = d.getString("historyId").orEmpty()
            if (historyId.isNotEmpty()) {
                col("history").document(historyId).delete()
                    .addOnFailureListener { e ->
                        Diagnostics.report("מחיקת רשומת ההיסטוריה נכשלה", e)
                    }
            } else {
                deleteRecentHistoryFallback("קנייה", d.getString("title").orEmpty())
            }
            doc.update(
                mapOf(
                    "bought" to false,
                    "boughtBy" to "",
                    "historyId" to "",
                    "lastAction" to "unbought",
                    "updatedBy" to me
                )
            )
        }
    }

    /** הוספה מרוכזת — משמשת את הרשימה הקבועה */
    fun addShoppingBulk(titles: List<String>, listName: String = "סופר") {
        val now = System.currentTimeMillis()
        titles.forEach { title ->
            col("shopping").add(
                ShoppingItem(
                    title = title,
                    listName = listName,
                    lastAction = "add",
                    createdBy = me,
                    createdAt = now,
                    updatedBy = me
                )
            )
        }
    }

    fun updateShopping(
        id: String,
        title: String? = null,
        assignedTo: String? = null,
        category: String? = null,
        listName: String? = null
    ) {
        val fields = mutableMapOf<String, Any>("updatedBy" to me, "lastAction" to "edit")
        title?.let { fields["title"] = it }
        assignedTo?.let { fields["assignedTo"] = it }
        category?.let { fields["category"] = it }
        listName?.let { fields["listName"] = it }
        col("shopping").document(id).update(fields)
            .addOnFailureListener { e -> Diagnostics.report("עדכון המוצר נכשל", e) }
    }

    fun clearBought(items: List<ShoppingItem>) {
        items.filter { it.bought }.forEach { col("shopping").document(it.id).delete() }
    }

    // ---------- recurring ----------

    fun recurring(): Flow<List<RecurringTask>> = listen<RecurringTask>(
        "recurring",
        setId = { r, id -> r.id = id },
        sort = { list -> list.sortedBy { it.nextDue } }
    )

    fun addRecurring(
        title: String,
        intervalDays: Int,
        assignedTo: String = "",
        weight: Int = 2
    ) {
        col("recurring").add(
            RecurringTask(
                title = title,
                intervalDays = intervalDays,
                assignedTo = assignedTo,
                weight = weight,
                active = true,
                lastAction = "add",
                nextDue = System.currentTimeMillis(),
                createdBy = me,
                updatedBy = me
            )
        )
    }

    fun markRecurringDone(r: RecurringTask) {
        val now = System.currentTimeMillis()
        col("recurring").document(r.id).update(
            mapOf(
                "nextDue" to now + TimeUnit.DAYS.toMillis(r.intervalDays.toLong()),
                "lastDoneBy" to me,
                "lastDoneAt" to now,
                // שומרים את המצב הקודם כדי שאפשר יהיה לחזור אליו
                "prevNextDue" to r.nextDue,
                "prevLastDoneBy" to r.lastDoneBy,
                "prevLastDoneAt" to r.lastDoneAt,
                "lastAction" to "done",
                "updatedBy" to me
            )
        )
        logHistoryTracked("משימה חוזרת", r.title, r.weight) { historyId ->
            col("recurring").document(r.id).update("historyId", historyId)
        }
    }

    /** מבטל את הביצוע האחרון של משימה חוזרת ומוחק את רשומת ההיסטוריה */
    fun undoRecurringCompletion(recurringId: String) {
        val doc = col("recurring").document(recurringId)
        doc.get()
            .addOnFailureListener { e -> Diagnostics.report("ביטול הביצוע נכשל", e) }
            .addOnSuccessListener { d ->
                val historyId = d.getString("historyId").orEmpty()
                if (historyId.isNotEmpty()) {
                    col("history").document(historyId).delete()
                        .addOnFailureListener { e ->
                            Diagnostics.report("מחיקת רשומת ההיסטוריה נכשלה", e)
                        }
                } else {
                    deleteRecentHistoryFallback("משימה חוזרת", d.getString("title").orEmpty())
                }
                doc.update(
                    mapOf(
                        "nextDue" to (d.getLong("prevNextDue") ?: 0L),
                        "lastDoneBy" to d.getString("prevLastDoneBy").orEmpty(),
                        "lastDoneAt" to (d.getLong("prevLastDoneAt") ?: 0L),
                        "prevNextDue" to 0L,
                        "prevLastDoneBy" to "",
                        "prevLastDoneAt" to 0L,
                        "historyId" to "",
                        "photoId" to "",
                        "lastAction" to "undone",
                        "updatedBy" to me
                    )
                )
            }
    }

    fun updateRecurring(
        id: String,
        title: String? = null,
        intervalDays: Int? = null,
        assignedTo: String? = null
    ) {
        val fields = mutableMapOf<String, Any>("updatedBy" to me, "lastAction" to "edit")
        title?.let { fields["title"] = it }
        intervalDays?.let { fields["intervalDays"] = it }
        assignedTo?.let { fields["assignedTo"] = it }
        col("recurring").document(id).update(fields)
            .addOnFailureListener { e -> Diagnostics.report("עדכון המשימה החוזרת נכשל", e) }
    }

    /** במקום מחיקה — השהיה. הנתונים נשמרים. */
    fun setRecurringActive(id: String, active: Boolean) {
        col("recurring").document(id).update(
            mapOf(
                "active" to active,
                "lastAction" to if (active) "resume" else "pause",
                "updatedBy" to me
            )
        ).addOnFailureListener { e -> Diagnostics.report("שינוי מצב המשימה נכשל", e) }
    }

    // ---------- צ'אט ----------

    fun chat(limit: Long = 200): Flow<List<ChatMessage>> = callbackFlow {
        val reg = col("chat")
            .orderBy("at", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) Diagnostics.report("קריאת הצ'אט נכשלה", err)
                if (snap == null) return@addSnapshotListener
                trySend(
                    snap.documents.mapNotNull { d ->
                        d.toObject(ChatMessage::class.java)?.also { it.id = d.id }
                    }.sortedBy { it.at }
                )
            }
        awaitClose { reg.remove() }
    }

    /**
     * סימון "מקליד עכשיו".
     * נכתב מווסת — פעם בכמה שניות בלבד — כדי לא לבזבז כתיבות.
     */
    fun setTyping(active: Boolean) {
        col("typing").document(me)
            .set(mapOf("at" to if (active) System.currentTimeMillis() else 0L))
    }

    /** מזהה → מתי דיווח לאחרונה שהוא מקליד */
    fun typing(): Flow<Map<String, Long>> = callbackFlow {
        val reg = col("typing").addSnapshotListener { snap, _ ->
            if (snap == null) return@addSnapshotListener
            trySend(snap.documents.associate { d -> d.id to (d.getLong("at") ?: 0L) })
        }
        awaitClose { reg.remove() }
    }

    fun sendChat(text: String) {
        col("chat").add(
            ChatMessage(who = me, text = text, at = System.currentTimeMillis())
        ).addOnFailureListener { e -> Diagnostics.report("שליחת ההודעה נכשלה", e) }
    }

    /** הופך הודעה למשימה או לפריט קנייה, ומסמן שהיא הומרה */
    fun convertChatMessage(message: ChatMessage, kind: String) {
        when (kind) {
            "task" -> addTask(message.text)
            "shopping" -> addShopping(message.text)
            else -> return
        }
        col("chat").document(message.id).update("convertedTo", kind)
            .addOnFailureListener { e -> Diagnostics.report("סימון ההודעה נכשל", e) }
    }

    // ---------- history ----------

    private fun logHistory(
        type: String,
        what: String,
        photoId: String = "",
        weight: Int = 2
    ) {
        col("history").add(
            HistoryEntry(
                who = me,
                what = what,
                type = type,
                photoId = photoId,
                weight = weight,
                at = System.currentTimeMillis()
            )
        )
    }

    /** כמו logHistory, אבל מחזיר את מזהה הרשומה כדי שאפשר יהיה לבטל אותה */
    private fun logHistoryTracked(
        type: String,
        what: String,
        weight: Int,
        onCreated: (String) -> Unit
    ) {
        col("history").add(
            HistoryEntry(
                who = me,
                what = what,
                type = type,
                weight = weight,
                at = System.currentTimeMillis()
            )
        ).addOnSuccessListener { ref -> onCreated(ref.id) }
            .addOnFailureListener { e -> Diagnostics.report("רישום ההיסטוריה נכשל", e) }
    }

    // ---------- תמונות ----------
    // נשמרות כ-Base64 באוסף נפרד, כדי שה-listeners של המשימות
    // לא יורידו את התוכן הכבד בכל עדכון.

    /** שומר תמונה ומסמן את המשימה כבוצעה */
    fun completeTaskWithPhoto(task: Task, base64: String, onDone: (Boolean) -> Unit = {}) {
        val now = System.currentTimeMillis()
        col("photos").add(mapOf("data" to base64, "by" to me, "at" to now))
            .addOnSuccessListener { ref ->
                col("tasks").document(task.id).update(
                    mapOf(
                        "done" to true,
                        "doneBy" to me,
                        "doneAt" to now,
                        "photoId" to ref.id,
                        "lastAction" to "done_photo",
                        "updatedBy" to me
                    )
                )
                col("history").add(
                    HistoryEntry(
                        who = me,
                        what = task.title,
                        type = "משימה",
                        photoId = ref.id,
                        weight = task.weight,
                        at = now
                    )
                ).addOnSuccessListener { h ->
                    col("tasks").document(task.id).update("historyId", h.id)
                }
                onDone(true)
            }
            .addOnFailureListener { e ->
                Diagnostics.report("שמירת התמונה נכשלה", e)
                onDone(false)
            }
    }

    /** שומר תמונה ומסמן משימה חוזרת כבוצעה */
    fun completeRecurringWithPhoto(r: RecurringTask, base64: String, onDone: (Boolean) -> Unit = {}) {
        val now = System.currentTimeMillis()
        col("photos").add(mapOf("data" to base64, "by" to me, "at" to now))
            .addOnSuccessListener { ref ->
                col("recurring").document(r.id).update(
                    mapOf(
                        "nextDue" to now + TimeUnit.DAYS.toMillis(r.intervalDays.toLong()),
                        "lastDoneBy" to me,
                        "lastDoneAt" to now,
                        "prevNextDue" to r.nextDue,
                        "prevLastDoneBy" to r.lastDoneBy,
                        "prevLastDoneAt" to r.lastDoneAt,
                        "photoId" to ref.id,
                        "lastAction" to "done_photo",
                        "updatedBy" to me
                    )
                )
                col("history").add(
                    HistoryEntry(
                        who = me,
                        what = r.title,
                        type = "משימה חוזרת",
                        photoId = ref.id,
                        weight = r.weight,
                        at = now
                    )
                ).addOnSuccessListener { h ->
                    col("recurring").document(r.id).update("historyId", h.id)
                }
                onDone(true)
            }
            .addOnFailureListener { e ->
                Diagnostics.report("שמירת התמונה נכשלה", e)
                onDone(false)
            }
    }

    /** טעינה חד-פעמית של תמונה לפי מזהה */
    fun loadPhoto(photoId: String, onResult: (String?) -> Unit) {
        col("photos").document(photoId).get()
            .addOnSuccessListener { onResult(it.getString("data")) }
            .addOnFailureListener { e ->
                Diagnostics.report("טעינת התמונה נכשלה", e)
                onResult(null)
            }
    }

    /** היסטוריה מלאה, ממוינת מהחדש לישן, עד limit רשומות */
    fun history(limit: Long = 500): Flow<List<HistoryEntry>> = callbackFlow {
        val reg = col("history")
            .orderBy("at", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) Diagnostics.report("קריאת ההיסטוריה נכשלה", err)
                if (snap == null) return@addSnapshotListener
                trySend(snap.documents.mapNotNull { d ->
                    d.toObject(HistoryEntry::class.java)?.also { it.id = d.id }
                })
            }
        awaitClose { reg.remove() }
    }

}
