package com.onewave.onekey

import com.onewave.onekey.net.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun versionsAreComparedAsNumbers() {
        for ((a, b) in listOf("1.0.1" to "1.0.0", "1.0.10" to "1.0.9", "1.10.0" to "1.9.9", "2.0" to "1.99.99", "1.0.0.1" to "1.0.0", "10.0.0" to "9.0.0")) {
            assertTrue("$a over $b", Updater.newer(a, b))
            assertFalse("$b over $a", Updater.newer(b, a))
        }
        assertFalse(Updater.newer("1.0.0", "1.0.0"))
        assertFalse(Updater.newer("1.0", "1.0.0"))
    }

    @Test fun notesBecomeHeadingsAndPoints() {
        val text = "## Typing\n\n- **Faster** keys with `less` lag\n* See [the guide](https://example.com)\n\n---\nSHA-256: abc"
        assertEquals(listOf(false to "Typing", true to "Faster keys with less lag", true to "See the guide"), Updater.notes(text))
    }
}
