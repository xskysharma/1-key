package com.onewave.onekey.keyboard

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.core.graphics.PathParser

/** 1-key's own line icons, drawn on a 24 by 24 grid. */
enum class Icon(internal val data: String) {
    TOOLS("M5,5h4.5v4.5h-4.5zM14.5,5h4.5v4.5h-4.5zM5,14.5h4.5v4.5h-4.5zM16.75,14v5.5M14,16.75h5.5"),
    CLOSE("M6.5,6.5L17.5,17.5M17.5,6.5L6.5,17.5"),
    BACK("M19,12H5.5M11,6L5,12L11,18"),
    CLIPBOARD("M8.5,5.5H7A1.5,1.5 0 0 0 5.5,7V18.5A1.5,1.5 0 0 0 7,20H17A1.5,1.5 0 0 0 18.5,18.5V7A1.5,1.5 0 0 0 17,5.5H15.5M9,4H15V7.5H9ZM9,12H15M9,15.5H13"),
    TRANSLATE("M4,6H13M8.5,4V6M11,6C10.5,9.5 8,12.5 4.5,14M6,9C7,11.5 9,13 11.5,14M12.5,20L16.5,10.5L20.5,20M14,17H19"),
    SETTINGS("M4,7H13M17,7H20M4,17H7M11,17H20M15,7m-2,0a2,2 0 1 0 4,0a2,2 0 1 0 -4,0M9,17m-2,0a2,2 0 1 0 4,0a2,2 0 1 0 -4,0M4,12H20"),
    VOICE_WAVE("M4,10V14M8,7V17M12,4.5V19.5M16,8V16M20,10V14"),
    MIC("M12,4A2.75,2.75 0 0 0 9.25,6.75V11.5A2.75,2.75 0 0 0 14.75,11.5V6.75A2.75,2.75 0 0 0 12,4ZM6,11.5A6,6 0 0 0 18,11.5M12,17.5V20.5"),
    SEARCH("M10.5,10.5m-5.5,0a5.5,5.5 0 1 0 11,0a5.5,5.5 0 1 0 -11,0M14.75,14.75L19.5,19.5"),
    ORBIT("M18.8,8.2C20.5,12.4 17.7,17.8 13.4,19.1C8.5,20.6 4.2,17.2 4.2,12.1C4.2,7.5 7.9,4.2 12.3,4.2C14,4.2 15.6,4.7 16.9,5.7M7.4,12.1A4.6,4.6 0 0 1 16.6,12.1A4.6,4.6 0 0 1 7.4,12.1M19.1,3.5V7.3M17.2,5.4H21"),
    MARKDOWN("M3.5,6.5H20.5V17.5H3.5ZM6.5,14.5V9.5L9,12L11.5,9.5V14.5M16.5,9.5V14.5M14.5,12.7L16.5,14.7L18.5,12.7"),
    GRAMMAR("M4,17L8.5,6L13,17M5.7,13H11.3M14.5,16.5L16.8,19L21,13.5"),
    EMOJI("M12,12m-8,0a8,8 0 1 0 16,0a8,8 0 1 0 -16,0M9,9.5V10M15,9.5V10M8.2,13.8A4.4,4.4 0 0 0 15.8,13.8"),
    EDIT("M12,5V19M9.5,5H14.5M9.5,19H14.5M6.5,9L3.5,12L6.5,15M17.5,9L20.5,12L17.5,15"),
    THEME("M12,4A8,8 0 0 0 12,20C13.5,20 14,19 13.5,17.8C13,16.5 13.8,15.5 15.2,15.5H17A3,3 0 0 0 20,12.4C20,7.6 16.4,4 12,4ZM8,11V11.1M11,7.9V8M15.5,8.9V9"),
    ONE_HAND("M9,3.5H16A1.5,1.5 0 0 1 17.5,5V19A1.5,1.5 0 0 1 16,20.5H9A1.5,1.5 0 0 1 7.5,19V5A1.5,1.5 0 0 1 9,3.5ZM10.5,13H14.5M10.5,16.5H14.5"),
    FLOAT("M4,5H20V13H4ZM7,9H17M9,17.5H20M4,17.5H5.5"),
    RESIZE("M5,10V5H10M19,14V19H14M5,5L10.5,10.5M19,19L13.5,13.5"),
    INCOGNITO("M4,11H20M7,11L8.5,5.5H15.5L17,11M7.8,16m-2.6,0a2.6,2.6 0 1 0 5.2,0a2.6,2.6 0 1 0 -5.2,0M16.2,16m-2.6,0a2.6,2.6 0 1 0 5.2,0a2.6,2.6 0 1 0 -5.2,0M10.4,15.5H13.6"),
    SCRIPT("M4,6H12M8,6V14M4.5,10H8M15,10.5L18,7.5L21,10.5M18,7.5V15.5M4,18.5H20"),
    SHORTCUT("M13,3.5L6,13.5H11.5L10.5,20.5L18,10H12.5Z"),
    PIN("M9,4H15L14,10L17.5,13.5H6.5L10,10ZM12,13.5V20"),
    BIN("M5,7H19M9.5,7V4.5H14.5V7M7,7L8,19.5H16L17,7M10.5,10.5V16M13.5,10.5V16"),
    COPY("M9,9H19V19H9ZM15,9V5H5V15H9"),
    CUT("M6,17.5m-2.5,0a2.5,2.5 0 1 0 5,0a2.5,2.5 0 1 0 -5,0M18,17.5m-2.5,0a2.5,2.5 0 1 0 5,0a2.5,2.5 0 1 0 -5,0M7.5,15.5L16,4M16.5,15.5L8,4"),
    PASTE("M7,5.5H5.5V20H13M9,4H15V7.5H9ZM17,5.5H18.5V10M11.5,11.5H20V20H11.5Z"),
    SELECT_ALL("M5,8V5H8M16,5H19V8M19,16V19H16M8,19H5V16M9,9H15V15H9Z"),
    UNDO("M8.5,5L4.5,9L8.5,13M4.5,9H14.5A5,5 0 0 1 14.5,19H9"),
    REDO("M15.5,5L19.5,9L15.5,13M19.5,9H9.5A5,5 0 0 0 9.5,19H15"),
    LEFT("M14.5,6L8.5,12L14.5,18"),
    INSERT("M4,12H20M13,5L20,12L13,19"),
    RIGHT("M9.5,6L15.5,12L9.5,18"),
    UP("M6,14.5L12,8.5L18,14.5"),
    DOWN("M6,9.5L12,15.5L18,9.5"),
    HOME("M17.5,6L11.5,12L17.5,18M6.5,6V18"),
    END("M6.5,6L12.5,12L6.5,18M17.5,6V18"),
    SWAP("M4.5,8.5H18M14.5,5L18,8.5L14.5,12M19.5,15.5H6M9.5,12L6,15.5L9.5,19"),
    ENTER("M19,6V12.5A1.5,1.5 0 0 1 17.5,14H5.5M9.5,9.5L5,14L9.5,18.5"),
    DOWNLOAD("M12,4.5V15M7.5,10.5L12,15L16.5,10.5M5,19H19"),
    BOOK("M12,7C10,5.4 7.5,4.9 4,5V17.5C7.5,17.4 10,17.9 12,19.5C14,17.9 16.5,17.4 20,17.5V5C16.5,4.9 14,5.4 12,7ZM12,7V19.5"),
    SPARK("M12,4L13.8,10.2L20,12L13.8,13.8L12,20L10.2,13.8L4,12L10.2,10.2Z"),
    SOUND("M4.5,9.5H8L12.5,5.5V18.5L8,14.5H4.5ZM15.5,9A4,4 0 0 1 15.5,15M18,6.5A7.5,7.5 0 0 1 18,17.5"),
    NUMBERS("M5,9.5L7,8V16M10.5,9.5A2,2 0 1 1 14,11L10.5,16H14.5M17,8H20.5L18.5,11A2.5,2.5 0 1 1 17,15.3"),
    INFO("M12,12m-8,0a8,8 0 1 0 16,0a8,8 0 1 0 -16,0M12,11V16M12,8V8.1"),
    KEYBOARD("M3.5,7H20.5V17.5H3.5ZM7,10.3V10.4M10.3,10.3V10.4M13.7,10.3V10.4M17,10.3V10.4M8,14.2H16"),
    CHECK("M5,12.5L10,17.5L19.5,7"),
    GLOBE("M12,12m-8,0a8,8 0 1 0 16,0a8,8 0 1 0 -16,0M4,12H20M12,4C9,7 9,17 12,20M12,4C15,7 15,17 12,20"),
    LOCK("M6.5,11H17.5V20H6.5ZM8.5,11V8A3.5,3.5 0 0 1 15.5,8V11M12,14.5V16.5"),
    CLOCK("M12,12m-8,0a8,8 0 1 0 16,0a8,8 0 1 0 -16,0M12,7.5V12L15,14"),
    DELETE("M3.5,12L8.5,6.5H20V17.5H8.5ZM12,10L16,14M16,10L12,14"),
    STICKER("M6.5,4.5H17.5A2,2 0 0 1 19.5,6.5V13L13,19.5H6.5A2,2 0 0 1 4.5,17.5V6.5A2,2 0 0 1 6.5,4.5ZM13,19.5V15A2,2 0 0 1 15,13H19.5M9,9V9.5M14.5,9V9.5"),
    GIF("M4,6H20V18H4ZM10,10.2A2,2 0 1 0 10,13.8V12.2H9M12.5,10V14M15,14V10H17.5M15,12H17"),
    LEAF("M12,20V12M12,15C7,15 5,12 5,7C10,7 12,10 12,15ZM12,13C12,9 14,6.5 19,6.5C19,11 17,13 12,13Z"),
    FOOD("M5,11H19A7,7 0 0 1 5,11ZM9,20H15M9,7V4.5M12,7.5V4M15,7V4.5"),
    CAR("M5,12L7,6.5H17L19,12V17.5H5ZM5,12H19M8,17.5V19.5M16,17.5V19.5M8,14.8V15M16,14.8V15"),
    BALL("M12,12m-8,0a8,8 0 1 0 16,0a8,8 0 1 0 -16,0M12,8.5L15.5,11L14.2,15H9.8L8.5,11ZM12,4V8.5M15.5,11L19.5,9.5M14.2,15L17,18.5M9.8,15L7,18.5M8.5,11L4.5,9.5"),
    BULB("M9.5,17H14.5M10,20H14M9.5,17C9.5,14 6.5,13 6.5,9.5A5.5,5.5 0 0 1 17.5,9.5C17.5,13 14.5,14 14.5,17"),
    SYMBOL("M12,19.5L5,12.5A4.2,4.2 0 0 1 12,7.5A4.2,4.2 0 0 1 19,12.5Z"),
    FLAG("M6,20V4.5M6,5H18L15.5,9L18,13H6"),
    PERSON("M12,8m-3.5,0a3.5,3.5 0 1 0 7,0a3.5,3.5 0 1 0 -7,0M5,19.5C5.5,15.5 8,14 12,14C16,14 18.5,15.5 19,19.5"),
    MORE("M9.5,6L15.5,12L9.5,18"),
    OPEN("M14,5H19V10M19,5L11.5,12.5M10,6.5H7A2,2 0 0 0 5,8.5V17A2,2 0 0 0 7,19H15.5A2,2 0 0 0 17.5,17V14"),
    ;

