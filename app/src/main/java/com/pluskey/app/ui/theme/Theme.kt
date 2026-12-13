package com.pluskey.app.ui.theme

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

private val OnePlusRed = Color(0xFFEB0028)
private val OnePlusRedSoft = Color(0xFFFF526B)

private val DarkColors = darkColorScheme(
    primary = OnePlusRedSoft,
    onPrimary = Color(0xFF47000B),
    primaryContainer = Color(0xFF6B0012),
    onPrimaryContainer = Color(0xFFFFDADE),
    secondary = Color(0xFFE5BDC0),
    onSecondary = Color(0xFF43292C),
    secondaryContainer = Color(0xFF5B3F42),
    onSecondaryContainer = Color(0xFFFFDADE),
    background = Color(0xFF121214),
    onBackground = Color(0xFFECECED),
    surface = Color(0xFF1A1A1D),
    onSurface = Color(0xFFECECED),
    surfaceVariant = Color(0xFF27272B),
    onSurfaceVariant = Color(0xFFB8B8C0),
)

private val LightColors = lightColorScheme(
    primary = OnePlusRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADE),
    onPrimaryContainer = Color(0xFF40000A),
    secondary = Color(0xFF765659),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDADE),
    onSecondaryContainer = Color(0xFF2C1518),
    background = Color(0xFFF7F7F9),
    onBackground = Color(0xFF19191C),
    surface = Color.White,
    onSurface = Color(0xFF19191C),
    surfaceVariant = Color(0xFFEFEFF2),
    onSurfaceVariant = Color(0xFF56565F),
)

@Composable
fun PlusKeyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
