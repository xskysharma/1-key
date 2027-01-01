package com.onewave.onekey

import com.onewave.onekey.keyboard.Board
import com.onewave.onekey.keyboard.Colours
import com.onewave.onekey.keyboard.KeyChoice
import com.onewave.onekey.keyboard.KeyboardTheme
import com.onewave.onekey.keyboard.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardTest {
    /** Width in dp: cover screens, small phones, every usual setting of today's phones, passport foldables, tablets. */
    private val widths = listOf(220f, 280f, 320f, 345f, 360f, 363f, 375f, 380f, 384f, 388f, 393f, 400f, 411f, 412f, 427f, 432f, 448f, 480f, 540f, 600f, 673f, 720f, 840f, 1024f, 1280f)

    private val fewer = KeyChoice(emoji = false, comma = false, period = false, symbols = false)
    private val boards = Language.all.flatMap { listOf(it.board(false), it.board(true), it.board(true, fewer)) } +
        listOf(Board.symbols(), Board.moreSymbols(), Board.numbers())

    @Test
    fun everyKeyFitsOnEveryScreen() {
        for (board in boards) for (width in widths) {
            val gap = if (width >= 600) width * 0.2f else 0f
            board.place(0f, 0f, width, 54f, gap)
            for (row in board.rows) {
                assertTrue("starts on screen at $width", row.first().left >= -0.01f)
                assertTrue("ends on screen at $width", row.last().right <= width + 0.01f)
                row.zipWithNext { a, b -> assertTrue("overlap at $width", b.left >= a.right - 0.01f) }
                row.forEach { assertTrue("too narrow at $width", it.right - it.left >= width * 0.06f) }
            }
        }
    }

    @Test
    fun touchAlwaysFindsTheNearestKey() {
        for (board in boards) {
            board.place(0f, 0f, 411f, 54f)
            for (key in board.rows.flatten()) assertSame(key, board.keyAt(key.centreX, key.centreY))
            assertSame(board.rows.first().first(), board.keyAt(-20f, -20f))
            assertSame(board.rows.last().last(), board.keyAt(999f, 999f))
        }
    }

    @Test
    fun textIsReadableOverAnyApp() {
        assertEquals(10, KeyboardTheme.all.size)
        val own = (0..359 step 5).flatMap { listOf(KeyboardTheme.custom(it, true), KeyboardTheme.custom(it, false)) }
        for (theme in KeyboardTheme.all.flatMap { it.toList() } + own) {
            assertTrue("${theme.name} ${theme.dark}: ${theme.worstContrast()}", theme.worstContrast() >= 7.0)
            assertTrue("${theme.name} accent", Colours.contrast(theme.onAccent, theme.accent) >= 4.5)
            assertTrue("${theme.name} button", Colours.contrast(theme.onFill, theme.fill) >= 4.5)
            assertTrue("${theme.name} card", Colours.contrast(0xFFFFFFFF.toInt(), theme.deep) >= 4.5)
            assertTrue("${theme.name} hint ${theme.worstContrast(theme.hint)}", theme.worstContrast(theme.hint) >= 4.5)
        }
    }

    @Test
    fun contrastMatchesTheStandard() {
        assertEquals(21.0, Colours.contrast(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0.01)
        assertEquals(4.54, Colours.contrast(0xFF767676.toInt(), 0xFFFFFFFF.toInt()), 0.01)
    }
}
