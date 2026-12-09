package by.shimakser.moneygrid.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MoneyGridDarkColors = darkColorScheme(
    primary = GridTeal,
    onPrimary = Color(0xFF0E0F11),
    secondary = GridBlue,
    onSecondary = Color(0xFF0E0F11),
    tertiary = GridBlue,
    background = GridBackground,
    onBackground = GridOnSurface,
    surface = GridSurface,
    onSurface = GridOnSurface,
    surfaceVariant = GridSurfaceVariant,
    onSurfaceVariant = GridOnSurfaceVariant,
    outline = GridOutline,
    surfaceTint = Color.Transparent,
    error = ExpenseRed,
)

private val MoneyGridLightColors = lightColorScheme(
    primary = GridTeal,
    onPrimary = Color(0xFF0E0F11),
    secondary = GridBlue,
    onSecondary = Color(0xFF0E0F11),
    tertiary = GridBlue,
    background = Color(0xFFF2F3F5),
    onBackground = Color(0xFF1B1C1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1C1F),
    surfaceVariant = Color(0xFFE6E8EC),
    onSurfaceVariant = Color(0xFF5C616A),
    outline = Color(0xFFD0D3D8),
    error = ExpenseRed,
)

@Composable
fun MoneyGridTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) MoneyGridDarkColors else MoneyGridLightColors,
        typography = Typography,
        content = content,
    )
}
