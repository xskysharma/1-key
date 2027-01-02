package com.onewave.onekey.panels

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Selection
import android.text.SpannableStringBuilder
import android.view.MotionEvent
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.InputConnection
import android.widget.TextView

/**
 * A text field inside the keyboard itself, for translating and searching.
 * Android never gives a keyboard's own window focus, so this keeps its own
 * text and cursor and offers the same connection as any other app's field.
 */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
class InnerField(ui: Ui, placeholder: String, private val onChange: (String) -> Unit) : TextView(ui.context) {
    private val buffer = SpannableStringBuilder().also { Selection.setSelection(it, 0) }
    private val caret = Paint().apply { color = ui.theme.accent; strokeWidth = 2 * ui.density }
    private var last = ""

    val cursor get() = Selection.getSelectionEnd(buffer)
    var onCaretMoved: (() -> Unit)? = null
    val value get() = buffer.toString()

    init {
        hint = placeholder
        textSize = 16f
        setTextColor(ui.theme.text)
        setHintTextColor(ui.theme.hint)
        maxLines = 3
        gravity = android.view.Gravity.CENTER_VERTICAL
        setPadding(ui.px(16), ui.px(8), ui.px(16), ui.px(8))
        background = ui.glass(20)
        contentDescription = placeholder
    }

    val connection: InputConnection = object : BaseInputConnection(this, true) {
        override fun getEditable() = buffer
        override fun commitText(text: CharSequence, cursor: Int) = super.commitText(text, cursor).also { show() }
        override fun setComposingText(text: CharSequence, cursor: Int) = super.setComposingText(text, cursor).also { show() }
        override fun deleteSurroundingText(before: Int, after: Int) = super.deleteSurroundingText(before, after).also { show() }
        override fun setSelection(start: Int, end: Int) = super.setSelection(start, end).also { show() }
        override fun setComposingRegion(start: Int, end: Int) = super.setComposingRegion(start, end).also { show() }
        override fun finishComposingText() = super.finishComposingText().also { show() }
    }

    fun set(text: String) {
        buffer.replace(0, buffer.length, text)
        Selection.setSelection(buffer, buffer.length)
        show()
    }

    /** Delete the selection, or one whole character such as an emoji. */
    fun deleteBack() {
        val (start, end) = Selection.getSelectionStart(buffer) to Selection.getSelectionEnd(buffer)
        if (start != end) buffer.delete(minOf(start, end), maxOf(start, end))
        else if (start > 0) buffer.delete(android.icu.text.BreakIterator.getCharacterInstance().run { setText(value); preceding(start) }, start)
        show()
    }

    fun moveCursor(steps: Int) {
        val boundaries = android.icu.text.BreakIterator.getCharacterInstance().apply { setText(value) }
        var at = cursor
        repeat(kotlin.math.abs(steps)) {
            val next = if (steps < 0) boundaries.preceding(at) else boundaries.following(at)
            if (next != android.icu.text.BreakIterator.DONE) at = next
        }
        Selection.setSelection(buffer, at)
        show()
    }

    private fun show() {
        text = SpannableStringBuilder(buffer)
        invalidate()
        if (parent is android.widget.ScrollView) post {
            if (!isAttachedToWindow) return@post
            val lines = layout ?: return@post
            val line = lines.getLineForOffset(cursor.coerceIn(0,lines.text.length))
            requestRectangleOnScreen(android.graphics.Rect(0, totalPaddingTop + lines.getLineTop(line),
                width, totalPaddingTop + lines.getLineBottom(line)), true)
        }
        val now = value
        if (now != last) { last = now; onChange(now) }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val lines = layout ?: return
        val at = Selection.getSelectionEnd(buffer).coerceIn(0, lines.text.length)
        val line = lines.getLineForOffset(at)
        val x = totalPaddingLeft + lines.getPrimaryHorizontal(at)
        canvas.drawLine(x, totalPaddingTop + lines.getLineTop(line) - scrollY.toFloat() + scrollY, x, totalPaddingTop + lines.getLineBottom(line).toFloat(), caret)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && buffer.isNotEmpty()) {
            connection.finishComposingText()
            val at = getOffsetForPosition(event.x, event.y).coerceIn(0, buffer.length)
            connection.setSelection(at, at)
            onCaretMoved?.invoke()
        }
        return true
    }
}
