package com.congge.easytierpanel.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Official-EasyTier-inspired dark palette requested for this independent panel. */
object PanelColors {
    val Background = Color(0xFF0B1220)
    val Card = Color(0xFF111A27)
    val CardElevated = Color(0xFF162333)
    val TableHeader = Color(0xFF0E1825)
    val Border = Color(0xFF1F2A3A)
    val BorderStrong = Color(0xFF2A3A50)
    val TextPrimary = Color(0xFFE5E7EB)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val Upload = Color(0xFF22C55E)
    val Download = Color(0xFF3B82F6)
    val Accent = Color(0xFF2DD4BF)
    val Warning = Color(0xFFFBBF24)
    val Error = Color(0xFFF87171)
    val ErrorContainer = Color(0xFF2B1A22)
    val WarningContainer = Color(0xFF2A2418)
}

private val PanelScheme = darkColorScheme(
    primary = PanelColors.Accent,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF123B3C),
    onPrimaryContainer = PanelColors.Accent,
    secondary = PanelColors.Upload,
    onSecondary = Color(0xFF052E16),
    tertiary = PanelColors.Download,
    onTertiary = Color.White,
    background = PanelColors.Background,
    onBackground = PanelColors.TextPrimary,
    surface = PanelColors.Card,
    onSurface = PanelColors.TextPrimary,
    surfaceVariant = PanelColors.CardElevated,
    onSurfaceVariant = PanelColors.TextSecondary,
    outline = PanelColors.Border,
    outlineVariant = PanelColors.Border,
    error = PanelColors.Error,
    onError = Color(0xFF450A0A),
    errorContainer = PanelColors.ErrorContainer,
    onErrorContainer = Color(0xFFFECACA),
    surfaceContainer = PanelColors.Card,
    surfaceContainerHigh = PanelColors.CardElevated,
    surfaceContainerHighest = PanelColors.CardElevated,
    scrim = Color(0xCC020617),
)

private val PanelTypography = Typography(
    headlineSmall = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
    ),
    titleSmall = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = androidx.compose.ui.text.TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
    ),
)

private val PanelShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun EasyTierPanelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PanelScheme,
        typography = PanelTypography,
        shapes = PanelShapes,
        content = content,
    )
}
