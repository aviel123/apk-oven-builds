@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aviel.hometasks.data.Categories
import com.aviel.hometasks.data.Member

/**
 * דיאלוג עריכה אחד שמשרת משימות, קניות ומשימות חוזרות.
 * intervalDays = null אומר שאין שדה תדירות לפריט הזה.
 */
@Composable
fun EditItemDialog(
    heading: String,
    initialTitle: String,
    initialAssignee: String,
    initialInterval: Int?,
    members: List<Member>,
    onDismiss: () -> Unit,
    initialCategory: String? = null,
    initialDue: Long? = null,
    initialWeight: Int? = null,
    onSave: (title: String, assignee: String, interval: Int?, category: String, dueAt: Long, weight: Int) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var assignee by remember { mutableStateOf(initialAssignee) }
    var interval by remember { mutableStateOf(initialInterval) }
    var category by remember { mutableStateOf(initialCategory ?: "") }
    var dueAt by remember { mutableStateOf(initialDue ?: 0L) }
    var weight by remember { mutableStateOf(initialWeight ?: 2) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("תיאור") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (interval != null) {
                    Text("תדירות", style = MaterialTheme.typography.labelLarge)
                    Row {
                        listOf(1 to "יום", 7 to "שבוע", 14 to "שבועיים", 30 to "חודש")
                            .forEach { (d, label) ->
                                FilterChip(
                                    selected = interval == d,
                                    onClick = { interval = d },
                                    label = { Text(label) },
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            }
                    }
                }

                if (initialWeight != null) {
                    Text("כמה זה מאמץ", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(1 to "קל", 2 to "רגיל", 3 to "כבד").forEach { (w, label) ->
                            FilterChip(
                                selected = weight == w,
                                onClick = { weight = w },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                if (initialDue != null) {
                    DueTimeSection(dueAt) { dueAt = it }
                }

                if (initialCategory != null) {
                    Text("קטגוריה", style = MaterialTheme.typography.labelLarge)
                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(Categories.CATEGORIES.size) { i ->
                            val c = Categories.CATEGORIES[i]
                            FilterChip(
                                selected = category == c,
                                onClick = { category = c },
                                label = { Text(c) }
                            )
                        }
                    }
                }

                if (members.isNotEmpty()) {
                    Text("שיוך", style = MaterialTheme.typography.labelLarge)
                    AssigneePicker(assignee, members) { assignee = it }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title.trim(), assignee, interval, category, dueAt, weight) },
                enabled = title.isNotBlank()
            ) { Text("שמור") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ביטול") }
        }
    )
}

@Composable
fun AssigneePicker(
    current: String,
    members: List<Member>,
    onSelect: (String) -> Unit
) {
    Row {
        FilterChip(
            selected = current.isEmpty(),
            onClick = { onSelect("") },
            label = { Text("לא משויך") },
            modifier = Modifier.padding(end = 4.dp)
        )
        members.forEach { m ->
            val tint = memberColor(m.id)
            FilterChip(
                selected = current == m.id,
                onClick = { onSelect(m.id) },
                label = { Text(m.name) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = tint.copy(alpha = 0.20f),
                    selectedLabelColor = tint,
                    labelColor = tint
                ),
                modifier = Modifier.padding(end = 4.dp)
            )
        }
    }
}

/** תגית "משויך ל-" קטנה */
@Composable
fun AssigneeBadge(assignee: String, names: Map<String, String>, myId: String) {
    if (assignee.isEmpty()) return
    val mine = assignee == myId
    val tint = memberColor(assignee)
    Surface(
        color = tint.copy(alpha = 0.16f),
        contentColor = tint,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            if (mine) "עליי" else "על ${names[assignee] ?: "?"}",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
