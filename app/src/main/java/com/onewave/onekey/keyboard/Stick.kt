package com.onewave.onekey.keyboard

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign

/**
 * The cursor stick between G, H and B. It lies on the corner where those keys meet, so it must
 * never cost a letter: a tap types as usual, a finger that races across the keys glides as usual,
 * and only a clear push or a hold takes the stick. All distances are in dp, and times in milliseconds.
 */
class Stick {
    enum class Touch { UNDECIDED, GLIDE, STICK }

    /** How far the stick leans, for drawing. */
    var leanX = 0f
        private set
    var leanY = 0f
        private set
    private var horizontal = true
    private var direction = 0
    private var wait = 0f
    private var repeating = false

    fun reset() {
        leanX = 0f
        leanY = 0f
        direction = 0
        repeating = false
        wait = 0f
    }

    /** What a finger that landed on the stick means, [dx] and [dy] from where it landed. */
    fun decide(dx: Float, dy: Float, time: Long, centred: Boolean = false): Touch = when {
        hypot(dx, dy) < PUSH -> Touch.UNDECIDED
        !centred && time < RACE && hypot(dx, dy) > FAR -> Touch.GLIDE
        else -> Touch.STICK
    }

    fun lean(dx: Float, dy: Float) { leanX = dx; leanY = dy }

    /** Steps to move after [passed] milliseconds: to the right and down, or negative for left and up. */
    fun steps(passed: Float): Pair<Int, Int> {
        // Lock to one axis. A diagonal wobble must never move both a line and a letter.
        val x = abs(leanX)
        val y = abs(leanY)
        val start = direction == 0
        val nextHorizontal = when {
            start -> x >= y
            horizontal -> y <= x * SWITCH
            else -> x > y * SWITCH
        }
        val push = if (nextHorizontal) leanX else leanY
        val next = sign(push).toInt()
        val changed = nextHorizontal != horizontal || direction != next
        // Crossing back through centre stops repeat. Re-entry needs a deliberate push.
        if (abs(push) < (if (changed) ENGAGE else REST)) {
            direction = 0
            return 0 to 0
        }
        var count = 0
        if (changed) {
            horizontal = nextHorizontal
            direction = next
            repeating = false
            wait = PAUSE
            count = direction
        } else {
            // Update the repeat interval immediately when pressure changes, without
            // shortening the initial single-step pause or accumulating a burst.
            val interval = 1000f / if (horizontal) rate(push, 4f, 42f) else rate(push, 2f, 13f)
            if (repeating) wait = minOf(wait, interval)
            wait -= passed.coerceIn(0f, 50f)
            while (wait <= 0f) {
                count += direction
                repeating = true
                wait += interval
            }
        }
        return if (horizontal) count to 0 else 0 to count
    }

    /** Steps in a second. A harder push is faster, and gentle pushes stay precise. */
    private fun rate(push: Float, slow: Float, fast: Float) = slow + (fast - slow) * ((abs(push) - REST) / (FULL - REST)).coerceIn(0f, 1f).pow(1.7f)

    companion object {
        /** A finger must land this close to the middle. */
        const val GRIP = 9f
        /** A tap wobbles less than this. */
        const val PUSH = 8f
        /** A finger this far away this soon is glide typing: no push needs to go beyond [FULL]. */
        const val FAR = 58f
        const val RACE = 220L
        const val REST = 5f
        const val FULL = 44f
        const val PAUSE = 230f
        private const val SWITCH = 1.35f
        private const val ENGAGE = 7f

        /** Where the stick is on a letters board, or null on boards without letters. */
        fun place(board: Board, position: String = "centre"): Pair<Float, Float>? {
            val row = board.rows.indexOfFirst { r -> r.any { it.kind == Kind.SHIFT } }
            if (row < 1) return null
            val upper = board.rows[row - 1]
            val target = when (position) {
                "shift" -> Kind.SHIFT
                "delete" -> Kind.DELETE
                else -> null
            }
            board.rows[row].firstOrNull { it.kind == target }?.let { key ->
                return (key.left + key.right) / 2f to key.top
            }
            val middle = (board.rows.flatten().minOf { it.left } + board.rows.flatten().maxOf { it.right }) / 2
            val right = upper.drop(1).minByOrNull { abs(it.left - middle - 0.1f) } ?: return null
            return right.left to right.bottom
        }
    }
}

/** Positive steps select words. Returning to zero remains a cancelled swipe. */
internal class DeleteDrag {
    var steps = 0
        private set
    var dragged = false
        private set
    fun move(leftDp: Float): Boolean {
        val next = when {
            leftDp >= 22f -> 1 + ((leftDp - 22f) / 26f).toInt()
            leftDp <= -12f && !dragged -> -1
            steps < 0 && leftDp <= -7f -> -1
            else -> 0
        }
        if (steps == next) return false
        dragged = true
        steps = next
        return true
    }

    companion object {
        fun suffix(text: String, count: Int): String {
            var i = text.length
            repeat(count) {
                while (i > 0 && text[i-1].isWhitespace()) i--
                while (i > 0 && !text[i-1].isWhitespace()) i--
                if (i == 0) return if (text.length == 2048) "" else text
            }
            return text.substring(i)
        }
    }
}
