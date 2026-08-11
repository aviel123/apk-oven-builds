@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aviel.hometasks.data.HistoryEntry
import com.aviel.hometasks.data.Member
import com.aviel.hometasks.data.Repo
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close

@Composable
fun HistoryScreen(
    repo: Repo,
    history: List<HistoryEntry>,
    members: List<Member>,
    names: Map<String, String>
) {
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<String?>(null) }
    var viewing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingDelete by remember { mutableStateOf<HistoryEntry?>(null) }

    viewing?.let { (id, caption) ->
        PhotoViewerDialog(repo, id, caption) { viewing = null }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("למחוק מההיסטוריה?") },
            text = {
                Text(
                    "\"${entry.what}\" יימחק לצמיתות. הסטטיסטיקה והחיזוי יתעדכנו בהתאם."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    repo.deleteHistoryEntry(entry.id)
                    pendingDelete = null
                }) { Text("מחק") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("ביטול") }
            }
        )
    }

    var personFilter by remember { mutableStateOf<String?>(null) }

    val needle = query.trim().lowercase()
    val filtered = history.filter {
        (typeFilter == null || it.type == typeFilter) &&
            (personFilter == null || it.who == personFilter) &&
            (needle.isEmpty() || it.what.lowercase().contains(needle))
    }
    val byDay = filtered.groupBy { formatDate(it.at) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("חפש בהיסטוריה…") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "נקה") }
                }
            }
        )
        Spacer(Modifier.height(8.dp))
        Row {
            listOf(null to "הכל", "משימה" to "משימות", "קנייה" to "קניות", "משימה חוזרת" to "חוזרות")
                .forEach { (value, label) ->
                    FilterChip(
                        selected = typeFilter == value,
                        onClick = { typeFilter = value },
                        label = { Text(label) },
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
        }

        if (members.size > 1) {
            Row {
                FilterChip(
                    selected = personFilter == null,
                    onClick = { personFilter = null },
                    label = { Text("כולם") },
                    modifier = Modifier.padding(end = 6.dp)
                )
                members.forEach { m ->
                    val tint = memberColor(m.id)
                    FilterChip(
                        selected = personFilter == m.id,
                        onClick = { personFilter = m.id },
                        label = { Text(m.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tint.copy(alpha = 0.20f),
                            selectedLabelColor = tint,
                            labelColor = tint
                        ),
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "${filtered.size} רשומות",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyState(
                if (needle.isEmpty()) "אין רשומות בסינון הזה"
                else "לא נמצאו תוצאות עבור \"$query\""
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                byDay.forEach { (day, entries) ->
                    item(key = "d-$day") {
                        Text(
                            day,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
                    }
                    items(entries, key = { it.id }) { h ->
                        Card {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    androidx.compose.foundation.text.selection.SelectionContainer {
                                        Text(h.what, style = MaterialTheme.typography.bodyLarge)
                                    }
                                    Row {
                                        Text(
                                            names[h.who] ?: "?",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = memberColor(h.who)
                                        )
                                        Text(
                                            " · ${h.type} · ${formatDayTime(h.at)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                                if (h.photoId.isNotEmpty()) {
                                    IconButton(onClick = { viewing = h.photoId to h.what }) {
                                        Icon(
                                            Icons.Default.Image,
                                            "צפה בצילום",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(onClick = { pendingDelete = h }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        "מחק רשומה",
                                        tint = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}
