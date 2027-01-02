package com.onewave.onekey

import android.text.InputType
import com.onewave.onekey.ime.FieldMode
import com.onewave.onekey.ime.PreparedCorrection
import com.onewave.onekey.ime.correctionEligible
import com.onewave.onekey.keyboard.pulseDuration
import org.junit.Assert.*
import org.junit.Test

class TypingRulesTest {
    @Test fun instantEnglishDoesNotWaitForPredictor() {
        val fix = com.onewave.onekey.ime.InstantEnglish
        assertEquals("ma'am", fix.fix("en", "maam"))
        assertEquals("Ma'am", fix.fix("en-hi", "Maam"))
        assertNull(fix.fix("vi", "maam"))
        assertNull(fix.fix("en", "MAAM"))
        assertNull(fix.fix("en", "cant"))
    }

    @Test fun stalePredictionsAreReplacedAndYieldToOtherWork() {
        val queue = java.util.ArrayDeque<Runnable>()
        val work = com.onewave.onekey.ime.LatestWork { queue.add(it) }
        val happened = mutableListOf<String>()
        work.submit { happened.add("obsolete") }
        work.submit { happened.add("latest"); work.submit { happened.add("next") } }
        queue.add(Runnable { happened.add("glide") })
        while (queue.isNotEmpty()) queue.remove().run()
        assertEquals(listOf("latest", "glide", "next"), happened)
        work.submit { happened.add("private") }; work.clear()
        queue.remove().run()
        assertFalse(happened.contains("private"))
    }

    @Test fun markdownPreservesSelectionAndCaret() {
        val bold = com.onewave.onekey.ime.Markdown.BOLD
        assertEquals("**hello**", bold.format("hello").before)
        assertEquals("**", bold.format("").after)
        assertEquals("1. a\n2. b", com.onewave.onekey.ime.Markdown.NUMBERED.format("a\nb").before)
    }

    @Test fun textPasswordsStayLiteral() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) {
            val field = FieldMode.from(InputType.TYPE_CLASS_TEXT or variation or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
            assertTrue(field.password && field.literal && field.noWords && !field.numeric)
        }
    }

    @Test fun numberPasswordIsNotAnAddress() {
        val field = FieldMode.from(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        assertTrue(field.numeric && field.password && field.noWords)
        val uri = FieldMode.from(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        assertTrue(uri.literal && uri.noWords && !uri.password && !uri.numeric)
    }

    @Test fun noSuggestionsStillAllowsLocalScript() {
        val field = FieldMode.from(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        assertTrue(field.noWords && !field.literal)
        assertFalse(FieldMode.from(InputType.TYPE_CLASS_TEXT).noWords)
    }

    @Test fun phoneAndDateKeepNumericLayout() {
        for (type in listOf(InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME, InputType.TYPE_CLASS_NUMBER)) {
            val field = FieldMode.from(type)
            assertTrue(field.numeric && field.noWords && !field.password)
        }
    }

    @Test fun staleCorrectionsCannotReplaceOtherWords() {
        val pending = PreparedCorrection(15, "teh", "the")
        assertNull(pending.forWord(15, "ten"))
        assertNull(pending.forWord(16, "teh"))
        assertEquals("the", pending.forWord(15, "teh"))
    }

    @Test fun namesAndAcronymsArePreserved() {
        for (word in listOf("GBoard", "USB", "iPhone", "A", "One2", "x".repeat(49))) assertFalse(correctionEligible(word))
        for (word in listOf("teh", "Teh", "hello", "किताब")) assertTrue(correctionEligible(word))
    }

    @Test fun fixedStrengthMotorsScaleWithDuration() {
        val lengths = (1..20).map { pulseDuration(it / 20f, false, false) }
        assertEquals(lengths.sorted(), lengths)
        assertTrue(lengths.distinct().size >= 10)
        assertTrue(pulseDuration(1f, true, false) > lengths.last())
        assertEquals(pulseDuration(0.2f, false, true), pulseDuration(1f, false, true))
    }
}
