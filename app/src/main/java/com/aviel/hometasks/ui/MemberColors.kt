package com.aviel.hometasks.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs

/**
 * צבע קבוע לכל חבר בית, נגזר מהמזהה שלו.
 * אותו אדם יקבל תמיד את אותו צבע בכל המסכים ובשני המכשירים,
 * כי הבחירה מבוססת על המזהה ולא על סדר ההצטרפות.
 */
object MemberColors {

    private val onLight = listOf(
        Color(0xFF1489B8),  // תכלת עמוק
        Color(0xFFB0561B),  // כתום שרוף
        Color(0xFF9E3363),  // ורוד עתיק
        Color(0xFF5A4BB0),  // סגול
        Color(0xFF1C7A57),  // ירוק
        Color(0xFF8A6D1F)   // חרדל
    )

    private val onDark = listOf(
        Color(0xFF6FCDEF),
        Color(0xFFF0A96B),
        Color(0xFFF29CBE),
        Color(0xFFB4A6F2),
        Color(0xFF7BD6AC),
        Color(0xFFE0C879)
    )

    fun indexFor(id: String): Int =
        if (id.isEmpty()) 0 else abs(id.hashCode()) % onLight.size

    /** לשימוש מחוץ ל-Compose, למשל בווידג'ט */
    fun argb(id: String, dark: Boolean): Int {
        val list = if (dark) onDark else onLight
        return list[indexFor(id)].toArgb()
    }
}

@Composable
@ReadOnlyComposable
fun memberColor(id: String): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val index = MemberColors.indexFor(id)
    return if (dark) darkPalette[index] else lightPalette[index]
}

private val lightPalette = listOf(
    Color(0xFF1489B8),
    Color(0xFFB0561B),
    Color(0xFF9E3363),
    Color(0xFF5A4BB0),
    Color(0xFF1C7A57),
    Color(0xFF8A6D1F)
)

private val darkPalette = listOf(
    Color(0xFF6FCDEF),
    Color(0xFFF0A96B),
    Color(0xFFF29CBE),
    Color(0xFFB4A6F2),
    Color(0xFF7BD6AC),
    Color(0xFFE0C879)
)
