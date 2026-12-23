package fr.antoninpamart.tntstore.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Colors = darkColorScheme(
    primary = Blaze500,
    onPrimary = Coal950,
    secondary = Blaze400,
    onSecondary = Coal950,
    background = Coal950,
    onBackground = Coal200,
    surface = Coal950,
    onSurface = Coal200,
    onSurfaceVariant = Coal300,
    surfaceContainer = Coal900,
    surfaceContainerHigh = Coal900,
    surfaceContainerHighest = Coal800,
    outline = Coal700,
    outlineVariant = Coal800,
    error = Danger,
)

private val Shapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp),
)

/** Thème sombre uniquement, comme le site. */
@Composable
fun TNTStoreTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, shapes = Shapes, typography = Typography, content = content)
}
