package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FinanceColors(
    val bg: Color,
    val card: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val field: Color,
    val ink: Color,
    val inkText: Color,
    val accent: Color,
    val danger: Color,
    val header: Color
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceColors(
        bg = LightBg,
        card = LightCard,
        text = LightText,
        muted = LightMuted,
        line = LightLine,
        field = LightField,
        ink = LightInk,
        inkText = LightInkOn,
        accent = LightAccent,
        danger = LightDanger,
        header = LightHeader
    )
}

private val LightColorScheme = lightColorScheme(
    primary = LightInk,
    onPrimary = LightInkOn,
    secondary = LightAccent,
    onSecondary = Color.White,
    tertiary = LightAccent,
    background = LightBg,
    onBackground = LightText,
    surface = LightCard,
    onSurface = LightText,
    surfaceVariant = LightField,
    onSurfaceVariant = LightMuted,
    outline = LightLine,
    outlineVariant = LightLine,
    error = LightDanger,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkInk,
    onPrimary = DarkInkOn,
    secondary = DarkAccent,
    onSecondary = DarkInkOn,
    tertiary = DarkAccent,
    background = DarkBg,
    onBackground = DarkText,
    surface = DarkCard,
    onSurface = DarkText,
    surfaceVariant = DarkField,
    onSurfaceVariant = DarkMuted,
    outline = DarkLine,
    outlineVariant = DarkLine,
    error = DarkDanger,
    onError = DarkInkOn
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BluebratzTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        FinanceColors(
            bg = DarkBg,
            card = DarkCard,
            text = DarkText,
            muted = DarkMuted,
            line = DarkLine,
            field = DarkField,
            ink = DarkInk,
            inkText = DarkInkOn,
            accent = DarkAccent,
            danger = DarkDanger,
            header = DarkHeader
        )
    } else {
        FinanceColors(
            bg = LightBg,
            card = LightCard,
            text = LightText,
            muted = LightMuted,
            line = LightLine,
            field = LightField,
            ink = LightInk,
            inkText = LightInkOn,
            accent = LightAccent,
            danger = LightDanger,
            header = LightHeader
        )
    }

    CompositionLocalProvider(LocalFinanceColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
