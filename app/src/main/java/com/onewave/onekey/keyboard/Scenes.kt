package com.onewave.onekey.keyboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.sin
import kotlin.random.Random

/** Backgrounds painted by 1-key itself, so nothing is downloaded and no photo is borrowed. */
enum class Scene(val label: String, private vararg val sky: Int, private val paint: (Painter.() -> Unit)? = null) {
    SUNSET("Sunset sea", 0x2A1B66, 0xC23A7E, 0xFF7A4F, paint = { sun(0.5f, 0.5f, 0.12f, 0xFFA06E); water(0.56f, 0x35246E, 0xF0607A) }),
    PEAKS("Blue peaks", 0x0E2A4A, 0x3E7FA8, 0xD9E8EA, paint = { hills(0.52f, 0.2f, 0x6C9DB8, 1, true); hills(0.66f, 0.18f, 0x34678A, 2, true); hills(0.82f, 0.13f, 0x173A56, 3, true) }),
    DUNES("Desert dusk", 0x3A1F47, 0xC75B4A, 0xF6B26B, paint = { sun(0.72f, 0.4f, 0.09f, 0xFFB98A); hills(0.6f, 0.1f, 0xB5623C, 4); hills(0.74f, 0.1f, 0x8A4230, 5); hills(0.88f, 0.08f, 0x562621, 6) }),
    AURORA("Northern lights", 0x020817, 0x071D33, 0x0B3240, paint = { stars(130); lights(0x4DF0B0); lights(0x8C6BFF); hills(0.84f, 0.12f, 0x030B14, 7, true) }),
    FOREST("Misty forest", 0x2C4A48, 0x7FA199, 0xDCE6DC, paint = { trees(0.55f, 0x7C9C92, 1); trees(0.7f, 0x446B60, 2); trees(0.86f, 0x173A33, 3) }),
    NIGHT("Starry night", 0x050714, 0x111B46, 0x3B2F6B, paint = { stars(260); sun(0.78f, 0.24f, 0.06f, 0xF4F1DC); hills(0.86f, 0.08f, 0x070A1C, 8) }),
    PEACH("Peach", 0xFFD3B0, 0xFFA7A0, 0xC58CE0),
    OCEAN("Ocean", 0x06304F, 0x0B7A93, 0x5FD6C3),
    LILAC("Lilac", 0xE7DBFF, 0xB6C8FF, 0xF7C9E4),
    EMBER("Ember", 0x2A0A18, 0x8E1D3A, 0xF0703A),
    MINT("Mint", 0xDDF7E8, 0xA2E3D0, 0x86BFE8),
    INK("Ink", 0x05070C, 0x172033, 0x31415F),
    ;

    fun draw(width: Int, height: Int): Bitmap {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val painter = Painter(Canvas(picture), width.toFloat(), height.toFloat())
        painter.sky(IntArray(sky.size) { sky[it] or OPAQUE }, slanted = paint == null)
        paint?.invoke(painter)
        return picture
    }

    private companion object { const val OPAQUE = 0xFF shl 24 }
}

class Painter internal constructor(private val canvas: Canvas, private val w: Float, private val h: Float) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    private fun solid(colour: Int) = colour or (0xFF shl 24)
    private fun clear(colour: Int, alpha: Int) = Colours.withAlpha(colour, alpha)
    private fun fill(shader: Shader) { paint.shader = shader; canvas.drawRect(0f, 0f, w, h, paint); paint.shader = null }

    fun sky(colours: IntArray, slanted: Boolean) = fill(LinearGradient(0f, 0f, if (slanted) w else 0f, h, colours, null, Shader.TileMode.CLAMP))

    fun sun(x: Float, y: Float, size: Float, colour: Int) {
        val r = size * w
        fill(RadialGradient(x * w, y * h, r * 4, clear(colour, 130), clear(colour, 0), Shader.TileMode.CLAMP))
        paint.color = solid(colour)
        canvas.drawCircle(x * w, y * h, r, paint)
    }

    fun water(from: Float, colour: Int, light: Int) {
        val top = from * h
        paint.shader = LinearGradient(0f, top, 0f, h, clear(light, 255), solid(colour), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, top, w, h, paint)
        paint.shader = null
        val random = Random(1)
        paint.color = clear(0xFFF1D6, 90)
        repeat(60) {
            val depth = random.nextFloat()
            val half = w * (0.02f + 0.07f * depth) * random.nextFloat()
            val x = w / 2 + (random.nextFloat() - 0.5f) * w * (0.16f + 0.5f * depth)
            val y = top + (h - top) * depth
            canvas.drawRoundRect(x - half, y, x + half, y + h * 0.004f, h, h, paint)
        }
    }

    /** Rolling hills, or sharp peaks. */
    fun hills(base: Float, tall: Float, colour: Int, seed: Int, sharp: Boolean = false) {
        val random = Random(seed)
        val shift = random.nextFloat() * 6
        val path = Path().apply { moveTo(0f, h) }
        val points = if (sharp) 15 else 80
        for (i in 0..points) {
            val x = i / points.toFloat()
            val lift = if (sharp) (if (i % 2 == 0) random.nextFloat() * 0.35f else 0.55f + random.nextFloat() * 0.45f) else (sin(x * 5 + shift) + sin(x * 9 + shift * 2) * 0.35f) / 2.7f + 0.5f
            path.lineTo(x * w, (base - tall * (lift - 0.4f)) * h)
        }
        path.lineTo(w, h)
        paint.color = solid(colour)
        canvas.drawPath(path, paint)
    }

    fun trees(base: Float, colour: Int, layer: Int) {
        val random = Random(layer * 11)
        val step = w * 0.035f * (1 + layer * 0.45f)
        val path = Path().apply { addRect(0f, base * h, w, h, Path.Direction.CW) }
        var x = -step
        while (x < w + step) {
            val tall = h * (0.1f + 0.07f * layer) * (0.55f + random.nextFloat() * 0.6f)
            path.moveTo(x - step * 0.75f, base * h + 2); path.lineTo(x, base * h - tall); path.lineTo(x + step * 0.75f, base * h + 2); path.close()
            x += step * (0.6f + random.nextFloat() * 0.6f)
        }
        paint.color = solid(colour)
        canvas.drawPath(path, paint)
        fill(LinearGradient(0f, base * h, 0f, h, clear(0xE4EEE6, 0), clear(0xE4EEE6, 70 / layer), Shader.TileMode.CLAMP))
    }

    fun stars(count: Int) {
        val random = Random(5)
        repeat(count) {
            paint.color = clear(0xFFFFFF, 90 + random.nextInt(165))
            canvas.drawCircle(random.nextFloat() * w, random.nextFloat() * h * 0.8f, w * 0.0009f * (1 + random.nextInt(3)), paint)
        }
    }

    /** One curtain of light. */
    fun lights(colour: Int) {
        val shift = (colour and 0xFF) / 40f
        val step = w / 220
        for (i in 0..220) {
            val x = i / 220f
            val low = (0.52f + 0.09f * sin(x * 6 + shift) + 0.04f * sin(x * 15 + shift)) * h
            val high = low - h * (0.26f + 0.1f * sin(x * 9 + shift * 2))
            paint.shader = LinearGradient(0f, high, 0f, low, intArrayOf(clear(colour, 0), clear(colour, 95), clear(colour, 0)), floatArrayOf(0f, 0.8f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(i * step, high, (i + 1) * step + 0.5f, low, paint)
        }
        paint.shader = null
    }
}
