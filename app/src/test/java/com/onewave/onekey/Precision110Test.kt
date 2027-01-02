package com.onewave.onekey

import com.onewave.onekey.ime.InstantEnglish
import com.onewave.onekey.ime.Markdown
import com.onewave.onekey.keyboard.SwipeIntent
import com.onewave.onekey.panels.Reactions
import org.junit.Assert.*
import org.junit.Test

class Precision110Test {
    @Test fun chat() {
        for (lang in listOf("en", "en-hi")) {
            assertEquals("What's", InstantEnglish.suggest(lang, "Whats"))
            assertEquals("what's", InstantEnglish.fix(lang, "whats"))
            assertEquals("ma'am", InstantEnglish.fix(lang, "maam"))
            assertTrue(InstantEnglish.protect(lang, "So"))
            assertNull(InstantEnglish.fix(lang, "well"))
            assertEquals("we'll", InstantEnglish.suggest(lang, "well"))
        }
        assertNull(InstantEnglish.suggest("hi", "whats"))
        assertEquals("What's up, ma'am?", InstantEnglish.proofread("Whats up, maam?"))
        assertEquals("whats@example.com", InstantEnglish.proofread("whats@example.com"))
    }
    @Test fun media() {
        assertEquals("Hi", Reactions.matches("hi").first())
        assertEquals("Hugs", Reactions.matches("hugs").first())
        assertEquals("Hi", Reactions.matches("नमस्ते").first())
        assertTrue("Yay" in Reactions.matches("celebrate"))
        assertEquals(12, Reactions.matches("").size)
        assertTrue(Reactions.matches("zzxxyy").isEmpty())
    }
    @Test fun markdown() {
        assertEquals("*hello*", Markdown.BOLD.format("hello", true).before)
        assertEquals("**hello**", Markdown.BOLD.format("hello").before)
        assertEquals("](<https://a.com/(b)>)", Markdown.LINK.format("https://a.com/(b)").after)
        val tick = 96.toChar().toString()
        assertEquals(tick.repeat(2)+" "+tick+"a "+tick.repeat(2), Markdown.CODE.format(tick+"a").before)
    }
    @Test fun translationBackpressure() {
        val queue = com.onewave.onekey.ime.TranslationQueue()
        assertEquals("मैं", queue.offer("मैं", false)?.text)
        assertNull(queue.offer("मैं घर", false))
        assertNull(queue.offer("मैं घर जा", false))
        assertEquals("मैं घर जा", queue.complete()?.text)
        assertNull(queue.offer("मैं घर जा रहा", false))
        assertNull(queue.offer("मैं घर जा रहा हूँ", true))
        assertNull(queue.offer("out of order", false))
        val last = queue.complete()!!
        assertTrue(last.final)
        assertEquals("मैं घर जा रहा हूँ", last.text)
        assertNull(queue.complete())
        assertNull(queue.offer(last.text, true))
    }
    @Test fun swipes() {
        val path = floatArrayOf(0f,0f,1f,1f,2f,2f,10f,2f)
        SwipeIntent.trimLift(path,40f,40f)
        assertEquals(4f,path[6],0.001f)
        val moving = floatArrayOf(0f,0f,15f,15f,30f,30f,40f,40f)
        SwipeIntent.trimLift(moving,40f,40f)
        assertEquals(40f,moving[6],0f)
    }
}
