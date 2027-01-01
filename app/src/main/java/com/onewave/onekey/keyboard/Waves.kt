package com.onewave.onekey.keyboard

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Build
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Soft shapes whose edges ripple like water. They are drawn as plain triangles, because
 * Android keeps a picture of every new path in graphics memory, and a path that moves is
 * new in every frame. Old versions of Android cannot draw triangles this way and use a path.
 */
class Waves {
    private val path = Path()
    // White, so the colours of the corners come through unchanged.
    private val plain = Paint().apply { color = Color.WHITE }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG)
    private val corners = FloatArray((POINTS + 1) * 4)
    private val colours = IntArray((POINTS + 1) * 2)

    /**
     * One closed ring. [layer] gives each ring its own rhythm, [time] is in seconds and [swell]
     * is how far the edge moves away from [radius]. It is filled, unless [line] gives a width.
     */
    fun ring(canvas: Canvas, x: Float, y: Float, radius: Float, swell: Float, time: Float, layer: Int, colour: Int, line: Float = 0f) {
        fun reach(i: Int): Float {
            val a = i % POINTS * STEP
            val turn = if (layer % 2 == 0) time else -time
            return radius + swell * (sin(a * (3 + layer) + turn * 1.7f + layer) * 0.6f + sin(a * (2 + layer) - turn * 1.1f + layer * 2) * 0.4f)
        }
        if (Build.VERSION.SDK_INT < 29) {
            path.rewind()
            for (i in 0 until POINTS) {
                val r = reach(i)
                if (i == 0) path.moveTo(x + r, y) else path.lineTo(x + r * cos(i * STEP), y + r * sin(i * STEP))
            }
            path.close()
            edge.color = colour
            edge.style = if (line > 0) Paint.Style.STROKE else Paint.Style.FILL
            edge.strokeWidth = line
            canvas.drawPath(path, edge)
            return
        }
        /** A band between two distances from the edge. */
        fun band(from: (Float) -> Float, to: (Float) -> Float, first: Int, last: Int) {
            for (i in 0..POINTS) {
                val r = reach(i)
                val (c, s) = cos(i % POINTS * STEP) to sin(i % POINTS * STEP)
                corners[i * 4] = x + from(r) * c
                corners[i * 4 + 1] = y + from(r) * s
                corners[i * 4 + 2] = x + to(r) * c
                corners[i * 4 + 3] = y + to(r) * s
                colours[i * 2] = first
                colours[i * 2 + 1] = last
            }
            strip(canvas, POINTS + 1)
        }
        val none = colour and 0xFFFFFF
        // The outermost pixel fades out, which keeps the edge smooth.
        val half = line / 2
        band({ if (line > 0) it - half + SOFT else 0f }, { it + half - SOFT }, colour, colour)
        band({ it + half - SOFT }, { it + half + SOFT }, colour, none)
        if (line > 0) band({ it - half - SOFT }, { it - half + SOFT }, none, colour)
    }

    /** Colour that grows from nothing at the top of the page to a wavy edge. */
    fun ribbon(canvas: Canvas, width: Float, full: Float, colour: Int, height: (Float) -> Float) {
        if (Build.VERSION.SDK_INT < 29) {
            path.rewind()
            path.moveTo(0f, 0f)
            for (i in 0..24) path.lineTo(width * i / 24, height(i / 24f))
            path.lineTo(width, 0f)
            path.close()
            edge.style = Paint.Style.FILL
            edge.color = Colours.withAlpha(colour, Color.alpha(colour) * 3 / 4)
            canvas.drawPath(path, edge)
            return
        }
        for (i in 0..RIBBON) {
            val x = i / RIBBON.toFloat()
            val y = height(x)
            corners[i * 4] = width * x
            corners[i * 4 + 1] = 0f
            corners[i * 4 + 2] = width * x
            corners[i * 4 + 3] = y
            colours[i * 2] = colour and 0xFFFFFF
            colours[i * 2 + 1] = Colours.withAlpha(colour, (Color.alpha(colour) * (y / full).coerceIn(0f, 1f)).toInt())
        }
        strip(canvas, RIBBON + 1)
    }

    private fun strip(canvas: Canvas, pairs: Int) =
        canvas.drawVertices(Canvas.VertexMode.TRIANGLE_STRIP, pairs * 4, corners, 0, null, 0, colours, 0, null, 0, 0, plain)

    private companion object {
        const val POINTS = 120
        const val STEP = 2 * PI.toFloat() / POINTS
        const val RIBBON = 60
        const val SOFT = 0.75f
    }
}
