package com.onewave.onekey

import android.app.Activity
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.View
import com.onewave.onekey.keyboard.Board
import com.onewave.onekey.keyboard.Key
import com.onewave.onekey.keyboard.KeyChoice
import com.onewave.onekey.keyboard.KeyboardView
import com.onewave.onekey.keyboard.Kind
import com.onewave.onekey.keyboard.Language
import com.onewave.onekey.keyboard.PopupLayer
import kotlin.random.Random

/** Debug builds only: presses every key of every layout, in many sizes, and checks what each one does. */
class KeyTest(private val activity: Activity) : KeyboardView.Listener {
    private val seen = ArrayList<String>()
    private val density = activity.resources.displayMetrics.density
    private val view = KeyboardView(activity, PopupLayer(activity), this)
    private var pressed = 0
    private val wrong = ArrayList<String>()

    override fun onText(text: String) { seen += text }
    override fun onKey(kind: Kind) { seen += kind.name }
    override fun onMoveCursor(steps: Int) { seen += "cursor" }
    override fun onStick(right: Int, down: Int) { if (right != 0 || down != 0) seen += "stick" }
    override fun onStickUndo() { seen.removeAll { it == "stick" } }
    override fun onGlide(path: FloatArray) { seen += "glide" }
    override fun onHold(kind: Kind) { seen += "hold" }
    override fun onDeleteWord(count: Int) { seen += "word" }
    override fun onPress(kind: Kind, held: Boolean) = Unit

