package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.data.CompanionId

private val HanaLightScheme = lightColorScheme(
    primary = HanaPrimary,
    onPrimary = HanaOnPrimary,
    primaryContainer = HanaPrimaryContainer,
    onPrimaryContainer = HanaOnPrimaryContainer,
    secondary = HanaSecondary,
    onSecondary = HanaOnSecondary,
    secondaryContainer = HanaSecondaryContainer,
    onSecondaryContainer = HanaOnSecondaryContainer,
    tertiary = HanaTertiary,
    onTertiary = HanaOnTertiary,
    tertiaryContainer = HanaTertiaryContainer,
    onTertiaryContainer = HanaOnTertiaryContainer,
    background = HanaBackground,
    onBackground = HanaOnBackground,
    surface = HanaSurface,
    onSurface = HanaOnBackground,
    surfaceVariant = HanaSurfaceContainerHigh,
    onSurfaceVariant = HanaOnSurfaceVariant,
    surfaceContainerLowest = HanaSurfaceContainerLowest,
    surfaceContainerLow = HanaSurfaceContainerLow,
    surfaceContainer = HanaSurfaceContainer,
    surfaceContainerHigh = HanaSurfaceContainerHigh,
    surfaceContainerHighest = HanaSurfaceContainerHighest,
    outline = HanaOutline,
    outlineVariant = HanaOutlineVariant
)

private val HanaDarkScheme = darkColorScheme(
    primary = DarkHanaPrimary,
    onPrimary = DarkHanaOnPrimary,
    primaryContainer = DarkHanaPrimaryContainer,
    onPrimaryContainer = DarkHanaOnPrimaryContainer,
    secondary = DarkHanaSecondary,
    onSecondary = DarkHanaOnSecondary,
    secondaryContainer = DarkHanaSecondaryContainer,
    onSecondaryContainer = DarkHanaOnSecondaryContainer,
    tertiary = DarkHanaTertiary,
    onTertiary = DarkHanaOnTertiary,
    tertiaryContainer = DarkHanaTertiaryContainer,
    onTertiaryContainer = DarkHanaOnTertiaryContainer,
    background = DarkHanaBackground,
    onBackground = DarkHanaOnBackground,
    surface = DarkHanaSurface,
    onSurface = DarkHanaOnBackground,
    surfaceVariant = DarkHanaSurfaceContainerHigh,
    onSurfaceVariant = DarkHanaOnSurfaceVariant,
    surfaceContainerLowest = DarkHanaBackground,
    surfaceContainerLow = DarkHanaSurfaceContainerLow,
    surfaceContainer = DarkHanaSurfaceContainer,
    surfaceContainerHigh = DarkHanaSurfaceContainerHigh,
    surfaceContainerHighest = DarkHanaSurfaceContainerHighest,
    outline = DarkHanaOutline,
    outlineVariant = DarkHanaOutlineVariant
)

private val KiraLightScheme = lightColorScheme(
    primary = KiraPrimary,
    onPrimary = KiraOnPrimary,
    primaryContainer = KiraPrimaryContainer,
    onPrimaryContainer = KiraOnPrimaryContainer,
    secondary = KiraSecondary,
    onSecondary = KiraOnSecondary,
    secondaryContainer = KiraSecondaryContainer,
    onSecondaryContainer = KiraOnSecondaryContainer,
    tertiary = KiraTertiary,
    onTertiary = KiraOnTertiary,
    tertiaryContainer = KiraTertiaryContainer,
    onTertiaryContainer = KiraOnTertiaryContainer,
    background = KiraBackground,
    onBackground = KiraOnBackground,
    surface = KiraSurface,
    onSurface = KiraOnBackground,
    surfaceVariant = KiraSurfaceContainerHigh,
    onSurfaceVariant = KiraOnSurfaceVariant,
    surfaceContainerLowest = KiraSurfaceContainerLowest,
    surfaceContainerLow = KiraSurfaceContainerLow,
    surfaceContainer = KiraSurfaceContainer,
    surfaceContainerHigh = KiraSurfaceContainerHigh,
    surfaceContainerHighest = KiraSurfaceContainerHighest,
    outline = KiraOutline,
    outlineVariant = KiraOutlineVariant
)

