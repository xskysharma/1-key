package com.onewave.onekey

import com.onewave.onekey.data.Clip
import com.onewave.onekey.data.ClipboardRetention
import com.onewave.onekey.ime.InstantEnglish
import com.onewave.onekey.keyboard.KeyGrid
import com.onewave.onekey.net.GifSearch
import com.onewave.onekey.net.OpenGifs
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class Precision111Test {
    @Test fun calendarExpiry() {
        fun date(d: String) = Instant.parse(d + "T12:00:00Z").toEpochMilli()
        val start = date("2024-01-31")
        val dates = listOf("2024-02-01","2024-02-07","2024-02-29","2024-03-31","2024-07-31","2025-01-31","2026-01-31")
        assertEquals(8, ClipboardRetention.choices.size)
        ClipboardRetention.choices.keys.drop(1).zip(dates).forEach { (key, d) ->
            val clips = listOf(Clip("good morning", start, false))
            assertEquals(date(d), ClipboardRetention.expires(start,key))
            assertEquals(clips, ClipboardRetention.retain(clips,date(d)-1,key))
            assertTrue(ClipboardRetention.retain(clips,date(d),key).isEmpty())
        }
    }
    @Test fun namesAndSearch() {
        assertTrue(GifSearch.endpoint(" Thor ").endsWith("&q=Thor"))
        assertTrue(GifSearch.endpoint("a & b").endsWith("&q=a+%26+b"))
        assertTrue(GifSearch.allowed("https://media.gifsnap.com/gifs/cosplay-thor-3.webp"))
        assertTrue(GifSearch.allowed("https://media.gifsnap.com/gifs/klipy_7311133023693862.gif"))
        assertFalse(GifSearch.allowed("https://media.gifsnap.com.example.org/gifs/file.gif"))
        assertFalse(GifSearch.allowed("https://media.gifsnap.com/gifs/../p.gif"))
        assertFalse(GifSearch.allowed("http://media.gifsnap.com/gifs/a.gif"))
    }
    @Test fun malformedMedia() {
        for (i in 0..90) assertFalse(GifSearch.validWebp(ByteArray(i)))
        for (i in 0..11) {
            val bytes = java.io.File("../assets/loops/$i.gif").readBytes()
            assertTrue(OpenGifs.validAnimation(bytes, true))
            assertFalse(GifSearch.validWebp(bytes))
        }
    }
    @Test fun conservativeMode() {
        for (word in listOf("So","im","ive","adn","Teh","well","Sky","Bengali","its"))
            assertFalse(InstantEnglish.safe("en",word))
        assertTrue(InstantEnglish.safe("en-hi","Whats"))
        assertTrue(InstantEnglish.safe("en","maam"))
        assertFalse(InstantEnglish.safe("en-hi","teh"))
        assertFalse(InstantEnglish.safe("bn","whats"))
    }
    @Test fun sizeRange() {
        for (height in listOf(260,320,420,480,600,800,1200,1600))
            for (rows in 4..5) assertTrue(KeyGrid.heightBudget(height, rows) in 0f..height*.53f)
    }
}
