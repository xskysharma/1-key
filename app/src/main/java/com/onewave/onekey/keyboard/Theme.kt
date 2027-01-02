package com.onewave.onekey.keyboard

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Colour maths without Android classes, so it can be tested on any machine. */
object Colours {
    fun alpha(c: Int) = c ushr 24
    fun hsl(hue: Int, saturation: Float, light: Float): Int {
        fun part(n: Int): Int {
            val k = (n + hue / 30f) % 12
            return ((light - saturation * min(light, 1 - light) * max(-1f, min(k - 3, min(9 - k, 1f)))) * 255).roundToInt()
        }
        return (0xFF shl 24) or (part(0) shl 16) or (part(8) shl 8) or part(4)
    }

    fun withAlpha(c: Int, alpha: Int) = (c and 0xFFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    /** [top] painted over an opaque [bottom]. */
    fun over(top: Int, bottom: Int): Int {
        val a = alpha(top) / 255f
        var out = 0xFF shl 24
        for (shift in intArrayOf(16, 8, 0)) {
            val mixed = ((top shr shift) and 255) * a + ((bottom shr shift) and 255) * (1 - a)
            out = out or (mixed.roundToInt() shl shift)
        }
        return out
    }

    private fun luminance(c: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel((c shr 16) and 255) +
            0.7152 * channel((c shr 8) and 255) +
            0.0722 * channel(c and 255)
    }

    /** WCAG contrast between two opaque colours, from 1 to 21. */
    fun contrast(a: Int, b: Int): Double {
        val (x, y) = luminance(a) to luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }
}

data class KeyboardTheme(
    val name: String,
    val dark: Boolean,
    /** Tint over whatever app is behind the keyboard. */
    val backdrop: Int,
    val key: Int,
    val specialKey: Int,
    val pressedKey: Int,
    val accent: Int,
    val onAccent: Int,
    val text: Int,
    val hint: Int,
    /** A fine light edge around each key, brightest at the top. */
    val edge: Int,
    /** Soft lights behind the keys, so the glass has depth over any app. */
    val glowLeft: Int,
    val glowRight: Int,
    /** Buttons and the Enter key. Often the accent itself, but a deep colour looks richer than its light text shade. */
    val fill: Int = accent,
    val onFill: Int = onAccent,
    /** A shade white text is always clear on. */
    val deep: Int = accent,
    val satin: Boolean = false,
) {
    /** For menus that must cover what is under them. */
    val solid get() = Colours.over(key, backdrop or (0xFF shl 24))

    /** The board colour with nothing behind it, for full screens. */
    val solidBack get() = Colours.over(backdrop, if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())

    /** A tactile, subdued material with theme colour in the undertone and action accents. */
    fun asSatin(): KeyboardTheme {
        if (satin) return this
        val swatch = satinPalettes[name]
        val base = swatch?.let { rgb(if (dark) it[0] else it[3]) }
            ?: Colours.over(Colours.withAlpha(deep, if (dark) 25 else 17), if (dark) rgb(0x181B20) else rgb(0xF3F4F7))
        val cap = swatch?.let { rgb(if (dark) it[1] else it[4]) }
            ?: Colours.over(Colours.withAlpha(if (dark) WHITE else deep, if (dark) 21 else 8), base)
        val special = swatch?.let { rgb(if (dark) it[2] else it[5]) }
            ?: Colours.over(Colours.withAlpha(deep, if (dark) 37 else 28), base)
        val ink = if (dark) WHITE else rgb(0x171A22)
        val secondary = if (dark) rgb(0xC5C9D2) else rgb(0x484E5A)
        return copy(backdrop = base, key = cap, specialKey = special,
            pressedKey = Colours.over(Colours.withAlpha(accent, if (dark) 64 else 32), cap),
            text = ink, hint = secondary,
            edge = if (dark) 0x30FFFFFF else 0x20000000,
            glowLeft = 0, glowRight = 0, satin = true).readable()
    }

    fun onBlack(): KeyboardTheme {
        if (!dark) return this
        return copy(backdrop = BLACK, glowLeft = 0, glowRight = 0,
            key = Colours.over(Colours.withAlpha(Colours.over(key, solidBack), 100), rgb(0x16191E)),
            specialKey = Colours.over(Colours.withAlpha(Colours.over(specialKey, solidBack), 100), rgb(0x202328)),
            edge = 0x24FFFFFF, text = WHITE).readable()
    }

    /** Over a picture, smoked glass keys keep white text clear without greying the picture. */
    fun overPicture() = if (dark) copy(key = 0x57000000, specialKey = 0x80000000.toInt(), edge = 0x66FFFFFF) else this

    /** The lowest text contrast over any possible app background. */
    fun worstContrast(ink: Int = text): Double = listOf(BLACK, WHITE, 0xFF808080.toInt()).minOf { behind ->
        val plain = Colours.over(backdrop, behind)
        val left = Colours.over(glowLeft, plain)
        // The two lights can overlap in the middle.
        listOf(plain, left, Colours.over(glowRight, plain), Colours.over(glowRight, left)).minOf { contrastOn(it, ink) }
    }

    private fun contrastOn(board: Int, ink: Int): Double = minOf(
        Colours.contrast(ink, Colours.over(key, board)),
        Colours.contrast(ink, Colours.over(specialKey, board)),
        Colours.contrast(ink, board),
    )

    /** Make the glass less clear, then the lights softer, until every key is readable. */
    fun readable(target: Double = 7.0): KeyboardTheme {
        var theme = this
        // Keep a little clearness, and dim the lights before giving it up entirely.
        while (theme.worstContrast() < target) {
            val clear = Colours.alpha(theme.backdrop)
            val lights = maxOf(Colours.alpha(theme.glowLeft), Colours.alpha(theme.glowRight))
            theme = when {
                clear < 235 || lights == 0 && clear < 255 ->
                    theme.copy(backdrop = Colours.withAlpha(theme.backdrop, min(255, clear + 5)))
                lights > 0 -> theme.copy(
                    glowLeft = Colours.withAlpha(theme.glowLeft, Colours.alpha(theme.glowLeft) - 3),
                    glowRight = Colours.withAlpha(theme.glowRight, Colours.alpha(theme.glowRight) - 3),
                )
                else -> return theme
            }
        }
        return theme
    }

    companion object {
        private const val BLACK = 0xFF000000.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()

        private fun mix(a: Int, b: Int, share: Float) =
            Colours.over(Colours.withAlpha(b, (share * 255).roundToInt()), a or BLACK)

        /** One accent becomes a dark and a light glass, both held to the same contrast rule. */
        private fun pair(name: String, bright: Int, deep: Int, glow: Int, fill: Int? = null): Pair<KeyboardTheme, KeyboardTheme> {
            val night = mix(BLACK, deep, 0.13f)
            val day = mix(WHITE, bright, 0.12f)
            val ink = mix(BLACK, deep, 0.14f)
            val dark = KeyboardTheme(
                name = name, dark = true,
                backdrop = Colours.withAlpha(night, 140), key = 0x2EF4FAFF, specialKey = Colours.withAlpha(mix(bright, WHITE, 0.4f), 26),
                pressedKey = Colours.withAlpha(bright, 102), accent = bright, onAccent = mix(BLACK, deep, 0.2f),
                text = WHITE, hint = mix(bright, WHITE, 0.78f), edge = 0x4DFFFFFF,
                glowLeft = Colours.withAlpha(deep, 90), glowRight = Colours.withAlpha(glow, 82),
                fill = fill ?: bright, onFill = if (fill != null) WHITE else mix(BLACK, deep, 0.2f), deep = deep,
            ).readable()
            val light = KeyboardTheme(
                name = name, dark = false,
                backdrop = Colours.withAlpha(day, 153), key = 0xB8FFFFFF.toInt(), specialKey = Colours.withAlpha(deep, 40),
                pressedKey = Colours.withAlpha(bright, 128), accent = deep, onAccent = WHITE,
                text = ink, hint = mix(ink, deep, 0.3f), edge = 0xCCFFFFFF.toInt(),
                glowLeft = Colours.withAlpha(bright, 80), glowRight = Colours.withAlpha(glow, 60),
            ).readable()
            if (name == "Royal") return dark.copy(
                backdrop = rgb(0x171719), key = rgb(0x56565A), specialKey = rgb(0x2C2C30),
                pressedKey = rgb(0x67759A), hint = rgb(0xE0E0E8), edge = 0x10FFFFFF,
                glowLeft = 0, glowRight = 0, accent = rgb(0xCDDAFF),
            ).readable() to light
            return dark to light
        }

        private fun rgb(value: Int) = value or BLACK

        /** Each finish has its own opaque deck, key and utility tones in both brightness modes. */
        private val satinPalettes = mapOf(
            "Royal" to intArrayOf(0x171D29, 0x283244, 0x203044, 0xE2E8F7, 0xF9FAFF, 0xCDD8F2),
            "Aurora" to intArrayOf(0x142720, 0x253C34, 0x1D352D, 0xDDEFE8, 0xF5FCF9, 0xC6E4D8),
            "Amethyst" to intArrayOf(0x211A2D, 0x362D45, 0x2C223D, 0xEDE5F6, 0xFCF9FF, 0xDFD1EF),
            "Rose" to intArrayOf(0x2B2028, 0x412F39, 0x382632, 0xF4E4EB, 0xFFF9FC, 0xEBCEDA),
            "Ruby" to intArrayOf(0x2A1A1D, 0x402D31, 0x382126, 0xF5E2E2, 0xFFF9F8, 0xEFCED0),
            "Sunset" to intArrayOf(0x2C211A, 0x423329, 0x3A2A21, 0xF3E8DE, 0xFFFAF5, 0xECD7C1),
            "Gold" to intArrayOf(0x292618, 0x3C3625, 0x35301E, 0xF0EBD9, 0xFFFCF4, 0xE7DDBA),
            "Lagoon" to intArrayOf(0x16272E, 0x253C44, 0x1E333C, 0xDDECF1, 0xF5FCFF, 0xC9E2EB),
            "Forest" to intArrayOf(0x1B261A, 0x2B3929, 0x243222, 0xE4EDDD, 0xFAFDF6, 0xD1E3C4),
            "Graphite" to intArrayOf(0x191C21, 0x282D35, 0x22262D, 0xE6E8EB, 0xFAFAFC, 0xD4D8DD),
            "Obsidian" to intArrayOf(0x08090C, 0x15171E, 0x1E232D, 0xE1E5EE, 0xF5F7FD, 0xCDD3E2),
            "Moonstone" to intArrayOf(0x1C222A, 0x2D3946, 0x24323F, 0xE1EBEF, 0xF7FAFD, 0xC9DCE5),
            "Copper" to intArrayOf(0x27201E, 0x3D302D, 0x332622, 0xF1E6E1, 0xFFFAF6, 0xDFC7BA),
        )

        /** Each has a dark and a light version. The first is 1-key's own royal blue. */
        val all: List<Pair<KeyboardTheme, KeyboardTheme>> = listOf(
            pair("Royal", rgb(0xA3B8FF), rgb(0x2743C9), rgb(0x1F7BFF), fill = rgb(0x3D5DF2)),
            pair("Aurora", rgb(0x3DDCAE), rgb(0x00775A), rgb(0x1E6FD9)),
            pair("Amethyst", rgb(0xC3A2FF), rgb(0x6B3CC9), rgb(0xD0479E)),
            pair("Rose", rgb(0xFF9FBD), rgb(0xB3265E), rgb(0xE28A4B)),
            pair("Ruby", rgb(0xFF8A85), rgb(0xB3261E), rgb(0x8A2BC2)),
            pair("Sunset", rgb(0xFFAE73), rgb(0xA8480A), rgb(0xD63A7A)),
            pair("Gold", rgb(0xF2CC6B), rgb(0x7D5A00), rgb(0x9C5B2E)),
            pair("Lagoon", rgb(0x5FD8EE), rgb(0x00697D), rgb(0x3E63DD)),
            pair("Forest", rgb(0xA3D977), rgb(0x3B6B12), rgb(0x0E8F7E)),
            pair("Graphite", rgb(0xD6DCE5), rgb(0x4A5563), rgb(0x6C7A8D)),
            pair("Obsidian", rgb(0xB7C8FF), rgb(0x3B4F89), rgb(0x687ADC)),
            pair("Moonstone", rgb(0xB0E0ED), rgb(0x2A6276), rgb(0x91B8DA)),
            pair("Copper", rgb(0xFFC6A5), rgb(0x85482F), rgb(0xE5A471)),
        )

        /** Any hue the user likes. The contrast rule still decides how clear the glass may be. */
        fun custom(hue: Int, dark: Boolean): KeyboardTheme {
            // Some hues look brighter than others, so darken the deep shade until white is clear on it.
            var light = 0.36f
            while (light > 0.1f && Colours.contrast(WHITE, Colours.hsl(hue, 0.72f, light)) < 6.0) light -= 0.01f
            return pair("Custom", Colours.hsl(hue, 0.82f, 0.76f), Colours.hsl(hue, 0.72f, light), Colours.hsl((hue + 45) % 360, 0.6f, 0.5f)).let { if (dark) it.first else it.second }
        }

        /** Colours taken from the phone's wallpaper, held to the same contrast rule. */
        fun wallpaper(bright: Int, deep: Int, glow: Int, dark: Boolean) = pair("Wallpaper", bright, deep, glow).let { if (dark) it.first else it.second }

        val RoyalDark = all[0].first
        val RoyalLight = all[0].second

        fun find(name: String, dark: Boolean) =
            (all.firstOrNull { it.first.name == name } ?: all[0]).let { if (dark) it.first else it.second }
    }
}
