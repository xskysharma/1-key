package com.onewave.onekey.panels

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.onewave.onekey.engine.Tongues
import com.onewave.onekey.keyboard.Colours
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.keyboard.IconDrawable

/** The two languages, the text being translated and, when reading, its meaning. */
@SuppressLint("ViewConstructor")
class TranslateBar(
    private val ui: Ui, val field: InnerField, private val onPick: (from: Boolean) -> Unit, onSwap: () -> Unit, onClose: () -> Unit, onDone: () -> Unit,
) : LinearLayout(ui.context) {
    private val done = ui.iconButton(Icon.CHECK, "Translate text", 22, ui.theme.accent, onClick = onDone)
    private val from = chip(true)
    private val to = chip(false)
    private val result = ui.text("", 16).apply { setPadding(ui.px(14), ui.px(8), ui.px(8), ui.px(8)); maxLines = 5; movementMethod = android.text.method.ScrollingMovementMethod() }
    private val action = ui.chip("") { onAction?.invoke() }
    private val extra = ui.row(result.sized(0, WRAP, 1f), action.sized(WRAP, ui.px(38))).apply { visibility = View.GONE; background = ui.glass(18); setPadding(0, 0, ui.px(6), 0) }
    private var onAction: (() -> Unit)? = null

    private fun chip(isFrom: Boolean) = ui.chip("") { onPick(isFrom) }.apply {
        compoundDrawablePadding = ui.px(4)
        setCompoundDrawablesWithIntrinsicBounds(null, null, IconDrawable(Icon.DOWN, ui.px(16), ui.theme.hint), null)
    }

    init {
        orientation = VERTICAL
        setPadding(ui.px(6), ui.px(6), ui.px(6), 0)
        addView(ui.row(
            ui.iconButton(Icon.BACK, "Close translation", onClick = onClose).sized(ui.px(42), ui.px(40)),
            from.sized(0, ui.px(38), 1f), ui.iconButton(Icon.SWAP, "Swap languages", 20, onClick = onSwap).sized(ui.px(44), ui.px(40)), to.sized(0, ui.px(38), 1f),
            done.sized(ui.px(42), ui.px(40)),
        ))
        addView(field.sized(MATCH, WRAP, margin = ui.px(3)))
        addView(extra.sized(MATCH, WRAP, margin = ui.px(3)))
    }

    fun languages(fromCode: String, toCode: String) {
        from.text = if (fromCode == "auto") "Detect" else Tongues.name(fromCode)
        to.text = Tongues.name(toCode)
        from.contentDescription = "Translate from ${from.text}"
        to.contentDescription = "Translate to ${to.text}"
    }

    fun ready(value: Boolean) {
        done.contentDescription = if (value) "Insert translation" else "Translate text"
    }

    /** A message or a translation to read, with an optional button. */
    fun say(text: String?, label: String? = null, onAction: (() -> Unit)? = null) {
        extra.visibility = if (text == null) View.GONE else View.VISIBLE
        result.text = text
        result.scrollTo(0, 0)
        action.visibility = if (label == null) View.GONE else View.VISIBLE
        action.text = label
        this.onAction = onAction
    }
}

/** Every language as a chip. [mark] adds a small note such as a download size. */
fun languagePanel(ui: Ui, title: String, codes: List<String>, current: String, name: (String) -> String, mark: (String) -> String, onPick: (String) -> Unit): View {
    val columns = (ui.context.resources.configuration.screenWidthDp / 118).coerceIn(3, 7)
    val grid = GridLayout(ui.context).apply { columnCount = columns; setPadding(ui.px(6), 0, ui.px(6), ui.px(8)) }
    for (code in codes) {
        val on = code == current
        val tile = ui.column(
            ui.oneLine(ui.text(name(code), 15, if (on) ui.theme.onFill else ui.theme.text, bold = on)).apply { gravity = Gravity.CENTER },
            ui.oneLine(ui.text(mark(code), 11, if (on) ui.theme.onFill else ui.theme.hint)).apply { gravity = Gravity.CENTER; if (text.isEmpty()) visibility = View.GONE },
        ).apply {
            gravity = Gravity.CENTER
            background = ui.glass(16, if (on) ui.theme.fill else ui.theme.key)
            contentDescription = "${name(code)} ${mark(code)}"
            isSelected = on
            setOnClickListener { onPick(code) }
        }
        grid.addView(tile, GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)).apply {
            width = 0; height = ui.px(50); setMargins(ui.px(3), ui.px(3), ui.px(3), ui.px(3))
        })
    }
    return ui.column(
        ui.text(title, 14, ui.theme.hint, bold = true).apply { setPadding(ui.px(14), ui.px(8), 0, ui.px(6)) },
        ScrollView(ui.context).apply { addView(grid) }.sized(MATCH, 0, 1f),
    )
}

/** Listening, with rings that follow the voice. */
@SuppressLint("ViewConstructor")
class VoicePanel(private val ui: Ui, private val onMic: () -> Unit, onDelete: () -> Unit, onSpace: () -> Unit, onEnter: () -> Unit, onLetters: () -> Unit, private val compact: Boolean = false) : LinearLayout(ui.context) {
    private val title = ui.text("", 17, bold = true).apply { gravity = Gravity.CENTER }
    private val note = ui.text("", 13, ui.theme.hint).apply { gravity = Gravity.CENTER; setPadding(ui.px(20), ui.px(2), ui.px(20), 0) }
    private val rings = Rings()
    private val dismiss = ui.iconButton(Icon.BIN, "Close dictation", 18, onClick = onLetters)
    private val surface = android.graphics.drawable.GradientDrawable().apply { cornerRadius = ui.px(26).toFloat() }
    private val chips = ui.row().apply { gravity = Gravity.CENTER }

