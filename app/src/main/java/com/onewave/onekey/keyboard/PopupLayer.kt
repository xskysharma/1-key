package com.onewave.onekey.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

/** Draws key previews and hold menus above everything else. It never takes touches itself. */
@SuppressLint("ViewConstructor")
class PopupLayer(context: Context) : View(context) {
    var theme = KeyboardTheme.RoyalDark
    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Fonts.regular(context)
    }
    private val box = RectF()
    private var options: List<String> = emptyList()
    private var cell = 0f
    private var selected = 0
    var motion = true
    private val dismiss = Runnable { hide() }
    fun release() {
        if (options.size != 1 || !motion || !android.animation.ValueAnimator.areAnimatorsEnabled()) return hide()
        animate().cancel()
        animate().alpha(0f).scaleX(0.92f).scaleY(0.92f).setStartDelay(24).setDuration(62).start()
        postDelayed(dismiss, 95L)
    }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** [key] is in this view's coordinates. */
    fun show(key: RectF, choices: List<String>) {
        if (choices.isEmpty() || width <= 0) return
        removeCallbacks(dismiss)
        animate().cancel()
        alpha = 1f
        scaleX = 1f
        scaleY = 1f
        options = choices
        selected = 0
        cell = (if (choices.size == 1) (key.width() * 1.48f).coerceIn(44 * density, 58 * density) else maxOf(key.width() * 0.98f, 40 * density)).coerceAtMost((width - 12 * density) / choices.size)
        val total = cell * choices.size
        val left = (key.centerX() - cell / 2).coerceIn(6 * density, maxOf(6 * density, width - total - 6 * density))
        val height = if (choices.size == 1) cell else (key.height() * 0.95f).coerceIn(44 * density, 58 * density)
        val top = maxOf(2 * density, key.top + 4 * density - height)
        box.set(left, top, left + total, top + height)
        if (motion && choices.size == 1 && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            pivotX = box.centerX()
            pivotY = box.bottom
            scaleX = 0.84f
            scaleY = 0.84f
            animate().setStartDelay(0).setDuration(65).setInterpolator(android.view.animation.DecelerateInterpolator()).scaleX(1f).scaleY(1f).start()
        }
        invalidate()
    }

    fun select(x: Float) {
        if (options.isEmpty()) return
        val next = ((x - box.left) / cell).toInt().coerceIn(0, options.size - 1)
        if (next != selected) { selected = next; invalidate() }
    }

    fun choice(): String? = options.getOrNull(selected)

    fun hide() {
        removeCallbacks(dismiss)
        if (options.isEmpty()) return
        animate().cancel()
        options = emptyList()
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent) = false

    override fun onDraw(canvas: Canvas) {
        if (options.isEmpty()) return
        val radius = if (options.size == 1) minOf(16 * density, cell / 2) else 14 * density
        fill.color = Colours.withAlpha(0xFF000000.toInt(), if (theme.dark) 56 else 30)
        canvas.drawRoundRect(box.left, box.top + density * 2, box.right, box.bottom + density * 2, radius, radius, fill)
        fill.color = theme.solid
        canvas.drawRoundRect(box, radius, radius, fill)
        fill.style = Paint.Style.STROKE
        fill.strokeWidth = 0.8f * density
        fill.color = theme.edge
        canvas.drawRoundRect(box, radius, radius, fill)
        fill.style = Paint.Style.FILL
        options.forEachIndexed { i, text ->
            val left = box.left + i * cell
            val chosen = i == selected && options.size > 1
            if (chosen) {
                fill.color = theme.fill
                val m = 4 * density
                canvas.drawRoundRect(left + m, box.top + m, left + cell - m, box.bottom - m, radius - m, radius - m, fill)
            }
            label.color = if (chosen) theme.onFill else theme.text
            label.textSize = (if (options.size == 1) 30 else 26) * density
            val wide = label.measureText(text)
            if (wide > cell * 0.86f) label.textSize *= cell * 0.86f / wide
            canvas.drawText(text, left + cell / 2, box.centerY() - (label.ascent() + label.descent()) / 2, label)
        }
    }
}