    val path: Path by lazy { PathParser.createPathFromPathData(data) }
}

/** Unified, font-independent emoji mark, with accessible ink on both light and dark themes. */
internal object SmileGlyph {
    fun draw(canvas: Canvas, paint: Paint, x: Float, y: Float, r: Float, colour: Int) {
        val ink = colour or (0xFF shl 24)
        val black = 0xFF101216.toInt()
        val white = 0xFFF8F9FC.toInt()
        paint.style = Paint.Style.FILL
        paint.color = ink
        canvas.drawCircle(x, y, r, paint)
        paint.color = if (Colours.contrast(ink, black) >= Colours.contrast(ink, white)) black else white
        canvas.drawCircle(x - r * 0.32f, y - r * 0.22f, r * 0.115f, paint)
        canvas.drawCircle(x + r * 0.32f, y - r * 0.22f, r * 0.115f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = r * 0.125f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawArc(x-r*0.39f, y-r*0.13f, x+r*0.39f, y+r*0.44f, 25f, 130f, false, paint)
        paint.style = Paint.Style.FILL
    }
}

class IconDrawable(private val icon: Icon, private val size: Int, private val colour: Int) : Drawable() {
    private val scaled = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = colour
    }

    override fun onBoundsChange(b: android.graphics.Rect) {
        val scale = minOf(b.width(), b.height()) / 24f
        paint.strokeWidth = 1.7f * scale
        icon.path.transform(Matrix().apply { setScale(scale, scale); postTranslate(b.exactCenterX() - 12 * scale, b.exactCenterY() - 12 * scale) }, scaled)
    }

    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size
    override fun draw(canvas: Canvas) {
        if (icon == Icon.EMOJI) {
            SmileGlyph.draw(canvas, paint, bounds.exactCenterX(), bounds.exactCenterY(), minOf(bounds.width(), bounds.height()) * 0.40f, colour)
        } else canvas.drawPath(scaled, paint)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter }

    @Deprecated("Required by Drawable")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
