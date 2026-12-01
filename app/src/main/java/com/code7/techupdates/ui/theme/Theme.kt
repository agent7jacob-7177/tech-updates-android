package com.code7.techupdates.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

// Every role is set, so nothing falls back to Material's baseline purple.
internal val LightColors =
    lightColorScheme(
        primary = Indigo600,
        onPrimary = LightBackground,
        primaryContainer = Indigo100,
        onPrimaryContainer = Indigo900,
        inversePrimary = IndigoLight,
        secondary = LightMuted,
        onSecondary = LightBackground,
        secondaryContainer = LightLine,
        onSecondaryContainer = LightText,
        tertiary = Teal700,
        onTertiary = Teal50,
        tertiaryContainer = Teal100,
        onTertiaryContainer = Teal900,
        background = LightBackground,
        onBackground = LightText,
        surface = LightBackground,
        onSurface = LightText,
        surfaceVariant = LightSurface2,
        onSurfaceVariant = LightMuted,
        surfaceTint = Indigo600,
        inverseSurface = LightText,
        inverseOnSurface = LightBackground,
        error = Rose700,
        onError = Rose50,
        errorContainer = Rose100,
        onErrorContainer = Rose900,
        outline = LightFaint,
        outlineVariant = LightLine,
        scrim = Black,
        surfaceBright = LightSurface,
        surfaceDim = LightLine,
        surfaceContainerLowest = LightSurface,
        surfaceContainerLow = LightSurface,
        surfaceContainer = LightSurface2,
        surfaceContainerHigh = LightSurface2,
        surfaceContainerHighest = LightLine,
        primaryFixed = Indigo100,
        primaryFixedDim = Indigo200,
        onPrimaryFixed = Indigo900,
        onPrimaryFixedVariant = Indigo600,
        secondaryFixed = LightSurface2,
        secondaryFixedDim = LightLine,
        onSecondaryFixed = LightText,
        onSecondaryFixedVariant = LightMuted,
        tertiaryFixed = Teal100,
        tertiaryFixedDim = Teal200,
        onTertiaryFixed = Teal950,
        onTertiaryFixedVariant = Teal700,
    )

internal val DarkColors =
    darkColorScheme(
        primary = IndigoLight,
        onPrimary = Ink,
        primaryContainer = IndigoDeep,
        onPrimaryContainer = Indigo50,
        inversePrimary = Indigo600,
        secondary = DarkMuted,
        onSecondary = DarkBackground,
        secondaryContainer = DarkLine,
        onSecondaryContainer = DarkText,
        tertiary = Teal400,
        onTertiary = Teal950,
        tertiaryContainer = Teal900,
        onTertiaryContainer = Teal100,
        background = DarkBackground,
        onBackground = DarkText,
        surface = DarkBackground,
        onSurface = DarkText,
        surfaceVariant = DarkSurface2,
        onSurfaceVariant = DarkMuted,
        surfaceTint = IndigoLight,
        inverseSurface = DarkText,
        inverseOnSurface = DarkBackground,
        error = Rose400,
        onError = Rose950,
        errorContainer = Rose950,
        onErrorContainer = Rose100,
        outline = DarkFaint,
        outlineVariant = DarkLine,
        scrim = Black,
        surfaceBright = DarkLine,
        surfaceDim = DarkBackground,
        surfaceContainerLowest = DarkBackground,
        surfaceContainerLow = DarkSurface,
        surfaceContainer = DarkSurface2,
        surfaceContainerHigh = DarkSurface2,
        surfaceContainerHighest = DarkLine,
        primaryFixed = Indigo100,
        primaryFixedDim = Indigo200,
        onPrimaryFixed = Indigo900,
        onPrimaryFixedVariant = Indigo600,
        secondaryFixed = LightSurface2,
        secondaryFixedDim = LightLine,
        onSecondaryFixed = LightText,
        onSecondaryFixedVariant = LightMuted,
        tertiaryFixed = Teal100,
        tertiaryFixedDim = Teal200,
        onTertiaryFixed = Teal950,
        onTertiaryFixedVariant = Teal700,
    )

@Composable
fun Code7Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> {
                DarkColors
            }

            else -> {
                LightColors
            }
        }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
