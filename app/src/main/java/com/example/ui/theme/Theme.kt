package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AfroDarkColorScheme = darkColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color(0xFFFFF8F2),
    primaryContainer = TerracottaContainerDark,
    onPrimaryContainer = Color(0xFFFFD8BD),
    secondary = SavannaGold,
    onSecondary = Color(0xFF281C02),
    secondaryContainer = SavannaContainerDark,
    onSecondaryContainer = SavannaGoldSoft,
    tertiary = EmeraldForest,
    onTertiary = Color(0xFFF0FFF9),
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = Color(0xFF8BE5C9),
    background = ObsidianBg,
    onBackground = WarmIvory,
    surface = ObsidianSurface,
    onSurface = WarmIvory,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextMutedDark,
    surfaceContainerLowest = Color(0xFF0E0B0A),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF40362E),
    outline = OutlineWarmDark,
    outlineVariant = Color(0xFF2F2823),
    error = ErrorWarm,
    onError = Color(0xFF2A0604),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD6)
)

private val AfroLightColorScheme = lightColorScheme(
    primary = TerracottaDark,
    onPrimary = Color.White,
    primaryContainer = TerracottaContainerLight,
    onPrimaryContainer = Color(0xFF421902),
    secondary = Color(0xFF8A5D08),
    onSecondary = Color.White,
    secondaryContainer = SavannaContainerLight,
    onSecondaryContainer = Color(0xFF2B1C00),
    tertiary = EmeraldDeep,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = Color(0xFF042B20),
    background = WarmIvory,
    onBackground = ObsidianBg,
    surface = WarmIvory,
    onSurface = ObsidianBg,
    surfaceVariant = WarmIvorySurface,
    onSurfaceVariant = TextMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = WarmIvorySurface,
    surfaceContainer = WarmIvoryHigh,
    surfaceContainerHigh = Color(0xFFE3D7C7),
    surfaceContainerHighest = Color(0xFFD9CBBA),
    outline = OutlineWarmLight,
    outlineVariant = Color(0xFFE5DACB),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val AfroShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun AfroConnectTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AfroDarkColorScheme else AfroLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AfroShapes,
        content = content
    )
}
