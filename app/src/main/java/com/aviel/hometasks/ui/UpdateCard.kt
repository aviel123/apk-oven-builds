@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import android.app.DownloadManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aviel.hometasks.update.UpdateInfo
import com.aviel.hometasks.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * כרטיס עדכון בהגדרות. בודק ברקע, מוריד דרך מנהל ההורדות,
 * ומפעיל את מתקין המערכת כשהקובץ מוכן.
 */
@Composable
fun UpdateCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var available by remember { mutableStateOf<UpdateInfo?>(null) }
    var state by remember { mutableStateOf("idle") } // idle | checking | downloading | ready
    var message by remember { mutableStateOf<String?>(null) }
    var downloadId by remember { mutableStateOf<Long?>(null) }

    // בדיקה אוטומטית בכניסה למסך
    LaunchedEffect(Unit) {
        val found = withContext(Dispatchers.IO) { Updater.check(context) }
        if (found != null) available = found
    }

    // מעקב אחרי ההורדה
    LaunchedEffect(downloadId) {
        val id = downloadId ?: return@LaunchedEffect
        val dm = context.getSystemService(DownloadManager::class.java)
        while (true) {
            delay(800)
            val cursor = dm.query(DownloadManager.Query().setFilterById(id)) ?: break
            cursor.use {
                if (it.moveToFirst()) {
                    val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        state = "ready"
                        downloadId = null
                    } else if (status == DownloadManager.STATUS_FAILED) {
                        state = "idle"
                        message = "ההורדה נכשלה"
                        downloadId = null
                    }
                }
            }
            if (downloadId == null) break
        }
    }

    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("עדכוני אפליקציה", fontWeight = FontWeight.SemiBold)
            Text(
                "גרסה מותקנת ${Updater.currentVersionName(context)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )

            val update = available
            if (update != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text("יש גרסה חדשה: ${update.versionName}", fontWeight = FontWeight.SemiBold)
                        if (update.notes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(update.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            when {
                state == "downloading" -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text("מוריד…", style = MaterialTheme.typography.bodySmall)
                }

                state == "ready" && update != null -> {
                    Button(onClick = {
                        Updater.install(context, Updater.installedFile(context, update))
                    }) { Text("התקן עכשיו") }
                }

                update != null -> {
                    Button(onClick = {
                        if (!Updater.canInstall(context)) {
                            Updater.requestInstallPermission(context)
                            message = "אשרו התקנה ממקור זה, ואז חזרו ולחצו שוב"
                        } else {
                            val id = Updater.download(context, update)
                            if (id != null) {
                                downloadId = id
                                state = "downloading"
                                message = null
                            } else {
                                message = "לא ניתן להתחיל את ההורדה"
                            }
                        }
                    }) { Text("הורד עדכון") }
                }

                else -> {
                    OutlinedButton(
                        enabled = state != "checking",
                        onClick = {
                            state = "checking"
                            message = null
                            scope.launch {
                                val found = withContext(Dispatchers.IO) {
                                    Updater.check(context, force = true)
                                }
                                state = "idle"
                                if (found == null) message = "אתם על הגרסה האחרונה"
                                else available = found
                            }
                        }
                    ) { Text(if (state == "checking") "בודק…" else "בדוק עדכונים") }
                }
            }

            message?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
