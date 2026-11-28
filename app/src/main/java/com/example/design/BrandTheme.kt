package com.example.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import com.egyphs.tvrescue.R

val LocalReduceMotion = compositionLocalOf { false }
val LocalLargeTextMode = compositionLocalOf { false }

object TvRescueColors {
    val ink = Color(0xFF0D1014)
    val panel = Color(0xFF151A20)
    val panelRaised = Color(0xFF1B222A)
    val panelSoft = Color(0xFF202933)
    val line = Color(0xFF2B3540)
    val text = Color(0xFFF3F5F7)
    val muted = Color(0xFFAAB5C2)
    val brass = Color(0xFFC9A45C)
    val brassHighlight = Color(0xFFE7D4A7)
    val healthyMint = Color(0xFF84D8B0)
    val attentionAmber = Color(0xFFF2C66D)
    val recoveryCoral = Color(0xFFF08D82)
    val supportBlue = Color(0xFF8AB4F8)
}

val DisplaySansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val ArabicFriendlyFontFamily = FontFamily(
    Font(R.font.cairo, FontWeight.Normal),
    Font(R.font.cairo, FontWeight.Medium),
    Font(R.font.cairo, FontWeight.SemiBold),
    Font(R.font.cairo, FontWeight.Bold),
)

val TelemetryMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
)

private val TvRescueColorScheme = darkColorScheme(
    primary = TvRescueColors.brass,
    onPrimary = TvRescueColors.ink,
    primaryContainer = TvRescueColors.panelRaised,
    onPrimaryContainer = TvRescueColors.brassHighlight,
    secondary = TvRescueColors.supportBlue,
    onSecondary = TvRescueColors.ink,
    secondaryContainer = TvRescueColors.panelSoft,
    onSecondaryContainer = TvRescueColors.text,
    tertiary = TvRescueColors.healthyMint,
    onTertiary = TvRescueColors.ink,
    background = TvRescueColors.ink,
    onBackground = TvRescueColors.text,
    surface = TvRescueColors.panel,
    onSurface = TvRescueColors.text,
    surfaceVariant = TvRescueColors.panelRaised,
    onSurfaceVariant = TvRescueColors.muted,
    error = TvRescueColors.recoveryCoral,
    onError = TvRescueColors.ink,
    border = TvRescueColors.line,
)

@Composable
fun TvRescueTheme(
    isArabic: Boolean = false,
    reduceMotion: Boolean = false,
    largeTextMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val activeBodyFamily = if (isArabic) ArabicFriendlyFontFamily else DisplaySansFontFamily
    val scale = if (largeTextMode) 1.15f else 1.0f

    val tvTypography = Typography(
        displayLarge = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * scale).sp,
            lineHeight = (34f * scale).sp,
            letterSpacing = (-0.3).sp,
        ),
        displayMedium = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * scale).sp,
            lineHeight = (28f * scale).sp,
            letterSpacing = (-0.2).sp,
        ),
        headlineLarge = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (19f * scale).sp,
            lineHeight = (25f * scale).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * scale).sp,
            lineHeight = (22f * scale).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15f * scale).sp,
            lineHeight = (20f * scale).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (13.5f * scale).sp,
            lineHeight = (18.5f * scale).sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * scale).sp,
            lineHeight = (19f * scale).sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (12.5f * scale).sp,
            lineHeight = (17f * scale).sp,
        ),
        labelLarge = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (12.5f * scale).sp,
            lineHeight = (16.5f * scale).sp,
            letterSpacing = 0.3.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = activeBodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (11.5f * scale).sp,
            lineHeight = (15f * scale).sp,
            letterSpacing = 0.4.sp,
        ),
    )

    CompositionLocalProvider(
        LocalReduceMotion provides reduceMotion,
        LocalLargeTextMode provides largeTextMode,
    ) {
        MaterialTheme(
            colorScheme = TvRescueColorScheme,
            typography = tvTypography,
            content = content,
        )
    }
}
