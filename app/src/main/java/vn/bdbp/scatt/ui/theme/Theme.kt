package vn.bdbp.scatt.ui.theme

import android.content.res.AssetManager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ==================== OBSIDIAN EMERALD GLASS TOKENS ====================
object ObsidianPalette {
    // Surface Hierarchy
    val BgCanvas = Color(0xFF070B09)
    val BgSurface1 = Color(0xFF0F1613)
    val BgSurface2 = Color(0xFF16201B)
    val BgGlass = Color(0xC70F1613) // rgba(15, 22, 19, 0.78)

    // Brand Accents
    val AccentPrimary = Color(0xFF10B981)
    val AccentDark = Color(0xFF059669)
    val AccentGlow = Color(0x2910B981) // rgba(16, 185, 129, 0.16)
    val AccentGold = Color(0xFFD4AF37)
    val DangerRed = Color(0xFFEF4444)
    val DangerDark = Color(0xFFB91C1C)

    // 1px Rim Borders
    val BorderSubtle = Color(0x14FFFFFF)    // rgba(255, 255, 255, 0.08)
    val BorderHighlight = Color(0x29FFFFFF) // rgba(255, 255, 255, 0.16)
    val BorderActive = Color(0x7310B981)    // rgba(16, 185, 129, 0.45)

    // Typography
    val TextPrimary = Color(0xFFF1F5F3)
    val TextSecondary = Color(0xFF94A39B)
    val TextMuted = Color(0xFF64746C)

    // Gradients
    val AccentGradient = Brush.linearGradient(
        colors = listOf(AccentPrimary, AccentDark)
    )
    val DangerGradient = Brush.linearGradient(
        colors = listOf(DangerRed, DangerDark)
    )

    // Concentric Radii & 8pt Grid
    val RadiusCard = 20.dp
    val RadiusControl = 14.dp
    val RadiusPill = 999.dp
    val ScreenMargin = 16.dp
    val CardGap = 12.dp
    val CardPadding = 16.dp
}

// Backward-compatible tactical color aliases used by Canvas/Logic UI
val MilitaryGreen = Color(0xFF059669)
val MilitaryGreenLight = ObsidianPalette.AccentPrimary
val MilitaryGreenDark = ObsidianPalette.BgSurface1
val StarYellow = ObsidianPalette.AccentGold
val AlertRed = ObsidianPalette.DangerRed
val AimBgDark = ObsidianPalette.BgCanvas
val CardDark = ObsidianPalette.BgSurface1
val CardBorderDark = ObsidianPalette.BorderSubtle
val TraceBlueGreen = Color(0xFF10B981)
val TraceYellow = Color(0xFFFBBF24)
val TraceRed = Color(0xFFFF3B5C)

private val ObsidianDarkColors = darkColorScheme(
    primary = ObsidianPalette.AccentPrimary,
    onPrimary = Color(0xFF032217),
    primaryContainer = ObsidianPalette.BgSurface2,
    onPrimaryContainer = ObsidianPalette.TextPrimary,
    secondary = ObsidianPalette.AccentGold,
    onSecondary = Color(0xFF1A1400),
    background = ObsidianPalette.BgCanvas,
    onBackground = ObsidianPalette.TextPrimary,
    surface = ObsidianPalette.BgSurface1,
    onSurface = ObsidianPalette.TextPrimary,
    surfaceVariant = ObsidianPalette.BgSurface2,
    onSurfaceVariant = ObsidianPalette.TextSecondary,
    outline = ObsidianPalette.BorderSubtle,
    error = ObsidianPalette.DangerRed,
    onError = Color.White
)

private val ObsidianShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

fun loadBeVietnamProFamily(assets: AssetManager): FontFamily = FontFamily(
    Font(path = "fonts/BeVietnamPro-Regular.ttf", assetManager = assets, weight = FontWeight.Normal),
    Font(path = "fonts/BeVietnamPro-Medium.ttf", assetManager = assets, weight = FontWeight.Medium),
    Font(path = "fonts/BeVietnamPro-SemiBold.ttf", assetManager = assets, weight = FontWeight.SemiBold),
    Font(path = "fonts/BeVietnamPro-Bold.ttf", assetManager = assets, weight = FontWeight.Bold),
    Font(path = "fonts/BeVietnamPro-ExtraBold.ttf", assetManager = assets, weight = FontWeight.ExtraBold)
)

private fun buildObsidianTypography(fontFamily: FontFamily): Typography = Typography(
    titleLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = ObsidianPalette.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = ObsidianPalette.TextPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = ObsidianPalette.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = ObsidianPalette.TextPrimary
    ),
    bodySmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = ObsidianPalette.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        color = ObsidianPalette.TextSecondary
    )
)

@Composable
fun ScattTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val fontFamily = remember(context) { loadBeVietnamProFamily(context.assets) }
    val typography = remember(fontFamily) { buildObsidianTypography(fontFamily) }

    MaterialTheme(
        colorScheme = ObsidianDarkColors,
        typography = typography,
        shapes = ObsidianShapes,
        content = content
    )
}
