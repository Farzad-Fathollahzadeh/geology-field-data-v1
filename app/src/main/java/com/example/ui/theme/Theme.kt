package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0D47A1),         // Crisp Field Cobalt Blue (High sunlight legibility)
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFFB45309),       // High-Visibility Field Ochre / Burnt Amber
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE5CC),
    onSecondaryContainer = Color(0xFF3A1800),
    tertiary = Color(0xFF880E4F),        // Mineral Garnet Crimson
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9E2),
    onTertiaryContainer = Color(0xFF3E001D),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    outline = Color(0xFF64748B)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),         // Crisp Sky Cobalt
    onPrimary = Color(0xFF0A244D),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFFBBF24),       // Warm Field Amber
    onSecondary = Color(0xFF3A1800),
    secondaryContainer = Color(0xFF5C3408),
    onSecondaryContainer = Color(0xFFFFE5CC),
    tertiary = Color(0xFFF472B6),
    onTertiary = Color(0xFF4A0428),
    tertiaryContainer = Color(0xFF6B103D),
    onTertiaryContainer = Color(0xFFFFD9E2),
    background = Color(0xFF0F172A),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1E293B),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF94A3B8)
)

private val HighContrastColorScheme = lightColorScheme(
    primary = Color(0xFF0A2E6E),         // Ultra-high contrast Navy Ink on White for Direct Sunlight
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC7DAFF),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF9A3412),       // Deep Burnt Rust/Amber
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDDBB),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF991B1B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEE2E2),
    onTertiaryContainer = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF000000),
    outline = Color(0xFF000000)
)

private val SilverColorScheme = lightColorScheme(
    primary = Color(0xFF1E3A5F),         // Sleek Slate Cobalt
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E0EC),
    onPrimaryContainer = Color(0xFF0F1F33),
    secondary = Color(0xFF92400E),       // Mineral Bronze
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFDE68A),
    onSecondaryContainer = Color(0xFF2D1600),
    tertiary = Color(0xFF475569),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF1F5F9),
    onTertiaryContainer = Color(0xFF1E293B),
    background = Color(0xFFF1F5F9),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    outline = Color(0xFF94A3B8)
)

@Composable
fun isAppDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun MyApplicationTheme(
    themeSetting: String,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeSetting) {
        "Dark" -> true
        "HighContrast" -> false
        "Light" -> false
        "Silver" -> false
        else -> isSystemInDarkTheme()
    }
    
    val colorScheme = when (themeSetting) {
        "HighContrast" -> HighContrastColorScheme
        "Dark" -> DarkColorScheme
        "Silver" -> SilverColorScheme
        "Light" -> LightColorScheme
        else -> if (darkTheme) DarkColorScheme else LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
