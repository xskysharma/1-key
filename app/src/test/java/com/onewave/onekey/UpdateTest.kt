package com.onewave.onekey

import com.onewave.onekey.ime.*
import com.onewave.onekey.keyboard.*
import com.onewave.onekey.panels.ReactionGif
import org.junit.Assert.*
import org.junit.Test

class UpdateTest {
    @Test fun swipeThenSpaceSwipeAndTap() {
        val q = GlideQueue()
        val log = StringBuilder()
        val first = q.start()
        var second = 0L
        q.defer { log.append(' ') }
        q.defer { second = q.start() }
        q.defer { log.append("!") }
        q.finish(first) { log.append("Hello") }
        assertEquals("Hello ", log.toString())
        q.finish(first) { fail() }
        q.finish(second) { log.append("world") }
        assertEquals("Hello world!", log.toString())
        assertFalse(q.pending)
    }
    @Test fun discardPreviousEditor() {
        val q = GlideQueue()
        val old = q.start()
        q.defer { fail() }
        q.cancel()
        val next = q.start()
        q.finish(old) { fail() }
        assertTrue(q.pending)
        var ran = false
        q.defer { ran = true }
        q.finish(next) {}
        assertTrue(ran)
    }
    @Test fun sentenceBoundaries() {
        for (v in listOf("", "Hi.", "Hello. ", "Done!”  ", "ठीक। ", "Yes?\n", "line\n  ", "Ok... ")) assertTrue(v, sentenceStart(v))
        for (v in listOf("Hi ", "3.", "3.14 ", "www.example.org ", "here, ")) assertFalse(v, sentenceStart(v))
        assertFalse(sentenceStart(null))
    }

    @Test fun fields() {
        val app = 1 or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        assertFalse(FieldMode.from(app, "Message", true).noWords)
        assertTrue(FieldMode.from(app, "verification_code", true).password)
        assertTrue(FieldMode.from(1 or android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, "", true).noWords)
        assertTrue(FieldMode.from(1 or android.text.InputType.TYPE_TEXT_VARIATION_URI, "", true).literal)
        assertTrue(Sensitive.code("OTP 123456"))
        assertTrue(Sensitive.code("12 34 56"))
        assertFalse(Sensitive.code("Happy 2027"))
    }
    @Test fun numbers() {
        assertTrue(Board.numbers(true).rows.flatten().any { it.kind == Kind.LETTERS })
        assertTrue(Board.numbers(phone = true).rows.flatten().map { it.text }.containsAll(listOf("+", "#", "*")))
        for (b in listOf(Board.symbols(), Board.moreSymbols())) {
            assertEquals(1, b.rows.flatten().count { it.kind == Kind.NUMPAD })
        }
    }
    @Test fun languages() {
        val bn = IndicIndex("bn", sequenceOf("বাবা"))
        assertEquals("আমি", bn.find("ami"))
        assertEquals("বাবা", bn.find("baba"))
        assertEquals("ভালো", bn.find("bhalo"))
        assertEquals("आहे", IndicIndex("mr", emptySequence()).find("aahe"))
        assertEquals("acho", Banglish.predict("tumi kemon", "a"))
        assertEquals("ho", ChatWords.predict("kaise", "h"))
        for (code in IndicIndex.scripts.keys) assertEquals(code, Language.find(code).code)
    }
    @Test fun writing() {
        assertEquals("Hello, world!", Writing.dictation("hello comma world exclamation mark"))
        assertEquals("Hello, world!", Writing.tidy(" Hello ,world ! "))
        assertEquals("Now", Writing.shorten("at this point in time"))
    }
    @Test fun stickAcceleration() {
        val stick = Stick()
        assertEquals(Stick.Touch.STICK, stick.decide(110f, 0f, 80, centred = true))
        assertEquals(Stick.Touch.GLIDE, stick.decide(110f, 0f, 80))
        stick.lean(9f, 0f)
        assertEquals(1 to 0, stick.steps(0f))
        repeat(5) { stick.steps(50f) }
        stick.lean(44f, 0f)
        assertTrue(stick.steps(32f).first > 0)
        stick.lean(-20f, 0f)
        assertEquals(-1 to 0, stick.steps(0f))
        stick.lean(0f, 0f)
        repeat(12) { assertEquals(0 to 0, stick.steps(50f)) }
    }
    @Test fun gifFrames() {
        val data = java.io.ByteArrayOutputStream()
        ReactionGif.encode(data, 144) { y -> IntArray(144*144) { if (it / 144 == 72+y) 0xffffff else 0 } }
        val reader = javax.imageio.ImageIO.getImageReadersByFormatName("gif").next()
        javax.imageio.stream.MemoryCacheImageInputStream(data.toByteArray().inputStream()).use { input ->
            reader.input = input
            assertEquals(8, reader.getNumImages(true))
            for (i in 0..7) {
                val image = reader.read(i)
                assertEquals(144, image.width)
                assertEquals(1, (0..143).count { image.getRGB(0,it) == -1 })
            }
        }
        reader.dispose()
    }
}
