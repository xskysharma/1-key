package com.onewave.onekey.panels

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.onewave.onekey.engine.Change

/** Shows what grammar fixing would change, before anything is changed. */
class GrammarPanel(private val ui: Ui, private val onApply: () -> Unit, private val onUndo: () -> Unit, private val onClose: () -> Unit) : LinearLayout(ui.context) {
    private val title = ui.text("Checking your text\u2026", 16, bold = true)
    private val body = ui.text("", 17).apply { setLineSpacing(ui.px(4).toFloat(), 1f); setPadding(ui.px(16), ui.px(12), ui.px(16), ui.px(12)) }
    private val notes = ui.text("", 13, ui.theme.hint).apply { setPadding(ui.px(16), 0, ui.px(16), ui.px(12)) }
    private val buttons = ui.row()

    init {
        orientation = VERTICAL
        setPadding(ui.px(8), ui.px(2), ui.px(8), ui.px(8))
        addView(title.apply { gravity = Gravity.CENTER_VERTICAL; setPadding(ui.px(8), 0, 0, 0) }.sized(MATCH, ui.px(34)))
        val card = ScrollView(context).apply {
            background = ui.glass(18)
            addView(ui.column(body, notes))
        }
        addView(card.sized(MATCH, 0, 1f, ui.px(2)))
        addView(buttons.sized(MATCH, ui.px(48)))
    }

    private fun button(label: String, main: Boolean, action: () -> Unit): View =
        ui.chip(label, main, action).sized(0, ui.px(42), 1f, ui.px(3))

    fun message(heading: String, text: String) {
        title.text = heading
        body.text = text
        notes.text = ""
        buttons.removeAllViews()
        buttons.addView(button("Done", true, onClose))
    }

    fun show(changes: List<Change>, reasons: List<String>) {
        var count = 0
        var inside = false
        val text = SpannableStringBuilder()
        for (c in changes) {
            val changed = c.kind != Change.Kind.SAME
            if (changed && !inside) count++
            inside = changed
            val start = text.length
            text.append(c.text)
            // Colour is never the only sign: old words are also struck through and new ones are bold.
            fun mark(span: Any) = text.setSpan(span, start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            when (c.kind) {
                Change.Kind.OLD -> { mark(StrikethroughSpan()); mark(ForegroundColorSpan(ui.theme.hint)); if (c.text.isNotBlank()) text.append(' ') }
                Change.Kind.NEW -> { mark(StyleSpan(Typeface.BOLD)); mark(ForegroundColorSpan(ui.theme.accent)) }
                else -> Unit
            }
        }
        title.text = if (count == 1) "1 fix found" else "$count fixes found"
        body.text = text
        notes.text = reasons.take(4).joinToString("\n") { "\u2022 $it" }
        buttons.removeAllViews()
        buttons.addView(button("Keep mine", false, onClose))
        buttons.addView(button("Fix all", true, onApply))
    }

    fun applied() {
        title.text = "Fixed"
        buttons.removeAllViews()
        buttons.addView(button("Undo", false, onUndo))
        buttons.addView(button("Done", true, onClose))
        buttons.gravity = Gravity.CENTER
    }
}
