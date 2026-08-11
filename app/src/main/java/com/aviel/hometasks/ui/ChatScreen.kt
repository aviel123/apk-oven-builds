@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.selection.SelectionContainer
import com.aviel.hometasks.data.ChatMessage
import com.aviel.hometasks.data.Member
import com.aviel.hometasks.data.Repo

@Composable
fun ChatScreen(
    repo: Repo,
    names: Map<String, String>,
    members: List<Member>,
    myId: String
) {
    val messages by remember { repo.chat() }.collectAsState(initial = emptyList())
    val typingMap by remember { repo.typing() }.collectAsState(initial = emptyMap())
    var draft by remember { mutableStateOf("") }
    var lastTypingPing by remember { mutableStateOf(0L) }
    val listState = rememberLazyListState()

    // שעון פנימי — בלעדיו "מקליד" היה נתקע על המסך אחרי שהשני עצר
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1500)
        }
    }
    val typers = typingMap
        .filterKeys { it != myId }
        .filterValues { it > 0L && now - it < 6000 }
        .keys
        .mapNotNull { id -> names[id]?.let { id to it } }

    // יציאה מהמסך מכבה את הסימון
    DisposableEffect(Unit) {
        onDispose { repo.setTyping(false) }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(listState.layoutInfo.totalItemsCount)
    }

    LaunchedEffect(typers.size) {
        if (typers.isNotEmpty()) {
            listState.animateScrollToItem(listState.layoutInfo.totalItemsCount)
        }
    }

    // כשגובה החלון משתנה (מקלדת נפתחת) — לגלול לסוף
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(imeBottom) {
        if (imeBottom > 0 && messages.isNotEmpty()) {
            listState.animateScrollToItem(listState.layoutInfo.totalItemsCount)
        }
    }

    val send = {
        val text = draft.trim()
        if (text.isNotEmpty()) {
            repo.sendChat(text)
            draft = ""
            lastTypingPing = 0L
            repo.setTyping(false)
        }
    }

    Column(Modifier.fillMaxSize()) {

        if (messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "כאן אפשר לתאם בלי להעמיס על הרשימות.\nכל הודעה אפשר להפוך למשימה בלחיצה.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { Spacer(Modifier.height(8.dp)) }
                items(messages, key = { it.id }) { m ->
                    MessageBubble(
                        message = m,
                        mine = m.who == myId,
                        senderName = names[m.who] ?: "?",
                        senderColor = memberColor(m.who),
                        senderPhotoId = members.firstOrNull { it.id == m.who }?.photoId ?: "",
                        repo = repo,
                        onConvert = { kind -> repo.convertChatMessage(m, kind) }
                    )
                }
                if (typers.isNotEmpty()) {
                    item(key = "typing") { TypingBubble(typers) }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }

        Surface(tonalElevation = 3.dp) {
            Row(
                Modifier.fillMaxWidth().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = {
                        draft = it
                        // דיווח מווסת: כתיבה אחת ל-Firestore כל 3 שניות לכל היותר
                        val t = System.currentTimeMillis()
                        if (it.isNotBlank() && t - lastTypingPing > 3000) {
                            lastTypingPing = t
                            repo.setTyping(true)
                        }
                        if (it.isBlank() && lastTypingPing != 0L) {
                            lastTypingPing = 0L
                            repo.setTyping(false)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("הודעה…") },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() })
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(onClick = send, enabled = draft.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, "שלח")
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    mine: Boolean,
    senderName: String,
    senderColor: androidx.compose.ui.graphics.Color,
    senderPhotoId: String,
    repo: Repo,
    onConvert: (String) -> Unit
) {
    var showActions by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!mine) {
            MemberAvatar(
                repo = repo,
                memberId = message.who,
                name = senderName,
                photoId = senderPhotoId,
                size = 32.dp
            )
            Spacer(Modifier.width(8.dp))
        }
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(Modifier.padding(10.dp)) {
                if (!mine) Text(
                    senderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = senderColor
                )
                SelectionContainer {
                    Text(message.text, style = MaterialTheme.typography.bodyLarge)
                }
                Text(
                    formatDayTime(message.at),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )

                when (message.convertedTo) {
                    "task" -> ConvertedTag("נוספה למשימות")
                    "shopping" -> ConvertedTag("נוספה לקניות")
                    else -> {
                        if (!showActions) {
                            TextButton(
                                onClick = { showActions = true },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) { Text("הפוך לפעולה", style = MaterialTheme.typography.labelMedium) }
                        } else {
                            Row {
                                TextButton(
                                    onClick = { onConvert("task"); showActions = false },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Icon(Icons.Default.AddTask, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("משימה", style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(
                                    onClick = { onConvert("shopping"); showActions = false },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Icon(Icons.Default.ShoppingCart, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("קנייה", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConvertedTag(text: String) {
    Text(
        "✓ $text",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 2.dp)
    )
}

/** "שחר מקליד…" עם שלוש נקודות מהבהבות */
@Composable
private fun TypingBubble(typers: List<Pair<String, String>>) {
    val tint = memberColor(typers.first().first)
    val joined = typers.joinToString(", ") { it.second }
    val label = if (typers.size == 1) "$joined מקליד/ה" else "$joined מקלידים"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    color = tint
                )
                Spacer(Modifier.width(8.dp))
                repeat(3) { i -> TypingDot(i, tint) }
            }
        }
    }
}

@Composable
private fun TypingDot(index: Int, tint: androidx.compose.ui.graphics.Color) {
    val transition = rememberInfiniteTransition(label = "dot$index")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = index * 200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha$index"
    )
    Box(
        Modifier
            .padding(horizontal = 2.dp)
            .size(6.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(tint)
    )
}
