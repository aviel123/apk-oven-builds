@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aviel.hometasks.data.*
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** שורת חיזוי קטנה מתחת למשימה */
@Composable
fun PredictionLine(
    title: String,
    type: String,
    history: List<HistoryEntry>,
    memberIds: List<String>,
    names: Map<String, String>
) {
    if (memberIds.size < 2) return
    val result = remember(title, history, memberIds) {
        Predictor.predict(title, type, history, memberIds)
    } ?: return
    val top = result.top ?: return
    if (top.second < 0.55) return
    Text(
        "צפי: ${names.nameOf(top.first)} ${(top.second * 100).toInt()}% · ${result.confidenceLabel}",
        style = MaterialTheme.typography.bodySmall,
        color = memberColor(top.first)
    )
}

/** מזהה → שם תצוגה */
private fun Map<String, String>.nameOf(id: String): String =
    if (id.isEmpty()) "" else this[id] ?: "משתמש אחר"

/* ---------------- משימות בית ---------------- */

@Composable
fun TasksScreen(
    repo: Repo,
    names: Map<String, String>,
    members: List<Member>,
    history: List<HistoryEntry>,
    myId: String,
    startWithAdd: Boolean = false
) {
    val tasks by remember { repo.tasks() }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Task?>(null) }
    var showDone by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(startWithAdd) }
    var photoTarget by remember { mutableStateOf<Task?>(null) }
    var viewing by remember { mutableStateOf<Pair<String, String>?>(null) }

    val memberIds = members.map { it.id }
    var assigneeFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val allOpen = tasks.filter { !it.done }
    val counts: Map<String?, Int> = buildMap {
        put(null, allOpen.size)
        put(UNASSIGNED, allOpen.count { it.assignedTo.isEmpty() })
        members.forEach { m -> put(m.id, allOpen.count { it.assignedTo == m.id }) }
    }

    val open = allOpen
        .filter { t ->
            when (assigneeFilter) {
                null -> true
                UNASSIGNED -> t.assignedTo.isEmpty()
                else -> t.assignedTo == assigneeFilter
            }
        }
        .sortedWith(
            // מועד קודם, אחר כך מה שמשויך אליי, ואז החדש ביותר
            compareBy<Task> { if (it.dueAt > 0L) 0 else 1 }
                .thenBy { if (it.dueAt > 0L) it.dueAt else Long.MAX_VALUE }
                .thenBy { if (it.assignedTo == myId) 0 else if (it.assignedTo.isEmpty()) 1 else 2 }
                .thenByDescending { it.createdAt }
        )
    val done = tasks.filter { it.done }

    val undo = LocalUndo.current
    val pastTitles = remember(history) {
        history.filter { it.type == "משימה" }.map { it.what }.distinct()
    }

    val picker = rememberPhotoPicker { base64 ->
        photoTarget?.let { repo.completeTaskWithPhoto(it, base64) }
        photoTarget = null
    }
    photoTarget?.let { t ->
        PhotoSourceDialog("צילום ביצוע: ${t.title}", picker) { photoTarget = null }
    }
    viewing?.let { (id, caption) -> PhotoViewerDialog(repo, id, caption) { viewing = null } }
    editing?.let { t ->
        EditItemDialog(
            heading = "עריכת משימה",
            initialTitle = t.title,
            initialAssignee = t.assignedTo,
            initialInterval = null,
            members = members,
            onDismiss = { editing = null },
            initialDue = t.dueAt,
            initialWeight = t.weight,
            onSave = { title, assignee, _, _, due, w ->
                repo.updateTask(
                    t.id, title = title, assignedTo = assignee, dueAt = due, weight = w
                )
                editing = null
            }
        )
    }
    if (showAdd) {
        AddItemSheet(
            heading = "משימה חדשה",
            placeholder = "מה צריך לעשות?",
            members = members,
            intervalOptions = false,
            onDismiss = { showAdd = false },
            dueOption = true,
            weightOption = true,
            pastTitles = pastTitles,
            onAdd = { text, assignee, _, due, w -> repo.addTask(text, assignee, due, w) }
        )
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Space.m, end = Space.m, top = Space.m, bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(Space.xs)
        ) {
            item(key = "hero") { WeeklyHero(history, names, myId) }

            if (members.size > 1) {
                item(key = "assignee-filter") {
                    AssigneeFilterRow(
                        members = members,
                        myId = myId,
                        selected = assigneeFilter,
                        counts = counts,
                        onSelect = { assigneeFilter = it }
                    )
                }
            }

            if (open.isEmpty() && done.isEmpty()) {
                item { EmptyState("עוד אין משימות. הכפתור למטה מוסיף אחת.") }
            } else if (open.isEmpty() && assigneeFilter != null) {
                item { EmptyState("אין משימות פתוחות בסינון הזה") }
            }

            items(open, key = { it.id }) { t ->
                SwipeRow(
                    onComplete = {
                        repo.toggleTask(t)
                        undo("בוצע: ${t.title}") { repo.undoTaskCompletion(t.id) }
                    },
                    onEdit = { editing = t }
                ) {
                    TaskRow(
                        title = t.title,
                        subtitle = if (t.createdBy.isNotEmpty())
                            "נוסף ע\"י ${names.nameOf(t.createdBy)}" else null,
                        due = t.dueAt,
                        shared = t.assignedTo.isEmpty(),
                        assignee = t.assignedTo,
                        names = names,
                        myId = myId,
                        checked = false,
                        onCheck = { repo.toggleTask(t) },
                        prediction = {
                            if (t.assignedTo.isEmpty())
                                PredictionLine(t.title, "משימה", history, memberIds, names)
                        },
                        trailing = {
                            IconButton(onClick = { photoTarget = t }) {
                                Icon(
                                    Icons.Default.PhotoCamera,
                                    "בוצע עם צילום",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }

            if (done.isNotEmpty()) {
                item(key = "done-toggle") {
                    TextButton(onClick = { showDone = !showDone }) {
                        Icon(
                            if (showDone) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            null
                        )
                        Spacer(Modifier.width(Space.xs))
                        Text("בוצעו (${done.size})")
                    }
                }
                if (showDone) {
                    items(done, key = { it.id }) { t ->
                        TaskRow(
                            title = t.title,
                            subtitle = "${names.nameOf(t.doneBy)} · ${formatDay(t.doneAt)}",
                            assignee = "",
                            names = names,
                            myId = myId,
                            checked = true,
                            onCheck = { repo.toggleTask(t) },
                            trailing = {
                                if (t.photoId.isNotEmpty()) {
                                    PhotoThumb(repo, t.photoId) { viewing = t.photoId to t.title }
                                }
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(Space.m),
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text("משימה") }
        )
    }
}

/** שורה אחידה — בלי כרטיס, עם מפריד עדין */
@Composable
private fun TaskRow(
    title: String,
    subtitle: String?,
    assignee: String,
    due: Long = 0L,
    shared: Boolean = false,
    names: Map<String, String>,
    myId: String,
    checked: Boolean,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
    prediction: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (checked) 0.dp else 1.dp
    ) {
        Row(
            Modifier.padding(horizontal = Space.s, vertical = Space.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = checked, onCheckedChange = { onCheck() })
            Column(Modifier.weight(1f).padding(vertical = Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (checked) TextDecoration.LineThrough else null,
                        color = if (checked) MaterialTheme.colorScheme.outline
                        else MaterialTheme.colorScheme.onSurface
                    )
                    if (assignee.isNotEmpty()) {
                        Spacer(Modifier.width(Space.s))
                        AssigneeBadge(assignee, names, myId)
                    }
                }
                if (due > 0L) {
                    val late = due < System.currentTimeMillis()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Schedule,
                            null,
                            Modifier.size(14.dp),
                            tint = if (late) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(Space.xs))
                        Text(
                            formatDue(due) + if (shared) " · לשניכם" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (late) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
                prediction?.invoke()
            }
            trailing?.invoke()
        }
    }
}

/* ---------------- פס התקדמות שבועי ---------------- */

@Composable
fun WeeklyHero(
    history: List<HistoryEntry>,
    names: Map<String, String>,
    myId: String
) {
    val now = System.currentTimeMillis()
    val week = TimeUnit.DAYS.toMillis(7)
    val thisWeek = history.filter { it.at >= now - week }
    val lastWeek = history.filter { it.at in (now - 2 * week) until (now - week) }

    val done = thisWeek.size
    val previous = lastWeek.size
    val progress by animateFloatAsState(
        targetValue = (done.toFloat() / maxOf(previous, 1)).coerceIn(0f, 1f),
        label = "weeklyProgress"
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(Space.l)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    done.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(Space.s))
                Text(
                    if (done == 1) "משימה השבוע" else "משימות השבוע",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(bottom = Space.xs)
                )
            }

            if (done > 0) {
                Spacer(Modifier.height(Space.s))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    strokeCap = StrokeCap.Round
                )
                Spacer(Modifier.height(Space.s))
                val ordered = thisWeek.groupBy { it.who }
                    .toList()
                    .sortedByDescending { it.second.size }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    ordered.forEach { (who, list) ->
                        Text(
                            "${if (who == myId) "אתה" else (names[who] ?: "?")} ${list.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = memberColor(who)
                        )
                    }
                }
                if (previous > 0) {
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        when {
                            done > previous -> "שבוע שעבר: $previous"
                            done == previous -> "כמו שבוע שעבר"
                            else -> "שבוע שעבר: $previous"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

/* ---------------- רשימת קניות ---------------- */

@Composable
fun ShoppingScreen(
    repo: Repo,
    names: Map<String, String>,
    members: List<Member>,
    history: List<HistoryEntry>,
    myId: String
) {
    val all by remember { repo.shopping() }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<ShoppingItem?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showMaster by remember { mutableStateOf(false) }
    var activeList by rememberSaveable { mutableStateOf("סופר") }
    val undo = LocalUndo.current

    val listNames = remember(all) {
        (listOf("סופר") + all.map { it.listName.ifEmpty { "סופר" } })
            .distinct()
            .let { if (it.contains("בית מרקחת")) it else it + "בית מרקחת" }
            .let { if (it.contains("אחר")) it else it + "אחר" }
    }
    val list = all.filter { it.listName.ifEmpty { "סופר" } == activeList }

    val pending = list.filter { !it.bought }
    val bought = list.filter { it.bought }
    val pastTitles = remember(history) {
        history.filter { it.type == "קנייה" }.map { it.what }.distinct()
    }

    // קיבוץ לפי קטגוריה, בסדר המעברים בסופר
    val grouped = remember(pending) {
        pending
            .groupBy { it.category.ifEmpty { Categories.guess(it.title) } }
            .toList()
            .sortedBy { Categories.order(it.first) }
    }

    val suggestions = remember(history, pending) {
        Habits.suggestions(history, pending.map { it.title }.toSet())
    }

    editing?.let { item ->
        EditItemDialog(
            heading = "עריכת מוצר",
            initialTitle = item.title,
            initialAssignee = item.assignedTo,
            initialInterval = null,
            initialCategory = item.category.ifEmpty { Categories.guess(item.title) },
            members = members,
            onDismiss = { editing = null },
            onSave = { title, assignee, _, category, _, _ ->
                repo.updateShopping(item.id, title = title, assignedTo = assignee, category = category)
                editing = null
            }
        )
    }
    if (showAdd) {
        AddItemSheet(
            heading = "מוצר ל$activeList",
            placeholder = "מה לקנות?",
            members = members,
            intervalOptions = false,
            onDismiss = { showAdd = false },
            pastTitles = pastTitles,
            onAdd = { text, assignee, _, _, _ ->
                repo.addShopping(text, assignee, listName = activeList)
            }
        )
    }
    if (showMaster) {
        MasterListSheet(
            suggestions = suggestions,
            onDismiss = { showMaster = false },
            onAdd = { titles -> repo.addShoppingBulk(titles, activeList) }
        )
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Space.m, end = Space.m, top = Space.m, bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(Space.xs)
        ) {
            item(key = "lists") {
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                    modifier = Modifier.padding(bottom = Space.s)
                ) {
                    items(listNames.size) { i ->
                        val nameOfList = listNames[i]
                        val count = all.count {
                            it.listName.ifEmpty { "סופר" } == nameOfList && !it.bought
                        }
                        FilterChip(
                            selected = activeList == nameOfList,
                            onClick = { activeList = nameOfList },
                            label = { Text(if (count > 0) "$nameOfList · $count" else nameOfList) }
                        )
                    }
                }
            }

            item(key = "master") {
                val ready = suggestions.count { it.overdueRatio >= 1.0 }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(Space.m),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "הרשימה הקבועה שלכם",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (suggestions.isEmpty())
                                    "תיבנה לבד מההיסטוריה שלכם"
                                else if (ready > 0)
                                    "$ready מוצרים כנראה נגמרו"
                                else
                                    "${suggestions.size} מוצרים קבועים",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        FilledTonalButton(
                            onClick = { showMaster = true },
                            enabled = suggestions.isNotEmpty(),
                            shape = MaterialTheme.shapes.small
                        ) { Text("פתח") }
                    }
                }
            }

            if (list.isEmpty()) item { EmptyState("הרשימה ריקה") }

            grouped.forEach { (category, items) ->
                item(key = "cat-$category") {
                    SectionHeader("$category · ${items.size}")
                }
                items(items, key = { it.id }) { s ->
                    SwipeRow(
                        onComplete = {
                            repo.toggleShopping(s)
                            undo("נקנה: ${s.title}") { repo.undoShoppingPurchase(s.id) }
                        },
                        onEdit = { editing = s }
                    ) {
                        TaskRow(
                            title = s.title,
                            subtitle = null,
                            assignee = s.assignedTo,
                            names = names,
                            myId = myId,
                            checked = false,
                            onCheck = { repo.toggleShopping(s) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }

            if (bought.isNotEmpty()) {
                item(key = "bought-header") {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader("נקנה (${bought.size})")
                        TextButton(onClick = { repo.clearBought(list) }) { Text("נקה") }
                    }
                }
                items(bought, key = { it.id }) { s ->
                    TaskRow(
                        title = s.title,
                        subtitle = if (s.boughtBy.isNotEmpty()) names.nameOf(s.boughtBy) else null,
                        assignee = "",
                        names = names,
                        myId = myId,
                        checked = true,
                        onCheck = { repo.toggleShopping(s) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(Space.m),
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text("מוצר") }
        )
    }
}

/* ---------------- משימות חוזרות ---------------- */

@Composable
fun RecurringScreen(
    repo: Repo,
    names: Map<String, String>,
    members: List<Member>,
    history: List<HistoryEntry>,
    myId: String
) {
    val all by remember { repo.recurring() }.collectAsState(initial = emptyList())
    val memberIds = members.map { it.id }
    var editing by remember { mutableStateOf<RecurringTask?>(null) }
    var showPaused by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var photoTarget by remember { mutableStateOf<RecurringTask?>(null) }
    var viewing by remember { mutableStateOf<Pair<String, String>?>(null) }
    val undo = LocalUndo.current

    var assigneeFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val allActive = all.filter { it.active }
    val counts: Map<String?, Int> = buildMap {
        put(null, allActive.size)
        put(UNASSIGNED, allActive.count { it.assignedTo.isEmpty() })
        members.forEach { m -> put(m.id, allActive.count { it.assignedTo == m.id }) }
    }
    val active = allActive.filter { r ->
        when (assigneeFilter) {
            null -> true
            UNASSIGNED -> r.assignedTo.isEmpty()
            else -> r.assignedTo == assigneeFilter
        }
    }
    val paused = all.filter { !it.active }
    val now = System.currentTimeMillis()

    val picker = rememberPhotoPicker { base64 ->
        photoTarget?.let { repo.completeRecurringWithPhoto(it, base64) }
        photoTarget = null
    }
    photoTarget?.let { r ->
        PhotoSourceDialog("צילום ביצוע: ${r.title}", picker) { photoTarget = null }
    }
    viewing?.let { (id, caption) -> PhotoViewerDialog(repo, id, caption) { viewing = null } }
    editing?.let { r ->
        EditItemDialog(
            heading = "עריכת משימה חוזרת",
            initialTitle = r.title,
            initialAssignee = r.assignedTo,
            initialInterval = r.intervalDays,
            members = members,
            onDismiss = { editing = null },
            initialWeight = r.weight,
            onSave = { title, assignee, iv, _, _, _ ->
                repo.updateRecurring(r.id, title = title, intervalDays = iv, assignedTo = assignee)
                editing = null
            }
        )
    }
    if (showAdd) {
        AddItemSheet(
            heading = "משימה קבועה",
            placeholder = "מה חוזר על עצמו?",
            members = members,
            intervalOptions = true,
            onDismiss = { showAdd = false },
            weightOption = true,
            onAdd = { text, assignee, interval, _, w ->
                repo.addRecurring(text, interval, assignee, w)
            }
        )
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Space.m, end = Space.m, top = Space.m, bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(Space.s)
        ) {
            if (members.size > 1) {
                item(key = "assignee-filter") {
                    AssigneeFilterRow(
                        members = members,
                        myId = myId,
                        selected = assigneeFilter,
                        counts = counts,
                        onSelect = { assigneeFilter = it }
                    )
                }
            }

            if (all.isEmpty()) item { EmptyState("אין משימות קבועות") }

            items(active, key = { it.id }) { r ->
                val overdue = r.nextDue <= now
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (overdue) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface,
                    tonalElevation = if (overdue) 0.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth().animateItem()
                ) {
                    Column(Modifier.padding(Space.m)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                                    if (r.assignedTo.isNotEmpty()) {
                                        Spacer(Modifier.width(Space.s))
                                        AssigneeBadge(r.assignedTo, names, myId)
                                    }
                                }
                                val days = TimeUnit.MILLISECONDS.toDays(r.nextDue - now)
                                Text(
                                    if (overdue) "עכשיו · כל ${r.intervalDays} ימים"
                                    else "בעוד $days ימים · ${formatDay(r.nextDue)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                if (r.lastDoneBy.isNotEmpty()) Text(
                                    "אחרון: ${names.nameOf(r.lastDoneBy)} · ${formatDay(r.lastDoneAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                if (r.assignedTo.isEmpty()) PredictionLine(
                                    r.title, "משימה חוזרת", history, memberIds, names
                                )
                            }
                            if (r.photoId.isNotEmpty()) {
                                PhotoThumb(repo, r.photoId) { viewing = r.photoId to r.title }
                                Spacer(Modifier.width(Space.s))
                            }
                            IconButton(onClick = { editing = r }) {
                                Icon(Icons.Default.Edit, "ערוך", tint = MaterialTheme.colorScheme.outline)
                            }
                            IconButton(onClick = { repo.setRecurringActive(r.id, false) }) {
                                Icon(
                                    Icons.Default.PauseCircleOutline,
                                    "השהה",
                                    tint = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                        Spacer(Modifier.height(Space.s))
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            FilledTonalButton(
                                onClick = {
                                    repo.markRecurringDone(r)
                                    undo("בוצע: ${r.title}") {
                                        repo.undoRecurringCompletion(r.id)
                                    }
                                },
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(Icons.Default.Done, null)
                                Spacer(Modifier.width(Space.xs))
                                Text("בוצע")
                            }
                            OutlinedButton(
                                onClick = { photoTarget = r },
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(Icons.Default.PhotoCamera, null)
                                Spacer(Modifier.width(Space.xs))
                                Text("עם צילום")
                            }
                        }
                    }
                }
            }

            if (paused.isNotEmpty()) {
                item(key = "paused-toggle") {
                    TextButton(onClick = { showPaused = !showPaused }) {
                        Icon(
                            if (showPaused) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            null
                        )
                        Spacer(Modifier.width(Space.xs))
                        Text("מושהות (${paused.size})")
                    }
                }
                if (showPaused) {
                    items(paused, key = { it.id }) { r ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().animateItem()
                        ) {
                            Row(
                                Modifier.padding(Space.m),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(r.title, Modifier.weight(1f))
                                TextButton(onClick = { repo.setRecurringActive(r.id, true) }) {
                                    Text("הפעל")
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(Space.m),
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text("קבועה") }
        )
    }
}

/* ---------------- סטטיסטיקה: מי עושה הכי הרבה ---------------- */

@Composable
fun SummaryScreen(
    repo: Repo,
    names: Map<String, String>,
    history: List<HistoryEntry>,
    members: List<Member>,
    myId: String,
    householdCode: String
) {
    var days by remember { mutableStateOf(7) }

    val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days.toLong())
    val recent = history.filter { it.at >= cutoff }
    fun effort(list: List<HistoryEntry>) = list.sumOf { it.weight.coerceIn(1, 3) }
    val total = effort(recent)

    // סה"כ לכל אדם + פילוח לפי סוג
    val perPerson = recent.groupBy { it.who }
    val ranked = perPerson.toList().sortedByDescending { effort(it.second) }
    val leader = ranked.firstOrNull()

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val problem = Diagnostics.lastError ?: com.aviel.hometasks.HomeTasksApp.authError
        if (problem != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text("בעיית חיבור", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(problem, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Row {
                listOf(7 to "שבוע", 30 to "חודש", 90 to "3 חודשים").forEach { (d, label) ->
                    FilterChip(
                        selected = days == d,
                        onClick = { days = d },
                        label = { Text(label) },
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }
        }

        // כרטיס מוביל
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    if (leader == null || total == 0) {
                        Text("עוד אין נתונים לתקופה הזו", fontWeight = FontWeight.SemiBold)
                        Text(
                            "כל משימה שתסמנו כבוצעה תיספר כאן",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    } else {
                        val tie = ranked.size > 1 &&
                            effort(ranked[1].second) == effort(leader.second)
                        Text(
                            if (tie) "תיקו" else "מוביל: ${names.nameOf(leader.first)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (tie) MaterialTheme.colorScheme.onPrimaryContainer
                            else memberColor(leader.first)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${recent.size} פעולות · $total נקודות מאמץ",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        // הפודיום — מי עושה הכי הרבה, לפי גודל
        if (members.isNotEmpty() && total > 0) {
            item(key = "podium") {
                Podium(
                    repo = repo,
                    members = members,
                    effortByMember = ranked.associate { it.first to effort(it.second) },
                    myId = myId
                )
            }
        }

        // חיזוי כללי
        item {
            val memberIds = members.map { it.id }
            val overall = Predictor.predict(null, null, history, memberIds)
            if (memberIds.size >= 2 && overall != null) {
                Card {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("חיזוי: מי יבצע את המשימה הבאה", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        overall.ranking.forEach { (id, p) ->
                            val tint = memberColor(id)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    names.nameOf(id),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tint
                                )
                                Text("${(p * 100).toInt()}%", fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(2.dp))
                            LinearProgressIndicator(
                                progress = { p.toFloat() },
                                color = tint,
                                trackColor = tint.copy(alpha = 0.15f),
                                modifier = Modifier.fillMaxWidth().height(6.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            "מבוסס על ${overall.categorySamples} ביצועים, עם משקל גבוה יותר לאחרונים. " +
                                "ההסתברות מתעדכנת לבד ככל שתסמנו יותר משימות.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }

        // פילוח לכל אדם
        items(ranked, key = { it.first }) { (who, entries) ->
            val count = effort(entries)
            val tasks = entries.count { it.type == "משימה" }
            val shopping = entries.count { it.type == "קנייה" }
            val rec = entries.count { it.type == "משימה חוזרת" }
            val tint = memberColor(who)
            Card {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (who == myId) "${names.nameOf(who)} (אתה)" else names.nameOf(who),
                            fontWeight = FontWeight.SemiBold,
                            color = tint
                        )
                        Text("$count · ${count * 100 / total.coerceAtLeast(1)}%")
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { count.toFloat() / total.coerceAtLeast(1) },
                        color = tint,
                        trackColor = tint.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth().height(10.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "משימות $tasks · קניות $shopping · חוזרות $rec · ${entries.size} פעולות",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }

        // מי מחובר
        item {
            Spacer(Modifier.height(4.dp))
            Text("חברי הבית", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        items(members, key = { "m-" + it.id }) { m ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                MemberAvatar(repo, m.id, m.name, m.photoId, size = 28.dp)
                Spacer(Modifier.width(Space.s))
                Text(
                    if (m.id == myId) "${m.name} (אתה)" else m.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = memberColor(m.id)
                )
            }
        }
        if (members.size <= 1) {
            item {
                Text(
                    "עדיין לא הצטרף אף אחד — שתף את הקוד $householdCode",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }

        if (recent.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text("פעילות אחרונה", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            items(recent, key = { it.id }) { h ->
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        "${names.nameOf(h.who)} · ${h.type}: ${h.what}",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        formatDayTime(h.at),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

/* ---------------- הגדרה ראשונית: יצירה, הצטרפות, שחזור ---------------- */

private fun newHouseCode(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..6).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
}

@Composable
fun SetupScreen(prefs: Prefs, onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf<String?>(null) }
    var createdCode by remember { mutableStateOf(newHouseCode()) }
    var joinCode by remember { mutableStateOf("") }

    // שחזור זהות
    var checking by remember { mutableStateOf(false) }
    var existing by remember { mutableStateOf<List<Member>?>(null) }
    var lookupError by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().padding(Space.l).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Text("הבית שלנו", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(Space.l))

        when (mode) {
            null -> {
                Text(
                    "אחד מכם יוצר בית, השאר מצטרפים עם הקוד. כל אחד נשאר מזוהה בנפרד.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(Space.m))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("השם שלי") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(Space.m))
                Button(
                    onClick = { mode = "create" },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = MaterialTheme.shapes.medium
                ) { Text("צור בית חדש") }
                Spacer(Modifier.height(Space.s))
                OutlinedButton(
                    onClick = { mode = "join" },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = MaterialTheme.shapes.medium
                ) { Text("הצטרף לבית קיים") }
            }

            "create" -> {
                Text("קוד הבית שלך:", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(Space.s))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        createdCode,
                        Modifier.fillMaxWidth().padding(Space.l),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(Space.s))
                Text(
                    "שלחו את הקוד לשאר בני הבית.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(Space.l))
                Button(
                    onClick = {
                        prefs.userName = name
                        prefs.household = createdCode
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = MaterialTheme.shapes.medium
                ) { Text("המשך") }
                TextButton(onClick = { createdCode = newHouseCode() }) { Text("קוד אחר") }
                TextButton(onClick = { mode = null }) { Text("חזור") }
            }

            else -> {
                OutlinedTextField(
                    value = joinCode,
                    onValueChange = {
                        joinCode = it.uppercase()
                        existing = null
                        lookupError = null
                    },
                    label = { Text("קוד הבית") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(Space.m))

                if (existing == null) {
                    Button(
                        onClick = {
                            checking = true
                            lookupError = null
                            Repo(joinCode.trim().uppercase(), prefs.userId)
                                .fetchMembersOnce { list ->
                                    checking = false
                                    existing = list
                                    if (list.isEmpty()) {
                                        lookupError =
                                            "לא נמצאו חברים בקוד הזה. בדקו שהוא נכון, או המשיכו כחדשים."
                                    }
                                }
                        },
                        enabled = joinCode.length >= 4 && !checking,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(if (checking) "בודק…" else "המשך")
                    }
                } else {
                    Text("מי אתה?", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "אם כבר היית בבית הזה, בחרו את השם שלכם כדי לשחזר את כל ההיסטוריה.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(Modifier.height(Space.s))

                    existing!!.forEach { member ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = Space.xs)
                                .clickable {
                                    // שחזור: מאמצים בחזרה את המזהה הקיים
                                    prefs.userId = member.id
                                    prefs.userName = member.name
                                    prefs.household = joinCode
                                    onDone()
                                }
                        ) {
                            Row(
                                Modifier.padding(Space.m),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Person, null)
                                Spacer(Modifier.width(Space.s))
                                Column {
                                    Text(member.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "זה אני — שחזר את ההיסטוריה שלי",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(Space.m))
                    Text("או שאני חדש כאן:", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(Space.s))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("השם שלי") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(Space.s))
                    Button(
                        onClick = {
                            prefs.userName = name
                            prefs.household = joinCode
                            onDone()
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = MaterialTheme.shapes.medium
                    ) { Text("הצטרף כחדש") }
                }

                lookupError?.let {
                    Spacer(Modifier.height(Space.s))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = { mode = null; existing = null }) { Text("חזור") }
            }
        }
    }
}

/* ---------------- מסך שגיאה ---------------- */

@Composable
fun ErrorScreen(message: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "האפליקציה לא הצליחה להתחבר ל-Firebase",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(16.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
        Text(
            "בדוק:\n" +
                "1. שמילאת את 4 הערכים בקובץ FirebaseConfig.kt\n" +
                "2. שהפעלת Anonymous Authentication בקונסולת Firebase\n" +
                "3. שיצרת Firestore Database ופרסמת את ה-Rules\n" +
                "4. שיש חיבור לאינטרנט",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

/* ---------------- פודיום: מי עושה הכי הרבה ---------------- */

@Composable
fun Podium(
    repo: Repo,
    members: List<Member>,
    effortByMember: Map<String, Int>,
    myId: String
) {
    val max = effortByMember.values.maxOrNull() ?: 0
    if (max <= 0) return

    // ממוינים כך שהמוביל באמצע, כמו פודיום אמיתי
    val ranked = members
        .map { it to (effortByMember[it.id] ?: 0) }
        .sortedByDescending { it.second }
    val arranged = when (ranked.size) {
        0, 1 -> ranked
        2 -> listOf(ranked[1], ranked[0])
        else -> {
            val rest = ranked.drop(1)
            val left = rest.filterIndexed { i, _ -> i % 2 == 0 }
            val right = rest.filterIndexed { i, _ -> i % 2 == 1 }
            left.reversed() + listOf(ranked[0]) + right
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(Space.m)) {
            Text(
                "מי מחזיק את הבית",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(Space.m))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                arranged.forEach { (member, score) ->
                    val share = score.toFloat() / max
                    // 52dp למי שכמעט לא עשה, עד 104dp למוביל
                    val size = (52 + (52 * share)).dp
                    val isLeader = score == max && score > 0

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MemberAvatar(
                            repo = repo,
                            memberId = member.id,
                            name = member.name,
                            photoId = member.photoId,
                            size = size,
                            ring = isLeader
                        )
                        Spacer(Modifier.height(Space.s))
                        Text(
                            if (member.id == myId) "${member.name} (אתה)" else member.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = memberColor(member.id)
                        )
                        Text(
                            "$score נקודות",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }
}
