package com.onewave.onekey.keyboard

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader

/** Tiny deterministic repeating grain. One cached texture, no frame-by-frame work. */
internal class Satin {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
    fun draw(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float) {
        canvas.drawRoundRect(l, t, r, b, radius, radius, paint)
    }
    companion object {
        private val tile by lazy {
            var seed = 127
            val pixels = IntArray(32 * 32) {
                seed = seed * 1664525 + 1013904223
                val n = (seed ushr 24) and 15
                ((n / 3) shl 24) or (if (n % 2 == 0) 0xFFFFFF else 0)
            }
            Bitmap.createBitmap(pixels, 32, 32, Bitmap.Config.ARGB_8888)
        }
    }
}
