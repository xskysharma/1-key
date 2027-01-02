package com.onewave.onekey.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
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
        /** The cursor stick was pushed: steps to the right and lines down. */
        fun onStick(right: Int, down: Int)
        /** Take back what [onStick] did since the stick was taken. */
        fun onStickUndo()
        fun onGlide(path: FloatArray)
        /** Space or Enter was held down. */
        fun onHold(kind: Kind)
        fun onDeleteWord(count: Int)
        fun onPress(kind: Kind, held: Boolean)
    }

    private class Finger(var key: Key, val x: Float, val y: Float) {
        val path = ArrayList<Float>(8)
        val since = SystemClock.uptimeMillis()
        var gliding = false
        var travelled = 0f
        var lastSampleX = x
        var lastSampleY = y
        var done = false
        var deletion: DeleteDrag? = null
        var cursorX = x
        var movingCursor = false
        /** A hold menu is open and follows this finger. */
        var choosing = false
        /** It landed on the cursor stick, and may still turn out to be a tap. */
        var onStick = false
        var centred = false
        var pushing = false
    }

    var theme = KeyboardTheme.RoyalDark
        set(value) { if (field == value) return; field = value; edges.clear(); material.clear(); depressedMaterial.clear(); surfaceDirty = true; invalidate() }
    var board: Board = Language.all.first().board(false)
        set(value) { field = value; cancelFingers(); placeKeys(); requestLayout(); invalidate(); reader?.invalidateRoot() }
    /** How a key looks with Shift, which depends on the language. */
    var upper: (String) -> String = String::uppercase
        set(value) { field = value; surfaceDirty = true; invalidate() }
    var shifted = false
        set(value) { if (field != value) { field = value; surfaceDirty = true; invalidate() } }
    var capsLock = false
        set(value) { if (field != value) { field = value; surfaceDirty = true; invalidate() } }
    /** A word such as Search, or empty for the new-line arrow. */
    var enterLabel = ""
        set(value) { if (field != value) { field = value; surfaceDirty = true; invalidate() } }
    var spaceLabel = ""
        set(value) { if (field != value) { field = value; surfaceDirty = true; invalidate() } }
    var useBundledFont = false
        set(value) {
            if (field == value) return
            field = value
            label.typeface = if (value) Fonts.regular(context) else android.graphics.Typeface.DEFAULT
            metrics.clear()
            surfaceDirty = true
            invalidate()
        }
    var letterScale = 1f
        set(value) { if (field != value) { field = value; surfaceDirty = true; invalidate() } }
    var animateKeys = true
        set(value) { field = value; popup.motion = value }
    var glideEnabled = true
    var preview = true
    var showTrail = true
    var swipeDelete = true
        set(value) { if (field != value) { field = value; placeKeys() } }
    var swipeCursor = true
    var flick = false
    var stickPosition = "centre"
        set(value) { field = value; stickAt = Stick.place(board, value); invalidate() }
    var stickOn = false
        set(value) { field = value; invalidate() }
    /** Languages that need accents offer them before the mark in the corner. */
    var accentsFirst = false
    var borders = true
        set(value) { if (field != value) { field = value; surfaceDirty = true; invalidate() } }
    var splitOnWide = true
        set(value) { if (field != value) { field = value; placeKeys(); invalidate() } }
    var holdDelay = 300L
    /** Height chosen by the user, where 1 is normal. */
    var scale = 1f
        set(value) { if (field != value) { field = value; placeKeys(); requestLayout() } }
    var accents: Map<Char, String> = emptyMap()
    internal var touchProfile: TouchProfile? = null
    internal var touchLayout = ""
    internal var adaptiveTouch = false

    /** Where the last letter was tapped, or NaN when it did not come from a tap. */
    var tapX = Float.NaN
        private set
    var tapY = Float.NaN
        private set

    private var surfaceDirty = true
    private var surface: Bitmap? = null
    private var surfaceFont = 0f
    private val surfacePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val density = resources.displayMetrics.density
    private val grain by lazy { Satin() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT
    }
    /** The swipe so far, as lines from point to point. A path would leave a picture of every frame in memory. */
    private val trailPath = Path()
    private var trailSize = 0
    private var trailX = 0f
    private var trailY = 0f
    private val icon = Path()
    private val fingers = HashMap<Int, Finger>()
    private var active: Finger? = null
    private var pitch = 0f
    private var released: Key? = null
    private var releasedAt = 0L
    private val timer = Handler(Looper.getMainLooper())
    private val stick = Stick()
    private var stickAt: Pair<Float, Float>? = null
    private var stickTime = 0L
    private val stickFrame = object : Runnable {
        override fun run() {
            if (fingers.values.none { it.pushing }) return
            val now = SystemClock.uptimeMillis()
            pushStick((now - stickTime).coerceAtMost(50).toFloat())
            stickTime = now
            postOnAnimation(this)
        }
    }

    private val rowHeight: Float
        get() {
            val config = resources.configuration
            // Never fill more than about half of a short or landscape screen.
            val limit = KeyGrid.heightBudget(config.screenHeightDp, board.rows.size)
            return minOf(pitch * scale, limit * density / board.rows.size)
        }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val next = KeyGrid.pitch(MeasureSpec.getSize(widthSpec).toFloat(), density, board.rows.size == 4)
        if (next != pitch) { pitch = next; placeKeys() }
        val height = rowHeight * board.rows.size + 6 * density
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), height.toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) = placeKeys()

    private fun placeKeys() {
        if (width == 0) return
        surfaceDirty = true
        edges.clear()
        material.clear()
        depressedMaterial.clear()
        val side = KeyGrid.margin(width.toFloat(), density, board.rows.size == 4)
        val usable = width - 2 * side
        // Split on unfolded phones and tablets so both thumbs can reach.
        val gap = if (splitOnWide && usable / density >= 600) usable * 0.2f else 0f
        board.place(side, 2 * density, usable, rowHeight, gap)
        stickAt = Stick.place(board, stickPosition)
        if (Build.VERSION.SDK_INT >= 29) {
            // Preserve system Back everywhere except the actual Delete key, where a deliberate
            // swipe deletes words. No broad edge exclusions or interference with the nav gesture.
            systemGestureExclusionRects = if (swipeDelete) board.rows.flatten()
                .filter { it.kind == Kind.DELETE && (it.left < 32 * density || width - it.right < 32 * density) }
                .map { android.graphics.Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
            else emptyList()
        }
    }

    override fun onDraw(canvas: Canvas) {
        fontFactor = density * resources.configuration.fontScale.coerceIn(0.85f, 1.3f)
        // Cache only opaque satin keys, so compositing never doubles glass translucency.
        // A tap or glide then redraws the changed key(s), cursor and trace, not the entire deck.
        val opaque = theme.satin && borders && Colours.alpha(theme.key) == 255 &&
            Colours.alpha(theme.specialKey) == 255 && Colours.alpha(theme.pressedKey) == 255
        val cached = if (opaque && width > 0 && height > 0 && width.toLong() * height <= 4_000_000) {
            var bitmap = surface
            if (bitmap == null || bitmap.width != width || bitmap.height != height) {
                bitmap = runCatching { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { density = Bitmap.DENSITY_NONE } }.getOrNull()
                surface = bitmap
                surfaceDirty = true
            }
            if (bitmap != null && (surfaceDirty || surfaceFont != fontFactor)) {
                bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
                val base = Canvas(bitmap)
                for (row in board.rows) for (key in row) drawKey(base, key, interactive = false)
                surfaceDirty = false
                surfaceFont = fontFactor
            }
            bitmap
        } else { surface = null; null }
        if (cached != null) {
            canvas.drawBitmap(cached, 0f, 0f, surfacePaint)
            val down = active?.takeIf { !it.gliding && (!it.done || it.key.kind == Kind.DELETE) }?.key
            val fading = released
            if (fading != null && fading !== down) drawKey(canvas, fading)
            if (down != null) drawKey(canvas, down)
        } else for (row in board.rows) for (key in row) drawKey(canvas, key)
        if (stickOn) stickAt?.let { (x, y) -> drawStick(canvas, x, y) }
        if (trailSize > 0 && showTrail) {
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = 9 * density
            paint.color = Colours.withAlpha(theme.accent, 45)
            canvas.drawPath(trailPath, paint)
            paint.strokeWidth = 3.5f * density
            paint.color = theme.accent
            canvas.drawPath(trailPath, paint)
            canvas.drawCircle(trailX, trailY, 1.75f * density, paint.apply { style = Paint.Style.FILL })
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawStick(canvas: Canvas, x: Float, y: Float) {
        val held = fingers.values.any { it.pushing }
        val lean = kotlin.math.hypot(stick.leanX, stick.leanY).coerceAtLeast(1f)
        val far = if (held) minOf(lean, 7f) / lean * density else 0f
        val cx = x + stick.leanX * far
        val cy = y + stick.leanY * far
        if (held) {
            paint.color = Colours.withAlpha(theme.accent, 70)
            canvas.drawCircle(x, y, 20 * density, paint)
        }
        paint.color = theme.solid
        canvas.drawCircle(cx, cy, (if (held) 9.5f else 6.2f) * density, paint)
        paint.color = theme.accent
        canvas.drawCircle(cx, cy, (if (held) 8f else 4.8f) * density, paint)
    }

    private fun drawKey(canvas: Canvas, key: Key, interactive: Boolean = true) {
        val inset = minOf(KeyGrid.inset(board.keyWidth), 3f * density)
        // Rows need more air than columns. The gaps are only drawn: a tap in one still finds its key.
        val rowGap = KeyGrid.vertical(board.rowHeight, board.rows.size == 4)
        val l = key.left + inset
        val t = key.top + rowGap
        val r = key.right - inset
        val b = if (key.bottom == board.rows.last().first().bottom) key.bottom - rowGap * (if (board.rows.size == 4) 0.76f else 0.2f) else key.bottom - rowGap
        val pressed = interactive && (active?.let { it.key === key && !it.gliding && (!it.done || key.kind == Kind.DELETE) } == true)
        val special = when (key.kind) {
            Kind.EMOJI, Kind.SPACE -> false
            Kind.TEXT -> key.top == board.rows.last().first().top && board.rows.last().any { it.kind == Kind.SPACE }
            else -> true
        }
        val capsule = key.kind == Kind.ENTER || key.kind == Kind.SYMBOLS || key.kind == Kind.LETTERS
        val radius = if (theme.satin) minOf(if (capsule || key.kind == Kind.SPACE) 12f * density else 9f * density, (b - t) * 0.28f, (r - l) * 0.26f) else if (capsule) (b - t) / 2 else minOf(8.5f * density, board.keyWidth * 0.21f)
        paint.color = when {
            pressed -> theme.pressedKey
            key.kind == Kind.ENTER -> theme.specialKey
            special -> theme.specialKey
            else -> theme.key
        }
        if (borders || pressed || special) {
            val colour = paint.color
            if (!pressed) {
                paint.color = Colours.withAlpha(0xFF000000.toInt(), if (theme.dark) 62 else 22)
                canvas.drawRoundRect(l, t + density, r, b + density, radius, radius, paint)
                paint.color = colour
            }
            canvas.drawRoundRect(l, t, r, b, radius, radius, paint)
            // Cached, restrained keycap highlight. The optional fine grain is one repeated tile.
            paint.shader = (if (pressed) depressedMaterial else material).getOrPut(t) {
                LinearGradient(0f, t, 0f, b, if (pressed) 0x02000000 else 0x0AFFFFFF,
                    if (pressed) 0x0D000000 else 0x08000000, Shader.TileMode.CLAMP)
            }
            paint.color = -1
            canvas.drawRoundRect(l, t, r, b, radius, radius, paint)
            paint.shader = null
            if (theme.satin && !pressed) grain.draw(canvas, l, t, r, b, radius)
        }
        if (interactive && key === released && !pressed) {
            val left = 1f - (SystemClock.uptimeMillis() - releasedAt) / 70f
            if (left > 0f) {
                paint.color = Colours.withAlpha(theme.pressedKey, (200 * left * left).toInt())
                canvas.drawRoundRect(l, t, r, b, radius, radius, paint)
                postInvalidateOnAnimation()
            } else released = null
        }
        // One shader per row lights the top of each outline and fades below it.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = density * 0.5f
        paint.shader = edgeShader(t, b)
        if (borders) canvas.drawRoundRect(l, t, r, b, radius, radius, paint)
        paint.shader = null
        paint.style = Paint.Style.FILL

        val x = key.centreX
        label.color = if (!pressed && (key.kind == Kind.ENTER || key.kind == Kind.SHIFT && (shifted || capsLock))) theme.accent else theme.text
        when (key.kind) {
            Kind.TEXT -> {
                // Letters sit a little lower and smaller where there is a corner mark, so the two never touch.
                val marked = key.hint.isNotEmpty()
                val narrow = r - l < 30 * density
                write(canvas, face(key), if (marked && narrow) x - density else x, key.centreY + if (marked) 3 * density else 0f, minOf((if (marked && narrow) 23f else 27f) * letterScale, board.rowHeight * 0.62f / density, board.keyWidth * 0.83f / density), r - l)
                if (key.hint.isNotEmpty()) {
                    label.color = theme.hint
                    write(canvas, key.hint, r - 6.5f * density, t + 8 * density, 10f, r - l)
                }
            }
            Kind.SPACE -> if (r - l > 65 * density) write(canvas, spaceLabel, x, key.centreY, 12f, r - l)
            Kind.NUMPAD -> {
                val dy = board.rowHeight * 0.14f
                write(canvas, "1 2", x, key.centreY - dy, 11.5f, r - l)
                write(canvas, "3 4", x, key.centreY + dy, 11.5f, r - l)
            }
            Kind.ENTER -> drawIcon(canvas, key)
            Kind.SYMBOLS -> write(canvas, "?123", x, key.centreY, 15f, r - l)
            Kind.MORE_SYMBOLS -> write(canvas, "=\\<", x, key.centreY, 15f, r - l)
            Kind.LETTERS -> write(canvas, "abc", x, key.centreY, 15f, r - l)
            Kind.SHIFT, Kind.DELETE, Kind.EMOJI -> drawIcon(canvas, key)
        }
    }

    private val edges = HashMap<Float, LinearGradient>()
    private val material = HashMap<Float, LinearGradient>()
    private val depressedMaterial = HashMap<Float, LinearGradient>()

    private fun edgeShader(top: Float, bottom: Float) = edges.getOrPut(top) {
        LinearGradient(0f, top, 0f, bottom, theme.edge, Colours.withAlpha(theme.edge, Colours.alpha(theme.edge) / 6), Shader.TileMode.CLAMP)
    }

    private class LabelMetrics(val target: Float, val room: Float, val size: Float, val offset: Float)
    private val metrics = HashMap<String, LabelMetrics>()
    private var fontFactor = density

    private fun write(canvas: Canvas, text: String, x: Float, y: Float, sp: Float, room: Float) {
        if (text.isEmpty()) return
        val target = sp * fontFactor
        var item = metrics[text]
        if (item == null || item.target != target || item.room != room) {
            label.textSize = target
            val width = label.measureText(text)
            if (width > room * 0.9f) label.textSize *= room * 0.9f / width
            item = LabelMetrics(target, room, label.textSize, (label.ascent() + label.descent()) / 2)
            if (metrics.size >= 384) metrics.clear()
            metrics[text] = item
        }
        label.textSize = item.size
        canvas.drawText(text, x, y - item.offset, label)
    }

    private val happy = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private fun drawIcon(canvas: Canvas, key: Key) {
        val s = minOf(11.5f * density, board.keyWidth * 0.32f, board.rowHeight * 0.32f)
        val x = key.centreX
        val y = key.centreY
        if (key.kind == Kind.EMOJI) {
            happy.textSize = minOf(24f * density, (key.right - key.left) * .67f, board.rowHeight * .62f)
            canvas.drawText("😊", x, y - (happy.ascent()+happy.descent())/2, happy)
            return
        }
        icon.reset()
        paint.color = label.color
        paint.strokeWidth = minOf(1.9f * density, s * 0.19f)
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
                // One press still deletes one character. Hold repeats.
                icon.moveTo(x-.83f*s, y-.60f*s); icon.lineTo(x+.83f*s, y-.60f*s)
                icon.moveTo(x-.31f*s, y-.66f*s); icon.lineTo(x-.24f*s, y-.93f*s)
                icon.lineTo(x+.24f*s, y-.93f*s); icon.lineTo(x+.31f*s, y-.66f*s)
                icon.moveTo(x-.64f*s, y-.42f*s); icon.lineTo(x-.53f*s, y+.68f*s)
                icon.quadTo(x-.51f*s, y+.91f*s, x-.28f*s, y+.91f*s)
                icon.lineTo(x+.28f*s, y+.91f*s)
                icon.quadTo(x+.51f*s, y+.91f*s, x+.53f*s, y+.68f*s)
                icon.lineTo(x+.64f*s, y-.42f*s)
                for (side in -1..1 step 2) {
                    icon.moveTo(x+side*.19f*s, y-.22f*s); icon.lineTo(x+side*.16f*s, y+.49f*s)
                }
            }
            Kind.ENTER -> when (enterLabel) {
                "Done" -> {
                    icon.moveTo(x - s, y); icon.lineTo(x - s * 0.35f, y + s * 0.6f); icon.lineTo(x + s, y - s * 0.8f)
                }
                "Search" -> {
                    icon.addCircle(x - s * 0.2f, y - s * 0.2f, s * 0.65f, Path.Direction.CW)
                    icon.moveTo(x + s * 0.3f, y + s * 0.3f); icon.lineTo(x + s, y + s)
                }
                "Go", "Next", "Send" -> {
                    icon.moveTo(x - s, y); icon.lineTo(x + s, y)
                    icon.moveTo(x + s * 0.3f, y - s * 0.7f); icon.lineTo(x + s, y); icon.lineTo(x + s * 0.3f, y + s * 0.7f)
                }
                else -> {
                    icon.moveTo(x + s, y - s * 0.7f); icon.lineTo(x + s, y + s * 0.2f); icon.lineTo(x - s, y + s * 0.2f)
                    icon.moveTo(x - s * 0.4f, y - s * 0.4f); icon.lineTo(x - s, y + s * 0.2f); icon.lineTo(x - s * 0.4f, y + s * 0.8f)
                }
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
                // Ignore accidental contacts in a tablet's split gutter before settling a thumb.
                if (board.touchAt(e.getX(i), e.getY(i)) == null) return true
                val previous = active
                if (previous != null) {
                    // Capture any final batched motion from the previous contact before settling it.
                    val previousId = fingers.entries.firstOrNull { it.value === previous }?.key
                    val p = previousId?.let(e::findPointerIndex) ?: -1
                    if (p >= 0 && p != i && previous.gliding) {
                        for (h in 0 until e.historySize) move(previous, e.getHistoricalX(p, h), e.getHistoricalY(p, h))
                        move(previous, e.getX(p), e.getY(p))
                    }
                }
                removeCallbacks(stickFrame)
                fingers.clear()
                active = null
                if (previous?.key?.kind == Kind.DELETE) { timer.removeCallbacksAndMessages(null); popup.hide() } else if (previous != null) finish(previous)
                press(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> for (p in 0 until e.pointerCount) {
                val finger = fingers[e.getPointerId(p)] ?: continue
                for (h in 0 until e.historySize) move(finger, e.getHistoricalX(p, h), e.getHistoricalY(p, h))
                move(finger, e.getX(p), e.getY(p))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val finger = fingers[e.getPointerId(i)] ?: return true
                if (finger.gliding || finger.choosing || finger.key.kind == Kind.SPACE && swipeCursor || finger.key.kind == Kind.DELETE && swipeDelete || finger.onStick && !finger.pushing ||
                    (glideEnabled && finger.key.kind == Kind.TEXT && !finger.done)) {
                    for (h in 0 until e.historySize) move(finger, e.getHistoricalX(i, h), e.getHistoricalY(i, h))
                    move(finger, e.getX(i), e.getY(i), final = true)
                }
                fingers.remove(e.getPointerId(i))
                active = null
                finish(finger)
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> cancelFingers()
        }
        return true
    }

    private fun press(id: Int, x: Float, y: Float) {
        val key = (if (adaptiveTouch) touchProfile?.choose(board, touchLayout, x, y) else board.touchAt(x, y)) ?: return
        val finger = Finger(key, x, y)
        finger.path += x
        finger.path += y
        stickAt?.let { (sx, sy) ->
            val distance = hypot(x - sx, y - sy) / density
            finger.onStick = stickOn && fingers.isEmpty() && (key.kind == Kind.TEXT || stickPosition == "shift" && key.kind == Kind.SHIFT || stickPosition == "delete" && key.kind == Kind.DELETE) && distance <= Stick.GRIP
            finger.centred = finger.onStick && distance <= 4.5f
        }
        active = finger
        fingers[id] = finger
        listener.onPress(key.kind, held = false)
        timer.removeCallbacksAndMessages(null)
        if (preview && key.kind == Kind.TEXT) popup.show(place(key), listOf(face(key))) else popup.hide()
        when {
            finger.onStick -> timer.postDelayed({ if (!finger.done && !finger.gliding && finger.onStick) grab(finger) }, holdDelay)
            key.kind == Kind.DELETE -> {
                if (swipeDelete) finger.deletion = DeleteDrag()
                else { finger.done = true; listener.onKey(Kind.DELETE) }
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

    /** The half-space is invisible, so its key carries the Persian word for "half". */
    private fun face(key: Key) = if (key.text == HALF_SPACE) "نیم" else shown(key)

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
            if (fingers[id] === finger && finger.deletion?.dragged != true) {
                finger.done = true
                listener.onKey(Kind.DELETE)
                repeatDelete(id, finger, count + 1)
            }
        }, if (count == 0) 380L else maxOf(28L, 75L - count * 3))
    }

    /** The finger holds the stick now, so it no longer types. */
    private fun grab(finger: Finger) {
        finger.pushing = true
        finger.done = true
        timer.removeCallbacksAndMessages(null)
        popup.hide()
        stick.reset()
        stickTime = SystemClock.uptimeMillis()
        listener.onPress(finger.key.kind, held = true)
        listener.onStick(0, 0)
        removeCallbacks(stickFrame)
        postOnAnimation(stickFrame)
        invalidate()
    }

    private fun pushStick(passed: Float) {
        val (right, down) = stick.steps(passed)
        if (right != 0 || down != 0) listener.onStick(right, down)
    }

    private fun move(finger: Finger, x: Float, y: Float, final: Boolean = false) {
        if (finger.onStick) {
            val (dx, dy) = (x - finger.x) / density to (y - finger.y) / density
            if (!finger.pushing || SystemClock.uptimeMillis() - finger.since < Stick.RACE) {
                finger.path += x
                finger.path += y
            }
            when (stick.decide(dx, dy, SystemClock.uptimeMillis() - finger.since, finger.centred)) {
                Stick.Touch.STICK -> if (!finger.pushing) grab(finger)
                Stick.Touch.GLIDE -> if (finger.key.kind != Kind.TEXT) { if (!finger.pushing) grab(finger) } else if (glideEnabled) {
                    // It was a word after all, so take back the one step that was made.
                    if (finger.pushing) listener.onStickUndo()
                    finger.pushing = false
                    finger.onStick = false
                    finger.done = false
                    finger.path.removeAt(finger.path.lastIndex)
                    finger.path.removeAt(finger.path.lastIndex)
                    stick.reset()
                } else if (!finger.pushing) grab(finger)
                Stick.Touch.UNDECIDED -> Unit
            }
            if (finger.pushing) {
                stick.lean(dx, dy)
                // The first step does not wait for the next frame.
                pushStick(0f)
                invalidate()
            }
            if (finger.onStick) return
        }
        if (finger.choosing) {
            // Follow only once the finger really moves, so a still hold keeps the first choice.
            if (abs(x - finger.x) > 8 * density) popup.select(x + offset().first)
            return
        }
        if (finger.key.kind == Kind.DELETE) {
            val drag = finger.deletion ?: return
            if (!finger.done && drag.move((finger.x - x) / density)) {
                timer.removeCallbacksAndMessages(null)
                listener.onPress(Kind.DELETE, held = false)
                val mark = when (drag.steps) { -1 -> "↶"; 0 -> "×"; else -> "−" + drag.steps }
                popup.show(place(finger.key), listOf(mark))
            }
            return
        }
        if (finger.key.kind == Kind.SPACE) {
            if (!swipeCursor) return
            val step = 9 * density
            if (finger.done && !finger.movingCursor) return
            if (!finger.movingCursor && abs(x - finger.x) > 12 * density) {
                finger.movingCursor = true
                timer.removeCallbacksAndMessages(null)
                finger.done = true
                finger.cursorX = finger.x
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
        if (finger.done || finger.key.kind != Kind.TEXT || !glideEnabled && !flick) return
        val n = finger.path.size
        val sampleDistance = hypot(x - finger.lastSampleX, y - finger.lastSampleY)
        if (sampleDistance < (if (final) 0.1f else 1.5f) * density) return
        finger.travelled += sampleDistance
        finger.lastSampleX = x
        finger.lastSampleY = y
        // Bound long accidental drags. Keep the first and last samples and thin intermediate ones.
        if (finger.path.size >= 2048) {
            val old = finger.path.toList()
            finger.path.clear()
            for (j in 0 until old.size step 4) { finger.path += old[j]; finger.path += old[j + 1] }
        }
        finger.path += x
        finger.path += y
        if (!finger.gliding) {
            val letter = finger.key.text.any { it.isWordPart() }
            val dx = abs(x - finger.x)
            val dy = y - finger.y
            val pullingMark = flick && finger.key.hint.isNotEmpty() && dx < board.keyWidth * 0.5f && y - finger.y in 0f..rowHeight * 1.6f
            val target = board.touchAt(x, y)
            val isLetter = target != null && target !== finger.key && target.kind == Kind.TEXT && target.text.any { it.isWordPart() }
            val far = !pullingMark && SwipeIntent.isGlide(dx, dy, finger.travelled, board.keyWidth, board.rowHeight, n / 2, isLetter)
            if (glideEnabled && letter && far && fingers.size == 1) {
                finger.gliding = true
                popup.hide()
                timer.removeCallbacksAndMessages(null)
                trailSize = 0
                trailPath.reset()
                trailX = finger.path[0]
                trailY = finger.path[1]
                trailPath.moveTo(trailX, trailY)
                for (p in 2 until finger.path.size step 2) trailTo(finger.path, p)
                postInvalidateOnAnimation()
            }
        } else {
            trailTo(finger.path, finger.path.size - 2)
            postInvalidateOnAnimation()
        }
    }

    /** Adds the line that ends at [p] to the trail. */
    private fun trailTo(path: List<Float>, p: Int) {
        val x = path[p]
        val y = path[p + 1]
        trailPath.quadTo(trailX, trailY, (trailX + x) / 2f, (trailY + y) / 2f)
        trailX = x
        trailY = y
        trailSize++
    }

    /** A short, quick pull straight down. */
    private fun flicked(finger: Finger): Boolean {
        val (x, y) = finger.path[finger.path.size - 2] to finger.path.last()
        return y - finger.y in rowHeight * 0.4f..rowHeight * 1.6f && abs(x - finger.x) < board.keyWidth * 0.5f && SystemClock.uptimeMillis() - finger.since < 260
    }

    private fun finish(finger: Finger) {
        if (animateKeys && !finger.gliding && !finger.pushing && !finger.choosing) {
            released = finger.key
            releasedAt = SystemClock.uptimeMillis()
        }
        timer.removeCallbacksAndMessages(null)
        if (finger.pushing) { finger.pushing = false; finger.onStick = false; removeCallbacks(stickFrame); stick.reset(); invalidate(); return }
        val drag = finger.deletion
        if (drag != null && drag.dragged) {
            popup.hide()
            if (drag.steps != 0) listener.onDeleteWord(drag.steps)
            return
        }
        val picked = if (finger.choosing && !finger.done) popup.choice() else null
        if (finger.choosing || finger.gliding) popup.hide() else popup.release()
        if (finger.choosing) {
            finger.done = true
            picked?.let(listener::onText)
            return
        }
        if (flick && !finger.gliding && !finger.done && finger.key.hint.isNotEmpty() && flicked(finger)) {
            finger.done = true
            trailSize = 0
            listener.onText(finger.key.hint)
            return
        }
        if (finger.gliding) {
            trailSize = 0
            listener.onGlide(finger.path.toFloatArray())
        } else if (!finger.done) {
            finger.done = true
            if (finger.key.kind == Kind.TEXT) {
                if (adaptiveTouch) touchProfile?.observe(board, touchLayout, finger.key, finger.x, finger.y)
                tapX = finger.x
                tapY = finger.y
                listener.onText(finger.key.text)
                tapX = Float.NaN
                tapY = Float.NaN
            } else listener.onKey(finger.key.kind)
        }
    }

    private fun cancelFingers() {
        timer.removeCallbacksAndMessages(null)
        removeCallbacks(stickFrame)
        fingers.clear()
        active = null
        released = null
        stick.reset()
        popup.hide()
        trailSize = 0
        trailPath.reset()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        surface = null
        surfaceDirty = true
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
