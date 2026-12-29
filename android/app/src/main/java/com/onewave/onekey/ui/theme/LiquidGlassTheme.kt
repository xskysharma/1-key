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
    val keySecondaryPillFill: Color,
    val keySecondaryPillText: Color,
    val keyAccentFill: Color,
    val keyAccentIcon: Color,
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

val LocalLiquidGlass = staticCompositionLocalOf { paletteFor("GboardMint", false, false) }

/**
 * Calibrated readability-first Liquid Glass alpha helper:
 * Keeps true translucent glass refraction when `clearGlass` is enabled WITHOUT ever
 * letting background glow wash out icons, titles, subtitles, or key labels.
 */
private fun glassAlpha(base: Float, clearGlass: Boolean, clearFloor: Float): Float {
    return if (clearGlass) (base * 0.78f).coerceAtLeast(clearFloor) else base
}

fun paletteFor(
    themeName: String,
    clearGlass: Boolean,
    focusMode: Boolean,
    materialYouAccent: Color? = null,
): LiquidGlassPalette {
    if (focusMode || themeName == "FocusMonolith") {
        return LiquidGlassPalette(
            isDark = true,
            canvasBg = Color(0xFF06070A),
            sheetFill = Color(0xFF0D0F14).copy(alpha = glassAlpha(0.95f, clearGlass, 0.76f)),
            sheetRimTop = Color.White.copy(alpha = if (clearGlass) 0.34f else 0.16f),
            sheetRimBottom = Color.White.copy(alpha = 0.06f),
            cardFill = Color(0xFF141720).copy(alpha = glassAlpha(0.90f, clearGlass, 0.72f)),
            cardBorder = Color.White.copy(alpha = if (clearGlass) 0.28f else 0.12f),
            keyFill = Color(0xFF1E222E).copy(alpha = glassAlpha(0.92f, clearGlass, 0.74f)),
            keyPressedFill = Color(0xFF343B4E),
            keyModifierFill = Color(0xFF141720).copy(alpha = glassAlpha(0.92f, clearGlass, 0.74f)),
            keySecondaryPillFill = Color(0xFF282E3D).copy(alpha = glassAlpha(0.95f, clearGlass, 0.78f)),
            keySecondaryPillText = Color(0xFFF1F5F9),
            keyAccentFill = Color(0xFFE9EDF5),
            keyAccentIcon = Color(0xFF0A0C10),
            keyBorderTop = Color.White.copy(alpha = if (clearGlass) 0.30f else 0.15f),
            keyBorderBottom = Color.Black.copy(alpha = 0.40f),
            keyText = Color(0xFFFFFFFF),
            keyHintText = if (clearGlass) Color(0xFFD2D8E6) else Color(0xFFA0A9BC),
            accent = Color(0xFFE2E8F0),
            accentSoft = Color.White.copy(alpha = if (clearGlass) 0.20f else 0.14f),
            swipeTrail = Color(0xFFE2E8F0),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = if (clearGlass) Color(0xFFD8DEEA) else Color(0xFFA6B0C3),
            divider = Color.White.copy(alpha = 0.14f),
            pillNavBg = Color(0xFF151822).copy(alpha = glassAlpha(0.90f, clearGlass, 0.74f)),
            pillNavActiveBubble = Color.White.copy(alpha = 0.22f),
            privacyGreen = Color(0xFF5EEAD4),
            grammarAmber = Color(0xFFFCD34D),
            clearGlassEnabled = clearGlass,
            focusModeEnabled = true,
        )
    }

    return when (themeName) {
        // 0. GBOARD MINT (Flagship Material You Dark Obsidian + Emerald Mint Stadium Pills!)
        "GboardMint" -> LiquidGlassPalette(
            isDark = true,
            canvasBg = Color(0xFF0E1113),
            sheetFill = Color(0xFF14171A).copy(alpha = glassAlpha(0.97f, clearGlass, 0.78f)),
            sheetRimTop = Color(0xFF8BE6B5).copy(alpha = if (clearGlass) 0.44f else 0.22f),
            sheetRimBottom = Color.White.copy(alpha = 0.06f),
            cardFill = Color(0xFF1A1E22).copy(alpha = glassAlpha(0.94f, clearGlass, 0.76f)),
            cardBorder = Color.White.copy(alpha = if (clearGlass) 0.28f else 0.12f),
            keyFill = Color(0xFF2A2E33).copy(alpha = glassAlpha(0.97f, clearGlass, 0.76f)),
            keyPressedFill = Color(0xFF3E4B45),
            keyModifierFill = Color(0xFF21262B).copy(alpha = glassAlpha(0.97f, clearGlass, 0.76f)),
            keySecondaryPillFill = Color(0xFFBBD3C4).copy(alpha = glassAlpha(0.98f, clearGlass, 0.88f)),
            keySecondaryPillText = Color(0xFF0E2118),
            keyAccentFill = Color(0xFF8BE6B5),
            keyAccentIcon = Color(0xFF0A2116),
            keyBorderTop = Color.White.copy(alpha = if (clearGlass) 0.30f else 0.12f),
            keyBorderBottom = Color.Black.copy(alpha = 0.45f),
            keyText = Color(0xFFF3F6F4),
            keyHintText = if (clearGlass) Color(0xFFD1DDD6) else Color(0xFF9EA8A3),
            accent = Color(0xFF8BE6B5),
            accentSoft = Color(0xFF8BE6B5).copy(alpha = if (clearGlass) 0.24f else 0.17f),
            swipeTrail = Color(0xFF7BE3AC),
            textPrimary = Color(0xFFF5F8F6),
            textSecondary = if (clearGlass) Color(0xFFD2DDD7) else Color(0xFFA0ABA5),
            divider = Color.White.copy(alpha = 0.14f),
            pillNavBg = Color(0xFF1A1F24).copy(alpha = glassAlpha(0.92f, clearGlass, 0.76f)),
            pillNavActiveBubble = Color(0xFF8BE6B5).copy(alpha = 0.22f),
            privacyGreen = Color(0xFF6EE7B7),
            grammarAmber = Color(0xFFFCD34D),
            clearGlassEnabled = clearGlass,
            focusModeEnabled = false,
        )

        // 1. PURE WHITE (Crisp Apple Porcelain + Gboard Soft Ice Stadium Pills)
        "PureWhite", "LiquidGlassLight" -> LiquidGlassPalette(
            isDark = false,
            canvasBg = Color(0xFFFFFFFF),
            sheetFill = Color(0xFFF0F3F8).copy(alpha = glassAlpha(0.96f, clearGlass, 0.82f)),
            sheetRimTop = Color.White,
            sheetRimBottom = Color(0xFF0F172A).copy(alpha = if (clearGlass) 0.20f else 0.12f),
            cardFill = Color(0xFFFFFFFF).copy(alpha = glassAlpha(0.96f, clearGlass, 0.84f)),
            cardBorder = Color(0xFF0F172A).copy(alpha = if (clearGlass) 0.22f else 0.12f),
            keyFill = Color(0xFFFFFFFF).copy(alpha = glassAlpha(0.98f, clearGlass, 0.86f)),
            keyPressedFill = Color(0xFFDBEAFE),
            keyModifierFill = Color(0xFFDDE3EE).copy(alpha = glassAlpha(0.96f, clearGlass, 0.80f)),
            keySecondaryPillFill = Color(0xFFD5E3F8).copy(alpha = glassAlpha(0.98f, clearGlass, 0.86f)),
            keySecondaryPillText = Color(0xFF0F294A),
            keyAccentFill = Color(0xFF007AFF),
            keyAccentIcon = Color.White,
            keyBorderTop = Color.White,
            keyBorderBottom = Color(0xFF64748B).copy(alpha = 0.28f),
            keyText = Color(0xFF090C10),
            keyHintText = if (clearGlass) Color(0xFF1E293B) else Color(0xFF475569),
            accent = Color(0xFF007AFF),
            accentSoft = Color(0xFF007AFF).copy(alpha = if (clearGlass) 0.18f else 0.13f),
            swipeTrail = Color(0xFF007AFF),
            textPrimary = Color(0xFF090C10),
            textSecondary = if (clearGlass) Color(0xFF1E293B) else Color(0xFF475569),
            divider = Color(0xFF0F172A).copy(alpha = 0.12f),
            pillNavBg = Color(0xFFF8FAFC).copy(alpha = glassAlpha(0.92f, clearGlass, 0.82f)),
            pillNavActiveBubble = Color(0xFF007AFF).copy(alpha = 0.14f),
            privacyGreen = Color(0xFF059669),
            grammarAmber = Color(0xFFB45309),
            clearGlassEnabled = clearGlass,
            focusModeEnabled = false,
        )

        // 2. OFF-WHITE (Warm Editorial Ceramic Paper — ultra-comfortable on eyes)
        "OffWhite" -> LiquidGlassPalette(
            isDark = false,
            canvasBg = Color(0xFFF4F1EA),
            sheetFill = Color(0xFFE9E4DA).copy(alpha = glassAlpha(0.96f, clearGlass, 0.82f)),
            sheetRimTop = Color(0xFFFFFDF9),
            sheetRimBottom = Color(0xFF3F3426).copy(alpha = if (clearGlass) 0.22f else 0.14f),
            cardFill = Color(0xFFFAF7F2).copy(alpha = glassAlpha(0.96f, clearGlass, 0.84f)),
            cardBorder = Color(0xFF4B3F30).copy(alpha = if (clearGlass) 0.24f else 0.14f),
            keyFill = Color(0xFFFDFBF7).copy(alpha = glassAlpha(0.98f, clearGlass, 0.86f)),
            keyPressedFill = Color(0xFFE5DCCB),
            keyModifierFill = Color(0xFFDFD8CB).copy(alpha = glassAlpha(0.95f, clearGlass, 0.80f)),
            keySecondaryPillFill = Color(0xFFD5CCB9).copy(alpha = glassAlpha(0.98f, clearGlass, 0.86f)),
            keySecondaryPillText = Color(0xFF211B13),
            keyAccentFill = Color(0xFF1D4ED8),
            keyAccentIcon = Color.White,
            keyBorderTop = Color(0xFFFFFDF9),
            keyBorderBottom = Color(0xFF5C4E3C).copy(alpha = 0.26f),
            keyText = Color(0xFF1C1712),
            keyHintText = if (clearGlass) Color(0xFF332B21) else Color(0xFF5E5243),
            accent = Color(0xFF1D4ED8),
            accentSoft = Color(0xFF1D4ED8).copy(alpha = if (clearGlass) 0.18f else 0.12f),
            swipeTrail = Color(0xFF1D4ED8),
            textPrimary = Color(0xFF1C1712),
            textSecondary = if (clearGlass) Color(0xFF332B21) else Color(0xFF5E5243),
            divider = Color(0xFF3F3426).copy(alpha = 0.13f),
            pillNavBg = Color(0xFFF8F5EE).copy(alpha = glassAlpha(0.92f, clearGlass, 0.82f)),
            pillNavActiveBubble = Color(0xFF1D4ED8).copy(alpha = 0.14f),
            privacyGreen = Color(0xFF047857),
            grammarAmber = Color(0xFFB45309),
            clearGlassEnabled = clearGlass,
            focusModeEnabled = false,
        )

        // 3. PURE AMOLED BLACK (True 0% #000000 pixel-off obsidian precision)
        "PureAmoled" -> LiquidGlassPalette(
            isDark = true,
            canvasBg = Color(0xFF000000),
            sheetFill = Color(0xFF000000).copy(alpha = glassAlpha(0.98f, clearGlass, 0.82f)),
            sheetRimTop = Color.White.copy(alpha = if (clearGlass) 0.36f else 0.18f),
            sheetRimBottom = Color.White.copy(alpha = 0.06f),
            cardFill = Color(0xFF090B0F).copy(alpha = glassAlpha(0.96f, clearGlass, 0.76f)),
            cardBorder = Color.White.copy(alpha = if (clearGlass) 0.28f else 0.14f),
            keyFill = Color(0xFF131720).copy(alpha = glassAlpha(0.96f, clearGlass, 0.78f)),
            keyPressedFill = Color(0xFF1F2A3E),
            keyModifierFill = Color(0xFF0B0E14).copy(alpha = glassAlpha(0.96f, clearGlass, 0.78f)),
            keySecondaryPillFill = Color(0xFF1C2736).copy(alpha = glassAlpha(0.98f, clearGlass, 0.84f)),
            keySecondaryPillText = Color(0xFFE0F2FE),
            keyAccentFill = Color(0xFF38BDF8),
            keyAccentIcon = Color(0xFF031724),
            keyBorderTop = Color.White.copy(alpha = if (clearGlass) 0.34f else 0.16f),
            keyBorderBottom = Color.Black,
            keyText = Color(0xFFFFFFFF),
            keyHintText = if (clearGlass) Color(0xFFD5DCEB) else Color(0xFF9AA5BA),
            accent = Color(0xFF38BDF8),
            accentSoft = Color(0xFF38BDF8).copy(alpha = if (clearGlass) 0.24f else 0.16f),
            swipeTrail = Color(0xFF38BDF8),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = if (clearGlass) Color(0xFFDCE3F0) else Color(0xFFA0ABBF),
            divider = Color.White.copy(alpha = 0.14f),
            pillNavBg = Color(0xFF0B0E14).copy(alpha = glassAlpha(0.94f, clearGlass, 0.78f)),
            pillNavActiveBubble = Color.White.copy(alpha = 0.20f),
            privacyGreen = Color(0xFF34D399),
            grammarAmber = Color(0xFFFBBF24),
            clearGlassEnabled = clearGlass,
            focusModeEnabled = false,
        )

        "LumiaMidnight" -> LiquidGlassPalette(
            isDark = true,
            canvasBg = Color(0xFF000000),
            sheetFill = Color(0xFF08090C).copy(alpha = glassAlpha(0.96f, clearGlass, 0.78f)),
            sheetRimTop = Color(0xFF00B4FF).copy(alpha = if (clearGlass) 0.48f else 0.34f),
            sheetRimBottom = Color.White.copy(alpha = 0.08f),
            cardFill = Color(0xFF101319).copy(alpha = glassAlpha(0.92f, clearGlass, 0.72f)),
            cardBorder = Color.White.copy(alpha = if (clearGlass) 0.28f else 0.14f),
            keyFill = Color(0xFF21252F).copy(alpha = glassAlpha(0.95f, clearGlass, 0.74f)),
            keyPressedFill = Color(0xFF00A8E8),
            keyModifierFill = Color(0xFF14171E).copy(alpha = glassAlpha(0.95f, clearGlass, 0.74f)),
            keySecondaryPillFill = Color(0xFF1A2A3B).copy(alpha = glassAlpha(0.96f, clearGlass, 0.82f)),
            keySecondaryPillText = Color(0xFFE0F2FE),
            keyAccentFill = Color(0xFF00B4FF),
            keyAccentIcon = Color(0xFF021622),
            keyBorderTop = Color.White.copy(alpha = if (clearGlass) 0.32f else 0.14f),
            keyBorderBottom = Color.Black,
            keyText = Color.White,
            keyHintText = if (clearGlass) Color(0xFFD5E1F2) else Color(0xFF9AA7BD),
            accent = Color(0xFF00B4FF),
            accentSoft = Color(0xFF00B4FF).copy(alpha = if (clearGlass) 0.24f else 0.18f),
            swipeTrail = Color(0xFF00D1FF),
            textPrimary = Color.White,
            textSecondary = if (clearGlass) Color(0xFFD8E4F4) else Color(0xFFA0AEC2),
            divider = Color.White.copy(alpha = 0.12f),
            pillNavBg = Color(0xFF11151E).copy(alpha = glassAlpha(0.90f, clearGlass, 0.74f)),
            pillNavActiveBubble = Color(0xFF00B4FF).copy(alpha = 0.26f),
            privacyGreen = Color(0xFF34D399),
            grammarAmber = Color(0xFFFBBF24),
            clearGlassEnabled = clearGlass,
            focusModeEnabled = false,
        )

        else -> {
            // Apple iOS-26 Liquid Glass Dark & Material You Glass — readable Clear Glass!
            val accent = materialYouAccent ?: Color(0xFF5EA8FF)
            val isBrightAccent = (accent.red * 0.299f + accent.green * 0.587f + accent.blue * 0.114f) > 0.62f
            LiquidGlassPalette(
                isDark = true,
                canvasBg = Color(0xFF0A0D16),
                sheetFill = Color(0xFF181D30).copy(alpha = glassAlpha(0.90f, clearGlass, 0.68f)),
                sheetRimTop = Color.White.copy(alpha = if (clearGlass) 0.50f else 0.30f),
                sheetRimBottom = Color.White.copy(alpha = if (clearGlass) 0.16f else 0.08f),
                cardFill = Color(0xFF161B2A).copy(alpha = glassAlpha(0.84f, clearGlass, 0.64f)),
                cardBorder = Color.White.copy(alpha = if (clearGlass) 0.36f else 0.18f),
                keyFill = Color(0xFF343B52).copy(alpha = glassAlpha(0.86f, clearGlass, 0.66f)),
                keyPressedFill = accent.copy(alpha = 0.56f),
                keyModifierFill = Color(0xFF252B3E).copy(alpha = glassAlpha(0.88f, clearGlass, 0.68f)),
                keySecondaryPillFill = Color(0xFF3E4866).copy(alpha = glassAlpha(0.92f, clearGlass, 0.76f)),
                keySecondaryPillText = Color(0xFFF1F5FF),
                keyAccentFill = accent,
                keyAccentIcon = if (isBrightAccent) Color(0xFF09131F) else Color.White,
                keyBorderTop = Color.White.copy(alpha = if (clearGlass) 0.44f else 0.24f),
                keyBorderBottom = Color.Black.copy(alpha = 0.36f),
                keyText = Color(0xFFFFFFFF),
                keyHintText = if (clearGlass) Color(0xFFDCE4F7) else Color(0xFFB4C0DA),
                accent = accent,
                accentSoft = accent.copy(alpha = if (clearGlass) 0.28f else 0.20f),
                swipeTrail = accent,
                textPrimary = Color(0xFFFFFFFF),
                textSecondary = if (clearGlass) Color(0xFFDCE4F5) else Color(0xFFB0BCD4),
                divider = Color.White.copy(alpha = if (clearGlass) 0.22f else 0.14f),
                pillNavBg = Color(0xFF21283A).copy(alpha = glassAlpha(0.86f, clearGlass, 0.68f)),
                pillNavActiveBubble = Color.White.copy(alpha = if (clearGlass) 0.26f else 0.20f),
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
    themeName: String = "GboardMint",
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
            onPrimary = palette.keyAccentIcon,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.canvasBg,
            surface = palette.cardFill,
            onPrimary = palette.keyAccentIcon,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
        )
    }

    CompositionLocalProvider(LocalLiquidGlass provides palette) {
        MaterialTheme(colorScheme = m3Scheme, content = content)
    }
}
