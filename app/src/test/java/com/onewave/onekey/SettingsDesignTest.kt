package com.onewave.onekey

import com.onewave.onekey.data.SnippetRules
import com.onewave.onekey.panels.EmojiGrid
import com.onewave.onekey.settings.SettingsIndex
import org.junit.Assert.*
import org.junit.Test

class SettingsDesignTest {
    @Test fun everySectionIsSearchableAndRoutesToExistingPage() {
        SettingsIndex.parts.forEachIndexed { tab, sections ->
            sections.indices.forEach { part -> assertTrue(SettingsIndex.targets.any { it.tab == tab && it.part == part }) }
        }
        assertEquals(4, SettingsIndex.search("emoji density").first().part)
        assertEquals(2, SettingsIndex.search("thumb haptic").first().part)
        assertEquals(4, SettingsIndex.search("snippet expansion").first().part)
        assertTrue(SettingsIndex.search("clipboard").any { it.tab == 3 && it.part == 3 })
        assertTrue(SettingsIndex.search("unmatchable").isEmpty())
    }

    @Test fun satinFinishPreservesAccentAndLegibility() {
        for (pair in com.onewave.onekey.keyboard.KeyboardTheme.all) for (original in listOf(pair.first, pair.second)) {
            val satin = original.asSatin()
            assertTrue(satin.satin)
            assertEquals(original.accent, satin.accent)
            assertEquals(original.fill, satin.fill)
            assertTrue(original.name, satin.worstContrast() >= 4.5)
            assertEquals(satin, satin.asSatin())
        }
        assertEquals(4, SettingsIndex.search("android integration").first().part)
    }

    @Test fun emojiGridRespectsDensityAndAvailableWidth() {
        assertEquals(5, EmojiGrid.columns(240, "balanced"))
        assertEquals(8, EmojiGrid.columns(400, "balanced"))
        assertEquals(15, EmojiGrid.columns(840, "large"))
        for (width in 220..1280 step 20) for (density in listOf("compact", "balanced", "large")) {
            val columns = EmojiGrid.columns(width, density)
            assertTrue(columns in 1..20)
            assertTrue(width / columns >= EmojiGrid.cellDp(density))
            assertTrue(EmojiGrid.faceSpans(columns, 17, 14).all { it in 1..columns })
        }
    }

    @Test fun snippetsMatchAtSafeBoundariesOnly() {
        assertEquals("!email", SnippetRules.token("Hello !email", ""))
        assertEquals("!Email", SnippetRules.token("(!Email", ")"))
        assertEquals("omw", SnippetRules.token("omw", " "))
        assertEquals("!फोन", SnippetRules.token(" !फोन", ""))
        assertNull(SnippetRules.token("me@example", ""))
        assertNull(SnippetRules.token("https://email", ""))
        assertNull(SnippetRules.token("test!email", ""))
        assertNull(SnippetRules.token("!em", "ail"))
        assertNull(SnippetRules.token("a".repeat(33), ""))
    }

    @Test fun explicitPrefixesRankExactFirstAndLegacyWordsOnlyMatchExactly() {
        val saved = mapOf("!email" to "hello@example.com", "!em" to "emergency", "omw" to "On my way!", "omega" to "long text")
        assertEquals(listOf("!em", "!email"), SnippetRules.matches(saved, "!EM").map { it.key })
        assertTrue(SnippetRules.matches(saved, "om").isEmpty())
        assertEquals(listOf("omw"), SnippetRules.matches(saved, "OMW").map { it.key })
        assertEquals(listOf("!email"), SnippetRules.find(saved, "example.com").map { it.key })
        assertEquals("first second", SnippetRules.preview("first\n\nsecond"))
        assertFalse(SnippetRules.valid("bad trigger"))
        assertFalse(SnippetRules.valid("!"))
        assertTrue(SnippetRules.valid(";sign_2"))
    }
}
