package app.dabdrive.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.dabdrive.settings.ThemeMode
import app.dabdrive.settings.UiSettings

@Composable
fun DabTheme(settings: UiSettings, content: @Composable () -> Unit) {
    val accent = Color(settings.accent.argb)
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
    }
    val base = if (dark) Color(0xFF14171A) else Color(0xFFF6F7F9)
    val scheme = if (dark) {
        val black = settings.theme == ThemeMode.BLACK
        darkColorScheme(
            primary = accent,
            onPrimary = Color.Black,
            primaryContainer = lerp(Color.Black, accent, 0.35f),
            onPrimaryContainer = Color.White,
            background = if (black) Color.Black else base,
            surface = if (black) Color.Black else base,
            surfaceVariant = if (black) Color(0xFF121212) else Color(0xFF20252A),
        )
    } else {
        val strong = lerp(accent, Color.Black, 0.35f)
        lightColorScheme(
            primary = strong,
            onPrimary = Color.White,
            primaryContainer = lerp(Color.White, accent, 0.35f),
            onPrimaryContainer = Color.Black,
            background = base,
            surface = base,
            surfaceVariant = Color.White,
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * settings.textScalePercent / 100f),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
