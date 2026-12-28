package com.onewave.onekey.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Immutable
data class LiquidGlassPalette(
    val isDark: Boolean,
    val canvasBg: Color,
    val sheetFill: Color,
    val sheetRimTop: Color,
    val sheetRimBottom: Color,
    val cardFill: Color,
    val cardBorder: Color,
    val keyFill: Color,
    val keyPressedFill: Color,
    val keyModifierFill: Color,
    val keyAccentFill: Color,
    val keyBorderTop: Color,
    val keyBorderBottom: Color,
    val keyText: Color,
    val keyHintText: Color,
    val accent: Color,
    val accentSoft: Color,
    val swipeTrail: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val pillNavBg: Color,
    val pillNavActiveBubble: Color,
    val privacyGreen: Color,
    val grammarAmber: Color,
    val clearGlassEnabled: Boolean,
    val focusModeEnabled: Boolean,
)

val LocalLiquidGlass = staticCompositionLocalOf { paletteFor("LiquidGlassDark", false, false) }

fun paletteFor(
    themeName: String,
    clearGlass: Boolean,
    focusMode: Boolean,
    materialYouAccent: Color? = null,
): LiquidGlassPalette {
    val alphaScale = if (clearGlass) 0.58f else 1.0f

    if (focusMode || themeName == "FocusMonolith") {
        return LiquidGlassPalette(
            isDark = true,
            canvasBg = Color(0xFF07080B),
            sheetFill = Color(0xFF0E1015).copy(alpha = 0.92f * alphaScale),
            sheetRimTop = Color.White.copy(alpha = 0.14f),
            sheetRimBottom = Color.White.copy(alpha = 0.04f),
            cardFill = Color(0xFF151821).copy(alpha = 0.84f * alphaScale),
            cardBorder = Color.White.copy(alpha = 0.10f),
            keyFill = Color(0xFF1C1F2A).copy(alpha = 0.88f * alphaScale),
            keyPressedFill = Color(0xFF2D3344),
            keyModifierFill = Color(0xFF141720).copy(alpha = 0.88f * alphaScale),
            keyAccentFill = Color(0xFFE5E9F0),
            keyBorderTop = Color.White.copy(alpha = 0.13f),
            keyBorderBottom = Color.Black.copy(alpha = 0.35f),
            keyText = Color(0xFFE9EDF5),
            keyHintText = Color(0xFF7F8799),
            accent = Color(0xFFD8DEE9),
            accentSoft = Color.White.copy(alpha = 0.14f),
            swipeTrail = Color(0xFFD8DEE9),
            textPrimary = Color(0xFFF2F4F8),
            textSecondary = Color(0xFF8C94A6),
            divider = Color.White.copy(alpha = 0.09f),
            pillNavBg = Color(0xFF161821).copy(alpha = 0.82f * alphaScale),
            pillNavActiveBubble = Color.White.copy(alpha = 0.16f),
            privacyGreen = Color(0xFF5EEAD4),
            grammarAmber = Color(0xFFFCD34D),
            clearGlassEnabled = clearGlass,
            focusModeEnabled = true,
        )
    }

    return when (themeName) {
        "LiquidGlassLight" -> LiquidGlassPalette(
            isDark = false,
            canvasBg = Color(0xFFEEF2F8),
            sheetFill = Color(0xFFF6F8FC).copy(alpha = 0.86f * alphaScale),
            sheetRimTop = Color.White.copy(alpha = 0.92f),
            sheetRimBottom = Color(0xFFCBD5E1).copy(alpha = 0.55f),
            cardFill = Color.White.copy(alpha = 0.78f * alphaScale),
            cardBorder = Color(0xFFCBD5E1).copy(alpha = 0.65f),
            keyFill = Color.White.copy(alpha = 0.92f * alphaScale),
            keyPressedFill = Color(0xFFDDE7F7),
            keyModifierFill = Color(0xFFE2E8F2).copy(alpha = 0.88f * alphaScale),
            keyAccentFill = Color(0xFF0A84FF),
            keyBorderTop = Color.White,
            keyBorderBottom = Color(0xFF94A3B8).copy(alpha = 0.35f),
            keyText = Color(0xFF0F172A),
            keyHintText = Color(0xFF64748B),
            accent = Color(0xFF0A84FF),
            accentSoft = Color(0xFF0A84FF).copy(alpha = 0.14f),
            swipeTrail = Color(0xFF0A84FF),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            divider = Color(0xFF0F172A).copy(alpha = 0.10f),
            pillNavBg = Color(0xFFE8EEF8).copy(alpha = 0.82f * alphaScale),
            pillNavActiveBubble = Color.White.copy(alpha = 0.85f),
            privacyGreen = Color(0xFF10B981),
            grammarAmber = Color(0xFFD97706),
            clearGlassEnabled = clearGlass,
            focusModeEnabled = false,
        )

        "LumiaMidnight" -> LiquidGlassPalette(
            isDark = true,
            canvasBg = Color(0xFF000000),
            sheetFill = Color(0xFF08090C).copy(alpha = 0.95f * alphaScale),
            sheetRimTop = Color(0xFF00B4FF).copy(alpha = 0.32f),
            sheetRimBottom = Color.White.copy(alpha = 0.06f),
            cardFill = Color(0xFF12141A).copy(alpha = 0.90f * alphaScale),
            cardBorder = Color.White.copy(alpha = 0.12f),
            keyFill = Color(0xFF23262E).copy(alpha = 0.95f * alphaScale),
            keyPressedFill = Color(0xFF00A8E8),
            keyModifierFill = Color(0xFF16181E).copy(alpha = 0.95f * alphaScale),
            keyAccentFill = Color(0xFF00B4FF),
            keyBorderTop = Color.White.copy(alpha = 0.12f),
            keyBorderBottom = Color.Black,
            keyText = Color.White,
            keyHintText = Color(0xFF8A93A6),
            accent = Color(0xFF00B4FF),
            accentSoft = Color(0xFF00B4FF).copy(alpha = 0.18f),
            swipeTrail = Color(0xFF00D1FF),
            textPrimary = Color.White,
            textSecondary = Color(0xFF94A3B8),
            divider = Color.White.copy(alpha = 0.10f),
            pillNavBg = Color(0xFF14171F).copy(alpha = 0.86f * alphaScale),
            pillNavActiveBubble = Color(0xFF00B4FF).copy(alpha = 0.24f),
            privacyGreen = Color(0xFF34D399),
            grammarAmber = Color(0xFFFBBF24),
            clearGlassEnabled = clearGlass,
            focusModeEnabled = false,
        )

        else -> {
            // Default: Apple iOS 26 Liquid Glass Dark (and Clear Glass / Material You Glass)
            val accent = materialYouAccent ?: Color(0xFF5EA8FF)
            LiquidGlassPalette(
                isDark = true,
                canvasBg = Color(0xFF0A0D16),
                sheetFill = Color(0xFF1C2136).copy(alpha = 0.84f * alphaScale),
                sheetRimTop = Color.White.copy(alpha = if (clearGlass) 0.42f else 0.28f),
                sheetRimBottom = Color.White.copy(alpha = 0.08f),
                cardFill = Color(0xFF1B2030).copy(alpha = 0.72f * alphaScale),
                cardBorder = Color.White.copy(alpha = if (clearGlass) 0.28f else 0.16f),
                keyFill = Color(0xFF3B4259).copy(alpha = 0.74f * alphaScale),
                keyPressedFill = accent.copy(alpha = 0.48f),
                keyModifierFill = Color(0xFF2B3146).copy(alpha = 0.76f * alphaScale),
                keyAccentFill = accent,
                keyBorderTop = Color.White.copy(alpha = if (clearGlass) 0.34f else 0.22f),
                keyBorderBottom = Color.Black.copy(alpha = 0.32f),
                keyText = Color(0xFFF7F9FF),
                keyHintText = Color(0xFFA7B2CC),
                accent = accent,
                accentSoft = accent.copy(alpha = 0.20f),
                swipeTrail = accent,
                textPrimary = Color(0xFFF8FAFF),
                textSecondary = Color(0xFFA4B0C8),
                divider = Color.White.copy(alpha = 0.14f),
                pillNavBg = Color(0xFF2A3142).copy(alpha = 0.68f * alphaScale),
                pillNavActiveBubble = Color.White.copy(alpha = 0.20f),
                privacyGreen = Color(0xFF34D399),
                grammarAmber = Color(0xFFFBBF24),
                clearGlassEnabled = clearGlass,
                focusModeEnabled = false,
            )
        }
    }
}

@Composable
fun OneKeyLiquidGlassTheme(
    themeName: String = "LiquidGlassDark",
    clearGlass: Boolean = false,
    focusMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context: Context = LocalContext.current
    val dynamicAccent = if (themeName == "MaterialYouGlass" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context).primary
    } else {
        null
    }

    val palette = paletteFor(themeName, clearGlass, focusMode, dynamicAccent)
    val m3Scheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.canvasBg,
            surface = palette.cardFill,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.canvasBg,
            surface = palette.cardFill,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
        )
    }

    CompositionLocalProvider(LocalLiquidGlass provides palette) {
        MaterialTheme(colorScheme = m3Scheme, content = content)
    }
}