    private fun touch(action: Int, vararg points: Triple<Int, Float, Float>) {
        val now = SystemClock.uptimeMillis()
        val ids = Array(points.size) { i -> MotionEvent.PointerProperties().apply { id = points[i].first; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val at = Array(points.size) { i -> MotionEvent.PointerCoords().apply { x = points[i].second; y = points[i].third; pressure = 1f; size = 1f } }
        val e = MotionEvent.obtain(now, now, action, points.size, ids, at, 0, 0, 1f, 1f, 0, 0, 0, 0)
        view.dispatchTouchEvent(e)
        e.recycle()
    }

    private fun wanted(key: Key) = if (key.kind == Kind.TEXT) key.text else key.kind.name

    private fun pressAll(name: String, board: Board, points: List<Pair<Float, Float>>) {
        view.board = board
        for (key in board.rows.flatten()) for ((fx, fy) in points) {
            val (x, y) = key.left + (key.right - key.left) * fx to key.top + (key.bottom - key.top) * fy
            seen.clear()
            touch(MotionEvent.ACTION_DOWN, Triple(0, x, y))
            touch(MotionEvent.ACTION_UP, Triple(0, x, y))
            pressed++
            if (seen != listOf(wanted(key))) wrong += "$name ${wanted(key)} at $fx,$fy gave $seen"
        }
    }

    private fun size(widthDp: Int) {
        view.measure(View.MeasureSpec.makeMeasureSpec((widthDp * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
    }

    /** In short pieces, because Android closes an app that keeps its screen busy for long. */
    fun run() {
        val work = all().iterator()
        fun next() {
            val until = SystemClock.uptimeMillis() + 700
            while (SystemClock.uptimeMillis() < until) if (work.hasNext()) work.next() else return
            activity.window.decorView.postDelayed(::next, 20)
        }
        next()
    }

    private fun all() = sequence {
        val start = SystemClock.uptimeMillis()
        view.preview = false
        view.stickOn = true
        val corners = listOf(0.5f to 0.5f, 0.06f to 0.06f, 0.94f to 0.06f, 0.06f to 0.94f, 0.94f to 0.94f)
        val few = KeyChoice(emoji = false, comma = false, period = false, symbols = false)
        val boards = Language.all.flatMap { l -> listOf("${l.code}" to l.board(false), "${l.code}+numbers" to l.board(true), "${l.code} plain" to l.board(true, few)) } +
            listOf("symbols" to Board.symbols(), "more symbols" to Board.moreSymbols(), "number pad" to Board.numbers())
        for (width in listOf(240, 320, 363, 380, 388, 412, 600, 840)) for (height in listOf(0.8f, 1f, 1.4f)) {
            view.scale = height
            for ((name, board) in boards) { view.board = board; size(width); pressAll("$name $width", board, if (height == 1f) corners else corners.take(1)); yield(Unit) }
        }
        view.scale = 1f

        // Two thumbs: the second key goes down before the first is up. Order must hold.
        val board = Language.all.first().board(false)
        view.board = board
        size(363)
        val letters = board.rows.flatten().filter { it.kind == Kind.TEXT }
        for (a in letters) for (b in letters) {
            if (a === b) continue
            seen.clear()
            val (one, two) = Triple(0, a.centreX, a.centreY) to Triple(1, b.centreX, b.centreY)
            touch(MotionEvent.ACTION_DOWN, one)
            touch(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), one, two)
            touch(MotionEvent.ACTION_POINTER_UP, one, two)
            touch(MotionEvent.ACTION_UP, two)
            pressed += 2
            yield(Unit)
            if (seen != listOf(a.text, b.text)) wrong += "fast ${a.text}${b.text} gave $seen"
        }

        // Around the cursor stick: wobbly taps still type, quick slides still glide, and pushes only move the cursor.
        val (sx, sy) = com.onewave.onekey.keyboard.Stick.place(board)!!
        val shake = Random(11)
        fun near(reach: Float) = (shake.nextFloat() - 0.5f) * 2 * reach * density
        repeat(600) { i ->
            val (x, y) = sx + near(6f) to sy + near(6f)
            seen.clear()
            touch(MotionEvent.ACTION_DOWN, Triple(0, x, y))
            if (i % 6 == 0) SystemClock.sleep(90)
            touch(MotionEvent.ACTION_MOVE, Triple(0, x + near(5f), y + near(5f)))
            touch(MotionEvent.ACTION_UP, Triple(0, x, y))
            pressed++
            if (seen != listOf(view.board.keyAt(x, y)!!.text)) wrong += "tap by the stick gave $seen"
            yield(Unit)
        }
        for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to -1, 1 to -1, -1 to 1)) repeat(12) {
            seen.clear()
            touch(MotionEvent.ACTION_DOWN, Triple(0, sx, sy))
            for (step in 1..12) touch(MotionEvent.ACTION_MOVE, Triple(0, sx + dx * step * 9 * density, sy + dy * step * 6 * density))
            touch(MotionEvent.ACTION_UP, Triple(0, sx + dx * 108 * density, sy + dy * 72 * density))
            pressed++
            if (seen != listOf("glide")) wrong += "glide $dx,$dy from the stick gave $seen"
            seen.clear()
            touch(MotionEvent.ACTION_DOWN, Triple(0, sx, sy))
            if (it % 2 == 0) SystemClock.sleep(85)
            touch(MotionEvent.ACTION_MOVE, Triple(0, sx + dx * 12 * density, sy + dy * 12 * density))
            touch(MotionEvent.ACTION_UP, Triple(0, sx + dx * 12 * density, sy + dy * 12 * density))
            pressed++
            if (seen != listOf("stick")) wrong += "push $dx,$dy gave $seen"
            yield(Unit)
        }

        // Nonsense input: random fingers, lifts that never came, cancels. Then every key must still work.
        val random = Random(7)
        repeat(40_000) {
            val points = Array(1 + random.nextInt(4)) { Triple(it, (random.nextFloat() * 1.4f - 0.2f) * view.width, (random.nextFloat() * 1.4f - 0.2f) * view.height) }
            val index = random.nextInt(points.size) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
            touch(when (random.nextInt(7)) { 0 -> 0; 1 -> 1; 2, 3 -> 2; 4 -> 3; 5 -> 5 or index; else -> 6 or index }, *points)
        }
        touch(MotionEvent.ACTION_CANCEL, Triple(0, 0f, 0f))
        yield(Unit)
        repeat(3) { pressAll("after chaos", board, corners) }
        wrong.take(15).forEach { Log.i(TAG, "WRONG $it") }
        Log.i(TAG, "DONE pressed=$pressed wrong=${wrong.size} layouts=${boards.size} ms=${SystemClock.uptimeMillis() - start}")
    }

    private companion object { const val TAG = "KEYTEST" }
}
