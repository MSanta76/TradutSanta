package com.tradutsanta.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Amber = Color(0xFFF6A93B)
val Coral = Color(0xFFEF5B4C)
val Teal = Color(0xFF2E9CB8)
val Navy = Color(0xFF1F2447)
val Cream = Color(0xFFFFF7EA)
val Sand = Color(0xFFFFE9C2)
val Mint = Color(0xFF3BB78F)

private val Light = lightColorScheme(
    primary = Navy, onPrimary = Color.White,
    secondary = Coral, onSecondary = Color.White,
    tertiary = Teal, onTertiary = Color.White,
    background = Cream, onBackground = Navy,
    surface = Color.White, onSurface = Navy,
    surfaceVariant = Sand, onSurfaceVariant = Color(0xFF4A4F70),
    primaryContainer = Sand, onPrimaryContainer = Navy,
    outline = Color(0x331F2447),
)
private val Dark = darkColorScheme(
    primary = Amber, onPrimary = Navy,
    secondary = Coral, onSecondary = Color.White,
    tertiary = Teal, onTertiary = Color.White,
    background = Color(0xFF14172E), onBackground = Cream,
    surface = Color(0xFF1E2240), onSurface = Cream,
    surfaceVariant = Color(0xFF2A2F55), onSurfaceVariant = Color(0xFFD7D3C5),
    primaryContainer = Color(0xFF2A2F55), onPrimaryContainer = Cream,
    outline = Color(0x33FFF7EA),
)

@Composable
fun TradutSantaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Typography(),
        shapes = Shapes(
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
