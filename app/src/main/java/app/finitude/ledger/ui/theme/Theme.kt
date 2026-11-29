package app.finitude.ledger.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = InkPrimary,
    onPrimary = PaperSurface,
    primaryContainer = SageContainer,
    onPrimaryContainer = SageOnContainer,
    secondary = SagePrimary,
    onSecondary = PaperSurface,
    secondaryContainer = PaperSurfaceVariant,
    onSecondaryContainer = InkPrimary,
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = PaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = PaperOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkInk,
    onPrimary = DarkBackground,
    primaryContainer = DarkSageContainer,
    onPrimaryContainer = DarkSageOnContainer,
    secondary = DarkSageOnContainer,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInk,
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkOutline
)

@Composable
fun FinitudeLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FinitudeTypography,
        content = content
    )
}
