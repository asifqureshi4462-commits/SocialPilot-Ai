package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlueBright,
    onPrimary = CrispWhite,
    primaryContainer = ElectricBlueSoft,
    onPrimaryContainer = TextPrimaryDark,
    secondary = BrandPurpleBright,
    onSecondary = CrispWhite,
    secondaryContainer = BrandPurpleSoft,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = CyanBright,
    onTertiary = NavyDeep,
    tertiaryContainer = CyanSoft,
    onTertiaryContainer = TextPrimaryDark,
    background = NavyBase,
    onBackground = TextPrimaryDark,
    surface = NavySurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = NavyOutline,
    error = StatusError,
    onError = CrispWhite
)

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = CrispWhite,
    primaryContainer = ColorTokens.LightPrimaryContainer,
    onPrimaryContainer = ElectricBlueSoft,
    secondary = BrandPurple,
    onSecondary = CrispWhite,
    secondaryContainer = ColorTokens.LightSecondaryContainer,
    onSecondaryContainer = BrandPurpleSoft,
    tertiary = CyanAccent,
    onTertiary = CrispWhite,
    tertiaryContainer = ColorTokens.LightTertiaryContainer,
    onTertiaryContainer = CyanSoft,
    background = SlateBackground,
    onBackground = TextPrimaryLight,
    surface = CrispWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = SlateOutline,
    error = StatusError,
    onError = CrispWhite
)

private object ColorTokens {
    val LightPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFDBEAFE)
    val LightSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFEDE9FE)
    val LightTertiaryContainer = androidx.compose.ui.graphics.Color(0xFFCFFAFE)
}

val SocialPilotShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SocialPilotTheme(
    themeMode: String = "SYSTEM",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode.uppercase()) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SocialPilotTypography,
        shapes = SocialPilotShapes,
        content = content
    )
}