private val KiraDarkScheme = darkColorScheme(
    primary = DarkKiraPrimary,
    onPrimary = DarkKiraOnPrimary,
    primaryContainer = DarkKiraPrimaryContainer,
    onPrimaryContainer = DarkKiraOnPrimaryContainer,
    secondary = DarkKiraSecondary,
    onSecondary = DarkKiraOnSecondary,
    secondaryContainer = DarkKiraSecondaryContainer,
    onSecondaryContainer = DarkKiraOnSecondaryContainer,
    tertiary = DarkKiraTertiary,
    onTertiary = DarkKiraOnTertiary,
    tertiaryContainer = DarkKiraTertiaryContainer,
    onTertiaryContainer = DarkKiraOnTertiaryContainer,
    background = DarkKiraBackground,
    onBackground = DarkKiraOnBackground,
    surface = DarkKiraSurface,
    onSurface = DarkKiraOnBackground,
    surfaceVariant = DarkKiraSurfaceContainerHigh,
    onSurfaceVariant = DarkKiraOnSurfaceVariant,
    surfaceContainerLowest = DarkKiraBackground,
    surfaceContainerLow = DarkKiraSurfaceContainerLow,
    surfaceContainer = DarkKiraSurfaceContainer,
    surfaceContainerHigh = DarkKiraSurfaceContainerHigh,
    surfaceContainerHighest = DarkKiraSurfaceContainerHighest,
    outline = DarkKiraOutline,
    outlineVariant = DarkKiraOutlineVariant
)

private val MinaLightScheme = lightColorScheme(
    primary = MinaPrimary,
    onPrimary = MinaOnPrimary,
    primaryContainer = MinaPrimaryContainer,
    onPrimaryContainer = MinaOnPrimaryContainer,
    secondary = MinaSecondary,
    onSecondary = MinaOnSecondary,
    secondaryContainer = MinaSecondaryContainer,
    onSecondaryContainer = MinaOnSecondaryContainer,
    tertiary = MinaTertiary,
    onTertiary = MinaOnTertiary,
    tertiaryContainer = MinaTertiaryContainer,
    onTertiaryContainer = MinaOnTertiaryContainer,
    background = MinaBackground,
    onBackground = MinaOnBackground,
    surface = MinaSurface,
    onSurface = MinaOnBackground,
    surfaceVariant = MinaSurfaceContainerHigh,
    onSurfaceVariant = MinaOnSurfaceVariant,
    surfaceContainerLowest = MinaSurfaceContainerLowest,
    surfaceContainerLow = MinaSurfaceContainerLow,
    surfaceContainer = MinaSurfaceContainer,
    surfaceContainerHigh = MinaSurfaceContainerHigh,
    surfaceContainerHighest = MinaSurfaceContainerHighest,
    outline = MinaOutline,
    outlineVariant = MinaOutlineVariant
)

private val MinaDarkScheme = darkColorScheme(
    primary = DarkMinaPrimary,
    onPrimary = DarkMinaOnPrimary,
    primaryContainer = DarkMinaPrimaryContainer,
    onPrimaryContainer = DarkMinaOnPrimaryContainer,
    secondary = DarkMinaSecondary,
    onSecondary = DarkMinaOnSecondary,
    secondaryContainer = DarkMinaSecondaryContainer,
    onSecondaryContainer = DarkMinaOnSecondaryContainer,
    tertiary = DarkMinaTertiary,
    onTertiary = DarkMinaOnTertiary,
    tertiaryContainer = DarkMinaTertiaryContainer,
    onTertiaryContainer = DarkMinaOnTertiaryContainer,
    background = DarkMinaBackground,
    onBackground = DarkMinaOnBackground,
    surface = DarkMinaSurface,
    onSurface = DarkMinaOnBackground,
    surfaceVariant = DarkMinaSurfaceContainerHigh,
    onSurfaceVariant = DarkMinaOnSurfaceVariant,
    surfaceContainerLowest = DarkMinaBackground,
    surfaceContainerLow = DarkMinaSurfaceContainerLow,
    surfaceContainer = DarkMinaSurfaceContainer,
    surfaceContainerHigh = DarkMinaSurfaceContainerHigh,
    surfaceContainerHighest = DarkMinaSurfaceContainerHighest,
    outline = DarkMinaOutline,
    outlineVariant = DarkMinaOutlineVariant
)

fun companionColorScheme(companionId: CompanionId, darkTheme: Boolean): ColorScheme = when (companionId) {
    CompanionId.HANA -> if (darkTheme) HanaDarkScheme else HanaLightScheme
    CompanionId.KIRA -> if (darkTheme) KiraDarkScheme else KiraLightScheme
    CompanionId.MINA -> if (darkTheme) MinaDarkScheme else MinaLightScheme
}

val AlbaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun RinconAlbaTheme(
    companionId: CompanionId = CompanionId.HANA,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = companionColorScheme(companionId, darkTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AlbaShapes,
        content = content
    )
}
