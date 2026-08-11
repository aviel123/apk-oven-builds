@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val dueFmt = SimpleDateFormat("EEE d/M · HH:mm", Locale("he"))

fun formatDue(ms: Long): String = dueFmt.format(Date(ms))

private fun at(daysAhead: Int, hour: Int): Long = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, daysAhead)
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

/**
 * בחירת מועד יעד: קיצורים מהירים לרוב המקרים,
 * ובורר מלא למי שצריך תאריך מדויק.
 */
@Composable
fun DueTimeSection(value: Long, onChange: (Long) -> Unit) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var pickedDate by remember { mutableStateOf<Long?>(null) }

    val now = System.currentTimeMillis()
    val quick = listOf(
        "היום בערב" to at(0, 19),
        "מחר בבוקר" to at(1, 9),
        "מחר בערב" to at(1, 19),
        "בעוד שבוע" to at(7, 9)
    ).filter { it.second > now }

    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Schedule,
                null,
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.outline
            )
            Spacer(Modifier.width(Space.xs))
            Text("מתי", style = MaterialTheme.typography.labelLarge)
            if (value > 0) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onChange(0L) }) { Text("בטל") }
            }
        }

        if (value > 0) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    formatDue(value),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = Space.m, vertical = Space.s)
                )
            }
        }

        FlowRowChips(
            options = quick.map { it.first },
            selectedIndex = quick.indexOfFirst { it.second == value },
            onSelect = { i -> onChange(quick[i].second) }
        )

        TextButton(onClick = { showDate = true }) { Text("בחר תאריך ושעה") }
    }

    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = if (value > 0) value else System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickedDate = state.selectedDateMillis
                    showDate = false
                    showTime = true
                }) { Text("המשך") }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text("ביטול") }
            }
        ) { DatePicker(state = state) }
    }

    if (showTime) {
        val cal = Calendar.getInstance().apply { timeInMillis = if (value > 0) value else now }
        val timeState = rememberTimePickerState(
            initialHour = if (value > 0) cal.get(Calendar.HOUR_OF_DAY) else 9,
            initialMinute = if (value > 0) cal.get(Calendar.MINUTE) else 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text("שעה") },
            text = {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val base = pickedDate ?: now
                    val result = Calendar.getInstance().apply {
                        timeInMillis = base
                        set(Calendar.HOUR_OF_DAY, timeState.hour)
                        set(Calendar.MINUTE, timeState.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    onChange(result)
                    showTime = false
                }) { Text("שמור") }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text("ביטול") }
            }
        )
    }
}

@Composable
private fun FlowRowChips(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        options.chunked(2).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                row.forEachIndexed { colIndex, label ->
                    val index = rowIndex * 2 + colIndex
                    FilterChip(
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        label = { Text(label) }
                    )
                }
            }
        }
    }
}
