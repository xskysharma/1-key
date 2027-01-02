package com.onewave.onekey.panels

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.content.FileProvider
import java.io.File
import java.io.OutputStream

internal object Reactions {
    val faces = listOf("😂","🥰","😍","🥳","😭","🙏","👍","🔥","❤️","👏","😎","🤔","🤗","😅","🤩","💯","✨","🎉","🙌","😊")
    private val searchable = listOf(
        "laugh funny hilarious haha lol", "love cute adore", "love heart eyes crush",
        "party celebrate birthday congratulations yay", "sad cry tears upset", "pray sorry thanks please grateful",
        "yes agree approval like good", "fire awesome hot", "heart love affection", "clap well done congratulations",
        "cool sunglasses", "think question hmm", "hug comfort support", "awkward sorry late sweat",
        "star excited amazing", "hundred perfect agree", "sparkle magic special", "celebrate party confetti",
        "celebrate cheers hands congratulations", "happy smile thanks"
    )
    fun search(query: String): List<String> {
        val exact = query.trim()
        if (exact in faces) return listOf(exact)
        val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter(String::isNotBlank)
        if (words.isEmpty()) return faces
        return faces.filterIndexed { i, face -> words.any { part -> searchable[i].split(' ').any { it.startsWith(part) } || face.contains(part) } }
    }
    @Synchronized fun file(context: Context, face: String, animated: Boolean): File {
        val id = faces.indexOf(face)
        require(id >= 0)
        val dir = File(context.cacheDir, "reactions").apply { mkdirs() }
        val file = File(dir, "v2-$id." + if (animated) "gif" else "png")
        if (!file.isFile) {
            val temp = File(dir, "render.tmp")
            val size = 144
            val image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(image)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = if (animated) 90f else 112f; textAlign = Paint.Align.CENTER }
            fun draw(offset: Int) {
                image.eraseColor(if (animated) 0xffe1eaff.toInt() else 0)
                canvas.drawText(face, size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2 + offset, paint)
            }
            temp.outputStream().buffered().use { out ->
                if (animated) {
                    val pixels = IntArray(size * size)
                    ReactionGif.encode(out, size) { offset ->
                        draw(offset)
                        image.getPixels(pixels, 0, size, 0, 0, size, size)
                        pixels
                    }
                } else { draw(0); check(image.compress(Bitmap.CompressFormat.PNG, 100, out)) }
            }
            image.recycle()
            check(temp.renameTo(file))
        }
        return file
    }
    fun create(context: Context, face: String, animated: Boolean): android.net.Uri =
        FileProvider.getUriForFile(context, context.packageName + ".reactions", file(context, face, animated))
}

// Small offline loops. Reset the GIF dictionary before code widths grow past nine bits.
internal object ReactionGif {
    fun encode(out: OutputStream, size: Int, frame: (Int) -> IntArray) {
        fun bytes(vararg values: Int) = values.forEach { out.write(it) }
        fun short(n: Int) = bytes(n, n shr 8)
        out.write("GIF89a".toByteArray())
        short(size); short(size); bytes(247, 0, 0)
        repeat(256) { bytes((it shr 5) * 255 / 7, (it shr 2 and 7) * 255 / 7, (it and 3) * 85) }
        bytes(33, 255, 11); out.write("NETSCAPE2.0".toByteArray()); bytes(3, 1, 0, 0, 0)
        for (offset in listOf(13, 4, -5, -11, -13, -11, -5, 4)) {
            bytes(33, 249, 4, 4, 8, 0, 0, 0, 44, 0, 0, 0, 0)
            short(size); short(size); bytes(0, 8)
            val data = java.io.ByteArrayOutputStream()
            var buffer = 0
            var bits = 0
            fun code(n: Int) {
                buffer = buffer or (n shl bits)
                bits += 9
                while (bits >= 8) { data.write(buffer); buffer = buffer ushr 8; bits -= 8 }
            }
            frame(offset).forEachIndexed { i, rgb ->
                if (i % 200 == 0) code(256)
                code((rgb shr 16 and 224) or (rgb shr 11 and 28) or (rgb shr 6 and 3))
            }
            code(257)
            if (bits > 0) data.write(buffer)
            val block = data.toByteArray()
            for (i in block.indices step 255) {
                val length = minOf(255, block.size - i)
                out.write(length); out.write(block, i, length)
            }
            out.write(0)
        }
        out.write(59)
    }
}

/** Decode and animate the exact cached GIF that will be committed to the receiving app.
 * The generation work is off the UI thread; detach cancels work, invalidation and decode callbacks.
 */
@Suppress("DEPRECATION")
internal class ReactionPreview(private val ui: Ui, private val face: String, private val animated: Boolean,
                               private val cachedFile: File? = null, click: () -> Unit) : android.view.View(ui.context) {
    private var movie: android.graphics.Movie? = null
    private var picture: Bitmap? = null
    private var generation = 0
    private var task: java.util.concurrent.Future<*>? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = ui.theme.text; textAlign = Paint.Align.CENTER; textSize = ui.px(28).toFloat()
    }
    init {
        contentDescription = "$face " + if (animated) "animated GIF" else "sticker"
        background = ui.glass(14, ui.theme.key)
        isFocusable = true
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP); click() }
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val revision = ++generation
        val context = context.applicationContext
        task = executor.submit {
            if (Thread.currentThread().isInterrupted) return@submit
            val file = runCatching { (cachedFile ?: Reactions.file(context, face, animated)) }.getOrNull() ?: return@submit
            val loop = if (animated) android.graphics.Movie.decodeFile(file.path) else null
            val image = if (animated) null else android.graphics.BitmapFactory.decodeFile(file.path)
            post {
                if (revision == generation && isAttachedToWindow) {
                    movie = loop
                    picture = image
                    invalidate()
                } else image?.recycle()
            }
        }
    }
    override fun onDetachedFromWindow() {
        generation++
        task?.cancel(true)
        task = null
        movie = null
        picture = null
        super.onDetachedFromWindow()
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val loop = movie
        val image = picture
        if (loop == null && image == null) {
            canvas.drawText(if (cachedFile != null) "GIF" else face, width / 2f, height / 2f - (paint.ascent() + paint.descent()) / 2, paint)
            return
        }
        val w = (loop?.width() ?: image!!.width).coerceAtLeast(1)
        val h = (loop?.height() ?: image!!.height).coerceAtLeast(1)
        val scale = minOf((width - ui.px(8)).coerceAtLeast(1).toFloat() / w, (height - ui.px(8)).coerceAtLeast(1).toFloat() / h)
        val save = canvas.save()
        canvas.translate((width - w * scale) / 2, (height - h * scale) / 2)
        canvas.scale(scale, scale)
        if (loop != null) {
            loop.setTime((android.os.SystemClock.uptimeMillis() % loop.duration().coerceAtLeast(1)).toInt())
            loop.draw(canvas, 0f, 0f)
            if (isShown && isAttachedToWindow) postInvalidateDelayed(65)
        } else if (image != null) canvas.drawBitmap(image, null, android.graphics.Rect(0, 0, w, h), paint)
        canvas.restoreToCount(save)
    }
    companion object {
        private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
    }
}
