@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aviel.hometasks.data.Member
import com.aviel.hometasks.data.Repo
import com.aviel.hometasks.util.ImageUtils

/* ---------- כותרת קטע ---------- */

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = Space.m, bottom = Space.xs)
    )
}

/* ---------- סינון לפי מי צריך לבצע ---------- */

/** ערך מיוחד ל"לא משויך", כדי להבדיל אותו מ-null שמשמעותו "הכל" */
const val UNASSIGNED = "\u0000unassigned"

@Composable
fun AssigneeFilterRow(
    members: List<Member>,
    myId: String,
    selected: String?,
    counts: Map<String?, Int>,
    onSelect: (String?) -> Unit
) {
    if (members.size < 2) return

    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(labelWithCount("הכל", counts[null])) }
            )
        }
        items(members.size) { i ->
            val m = members[i]
            val tint = memberColor(m.id)
            val text = if (m.id == myId) "עליי" else m.name
            FilterChip(
                selected = selected == m.id,
                onClick = { onSelect(m.id) },
                label = { Text(labelWithCount(text, counts[m.id])) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = tint.copy(alpha = 0.20f),
                    selectedLabelColor = tint,
                    labelColor = tint
                )
            )
        }
        item {
            FilterChip(
                selected = selected == UNASSIGNED,
                onClick = { onSelect(UNASSIGNED) },
                label = { Text(labelWithCount("לא משויך", counts[UNASSIGNED])) }
            )
        }
    }
}

private fun labelWithCount(text: String, count: Int?): String =
    if (count != null && count > 0) "$text · $count" else text

/* ---------- החלקה לפעולה ---------- */

/**
 * החלקה לכיוון אחד מבצעת, לכיוון השני עורכת.
 * confirmValueChange מחזיר false כדי שהשורה תחזור למקומה אחרי הפעולה.
 */
@Composable
fun SwipeRow(
    onComplete: (() -> Unit)?,
    onEdit: (() -> Unit)?,
    content: @Composable () -> Unit
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onComplete?.invoke()
                SwipeToDismissBoxValue.EndToStart -> onEdit?.invoke()
                else -> Unit
            }
            false
        },
        positionalThreshold = { distance -> distance * 0.35f }
    )

    val background by animateColorAsState(
        when (state.dismissDirection) {
            SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primary
            SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.secondaryContainer
            else -> Color.Transparent
        },
        label = "swipeBackground"
    )

    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = onComplete != null,
        enableDismissFromEndToStart = onEdit != null,
        backgroundContent = {
            val isComplete = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Row(
                Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(background)
                    .padding(horizontal = Space.l),
                horizontalArrangement = if (isComplete) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.dismissDirection != SwipeToDismissBoxValue.Settled) {
                    Icon(
                        if (isComplete) Icons.Default.Check else Icons.Default.Edit,
                        contentDescription = null,
                        tint = if (isComplete) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        },
        content = { content() }
    )
}

/* ---------- תמונה ממוזערת ---------- */

@Composable
fun PhotoThumb(
    repo: Repo,
    photoId: String,
    size: Dp = 48.dp,
    onClick: () -> Unit
) {
    var bitmap by remember(photoId) { mutableStateOf(PhotoCache.get(photoId)) }

    LaunchedEffect(photoId) {
        if (bitmap == null) {
            repo.loadPhoto(photoId) { data ->
                if (data != null) {
                    ImageUtils.base64ToBitmap(data)?.let {
                        PhotoCache.put(photoId, it)
                        bitmap = it
                    }
                }
            }
        }
    }

    Box(
        Modifier
            .size(size)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "צילום ביצוע",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/* ---------- גיליון הוספה ---------- */

@Composable
fun AddItemSheet(
    heading: String,
    placeholder: String,
    members: List<Member>,
    intervalOptions: Boolean,
    onDismiss: () -> Unit,
    dueOption: Boolean = false,
    weightOption: Boolean = false,
    pastTitles: List<String> = emptyList(),
    onAdd: (text: String, assignee: String, interval: Int, dueAt: Long, weight: Int) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var assignee by remember { mutableStateOf("") }
    var interval by remember { mutableStateOf(7) }
    var dueAt by remember { mutableStateOf(0L) }
    var weight by remember { mutableStateOf(2) }

    val matches = remember(text, pastTitles) {
        val q = text.trim()
        if (q.length < 1) emptyList()
        else pastTitles.filter { it.contains(q, ignoreCase = true) && !it.equals(q, true) }
            .distinct()
            .take(6)
    }
    val sheetState = rememberModalBottomSheetState()

    val submit = {
        val clean = text.trim()
        if (clean.isNotEmpty()) {
            onAdd(clean, assignee, interval, dueAt, weight)
            text = ""
            onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.l)
                .padding(bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            Text(heading, style = MaterialTheme.typography.headlineSmall)

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(placeholder) },
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )

            if (intervalOptions) {
                Text("כל כמה זמן", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    listOf(1 to "יום", 7 to "שבוע", 14 to "שבועיים", 30 to "חודש")
                        .forEach { (d, label) ->
                            FilterChip(
                                selected = interval == d,
                                onClick = { interval = d },
                                label = { Text(label) }
                            )
                        }
                }
            }

            if (matches.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "כבר היה אצלכם",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(matches.size) { i ->
                            SuggestionChip(
                                onClick = { text = matches[i] },
                                label = { Text(matches[i]) }
                            )
                        }
                    }
                }
            }

            if (weightOption) {
                Text("כמה זה מאמץ", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    listOf(1 to "קל", 2 to "רגיל", 3 to "כבד").forEach { (w, label) ->
                        FilterChip(
                            selected = weight == w,
                            onClick = { weight = w },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (dueOption) {
                DueTimeSection(dueAt) { dueAt = it }
            }

            if (members.size > 1) {
                Text("על מי זה", style = MaterialTheme.typography.labelLarge)
                AssigneePicker(assignee, members) { assignee = it }
            }

            Button(
                onClick = submit,
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) { Text("הוסף", style = MaterialTheme.typography.titleMedium) }
        }
    }
}
