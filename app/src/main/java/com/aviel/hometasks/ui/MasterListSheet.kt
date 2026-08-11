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
import com.aviel.hometasks.data.Habits

/**
 * "הרשימה הקבועה" — לא רשימה שהוקלדה מראש, אלא מה שהמערכת
 * למדה שאתם קונים, ומתי בדרך כלל נגמר.
 */
@Composable
fun MasterListSheet(
    suggestions: List<Habits.Suggestion>,
    onDismiss: () -> Unit,
    onAdd: (List<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selected = remember { mutableStateListOf<String>() }

    LaunchedEffect(suggestions) {
        // מסומנים מראש: מה שבאמת הגיע הזמן שלו
        selected.clear()
        selected.addAll(suggestions.filter { it.overdueRatio >= 1.0 }.map { it.title })
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.s)
        ) {
            Text("הרשימה הקבועה שלכם", style = MaterialTheme.typography.headlineSmall)
            Text(
                "נבנתה מההיסטוריה — מוצרים שאתם קונים באופן קבוע, לפי המרווח הרגיל ביניכם.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }

        if (suggestions.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().padding(Space.xl),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "עוד אין מספיק היסטוריה.\nאחרי כמה שבועות של קניות זה יתמלא לבד.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f, fill = false).padding(horizontal = Space.s),
                contentPadding = PaddingValues(vertical = Space.s)
            ) {
                items(suggestions, key = { it.title }) { s ->
                    val isSelected = selected.contains(s.title)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        Row(
                            Modifier.padding(horizontal = Space.s, vertical = Space.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = {
                                    if (isSelected) selected.remove(s.title)
                                    else selected.add(s.title)
                                }
                            )
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(s.title, style = MaterialTheme.typography.bodyLarge)
                                    if (s.overdueRatio >= 1.3) {
                                        Spacer(Modifier.width(Space.s))
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(
                                                "כנראה נגמר",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(
                                                    horizontal = Space.s, vertical = 2.dp
                                                )
                                            )
                                        }
                                    }
                                }
                                Text(
                                    s.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.s)
        ) {
            Button(
                onClick = {
                    onAdd(selected.toList())
                    onDismiss()
                },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    if (selected.isEmpty()) "בחר מוצרים"
                    else "הוסף ${selected.size} לרשימה",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
