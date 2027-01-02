package com.onewave.onekey

import android.text.InputType
import com.onewave.onekey.ime.FieldMode
import com.onewave.onekey.ime.PreparedCorrection
import com.onewave.onekey.ime.correctionEligible
import com.onewave.onekey.keyboard.pulseDuration
import org.junit.Assert.*
import org.junit.Test

class TypingRulesTest {
    @Test fun updateSnoozeOnlyAppliesToTheSameVersion() {
        val prompt = com.onewave.onekey.ime.UpdatePrompt
        assertTrue(prompt.snoozed("1.0.9", "1.0.9", 300, 299))
        assertFalse(prompt.snoozed("1.0.9", "1.0.9", 300, 300))
        assertFalse(prompt.snoozed("1.0.10", "1.0.9", 300, 299))
    }

    @Test fun originalKeyClicksAreDistinctPcmWavs() {
        val samples = (0..3).map { com.onewave.onekey.keyboard.KeySounds.wav(it) }
        assertTrue(samples.all { String(it, 0, 4, Charsets.US_ASCII) == "RIFF" })
        assertTrue(samples.all { String(it, 8, 4, Charsets.US_ASCII) == "WAVE" && it.size > 44 })
        assertEquals(4, samples.map { it.contentHashCode() }.distinct().size)
        assertTrue(samples.all { it.drop(44).any { value -> value != 0.toByte() } })
    }

    @Test fun publicGifValidatorRejectsMalformedAndStaticMedia() {
        val out = java.io.ByteArrayOutputStream()
        com.onewave.onekey.panels.ReactionGif.encode(out, 144) { y -> IntArray(144 * 144) { if (it / 144 == 72 + y) -1 else 0 } }
        val gif = out.toByteArray()
        assertTrue(com.onewave.onekey.net.OpenGifs.validAnimation(gif))
        assertFalse(com.onewave.onekey.net.OpenGifs.validAnimation(gif.copyOf(gif.size - 1)))
        assertFalse(com.onewave.onekey.net.OpenGifs.validAnimation(gif.copyOfRange(0, 12)))
        val tooWide = gif.clone().apply { this[6] = 0xff.toByte(); this[7] = 0x7f }
        assertFalse(com.onewave.onekey.net.OpenGifs.validAnimation(tooWide))
        val static = java.io.ByteArrayOutputStream()
        javax.imageio.ImageIO.write(java.awt.image.BufferedImage(10, 10, java.awt.image.BufferedImage.TYPE_INT_RGB), "gif", static)
        assertFalse(com.onewave.onekey.net.OpenGifs.validAnimation(static.toByteArray()))
    }

    @Test fun instantEnglishDoesNotWaitForPredictor() {
        val fix = com.onewave.onekey.ime.InstantEnglish
        assertEquals("ma'am", fix.fix("en", "maam"))
        assertEquals("Ma'am", fix.fix("en-hi", "Maam"))
        assertNull(fix.fix("vi", "maam"))
        assertNull(fix.fix("en", "MAAM"))
        assertNull(fix.fix("en", "cant"))
        assertEquals("the", fix.fix("en", "teh"))
        assertEquals("Keyboard", fix.fix("en", "Keybaord"))
        assertEquals("don't", fix.fix("en", "dont"))
        assertEquals("tomorrow", fix.fix("en", "tommorow"))
        assertNull(fix.fix("hi", "teh"))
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
