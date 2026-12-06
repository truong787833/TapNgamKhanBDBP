package vn.bdbp.scatt.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MilitaryGreen = Color(0xFF1B5E20)
val MilitaryGreenLight = Color(0xFF2E7D32)
val MilitaryGreenDark = Color(0xFF0E3B14)
val StarYellow = Color(0xFFFBC02D)
val AlertRed = Color(0xFFD50000)
val AimBgDark = Color(0xFF0F1712)
val CardDark = Color(0xFF17241B)
val CardBorderDark = Color(0xFF2B4031)
val TraceBlueGreen = Color(0xFF00E676)
val TraceYellow = Color(0xFFFBC02D)
val TraceRed = Color(0xFFFF1744)

private val ScattDarkColors = darkColorScheme(
    primary = MilitaryGreenLight,
    onPrimary = Color.White,
    primaryContainer = MilitaryGreenDark,
    onPrimaryContainer = Color(0xFFE8F5E9),
    secondary = StarYellow,
    onSecondary = Color(0xFF1A1A00),
    background = AimBgDark,
    onBackground = Color(0xFFF1F5F1),
    surface = CardDark,
    onSurface = Color(0xFFF1F5F1),
    surfaceVariant = Color(0xFF203025),
    onSurfaceVariant = Color(0xFFC2D1C4),
    outline = CardBorderDark,
    error = AlertRed,
    onError = Color.White
)

@Composable
fun ScattTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ScattDarkColors,
        content = content
    )
}
