@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EmptyState(text: String) {
    Box(
        Modifier.fillMaxWidth().padding(top = 72.dp, bottom = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

private val dayFmt = SimpleDateFormat("dd/MM", Locale("he"))
private val dayTimeFmt = SimpleDateFormat("dd/MM HH:mm", Locale("he"))
private val dateFmt = SimpleDateFormat("EEEE, d/M/yyyy", Locale("he"))

fun formatDay(ms: Long): String = dayFmt.format(Date(ms))
fun formatDayTime(ms: Long): String = dayTimeFmt.format(Date(ms))
fun formatDate(ms: Long): String = dateFmt.format(Date(ms))
