package com.onewave.onekey.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Draws every key on one canvas and handles all fingers itself. One view with
 * no child views keeps each key press to a single cheap redraw.
 */
@SuppressLint("ViewConstructor")
class KeyboardView(context: Context, private val popup: PopupLayer, private val listener: Listener) : View(context) {
    interface Listener {
        fun onText(text: String)
        fun onKey(kind: Kind)
        fun onMoveCursor(steps: Int)
        fun onGlide(path: FloatArray)
        /** Space or Enter was held down. */
        fun onHold(kind: Kind)
        fun onDeleteWord()
        fun onPress(kind: Kind, held: Boolean)
    }

    private class Finger(var key: Key, val x: Float, val y: Float) {
        val path = ArrayList<Float>(128)
        val since = SystemClock.uptimeMillis()
        var gliding = false
        var done = false
        var cursorX = x
        var movingCursor = false
        /** A hold menu is open and follows this finger. */
        var choosing = false
    }

    var theme = KeyboardTheme.RoyalDark
        set(value) { field = value; edges.clear(); invalidate() }
    var board: Board = Language.all.first().board(false)
        set(value) { field = value; cancelFingers(); placeKeys(); requestLayout(); invalidate(); reader?.invalidateRoot() }
    /** How a key looks with Shift, which depends on the language. */
    var upper: (String) -> String = String::uppercase
    var shifted = false
        set(value) { field = value; invalidate() }
    var capsLock = false
        set(value) { field = value; invalidate() }
    /** A word such as Search, or empty for the new-line arrow. */
    var enterLabel = ""
        set(value) { field = value; invalidate() }
    var spaceLabel = ""
        set(value) { field = value; invalidate() }
    var glideEnabled = true
    var preview = true
    var showTrail = true
    var swipeDelete = true
    var swipeCursor = true
    var flick = false
    /** Languages that need accents offer them before the mark in the corner. */
    var accentsFirst = false
    var borders = true
        set(value) { field = value; invalidate() }
    var splitOnWide = true
    var holdDelay = 300L
    /** Height chosen by the user, where 1 is normal. */
    var scale = 1f
        set(value) { if (field != value) { field = value; placeKeys(); requestLayout() } }
    var accents: Map<Char, String> = emptyMap()

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Fonts.regular(context)
    }
    private val trail = Path()
    private val icon = Path()
    private val fingers = HashMap<Int, Finger>()
    private val timer = Handler(Looper.getMainLooper())

    private val rowHeight: Float
        get() {
            val config = resources.configuration
            // Never fill more than about half of a short or landscape screen.
            val limit = config.screenHeightDp * (if (config.screenHeightDp < 480) 0.5f else 0.36f)
            return minOf(54f, limit / board.rows.size) * scale * density
        }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val height = rowHeight * board.rows.size + 6 * density
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), height.toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) = placeKeys()

    private fun placeKeys() {
        if (width == 0) return
        edges.clear()
        val side = 3 * density
        val usable = width - 2 * side
        // Split on unfolded phones and tablets so both thumbs can reach.
        val gap = if (splitOnWide && usable / density >= 600) usable * 0.2f else 0f
        board.place(side, 2 * density, usable, rowHeight, gap)
        if (Build.VERSION.SDK_INT >= 29) {
            // Swiping from Delete or Shift at the edge is for the keyboard. Without this, Android
            // reads it as Back and closes the keyboard. Android allows 200 dp on each side.
            val top = (height - 200 * density).toInt().coerceAtLeast(0)
            val strip = (40 * density).toInt()
            systemGestureExclusionRects = listOf(android.graphics.Rect(0, top, strip, height), android.graphics.Rect(width - strip, top, width, height))
        }
    }

    override fun onDraw(canvas: Canvas) {
        for (row in board.rows) for (key in row) drawKey(canvas, key)
        if (!trail.isEmpty && showTrail) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5 * density
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = theme.accent
            canvas.drawPath(trail, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawKey(canvas: Canvas, key: Key) {
        val inset = 2.6f * density
        val (l, t) = key.left + inset to key.top + inset * 1.3f
        val (r, b) = key.right - inset to key.bottom - inset * 1.3f
        val pressed = fingers.values.any { it.key === key && !it.gliding && !it.done }
        val special = key.kind != Kind.TEXT && key.kind != Kind.SPACE
        val radius = if (special) (b - t) / 2 else 11 * density
        paint.color = when {
            pressed -> theme.pressedKey
            key.kind == Kind.ENTER -> theme.fill
            special -> theme.specialKey
            else -> theme.key
        }
        if (borders || pressed || special) canvas.drawRoundRect(l, t, r, b, radius, radius, paint)
        // One shader per row lights the top of each outline and fades below it.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = density * 0.9f
        paint.shader = edgeShader(t, b)
        if (borders) canvas.drawRoundRect(l, t, r, b, radius, radius, paint)
        paint.shader = null
        paint.style = Paint.Style.FILL

        val x = key.centreX
        label.color = if (key.kind == Kind.ENTER && !pressed) theme.onFill else theme.text
        when (key.kind) {
            Kind.TEXT -> {
                // Letters sit a little lower and smaller where there is a corner mark, so the two never touch.
                val marked = key.hint.isNotEmpty()
                val narrow = r - l < 36 * density
                write(canvas, shown(key), if (marked && narrow) x - density else x, key.centreY + if (marked) 3 * density else 0f, if (marked && narrow) 21f else 23f, r - l)
                if (key.hint.isNotEmpty()) {
                    label.color = theme.hint
                    write(canvas, key.hint, r - 6.5f * density, t + 8 * density, 10f, r - l)
                }
            }
            Kind.SPACE -> { label.color = theme.hint; write(canvas, spaceLabel, x, key.centreY, 13f, r - l) }
            Kind.ENTER -> if (enterLabel.isEmpty()) drawIcon(canvas, key) else write(canvas, enterLabel, x, key.centreY, 14f, r - l)
            Kind.SYMBOLS -> write(canvas, "123", x, key.centreY, 15f, r - l)
            Kind.MORE_SYMBOLS -> write(canvas, "#+=", x, key.centreY, 15f, r - l)
            Kind.LETTERS -> write(canvas, "abc", x, key.centreY, 15f, r - l)
            Kind.SHIFT, Kind.DELETE, Kind.EMOJI -> drawIcon(canvas, key)
        }
    }

    private val edges = HashMap<Float, LinearGradient>()

    private fun edgeShader(top: Float, bottom: Float) = edges.getOrPut(top) {
        LinearGradient(0f, top, 0f, bottom, theme.edge, Colours.withAlpha(theme.edge, Colours.alpha(theme.edge) / 6), Shader.TileMode.CLAMP)
    }

    private fun write(canvas: Canvas, text: String, x: Float, y: Float, sp: Float, room: Float) {
        if (text.isEmpty()) return
        label.textSize = sp * density * resources.configuration.fontScale.coerceIn(0.85f, 1.3f)
        val width = label.measureText(text)
        if (width > room * 0.9f) label.textSize *= room * 0.9f / width
        canvas.drawText(text, x, y - (label.ascent() + label.descent()) / 2, label)
    }

    private fun drawIcon(canvas: Canvas, key: Key) {
        val s = 9.5f * density
        val (x, y) = key.centreX to key.centreY
        icon.reset()
        paint.color = if (key.kind == Kind.ENTER) label.color else theme.text
        paint.strokeWidth = 1.8f * density
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeCap = Paint.Cap.ROUND
        paint.style = Paint.Style.STROKE
        when (key.kind) {
            Kind.SHIFT -> {
                icon.moveTo(x, y - s); icon.lineTo(x + s, y + s * 0.1f); icon.lineTo(x + s * 0.45f, y + s * 0.1f)
                icon.lineTo(x + s * 0.45f, y + s * 0.75f); icon.lineTo(x - s * 0.45f, y + s * 0.75f)
                icon.lineTo(x - s * 0.45f, y + s * 0.1f); icon.lineTo(x - s, y + s * 0.1f); icon.close()
                if (shifted || capsLock) paint.style = Paint.Style.FILL_AND_STROKE
                if (capsLock) { icon.moveTo(x - s * 0.45f, y + s * 1.15f); icon.lineTo(x + s * 0.45f, y + s * 1.15f) }
            }
            Kind.DELETE -> {
                icon.moveTo(x - s * 1.2f, y); icon.lineTo(x - s * 0.5f, y - s * 0.75f); icon.lineTo(x + s * 1.1f, y - s * 0.75f)
                icon.lineTo(x + s * 1.1f, y + s * 0.75f); icon.lineTo(x - s * 0.5f, y + s * 0.75f); icon.close()
                icon.moveTo(x, y - s * 0.3f); icon.lineTo(x + s * 0.6f, y + s * 0.3f)
                icon.moveTo(x + s * 0.6f, y - s * 0.3f); icon.lineTo(x, y + s * 0.3f)
            }
            Kind.ENTER -> {
                icon.moveTo(x + s, y - s * 0.7f); icon.lineTo(x + s, y + s * 0.2f); icon.lineTo(x - s, y + s * 0.2f)
                icon.moveTo(x - s * 0.4f, y - s * 0.4f); icon.lineTo(x - s, y + s * 0.2f); icon.lineTo(x - s * 0.4f, y + s * 0.8f)
            }
            else -> {
                icon.addCircle(x, y, s, Path.Direction.CW)
                icon.moveTo(x - s * 0.35f, y - s * 0.3f); icon.lineTo(x - s * 0.35f, y - s * 0.2f)
                icon.moveTo(x + s * 0.35f, y - s * 0.3f); icon.lineTo(x + s * 0.35f, y - s * 0.2f)
                icon.addArc(x - s * 0.55f, y - s * 0.5f, x + s * 0.55f, y + s * 0.6f, 25f, 130f)
            }
        }
        canvas.drawPath(icon, paint)
        paint.style = Paint.Style.FILL
    }

    // Touch -----------------------------------------------------------------

    // Typed as nullable because the board above is set before this line runs.
    private val reader: KeyReader? = KeyReader(this) { key ->
        listener.onPress(key.kind, held = false)
        if (key.kind == Kind.TEXT) listener.onText(key.text) else listener.onKey(key.kind)
    }.also { androidx.core.view.ViewCompat.setAccessibilityDelegate(this, it) }

    override fun dispatchHoverEvent(event: MotionEvent) = reader?.dispatchHoverEvent(event) == true || super.dispatchHoverEvent(event)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                // A second thumb landing types the first key, so fast typing keeps its order.
                fingers.values.filter { !it.gliding }.forEach(::finish)
                press(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> for (p in 0 until e.pointerCount) {
                val finger = fingers[e.getPointerId(p)] ?: continue
                for (h in 0 until e.historySize) move(finger, e.getHistoricalX(p, h), e.getHistoricalY(p, h))
                move(finger, e.getX(p), e.getY(p))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                fingers.remove(e.getPointerId(i))?.let(::finish)
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> cancelFingers()
        }
        return true
    }

    private fun press(id: Int, x: Float, y: Float) {
        val key = board.keyAt(x, y) ?: return
        val finger = Finger(key, x, y)
        finger.path += x
        finger.path += y
        fingers[id] = finger
        listener.onPress(key.kind, held = false)
        timer.removeCallbacksAndMessages(null)
        if (preview && key.kind == Kind.TEXT) popup.show(place(key), listOf(shown(key)))
        when {
            key.kind == Kind.DELETE -> {
                // Delete acts at once and then repeats, getting faster.
                finger.done = true
                listener.onKey(Kind.DELETE)
                repeatDelete(id, finger, 0)
            }
            key.kind == Kind.SPACE || key.kind == Kind.ENTER -> timer.postDelayed({
                if (!finger.done && !finger.movingCursor) {
                    finger.done = true
                    listener.onPress(key.kind, held = true)
                    listener.onHold(key.kind)
                }
            }, holdDelay + 150)
            key.kind == Kind.TEXT -> {
                val choices = choices(key)
                if (choices.isNotEmpty()) timer.postDelayed({
                    if (!finger.done && !finger.gliding) {
                        finger.choosing = true
                        listener.onPress(key.kind, held = true)
                        popup.show(place(key), choices)
                    }
                }, holdDelay)
            }
        }
        invalidate()
    }

    internal fun shown(key: Key) = if (shifted || capsLock) upper(key.text) else key.text

    private fun choices(key: Key): List<String> {
        val extra = MARKS[key.text] ?: accents[key.text.singleOrNull()]
        val letters = extra.orEmpty().map { if (shifted || capsLock) upper(it.toString()) else it.toString() }
        return if (key.hint.isEmpty()) letters else if (accentsFirst) letters + key.hint else listOf(key.hint) + letters
    }

    /** How far this view is from the popup layer, which covers the whole keyboard. */
    private fun offset(): Pair<Float, Float> {
        val (mine, theirs) = IntArray(2) to IntArray(2)
        getLocationInWindow(mine)
        popup.getLocationInWindow(theirs)
        return (mine[0] - theirs[0]).toFloat() to (mine[1] - theirs[1]).toFloat()
    }

    private fun place(key: Key) = offset().let { (dx, dy) -> RectF(key.left + dx, key.top + dy, key.right + dx, key.bottom + dy) }

    private fun repeatDelete(id: Int, finger: Finger, count: Int) {
        timer.postDelayed({
            if (fingers[id] === finger) {
                listener.onKey(Kind.DELETE)
                repeatDelete(id, finger, count + 1)
            }
        }, if (count == 0) 380L else maxOf(28L, 75L - count * 3))
    }

    private fun move(finger: Finger, x: Float, y: Float) {
        if (finger.choosing) {
            // Follow only once the finger really moves, so a still hold keeps the first choice.
            if (abs(x - finger.x) > 8 * density) popup.select(x + offset().first)
            return
        }
        if (finger.key.kind == Kind.DELETE) {
            if (!swipeDelete) return
            // Slide left from Delete to remove whole words.
            if (finger.cursorX - x > 26 * density) {
                timer.removeCallbacksAndMessages(null)
                finger.cursorX = x
                listener.onPress(Kind.DELETE, held = false)
                listener.onDeleteWord()
            } else if (x > finger.cursorX) {
                finger.cursorX = x
            }
            return
        }
        if (finger.key.kind == Kind.SPACE) {
            if (!swipeCursor) return
            val step = 9 * density
            if (!finger.movingCursor && abs(x - finger.x) > 18 * density) {
                finger.movingCursor = true
                timer.removeCallbacksAndMessages(null)
                finger.done = true
                finger.cursorX = x
            }
            if (finger.movingCursor) {
                val steps = ((x - finger.cursorX) / step).toInt()
                if (steps != 0) {
                    listener.onMoveCursor(steps)
                    finger.cursorX += steps * step
                }
            }
            return
        }
        if (finger.done || finger.key.kind != Kind.TEXT) return
        val n = finger.path.size
        if (hypot(x - finger.path[n - 2], y - finger.path[n - 1]) < 2 * density) return
        finger.path += x
        finger.path += y
        if (!finger.gliding) {
            val letter = finger.key.text.singleOrNull()?.isWordPart() == true
            val far = hypot(x - finger.x, y - finger.y) > board.keyWidth * 0.9f
            if (glideEnabled && letter && far && fingers.size == 1 && board.keyAt(x, y) !== finger.key) {
                finger.gliding = true
                popup.hide()
                timer.removeCallbacksAndMessages(null)
                trail.reset()
                trail.moveTo(finger.path[0], finger.path[1])
                for (p in 2 until finger.path.size step 2) trail.lineTo(finger.path[p], finger.path[p + 1])
                invalidate()
            }
        } else {
            trail.lineTo(x, y)
            invalidate()
        }
    }

    /** A short, quick pull straight down. */
    private fun flicked(finger: Finger): Boolean {
        val (x, y) = finger.path[finger.path.size - 2] to finger.path.last()
        return y - finger.y in rowHeight * 0.4f..rowHeight * 1.6f && abs(x - finger.x) < board.keyWidth * 0.5f && SystemClock.uptimeMillis() - finger.since < 260
    }

    private fun finish(finger: Finger) {
        timer.removeCallbacksAndMessages(null)
        val picked = if (finger.choosing && !finger.done) popup.choice() else null
        popup.hide()
        if (finger.choosing) {
            finger.done = true
            picked?.let(listener::onText)
            return
        }
        if (flick && !finger.done && finger.key.hint.isNotEmpty() && flicked(finger)) {
            finger.done = true
            trail.reset()
            listener.onText(finger.key.hint)
            return
        }
        if (finger.gliding) {
            trail.reset()
            listener.onGlide(finger.path.toFloatArray())
        } else if (!finger.done) {
            finger.done = true
            if (finger.key.kind == Kind.TEXT) listener.onText(finger.key.text) else listener.onKey(finger.key.kind)
        }
    }

    private fun cancelFingers() {
        timer.removeCallbacksAndMessages(null)
        fingers.clear()
        popup.hide()
        trail.reset()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        cancelFingers()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val ENDS = "?!'-:;/@"
        val MARKS = mapOf(
            "।" to ENDS, "۔" to "؟!'-:؛/@", "،" to "؟!؛\"()", "。" to "？！…：；·~@", "，" to "、！？“”（）《》", "、" to "！？「」（）・『』",
            "." to "?!'-:;/@", "," to "!?'\"()", "-" to "_~", "$" to "€£₹¥", "₹" to "$€£¥", "?" to "¿", "!" to "¡",
            "'" to "‘’`", "\"" to "“”„«»", "0" to "°", "1" to "½¼¹", "2" to "²", "3" to "³¾", "%" to "‰", "=" to "≠≈",
        )
    }
}
