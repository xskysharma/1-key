package com.onewave.onekey.panels

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import com.onewave.onekey.keyboard.Colours

/**
 * A long glass pill: clear in the middle, with light caught along its top and
 * bottom edges. The fill keeps the same tested contrast as a key.
 */
class GlassPill(private val ui: Ui) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ui.theme.key }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * ui.density }
    private val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3 * ui.density }
    private val shape = RectF()

    override fun onBoundsChange(bounds: Rect) {
        shape.set(bounds)
        shape.inset(ui.density, ui.density)
        val light = if (ui.theme.dark) 0xFFFFFFFF.toInt() else ui.theme.accent
        fun edge(top: Int, middle: Int, bottom: Int) = LinearGradient(
            0f, shape.top, shape.width() * 0.12f, shape.bottom,
            intArrayOf(Colours.withAlpha(light, top), Colours.withAlpha(light, middle), Colours.withAlpha(light, bottom)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
        rim.shader = edge(150, 26, 92)
        inner.shader = edge(34, 0, 22)
    }

    override fun draw(canvas: Canvas) {
        val r = shape.height() / 2
        canvas.drawRoundRect(shape, r, r, fill)
        shape.inset(2 * ui.density, 2 * ui.density)
        canvas.drawRoundRect(shape, r, r, inner)
        shape.inset(-2 * ui.density, -2 * ui.density)
        canvas.drawRoundRect(shape, r, r, rim)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
