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
    private var waitX = 0f
    private var waitY = 0f
    private var signX = 0
    private var signY = 0

    fun reset() { leanX = 0f; leanY = 0f; waitX = 0f; waitY = 0f; signX = 0; signY = 0 }

    /** What a finger that landed on the stick means, [dx] and [dy] from where it landed. */
    fun decide(dx: Float, dy: Float, time: Long): Touch = when {
        hypot(dx, dy) < PUSH -> Touch.UNDECIDED
        time < RACE && hypot(dx, dy) > FAR -> Touch.GLIDE
        else -> Touch.STICK
    }

    fun lean(dx: Float, dy: Float) { leanX = dx; leanY = dy }

    /** Steps to move after [passed] milliseconds: to the right and down, or negative for left and up. */
    fun steps(passed: Float): Pair<Int, Int> {
        // A mostly level push stays on its line, and a mostly upright one keeps its column.
        val x = if (abs(leanX) * LEVEL < abs(leanY)) 0f else leanX
        val y = if (abs(leanY) * LEVEL < abs(leanX)) 0f else leanY
        val nowX = if (abs(x) < REST) 0 else sign(x).toInt()
        val nowY = if (abs(y) < REST) 0 else sign(y).toInt()
        var right = 0
        var down = 0
        // The first step comes at once. A short pause follows, so one nudge is exactly one step.
        if (nowX != signX) { signX = nowX; right = nowX; waitX = PAUSE }
        else if (nowX != 0) { waitX -= passed; while (waitX <= 0) { right += nowX; waitX += 1000 / rate(x, 6f, 42f) } }
        if (nowY != signY) { signY = nowY; down = nowY; waitY = PAUSE }
        else if (nowY != 0) { waitY -= passed; while (waitY <= 0) { down += nowY; waitY += 1000 / rate(y, 3f, 15f) } }
        return right to down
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
        private const val LEVEL = 1.8f

        /** Where the stick is on a letters board, or null on boards without letters. */
        fun place(board: Board): Pair<Float, Float>? {
            val row = board.rows.indexOfFirst { r -> r.any { it.kind == Kind.SHIFT } }
            if (row < 1) return null
            val upper = board.rows[row - 1]
            val middle = (board.rows.flatten().minOf { it.left } + board.rows.flatten().maxOf { it.right }) / 2
            val right = upper.drop(1).minByOrNull { abs(it.left - middle - 0.1f) } ?: return null
            return right.left to right.bottom
        }
    }
}
