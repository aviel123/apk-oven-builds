package com.aviel.hometasks.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** שגיאות Firestore/Auth שאחרת היו נבלעות בשקט */
object Diagnostics {
    var lastError by mutableStateOf<String?>(null)

    fun report(where: String, e: Throwable?) {
        lastError = "$where: ${e?.message ?: "שגיאה לא ידועה"}"
    }
}
