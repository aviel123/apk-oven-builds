@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aviel.hometasks.data.Prefs
import com.aviel.hometasks.location.HomeGeofence
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

@SuppressLint("MissingPermission")
@Composable
fun LocationSettingsCard(prefs: Prefs) {
    val context = LocalContext.current
    var status by remember { mutableStateOf<String?>(null) }
    var enabled by remember { mutableStateOf(prefs.geofenceEnabled) }
    var hasLocation by remember { mutableStateOf(prefs.hasHomeLocation) }
    var radius by remember { mutableStateOf(prefs.homeRadius) }

    var awaitingBackground by remember { mutableStateOf(false) }

    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            HomeGeofence.register(context) { ok, err ->
                enabled = ok
                status = if (ok) "התזכורות פעילות" else "ההפעלה נכשלה: $err"
            }
        } else {
            status = "צריך לבחור \"אפשר תמיד\" בהרשאות המיקום"
        }
    }

    val foregroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (!granted) {
            status = "הרשאת המיקום נדחתה"
        } else if (awaitingBackground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    fun captureCurrentLocation() {
        if (!HomeGeofence.hasForegroundPermission(context)) {
            awaitingBackground = false
            foregroundLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        status = "מאתר מיקום…"
        try {
            LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc == null) {
                        status = "לא הצלחתי לקבל מיקום. ודא ששירותי המיקום דולקים."
                    } else {
                        prefs.homeLat = loc.latitude
                        prefs.homeLng = loc.longitude
                        hasLocation = true
                        status = "מיקום הבית נשמר"
                    }
                }
                .addOnFailureListener { e -> status = "שגיאה: ${e.message}" }
        } catch (e: SecurityException) {
            status = "אין הרשאת מיקום"
        }
    }

    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("תזכורות לפי מיקום", fontWeight = FontWeight.SemiBold)
            Text(
                "כשתצא מהבית תקבל התראה עם כל רשימת הקניות. כשתחזור — סיכום המשימות הפתוחות.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )

            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { captureCurrentLocation() }) {
                Text(if (hasLocation) "עדכן את מיקום הבית" else "השתמש במיקום הנוכחי")
            }

            if (hasLocation) {
                Spacer(Modifier.height(12.dp))
                Text("רדיוס: ${radius.toInt()} מטר", style = MaterialTheme.typography.bodyMedium)
                Row {
                    listOf(100f, 150f, 250f, 400f).forEach { r ->
                        FilterChip(
                            selected = radius == r,
                            onClick = {
                                radius = r
                                prefs.homeRadius = r
                                if (enabled) HomeGeofence.register(context) { ok, _ -> enabled = ok }
                            },
                            label = { Text("${r.toInt()}מ") },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
                Text(
                    "מתחת ל-100 מטר יגרום להתראות שווא. 150 מטר מתאים לרוב הבתים.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Switch(
                        checked = enabled,
                        onCheckedChange = { want ->
                            if (!want) {
                                HomeGeofence.remove(context)
                                enabled = false
                                status = "התזכורות כבויות"
                            } else if (!HomeGeofence.hasForegroundPermission(context)) {
                                awaitingBackground = true
                                foregroundLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            } else if (!HomeGeofence.hasBackgroundPermission(context)) {
                                backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                            } else {
                                HomeGeofence.register(context) { ok, err ->
                                    enabled = ok
                                    status = if (ok) "התזכורות פעילות" else "ההפעלה נכשלה: $err"
                                }
                            }
                        }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("הפעל תזכורות לפי מיקום")
                }
            }

            status?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
