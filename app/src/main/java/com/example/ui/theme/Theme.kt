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
data class MandiSemanticColors(
    val dueText: Color,
    val dueContainer: Color,
    val clearText: Color,
    val clearContainer: Color,
    val saleText: Color,
    val saleContainer: Color,
    val whatsappBg: Color,
    val whatsappOnBg: Color,
    val subtleBorder: Color
)

private val LightSemanticColors = MandiSemanticColors(
    dueText = DueRedText,
    dueContainer = DueRedBg,
    clearText = ClearGreenText,
    clearContainer = ClearGreenBg,
    saleText = SaleAmberText,
    saleContainer = SaleAmberBg,
    whatsappBg = WhatsAppGreen,
    whatsappOnBg = WhatsAppOnGreen,
    subtleBorder = MandiOutlineSubtle
)

private val DarkSemanticColors = MandiSemanticColors(
    dueText = DarkDueRedText,
    dueContainer = DarkDueRedBg,
    clearText = DarkClearGreenText,
    clearContainer = DarkClearGreenBg,
    saleText = DarkSaleAmberText,
    saleContainer = DarkSaleAmberBg,
    whatsappBg = WhatsAppGreen,
    whatsappOnBg = WhatsAppOnGreen,
    subtleBorder = MandiDarkOutline
)

val LocalMandiColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = MandiForestPrimary,
    onPrimary = MandiForestOnPrimary,
    primaryContainer = MandiForestContainer,
    onPrimaryContainer = MandiOnForestContainer,
    secondary = MandiTurmericSecondary,
    onSecondary = MandiTurmericOnSecondary,
    secondaryContainer = MandiTurmericContainer,
    onSecondaryContainer = MandiOnTurmericContainer,
    tertiary = MandiChiliTertiary,
    onTertiary = MandiChiliOnTertiary,
    tertiaryContainer = MandiChiliContainer,
    onTertiaryContainer = MandiOnChiliContainer,
    background = MandiIvoryBackground,
    onBackground = MandiInkOnBackground,
    surface = MandiSurfaceCard,
    onSurface = MandiInkOnBackground,
    surfaceVariant = MandiSurfaceVariant,
    onSurfaceVariant = MandiOnSurfaceVariant,
    outline = MandiOutlineWarm,
    outlineVariant = MandiOutlineSubtle,
    error = MandiChiliTertiary,
    onError = MandiChiliOnTertiary,
    errorContainer = MandiChiliContainer,
    onErrorContainer = MandiOnChiliContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = MandiDarkPrimary,
    onPrimary = MandiDarkOnPrimary,
    primaryContainer = MandiDarkPrimaryContainer,
    onPrimaryContainer = MandiDarkOnPrimaryContainer,
    secondary = MandiDarkSecondary,
    onSecondary = MandiDarkOnSecondary,
    secondaryContainer = MandiDarkSecondaryContainer,
    onSecondaryContainer = MandiDarkOnSecondaryContainer,
    tertiary = MandiDarkTertiary,
    onTertiary = MandiDarkOnTertiary,
    tertiaryContainer = MandiDarkTertiaryContainer,
    onTertiaryContainer = MandiDarkOnTertiaryContainer,
    background = MandiDarkBackground,
    onBackground = MandiDarkOnBackground,
    surface = MandiDarkSurface,
    onSurface = MandiDarkOnBackground,
    surfaceVariant = MandiDarkSurfaceVariant,
    onSurfaceVariant = MandiDarkOnSurfaceVariant,
    outline = MandiDarkOutline,
    outlineVariant = MandiDarkOutline,
    error = MandiDarkTertiary,
    onError = MandiDarkOnTertiary,
    errorContainer = MandiDarkTertiaryContainer,
    onErrorContainer = MandiDarkOnTertiaryContainer
)

val MandiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MandiKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalMandiColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MandiTypography,
            shapes = MandiShapes,
            content = content
        )
    }
}
