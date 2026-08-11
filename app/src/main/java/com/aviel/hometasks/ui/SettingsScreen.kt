@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.selection.SelectionContainer
import com.aviel.hometasks.data.Member
import com.aviel.hometasks.data.Prefs
import com.aviel.hometasks.data.Repo

@Composable
fun SettingsScreen(
    repo: Repo,
    prefs: Prefs,
    currentHouseName: String,
    currentMyName: String,
    householdCode: String,
    myId: String = "",
    myPhotoId: String = "",
    currentTheme: String,
    onThemeChanged: (String) -> Unit,
    dynamicColor: Boolean = false,
    onDynamicColorChanged: (Boolean) -> Unit = {},
    onMyNameChanged: (String) -> Unit,
    onLeaveHouse: () -> Unit
) {
    var myName by remember(currentMyName) { mutableStateOf(currentMyName) }
    var houseName by remember(currentHouseName) { mutableStateOf(currentHouseName) }
    var savedNote by remember { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        // --- תמונת פרופיל ---
        Card {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("התמונה שלי", fontWeight = FontWeight.SemiBold)
                Text(
                    "תופיע בצ׳אט ובסטטיסטיקה, ותהיה גלויה לבני הבית",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(12.dp))

                var showPicker by remember { mutableStateOf(false) }
                val picker = rememberPhotoPicker { base64 ->
                    repo.setMyPhoto(base64) { ok ->
                        savedNote = if (ok) "התמונה נשמרה" else "שמירת התמונה נכשלה"
                    }
                }
                if (showPicker) {
                    PhotoSourceDialog("תמונת פרופיל", picker) { showPicker = false }
                }

                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    MemberAvatar(
                        repo = repo,
                        memberId = myId,
                        name = currentMyName,
                        photoId = myPhotoId,
                        size = 64.dp
                    )
                    Spacer(Modifier.width(16.dp))
                    Column {
                        OutlinedButton(onClick = { showPicker = true }) {
                            Text(if (myPhotoId.isEmpty()) "הוסף תמונה" else "החלף תמונה")
                        }
                        if (myPhotoId.isNotEmpty()) {
                            TextButton(onClick = {
                                repo.clearMyPhoto()
                                savedNote = "התמונה הוסרה"
                            }) { Text("הסר") }
                        }
                    }
                }
            }
        }

        // --- שם אישי ---
        Card {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("השם שלי", fontWeight = FontWeight.SemiBold)
                Text(
                    "כך תופיע אצל בן/בת הזוג ובסטטיסטיקה",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = myName,
                    onValueChange = { myName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val clean = myName.trim()
                        if (clean.isNotEmpty()) {
                            prefs.userName = clean
                            repo.setMyName(clean)
                            onMyNameChanged(clean)
                            savedNote = "השם נשמר"
                        }
                    },
                    enabled = myName.isNotBlank() && myName.trim() != currentMyName
                ) { Text("שמור") }
            }
        }

        // --- שם המשפחה ---
        Card {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("שם המשפחה", fontWeight = FontWeight.SemiBold)
                Text(
                    "מופיע בראש המסך אצל שניכם",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = houseName,
                    onValueChange = { houseName = it },
                    singleLine = true,
                    placeholder = { Text("משפחת מציון") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val clean = houseName.trim()
                        if (clean.isNotEmpty()) {
                            repo.setHouseName(clean)
                            savedNote = "שם המשפחה נשמר"
                        }
                    },
                    enabled = houseName.isNotBlank() && houseName.trim() != currentHouseName
                ) { Text("שמור") }
            }
        }

        // --- מראה ---
        Card {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("מראה", fontWeight = FontWeight.SemiBold)
                Text(
                    "מצב כהה נוח יותר לעיניים בלילה",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(10.dp))
                Row {
                    listOf("system" to "לפי המכשיר", "light" to "בהיר", "dark" to "כהה")
                        .forEach { (value, label) ->
                            FilterChip(
                                selected = currentTheme == value,
                                onClick = { onThemeChanged(value) },
                                label = { Text(label) },
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                }

                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Switch(checked = dynamicColor, onCheckedChange = onDynamicColorChanged)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("צבעים לפי המכשיר")
                            Text(
                                "לוקח את הגוונים מטפט המסך שלך",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }
        }

        LocationSettingsCard(prefs)

        UpdateCard()

        // --- קוד הבית ---
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("קוד הבית", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                SelectionContainer {
                    Text(householdCode, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = {
                    clipboard.setText(AnnotatedString(householdCode))
                    savedNote = "הקוד הועתק"
                }) { Text("העתק קוד") }
            }
        }

        // --- יציאה ---
        Card {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("יציאה מהבית", fontWeight = FontWeight.SemiBold)
                Text(
                    "מנתק את המכשיר הזה מהבית. המשימות נשארות בענן ואפשר לחזור עם הקוד.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(10.dp))
                if (!confirmLeave) {
                    OutlinedButton(onClick = { confirmLeave = true }) { Text("צא מהבית") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { prefs.reset(); onLeaveHouse() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) { Text("כן, צא") }
                        TextButton(onClick = { confirmLeave = false }) { Text("ביטול") }
                    }
                }
            }
        }

        savedNote?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
