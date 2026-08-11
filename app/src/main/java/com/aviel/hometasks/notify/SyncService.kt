package com.aviel.hometasks.notify

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.aviel.hometasks.data.Prefs
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * Foreground service holding live Firestore listeners so the app can raise a
 * local notification the moment the other person adds or completes something.
 * No FCM / Cloud Functions required.
 */
class SyncService : Service() {

    private val regs = mutableListOf<ListenerRegistration>()
    private lateinit var prefs: Prefs
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        try {
            startAsForeground()
        } catch (e: Throwable) {
            android.util.Log.e("HomeTasks", "startForeground failed", e)
            stopSelf()
        }
    }

    private fun startAsForeground() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            startForeground(
                1,
                Notifier.ongoing(this),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(1, Notifier.ongoing(this))
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!started && prefs.isConfigured && com.aviel.hometasks.HomeTasksApp.firebaseReady) {
            started = true
            try {
                val auth = FirebaseAuth.getInstance()
                if (auth.currentUser != null) attach()
                else auth.signInAnonymously().addOnSuccessListener { attach() }
            } catch (e: Throwable) {
                android.util.Log.e("HomeTasks", "sync attach failed", e)
            }
        }
        return START_STICKY
    }

    private val memberNames = mutableMapOf<String, String>()

    private fun attach() {
        val db = FirebaseFirestore.getInstance()
        val base = db.collection("households").document(prefs.household)
        val me = prefs.userId

        // מפת מזהה → שם, כדי שההתראה תציג שם ולא מזהה
        regs += base.collection("members").addSnapshotListener { snap, _ ->
            if (snap == null) return@addSnapshotListener
            snap.documents.forEach { d ->
                memberNames[d.id] = d.getString("name") ?: "משתמש אחר"
            }
        }

        // מטמון לווידג'ט — נכתב בכל שינוי, כולל הטעינה הראשונה
        regs += base.collection("tasks").addSnapshotListener { snap, _ ->
            if (snap == null) return@addSnapshotListener
            val open = snap.documents
                .filter { it.getBoolean("done") != true }
                .sortedByDescending { it.getLong("createdAt") ?: 0L }
                .map { d ->
                    com.aviel.hometasks.data.TaskCache.Item(
                        id = d.id,
                        title = d.getString("title") ?: "",
                        assignee = memberNames[d.getString("assignedTo") ?: ""] ?: "",
                        assigneeId = d.getString("assignedTo") ?: ""
                    )
                }
            com.aviel.hometasks.data.TaskCache.save(this, open)
            com.aviel.hometasks.widget.TasksWidgetProvider.refresh(this)

            // תזכורות מקומיות: משימה ללא שיוך שייכת לשניכם ולכן מתריעה אצל שניכם
            snap.documents.forEach { d ->
                val id = d.id
                val due = d.getLong("dueAt") ?: 0L
                val title = d.getString("title") ?: ""
                val assigned = d.getString("assignedTo") ?: ""
                val isDone = d.getBoolean("done") == true
                val mine = assigned.isEmpty() || assigned == me
                if (!isDone && due > System.currentTimeMillis() && mine) {
                    com.aviel.hometasks.reminders.TaskAlarms.schedule(
                        this, id, title, due, assigned.isEmpty()
                    )
                } else {
                    com.aviel.hometasks.reminders.TaskAlarms.cancel(this, id)
                }
            }
        }

        listen(base.collection("tasks"), me) { _, doc ->
            val title = doc["title"] as? String ?: return@listen null
            when (doc["lastAction"] as? String) {
                "add" -> "משימות בית" to "נוספה משימה: $title"
                "done" -> "משימות בית" to "בוצע: $title"
                "done_photo" -> "משימות בית" to "בוצע עם צילום: $title"
                "assign" ->
                    if (doc["assignedTo"] == me) "משימות בית" to "שויכה אליך: $title"
                    else null
                "schedule" -> {
                    val due = doc["dueAt"] as? Long ?: 0L
                    if (due > 0L) "משימות בית" to "נקבע מועד: $title" else null
                }
                else -> null
            }
        }

        // מטמון רשימת הקניות — לתזכורת ביציאה מהבית
        regs += base.collection("shopping").addSnapshotListener { snap, _ ->
            if (snap == null) return@addSnapshotListener
            val pending = snap.documents
                .filter { it.getBoolean("bought") != true }
                .mapNotNull { d ->
                    val t = d.getString("title") ?: return@mapNotNull null
                    val listName = d.getString("listName") ?: "סופר"
                    if (listName == "סופר") t else "$t ($listName)"
                }
            com.aviel.hometasks.data.TaskCache.saveShopping(this, pending)
        }

        listen(base.collection("shopping"), me) { _, doc ->
            val title = doc["title"] as? String ?: return@listen null
            when (doc["lastAction"] as? String) {
                "add" -> "רשימת קניות" to "נוסף לרשימה: $title"
                "bought" -> "רשימת קניות" to "נקנה: $title"
                else -> null
            }
        }

        listen(base.collection("chat"), me, Notifier.GROUP_CHAT) { change, doc ->
            if (change != DocumentChange.Type.ADDED) return@listen null
            if (AppPresence.chatOpen) return@listen null   // כבר קוראים את זה
            val text = doc["text"] as? String ?: return@listen null
            "הודעה חדשה" to text
        }

        listen(base.collection("recurring"), me) { _, doc ->
            val title = doc["title"] as? String ?: return@listen null
            when (doc["lastAction"] as? String) {
                "add" -> "משימות חוזרות" to "נוספה משימה קבועה: $title"
                "done" -> "משימות חוזרות" to "בוצע: $title"
                "done_photo" -> "משימות חוזרות" to "בוצע עם צילום: $title"
                else -> null
            }
        }
    }

    private fun listen(
        query: com.google.firebase.firestore.Query,
        me: String,
        group: String = Notifier.GROUP_ACTIVITY,
        build: (DocumentChange.Type, Map<String, Any>) -> Pair<String, String>?
    ) {
        var firstLoad = true
        val reg = query.addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            if (firstLoad) { firstLoad = false; return@addSnapshotListener }
            for (change in snap.documentChanges) {
                if (change.document.metadata.hasPendingWrites()) continue
                if (change.type == DocumentChange.Type.REMOVED) continue
                val data = change.document.data
                val by = (data["updatedBy"] ?: data["who"]) as? String ?: continue
                if (by == me) continue
                val msg = build(change.type, data) ?: continue
                val who = memberNames[by] ?: "בן/בת הזוג"
                Notifier.show(this, msg.first, "$who · ${msg.second}", group)
            }
        }
        regs += reg
    }

    override fun onDestroy() {
        regs.forEach { it.remove() }
        regs.clear()
        super.onDestroy()
    }

    companion object {
        fun start(ctx: Context) {
            val i = Intent(ctx, SyncService::class.java)
            ctx.startForegroundService(i)
        }
    }
}
