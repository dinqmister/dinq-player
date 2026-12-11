package com.example.offlineplayer

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

data class AppTheme(
    val name: String,
    val dark: Boolean,
    val primary: Color,
    val background: Color,
    val surface: Color
)

val AppThemes = listOf(
    AppTheme("Классика", true, Color(0xFF8AB4F8), Color(0xFF121212), Color(0xFF1E1E1E)),
    AppTheme("Светлая", false, Color(0xFF3F51B5), Color(0xFFFAFAFA), Color(0xFFFFFFFF)),
    AppTheme("Полночь", true, Color(0xFFBB86FC), Color(0xFF000000), Color(0xFF0D0D0D)),
    AppTheme("Океан", true, Color(0xFF4FC3F7), Color(0xFF0A1929), Color(0xFF102A43)),
    AppTheme("Лес", true, Color(0xFF81C784), Color(0xFF0F1F14), Color(0xFF183222)),
    AppTheme("Закат", true, Color(0xFFFF8A65), Color(0xFF1F1218), Color(0xFF2D1A22)),
    AppTheme("Сакура", false, Color(0xFFD81B60), Color(0xFFFFF0F5), Color(0xFFFFFFFF)),
    AppTheme("Лаванда", false, Color(0xFF7E57C2), Color(0xFFF5F0FF), Color(0xFFFFFFFF)),
    AppTheme("Мята", false, Color(0xFF00897B), Color(0xFFECFBF7), Color(0xFFFFFFFF)),
    AppTheme("Лава", true, Color(0xFFFF5252), Color(0xFF1A0A0A), Color(0xFF2A1111)),
    AppTheme("Золото", true, Color(0xFFFFC107), Color(0xFF16130A), Color(0xFF241E0D)),
    AppTheme("Неон", true, Color(0xFF39FF14), Color(0xFF0B0B14), Color(0xFF15152A)),
    AppTheme("Кофе", true, Color(0xFFD7A86E), Color(0xFF1E1612), Color(0xFF2C211A)),
    AppTheme("Арктика", false, Color(0xFF0288D1), Color(0xFFEEF6FB), Color(0xFFFFFFFF)),
    AppTheme("Космос", true, Color(0xFF7C4DFF), Color(0xFF0B0620), Color(0xFF150D33)),
    AppTheme("Малина", true, Color(0xFFEC407A), Color(0xFF1D0B14), Color(0xFF2D1220)),
    AppTheme("Изумруд", true, Color(0xFF00E676), Color(0xFF071A12), Color(0xFF0E2A1D)),
    AppTheme("Графит", true, Color(0xFFB0BEC5), Color(0xFF1C1F22), Color(0xFF262A2E)),
    AppTheme("Персик", false, Color(0xFFF4511E), Color(0xFFFFF3EA), Color(0xFFFFFFFF)),
    AppTheme("Ретровейв", true, Color(0xFFFF2EC4), Color(0xFF1A0933), Color(0xFF2A0F4D))
)

/** Своя тема из выбранного цвета (палитра): фон подкрашивается в оттенок цвета, а не чернеет. */
fun customTheme(color: Int, dark: Boolean): AppTheme {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color, hsv)
    val gray = hsv[1] < 0.12f
    val p = Color(color)
    return if (dark) {
        val bg = if (gray) Color(0xFF161616)
        else Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.50f, 0.17f)))
        val sf = if (gray) Color(0xFF222222)
        else Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.45f, 0.25f)))
        AppTheme("Своя", true, p, bg, sf)
    } else {
        val bg = if (gray) Color(0xFFF6F6F6)
        else Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.10f, 0.97f)))
        AppTheme("Своя", false, p, bg, Color.White)
    }
}

private fun contrast(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

/** Подтягивает акцентный цвет, чтобы он был виден на фоне. */
private fun readableAccent(primary: Color, bg: Color, dark: Boolean): Color {
    var c = primary
    var i = 0
    while (contrast(c, bg) < 3.2f && i < 12) {
        c = lerp(c, if (dark) Color.White else Color.Black, 0.12f)
        i++
    }
    return c
}

/** Итоговая тема: выбранная, своя (index = -1) или чёрная в режиме экономии. */
fun resolveTheme(index: Int, customColor: Int, customDark: Boolean, powerSaver: Boolean): AppTheme {
    val base = if (index < 0) customTheme(customColor, customDark) else AppThemes[index.coerceIn(0, AppThemes.lastIndex)]
    if (!powerSaver) return base
    return AppTheme(
        "Экономия",
        true,
        lerp(base.primary, Color(0xFF808080), 0.45f),
        Color.Black,
        Color(0xFF080808)
    )
}

fun AppTheme.toColorScheme(): ColorScheme {
    val text = if (dark) Color(0xFFECECEC) else Color(0xFF1B1B1B)
    val textVariant = if (dark) Color(0xFFB4B4B4) else Color(0xFF5A5A5A)
    val accent = readableAccent(primary, background, dark)
    val onPrimary = if (accent.luminance() > 0.5f) Color(0xFF101010) else Color.White
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onPrimary,
        primaryContainer = lerp(surface, accent, 0.30f),
        onPrimaryContainer = text,
        secondary = accent,
        onSecondary = onPrimary,
        secondaryContainer = lerp(surface, accent, 0.25f),
        onSecondaryContainer = text,
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = lerp(surface, accent, 0.14f),
        onSurfaceVariant = textVariant,
        surfaceTint = accent,
        outline = textVariant
    )
}

@Composable
fun PlayerTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val scheme = remember(theme) { theme.toColorScheme() }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = scheme.background.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = scheme.surface.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !theme.dark
            controller.isAppearanceLightNavigationBars = !theme.dark
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
