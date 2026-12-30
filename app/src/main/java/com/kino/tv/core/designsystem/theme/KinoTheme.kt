package com.kino.tv.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

/**
 * NOCTURNE — 10-Foot Projection Room Design System for Kino Android TV.
 *
 * Intentionally avoids OLED black-crush (#000000) and dark-room white halation (#FFFFFF),
 * pairing obsidian theater surfaces with warm alabaster focus states and restrained brass accents.
 */
object KinoPalette {
    val Canvas = Color(0xFF0B0C0E)
    val Surface1 = Color(0xFF14161A)
    val Surface2 = Color(0xFF1C1F25)
    val Surface3 = Color(0xFF262A32)

    val Hairline = Color(0xFF2A2E37)
    val HairlineSubtle = Color(0xFF1C1F26)

    val FocusSurface = Color(0xFFF2EFE9)
    val OnFocusSurface = Color(0xFF0B0C0E)

    val InkPrimary = Color(0xFFF4F2ED)
    val InkSecondary = Color(0xFFA0A5B0)
    val InkMuted = Color(0xFF696F7B)

    val Brass = Color(0xFFE2B76A)
    val BrassBorder = Color(0x66E2B76A)
    val BrassWash = Color(0x22E2B76A)

    val LiveRed = Color(0xFFD9534F)
    val SuccessSage = Color(0xFF7CB68C)
}

object KinoMetrics {
    val RailCollapsedWidth = 68.dp
    val RailExpandedWidth = 236.dp
    val HorizontalMargin = 48.dp
    val TopSafeMargin = 28.dp
    val RowSpacing = 32.dp
    val CardSpacing = 18.dp
    val CardCorner = 8.dp
    val PillCorner = 999.dp
}

@Immutable
data class KinoTypography(
    val displayHero: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.8).sp,
        color = KinoPalette.InkPrimary
    ),
    val displayScreen: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
        color = KinoPalette.InkPrimary
    ),
    val headlineSection: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.sp,
        color = KinoPalette.InkPrimary
    ),
    val titleCard: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = KinoPalette.InkPrimary
    ),
    val bodyOverview: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = KinoPalette.InkSecondary
    ),
    val metaLine: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontFeatureSettings = "tnum",
        color = KinoPalette.InkSecondary
    ),
    val techSpec: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum",
        color = KinoPalette.InkPrimary
    ),
    val eyebrow: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.6.sp,
        color = KinoPalette.InkMuted
    ),
    val labelButton: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    )
)

val LocalKinoTypography = staticCompositionLocalOf { KinoTypography() }

object KinoTheme {
    val typography: KinoTypography
        @Composable get() = LocalKinoTypography.current
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KinoTvTheme(content: @Composable () -> Unit) {
    val colorScheme = darkColorScheme(
        primary = KinoPalette.FocusSurface,
        onPrimary = KinoPalette.OnFocusSurface,
        secondary = KinoPalette.Brass,
        onSecondary = KinoPalette.OnFocusSurface,
        tertiary = KinoPalette.SuccessSage,
        background = KinoPalette.Canvas,
        onBackground = KinoPalette.InkPrimary,
        surface = KinoPalette.Surface1,
        onSurface = KinoPalette.InkPrimary,
        surfaceVariant = KinoPalette.Surface2,
        onSurfaceVariant = KinoPalette.InkSecondary,
        border = KinoPalette.Hairline,
        error = KinoPalette.LiveRed
    )

    CompositionLocalProvider(LocalKinoTypography provides KinoTypography()) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
