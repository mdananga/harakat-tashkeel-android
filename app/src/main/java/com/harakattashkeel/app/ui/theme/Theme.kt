package com.harakattashkeel.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.harakattashkeel.app.model.ThemeMode

// Palette: Google Translate-inspired calm surfaces + Emerald-Teal brand + Warm Amber low-confidence cues
val TealPrimary = Color(0xFF0F766E)
val TealLight = Color(0xFF14B8A6)
val TealContainerLight = Color(0xFFCCFBF1)
val OnTealContainerLight = Color(0xFF042F2E)
val TealContainerDark = Color(0xFF134E4A)
val OnTealContainerDark = Color(0xFF99F6E4)

val AmberWarning = Color(0xFFD97706)
val AmberWarningLight = Color(0xFFF59E0B)
val AmberBgLight = Color(0xFFFEF3C7)
val AmberBgDark = Color(0xFF451A03)

private val LightColors = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = OnTealContainerLight,
    secondary = Color(0xFF3B6662),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6F0EF),
    onSecondaryContainer = Color(0xFF133331),
    tertiary = AmberWarning,
    onTertiary = Color.White,
    tertiaryContainer = AmberBgLight,
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF4F7F9),
    onBackground = Color(0xFF101820),
    surface = Color(0xFFF4F7F9),
    onSurface = Color(0xFF101820),
    surfaceVariant = Color(0xFFE8EEF2),
    onSurfaceVariant = Color(0xFF4A5965),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFCFD),
    surfaceContainer = Color(0xFFEEF3F6),
    surfaceContainerHigh = Color(0xFFE5ECF0),
    surfaceContainerHighest = Color(0xFFDCE4EA),
    outline = Color(0xFFC6D1D9),
    outlineVariant = Color(0xFFDCE4EA)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4FD1C5),
    onPrimary = Color(0xFF003733),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = OnTealContainerDark,
    secondary = Color(0xFFA9CBC8),
    onSecondary = Color(0xFF143532),
    secondaryContainer = Color(0xFF1E3736),
    onSecondaryContainer = Color(0xFFC6E5E2),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = AmberBgDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = Color(0xFF0E1316),
    onBackground = Color(0xFFE6EDF0),
    surface = Color(0xFF0E1316),
    onSurface = Color(0xFFE6EDF0),
    surfaceVariant = Color(0xFF212B31),
    onSurfaceVariant = Color(0xFF9FB0BA),
    surfaceContainerLowest = Color(0xFF141B1F),
    surfaceContainerLow = Color(0xFF172025),
    surfaceContainer = Color(0xFF1C262C),
    surfaceContainerHigh = Color(0xFF222E35),
    surfaceContainerHighest = Color(0xFF293740),
    outline = Color(0xFF394A54),
    outlineVariant = Color(0xFF28353D)
)

@Composable
fun HarakatTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (isDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        isDark -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