    init {
        orientation = VERTICAL
        setPadding(ui.px(6), ui.px(4), ui.px(6), ui.px(4))
        if (compact) {
            title.maxLines = 1
            title.ellipsize = android.text.TextUtils.TruncateAt.END
            title.gravity = Gravity.CENTER_VERTICAL
            note.gravity = Gravity.CENTER_VERTICAL
            note.setPadding(0, 0, 0, 0)
            note.maxLines = 2
            val text = ui.column(title.sized(MATCH, WRAP), note.sized(MATCH, WRAP))
            addView(ui.row(
                View(context).sized(ui.px(18), 1),
                text.sized(0, WRAP, 1f),
                dismiss.sized(ui.px(48), ui.px(48)),
                rings.sized(ui.px(56), ui.px(56))
            ).apply {
                background = surface
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, ui.px(4), ui.px(5), ui.px(4))
            }.sized(MATCH, WRAP))
            addView(android.widget.HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                addView(chips, WRAP, MATCH)
            }.sized(MATCH, ui.px(40)))
        } else {
        addView(chips.sized(MATCH, ui.px(40)))
        addView(rings.sized(MATCH, 0, 1f))
        addView(title.sized(MATCH, WRAP))
        addView(note.sized(MATCH, WRAP))
        val delete = ui.iconButton(Icon.DELETE, "Delete", 22, onClick = onDelete).apply { repeatWhileHeld(onDelete) }
        addView(ui.row(
            ui.chip("abc", onClick = onLetters).sized(ui.px(64), ui.px(40)), View(context).sized(ui.px(6), 1),
            ui.chip("space", onClick = onSpace).sized(0, ui.px(40), 1f), delete.sized(ui.px(56), ui.px(42)),
            ui.iconButton(Icon.ENTER, "Enter", 22, onClick = onEnter).sized(ui.px(56), ui.px(42)),
        ).sized(MATCH, ui.px(48)))
        }
    }

    fun languages(codes: List<String>, current: String, name: (String) -> String, onPick: (String) -> Unit) {
        chips.removeAllViews()
        for (code in codes) chips.addView(ui.chip(name(code), code == current) { onPick(code) }.sized(WRAP, ui.px(34), margin = ui.px(3)))
    }

    fun state(heading: String, detail: String, listening: Boolean) {
        title.text = heading
        note.text = detail
        val dark = android.graphics.Color.red(ui.theme.text) > 145
        if (compact) {
            surface.colors = when {
                !listening -> intArrayOf(ui.theme.key, ui.theme.key)
                dark -> intArrayOf(0xff123238.toInt(), 0xff12565a.toInt())
                else -> intArrayOf(0xffe0f6f7.toInt(), 0xffbdece9.toInt())
            }
            title.setTextColor(if (!listening) ui.theme.text else if (dark) -1 else 0xff063f43.toInt())
            note.setTextColor(if (!listening) ui.theme.hint else if (dark) 0xffc1edeb.toInt() else 0xff235459.toInt())
            dismiss.contentDescription = if (listening) "Discard dictation" else "Close dictation"
        }
        rings.active = listening
        rings.target = 0f
        rings.contentDescription = if (listening) "Stop listening" else "Start"
        rings.invalidate()
    }

    fun preview(value: String) { note.text = value.takeLast(75) }

    fun level(value: Float) { rings.target = value; rings.postInvalidateOnAnimation() }

    private inner class Rings : View(ui.context) {
        var active = false
        @Volatile var target = 0f
        private var shown = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = ui.px(2).toFloat()
        }
        private val bars = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = ui.px(2).toFloat()
            strokeCap = Paint.Cap.ROUND
            color = -1
        }
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            rim.shader = android.graphics.SweepGradient(w / 2f, h / 2f,
                intArrayOf(ui.theme.accent, ui.theme.text, ui.theme.fill, ui.theme.accent), null)
        }
        private val off = IconDrawable(Icon.ORBIT, ui.px(30), ui.theme.text)

        init { setOnClickListener { onMic() }; background = null }

        override fun onDraw(canvas: Canvas) {
            val x = width / 2f
            val y = height / 2f
            val core = minOf(ui.px(34).toFloat(), minOf(width, height) * 0.32f)
            if (active) {
                val motion = android.animation.ValueAnimator.areAnimatorsEnabled()
                shown = if (motion) shown + (target.coerceIn(0f, 1f) - shown) * 0.24f else 0.35f
                paint.color = ui.theme.fill
                canvas.drawCircle(x, y, core, paint)
                canvas.drawCircle(x, y, core + ui.px(2) + shown * ui.px(3), rim)
                for (i in -2..2) {
                    val d = kotlin.math.abs(i)
                    val amplitude = ui.px(3) + (2 - d) * ui.px(2) + shown * ui.px(if (d == 1) 6 else 3)
                    val cx = x + i * ui.px(4)
                    bars.color = ui.theme.onFill
                    canvas.drawLine(cx, y - amplitude, cx, y + amplitude, bars)
                }
                if (motion && kotlin.math.abs(target.coerceIn(0f, 1f) - shown) > 0.01f) postInvalidateOnAnimation()
                return
            }
            paint.color = ui.theme.key
            canvas.drawCircle(x, y, core, paint)
            val icon = off
            val half = ui.px(15)
            icon.setBounds((x - half).toInt(), (y - half).toInt(), (x + half).toInt(), (y + half).toInt())
            icon.draw(canvas)
        }
    }
}
