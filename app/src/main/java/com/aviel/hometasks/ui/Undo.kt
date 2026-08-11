package com.aviel.hometasks.ui

import androidx.compose.runtime.compositionLocalOf

/**
 * דרך אחידה להציע "בטל" אחרי פעולה הפיכה.
 * המסכים קוראים ל-LocalUndo.current("בוצע: כביסה") { ...החזרה... }
 */
typealias UndoRequest = (message: String, onUndo: () -> Unit) -> Unit

val LocalUndo = compositionLocalOf<UndoRequest> { { _, _ -> } }
