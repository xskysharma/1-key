package com.onewave.onekey

import com.onewave.onekey.keyboard.Kind
import com.onewave.onekey.keyboard.Language
import com.onewave.onekey.keyboard.Stick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class StickTest {
    /** The corner of G, H and B, and inside the letters of every other language. */
    @Test
    fun liesBetweenLetters() {
        for (language in Language.all) for (width in listOf(280f, 363f, 411f, 840f)) {
            val board = language.board(false)
            board.place(0f, 0f, width, 54f, if (width >= 600) width * 0.2f else 0f)
            val (x, y) = Stick.place(board)!!
            for (dx in listOf(-4f, 4f)) for (dy in listOf(-4f, 4f)) assertEquals("${language.code} $width", Kind.TEXT, board.keyAt(x + dx, y + dy)!!.kind)
            if (language.code == "en") {
                assertEquals("h", board.keyAt(x + 1, y - 1)!!.text)
                assertEquals("b", board.keyAt(x + 1, y + 1)!!.text)
                if (width < 600) assertEquals("g", board.keyAt(x - 1, y - 1)!!.text)
            }
        }
    }

    /** Fingers wobble while they tap and race while they glide. Neither may take the stick. */
    @Test
    fun tapsAndGlidesStayLetters() {
        val random = Random(7)
        val stick = Stick()
        repeat(100_000) {
            val (dx, dy) = (random.nextFloat() - 0.5f) * 11 to (random.nextFloat() - 0.5f) * 11
            assertEquals(Stick.Touch.UNDECIDED, stick.decide(dx, dy, random.nextLong(0, 290)))
            // Glide typing is soon several keys away. A push is not, however fast it starts.
            assertEquals(Stick.Touch.GLIDE, stick.decide(60f + random.nextFloat() * 90, dy, random.nextLong(60, 219)))
            assertEquals(Stick.Touch.STICK, stick.decide(9f + random.nextFloat() * 40, dy, random.nextLong(8, 2000)))
        }
        assertEquals(Stick.Touch.STICK, stick.decide(-9f, 0f, 120))
    }

    @Test
    fun oneNudgeIsOneStep() {
        for ((push, wanted) in listOf((9f to 1f) to (1 to 0), (-9f to 2f) to (-1 to 0), (1f to 9f) to (0 to 1), (0f to -9f) to (0 to -1))) {
            val stick = Stick()
            stick.lean(push.first, push.second)
            var (right, down) = stick.steps(0f)
            // Held for a fifth of a second at 120 Hz, then let go.
            repeat(24) { stick.steps(8.33f).let { (r, d) -> right += r; down += d } }
            assertEquals(wanted, right to down)
        }
    }

    /** The speed depends on the push, never on how often the screen is drawn. */
    @Test
    fun sameSpeedOnEveryScreen() {
        fun distance(hz: Int, push: Float): Int {
            val stick = Stick()
            stick.lean(push, 0f)
            var sum = stick.steps(0f).first
            repeat(hz * 3) { sum += stick.steps(1000f / hz).first }
            return sum
        }
        for (push in listOf(8f, 20f, 44f)) {
            val usual = distance(60, push)
            for (hz in listOf(30, 90, 120, 144, 250, 500)) assertTrue("$hz Hz, push $push", abs(distance(hz, push) - usual) <= 1)
        }
        assertTrue(distance(120, 44f) > 4 * distance(120, 8f))
    }

    @Test fun diagonalWobbleKeepsOneAxis() {
        val stick = Stick()
        stick.lean(12f, 10f)
        assertEquals(1 to 0, stick.steps(0f))
        repeat(80) {
            stick.lean(12f, if (it % 2 == 0) 14f else 10f)
            assertEquals(0, stick.steps(10f).second)
        }
        stick.lean(8f, 18f)
        assertEquals(0 to 1, stick.steps(0f))
        stick.lean(1f, -15f)
        assertEquals(0 to -1, stick.steps(0f))
    }

    @Test fun returningToCentreStopsRepeatAndJitter() {
        val stick = Stick()
        stick.lean(-30f, 0f)
        assertEquals(-1 to 0, stick.steps(0f))
        repeat(100) {
            stick.lean(if (it % 2 == 0) 4f else 6f, 0f)
            assertEquals(0 to 0, stick.steps(16f))
        }
        stick.lean(9f, 0f)
        assertEquals(1 to 0, stick.steps(0f))
        stick.reset()
        assertEquals(0 to 0, stick.steps(500f))
    }
}
