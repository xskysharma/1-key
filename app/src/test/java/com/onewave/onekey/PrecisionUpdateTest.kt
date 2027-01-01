package com.onewave.onekey

import com.onewave.onekey.keyboard.*
import com.onewave.onekey.ime.ChatWords
import com.onewave.onekey.ime.Writing
import org.junit.Assert.*
import org.junit.Test

class PrecisionUpdateTest {
    @Test fun humanThumbDriftIsNotAGlide() {
        assertFalse(SwipeIntent.isGlide(16f, 12f, 21f, 42f, 52f, 4, true))
        assertFalse(SwipeIntent.isGlide(40f, 0f, 40f, 42f, 52f, 4, false))
        assertTrue(SwipeIntent.isGlide(42f, 0f, 42f, 42f, 52f, 4, true))
        assertTrue(SwipeIntent.isGlide(1f, 52f, 52f, 42f, 52f, 4, true))
        assertFalse(SwipeIntent.isGlide(20f, 0f, 20f, 42f, 52f, 2, true))
    }

    @Test fun everyLanguageHasResponsiveCentresAndSplitGutter() {
        for (language in Language.all) for (width in listOf(220f, 320f, 411f, 600f, 840f, 1280f)) {
            for (numberRow in listOf(false, true)) {
                val b = language.board(numberRow)
                val gap = if (width >= 600f) width * 0.2f else 0f
                b.place(0f, 0f, width, 48f, gap)
                b.rows.flatten().forEach { assertSame(language.code, it, b.touchAt(it.centreX, it.centreY)) }
                for (row in b.rows) for ((a, z) in row.zipWithNext()) {
                    assertTrue(language.code, z.left >= a.right - 0.01f)
                    if (z.left - a.right > b.keyWidth) assertNull(language.code, b.touchAt((z.left + a.right) / 2f, a.centreY))
                }
            }
        }
    }

    @Test fun languageShiftMappingStaysInItsOwnRow() {
        val tamil = Language.find("ta")
        assertEquals("எ", tamil.upper("ெ"))
        assertEquals("ஒ", tamil.upper("ொ"))
        val korean = Language.find("ko")
        assertEquals("ㅃ", korean.upper("ㅂ"))
        assertEquals("ㅁ", korean.upper("ㅁ"))
        assertEquals("İ", Language.find("tr").upper("i"))
    }

    @Test fun adaptiveTouchKeepsCentralKeysAndNeverCrossesSplitGap() {
        val b = Language.find("en").board(false)
        b.place(0f, 0f, 840f, 48f, 168f)
        val model = TouchProfile()
        val key = b.rows.first().first()
        repeat(24) { model.observe(b, "en", key, key.centreX + b.keyWidth * 0.22f, key.centreY) }
        assertSame(key, model.choose(b, "en", key.centreX, key.centreY))
        val (a, z) = b.rows.first().zipWithNext().maxBy { (a,z) -> z.left - a.right }
        assertNull(model.choose(b, "en", (z.left + a.right) / 2f, a.centreY))
    }

    @Test fun hinglishUsesContext() {
        assertEquals("hain", ChatWords.predict("aap kaise", "h"))
        assertEquals("ho", ChatWords.predict("tum kaise", "h"))
        assertEquals("pata", ChatWords.predict("mujhe nahi", "p"))
        assertEquals("nahi", ChatWords.predict("koi baat,", "n"))
    }

    @Test fun dictationPreservesIntermediateSpeechAndFormatsOnFinish() {
        assertEquals("Can you send the report", Writing.speech("can you send the report", false, true, false, true))
        assertEquals("Can you send the report?", Writing.speech("can you send the report", false, true, true, true))
        assertEquals("I will call you.", Writing.speech("i will call you", false, true, true, true))
        assertEquals("Hello, world!", Writing.speech("hello comma world exclamation mark", true, true, true, true))
        assertEquals("hello world", Writing.speech("hello world", false, false, true, true))
    }

    @Test fun offlineReactionSearchUsesKeywords() {
        val found = com.onewave.onekey.panels.Reactions.search("celebrate")
        assertTrue("🥳" in found)
        assertTrue("🎉" in found)
        assertTrue(com.onewave.onekey.panels.Reactions.search("unmatchable").isEmpty())
        assertEquals(listOf("😂"), com.onewave.onekey.panels.Reactions.search("😂"))
    }

    @Test fun tonePreservesContent() {
        assertEquals("I am available", Writing.tone("I'm available", "Professional"))
        assertEquals("I'm available", Writing.tone("I am available", "Casual"))
        assertEquals("Could you please send the report?", Writing.tone("Send the report.", "Polite"))
    }
}
