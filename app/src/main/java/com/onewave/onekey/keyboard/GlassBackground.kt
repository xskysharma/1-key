package com.onewave.onekey.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import com.onewave.onekey.settings.Prefs
import java.io.File

/** The user's own photo behind the keys, with the lightest tint that still keeps every key readable. */
object Photo {
    fun file(context: Context) = File(context.filesDir, "background.jpg")

    private var cached: Pair<Pair<Long, Boolean>, Bitmap>? = null

    fun load(context: Context, dark: Boolean): Bitmap? {
        val file = file(context)
        if (!file.exists()) return null
        val stamp = file.lastModified() to dark
        cached?.let { if (it.first == stamp) return it.second }
        return BitmapFactory.decodeFile(file.path)?.let { tame(it, dark) }?.also { cached = stamp to it }
    }

    /**
     * Soften only what would hide the letters: bright spots behind white text,
     * or shadows behind dark text. Colours stay rich, so little tint is needed.
     */
    private fun tame(photo: Bitmap, dark: Boolean): Bitmap {
        val share = minOf(1f, 1000f / maxOf(photo.width, photo.height))
        val (w, h) = maxOf(1, (photo.width * share).toInt()) to maxOf(1, (photo.height * share).toInt())
        val pixels = IntArray(w * h)
        Bitmap.createScaledBitmap(photo, w, h, true).getPixels(pixels, 0, w, 0, 0, w, h)
        val table = FloatArray(256) { y ->
            if (dark) { val to = 86f * (1 - kotlin.math.exp(-y / 70f)); if (y == 0) 1f else to / y } else { val to = 186f + 69f * y / 255f; if (y == 255) 0f else (to - y) / (255f - y) }
        }
        for (i in pixels.indices) {
            val c = pixels[i]
            val (r, g) = (c shr 16 and 255) to (c shr 8 and 255)
            val b = c and 255
            val k = table[(r * 54 + g * 183 + b * 19) shr 8]
            fun move(v: Int) = (if (dark) v * k else v + (255 - v) * k).toInt().coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (move(r) shl 16) or (move(g) shl 8) or move(b)
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    /** The tint strength from 0 to 255 that keeps text contrast at 7 or more over this photo. */
    fun tint(theme: KeyboardTheme, photo: Bitmap, wanted: Int): Int {
        val small = Bitmap.createScaledBitmap(photo, 32, 32, true)
        val pixels = IntArray(32 * 32).also { small.getPixels(it, 0, 32, 0, 0, 32, 32) }
        val hardest = pixels.minBy { Colours.contrast(theme.text, it or (0xFF shl 24)) } or (0xFF shl 24)
        var alpha = wanted.coerceIn(0, 255)
        while (alpha < 255) {
            val board = Colours.over(Colours.withAlpha(theme.backdrop, alpha), hardest)
            if (minOf(Colours.contrast(theme.text, board), Colours.contrast(theme.text, Colours.over(theme.key, board))) >= 7.0) break
            alpha += 5
        }
        return minOf(255, alpha)
    }
}

/** The tinted glass behind the keys, with a soft light in two corners. */
class GlassBackground(private val theme: KeyboardTheme, context: Context? = null) : Drawable() {
    private val grain by lazy { Satin() }
    private val left = Paint(Paint.ANTI_ALIAS_FLAG)
    private val right = Paint(Paint.ANTI_ALIAS_FLAG)
    private val photo = context?.let { c -> Prefs(c).takeIf { it.photo }?.let { Photo.load(c, theme.dark) } }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val place = Matrix()
    private val tint = photo?.let { Colours.withAlpha(theme.backdrop, Photo.tint(theme, it, Prefs(context!!).photoDim * 255 / 100)) } ?: theme.backdrop

    override fun onBoundsChange(bounds: Rect) {
        if (bounds.isEmpty) return
        val reach = maxOf(bounds.width(), bounds.height()) * 0.85f
        left.shader = light(bounds.left.toFloat(), bounds.top.toFloat(), reach, theme.glowLeft)
        right.shader = light(bounds.right.toFloat(), bounds.bottom.toFloat(), reach, theme.glowRight)
        photo?.let {
            val scale = maxOf(bounds.width() / it.width.toFloat(), bounds.height() / it.height.toFloat())
            place.setScale(scale, scale)
            place.postTranslate(bounds.exactCenterX() - it.width * scale / 2, bounds.exactCenterY() - it.height * scale / 2)
        }
    }

    private fun light(x: Float, y: Float, reach: Float, colour: Int) =
        RadialGradient(x, y, reach, colour, Colours.withAlpha(colour, 0), Shader.TileMode.CLAMP)

    override fun draw(canvas: Canvas) {
        photo?.let {
            canvas.save()
            canvas.clipRect(bounds)
            canvas.drawBitmap(it, place, smooth)
            canvas.restore()
        }
        smoothTint.color = tint
        canvas.drawRect(bounds, smoothTint)
        if (photo == null) {
            canvas.drawRect(bounds, left)
            canvas.drawRect(bounds, right)
            if (theme.satin) grain.draw(canvas, bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), 0f)
        }
    }

    private val smoothTint = Paint()

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Required by Drawable")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
