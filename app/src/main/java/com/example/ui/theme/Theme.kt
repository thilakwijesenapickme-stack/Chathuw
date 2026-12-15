package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class ChatuwExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color
)

val LocalChatuwColors = staticCompositionLocalOf {
    ChatuwExtendedColors(
        success = EmeraldSignal,
        onSuccess = EmeraldOnSignal,
        successContainer = EmeraldContainer,
        onSuccessContainer = OnEmeraldContainer,
        warning = AmberPrimary,
        warningContainer = AmberContainer,
        onWarningContainer = OnAmberContainer,
        info = CyanSecondary,
        infoContainer = CyanContainer,
        onInfoContainer = OnCyanContainer
    )
}

private val ChatuwDarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = AmberOnPrimary,
    primaryContainer = AmberContainer,
    onPrimaryContainer = OnAmberContainer,
    secondary = CyanSecondary,
    onSecondary = CyanOnSecondary,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = OnCyanContainer,
    tertiary = EmeraldSignal,
    onTertiary = EmeraldOnSignal,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceBright,
    surfaceContainerHighest = Color(0xFF2B374A),
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = CrimsonAlert,
    onError = CrimsonOnAlert,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer
)

private val ChatuwLightColorScheme = lightColorScheme(
    primary = AmberPrimaryLightMode,
    onPrimary = Color.White,
    primaryContainer = AmberContainerLightMode,
    onPrimaryContainer = OnAmberContainerLightMode,
    secondary = CyanSecondaryLightMode,
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLightMode,
    onSecondaryContainer = OnCyanContainerLightMode,
    tertiary = EmeraldLightMode,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLightMode,
    onTertiaryContainer = OnEmeraldContainerLightMode,
    background = StudioBg,
    onBackground = TextPrimaryLight,
    surface = StudioSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = StudioSurface,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceBright,
    surfaceContainerHighest = Color(0xFFD5DFEC),
    outline = StudioOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = CrimsonLightMode,
    onError = Color.White,
    errorContainer = CrimsonContainerLightMode,
    onErrorContainer = OnCrimsonContainerLightMode
)

private val DarkExtended = ChatuwExtendedColors(
    success = EmeraldSignal,
    onSuccess = EmeraldOnSignal,
    successContainer = EmeraldContainer,
    onSuccessContainer = OnEmeraldContainer,
    warning = AmberPrimary,
    warningContainer = AmberContainer,
    onWarningContainer = OnAmberContainer,
    info = CyanSecondary,
    infoContainer = CyanContainer,
    onInfoContainer = OnCyanContainer
)

private val LightExtended = ChatuwExtendedColors(
    success = EmeraldLightMode,
    onSuccess = Color.White,
    successContainer = EmeraldContainerLightMode,
    onSuccessContainer = OnEmeraldContainerLightMode,
    warning = AmberPrimaryLightMode,
    warningContainer = AmberContainerLightMode,
    onWarningContainer = OnAmberContainerLightMode,
    info = CyanSecondaryLightMode,
    infoContainer = CyanContainerLightMode,
    onInfoContainer = OnCyanContainerLightMode
)

val ChatuwShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

enum class ThemePreference {
    DARK, LIGHT, SYSTEM
}

@Composable
fun ChatuwTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) ChatuwDarkColorScheme else ChatuwLightColorScheme
    val extended = if (useDark) DarkExtended else LightExtended

    CompositionLocalProvider(LocalChatuwColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ChatuwTypography,
            shapes = ChatuwShapes,
            content = content
        )
    }
}
