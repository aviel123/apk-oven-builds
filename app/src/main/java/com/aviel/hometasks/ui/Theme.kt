package com.aviel.hometasks.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/** תכלת–לבן */
private val LightColors = lightColorScheme(
    primary = Color(0xFF1CA3D8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCF2FB),
    onPrimaryContainer = Color(0xFF06344A),
    secondary = Color(0xFF64C7E9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAF7FC),
    onSecondaryContainer = Color(0xFF06344A),
    background = Color(0xFFF7FCFE),
    onBackground = Color(0xFF10232C),
    surface = Color.White,
    onSurface = Color(0xFF10232C),
    surfaceVariant = Color(0xFFE9F5FB),
    onSurfaceVariant = Color(0xFF3E5B68),
    outline = Color(0xFF7C9AA8),
    outlineVariant = Color(0xFFCBE3ED),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

/** תכלת על רקע כהה — נועד לשימוש בלילה */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF6FCDEF),
    onPrimary = Color(0xFF00344A),
    primaryContainer = Color(0xFF124F69),
    onPrimaryContainer = Color(0xFFCDEBF8),
    secondary = Color(0xFF9CD4E8),
    onSecondary = Color(0xFF04323F),
    secondaryContainer = Color(0xFF17414F),
    onSecondaryContainer = Color(0xFFD5EFF8),
    background = Color(0xFF0F1619),
    onBackground = Color(0xFFE2E9ED),
    surface = Color(0xFF161F24),
    onSurface = Color(0xFFE2E9ED),
    surfaceVariant = Color(0xFF212C33),
    onSurfaceVariant = Color(0xFFB8C9D2),
    outline = Color(0xFF89A2AF),
    outlineVariant = Color(0xFF33434C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

/** פינות נדיבות — שפת העיצוב האקספרסיבית */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

/** "system" / "light" / "dark" */
@Composable
fun AppTheme(
    mode: String = "system",
    dynamic: Boolean = false,
    content: @Composable () -> Unit
) {
    val dark = when (mode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val dynamicAvailable = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val colors = when {
        dynamic && dynamicAvailable && dark -> dynamicDarkColorScheme(context)
        dynamic && dynamicAvailable -> dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // מ-API 35 הצבע נשלט על ידי edge-to-edge, ונשאר כאן רק למכשירים ישנים
            @Suppress("DEPRECATION")
            if (android.os.Build.VERSION.SDK_INT < 35) {
                window.statusBarColor = (if (dark) colors.surface else colors.primary).toArgb()
            }
            WindowCompat.getInsetsController(window, view)
                .isAppearanceLightStatusBars = dark.not() && false
        }
    }

    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
