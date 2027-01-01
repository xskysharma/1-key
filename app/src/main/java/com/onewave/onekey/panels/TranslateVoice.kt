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
            ui.iconButton(Icon.CHECK, "Finish", 22, ui.theme.accent, onClick = onDone).sized(ui.px(42), ui.px(40)),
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
    private val chips = ui.row().apply { gravity = Gravity.CENTER }

    init {
        orientation = VERTICAL
        setPadding(ui.px(6), ui.px(4), ui.px(6), ui.px(4))
        if (compact) {
            title.gravity = Gravity.CENTER_VERTICAL
            note.gravity = Gravity.CENTER_VERTICAL
            note.setPadding(0, 0, 0, 0)
            note.maxLines = 2
            val text = ui.column(title.sized(MATCH, WRAP), note.sized(MATCH, WRAP))
            addView(ui.row(
                ui.iconButton(Icon.CLOSE, "Close dictation", 18, onClick = onLetters).sized(ui.px(38), ui.px(42)),
                text.sized(0, WRAP, 1f),
                rings.sized(ui.px(52), ui.px(52))
            ).sized(MATCH, WRAP))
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
        rings.active = listening
        rings.contentDescription = if (listening) "Stop listening" else "Start"
        rings.invalidate()
    }

    fun level(value: Float) { rings.target = value }

    private inner class Rings : View(ui.context) {
        var active = false
        var target = 0f
        private var shown = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val waves = com.onewave.onekey.keyboard.Waves()
        private val on = IconDrawable(Icon.MIC, ui.px(30), ui.theme.onFill)
        private val off = IconDrawable(Icon.MIC, ui.px(30), ui.theme.text)

        init { setOnClickListener { onMic() }; background = null }

        override fun onDraw(canvas: Canvas) {
            val (x, y) = width / 2f to height / 2f
            val core = minOf(ui.px(34).toFloat(), height * 0.32f)
            shown += (target - shown) * 0.22f
            if (active) for (i in 3 downTo 1) {
                val swell = ui.px(2) + shown * ui.px(7)
                val radius = minOf(core + shown * i * ui.px(14) + i * ui.px(5), height / 2f - swell).coerceAtLeast(0f)
                waves.ring(canvas, x, y, radius, swell, android.os.SystemClock.uptimeMillis() % 1_000_000 / 1000f, i, Colours.withAlpha(ui.theme.accent, 70 / i))
            }
            paint.color = if (active) ui.theme.fill else ui.theme.key
            canvas.drawCircle(x, y, core, paint)
            val icon = if (active) on else off
            val half = ui.px(15)
            icon.setBounds((x - half).toInt(), (y - half).toInt(), (x + half).toInt(), (y + half).toInt())
            icon.draw(canvas)
            // Draw again only while listening, so an idle panel uses no power.
            if (active) postInvalidateOnAnimation()
        }
    }
}
