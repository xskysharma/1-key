package com.onewave.onekey.panels

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.onewave.onekey.keyboard.Fonts
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.keyboard.IconDrawable
import com.onewave.onekey.keyboard.KeyboardTheme

/** Small building blocks that give every panel the same glass look. */
class Ui(val context: Context, val theme: KeyboardTheme) {
    val density = context.resources.displayMetrics.density
    fun px(dp: Number) = (dp.toFloat() * density).toInt()

    /** A rounded glass shape with a fine edge, matching the keys. */
    fun glass(radius: Number = 14, fill: Int = theme.key, edge: Boolean = true): Drawable =
        RippleDrawable(
            ColorStateList.valueOf(theme.pressedKey),
            GradientDrawable().apply {
                cornerRadius = radius.toFloat() * density
                if (theme.satin && (fill ushr 24) == 255 && fill != theme.fill) {
                    val top = com.onewave.onekey.keyboard.Colours.over(0x0BFFFFFF, fill)
                    val bottom = com.onewave.onekey.keyboard.Colours.over(0x08000000, fill)
                    orientation = GradientDrawable.Orientation.TOP_BOTTOM
                    colors = intArrayOf(top, bottom)
                } else setColor(fill)
                if (edge) setStroke(maxOf(1, px(0.8)), theme.edge)
            },
            GradientDrawable().apply { cornerRadius = radius.toFloat() * density; setColor(-1) },
        )

    fun iconButton(
        icon: Icon, label: String, size: Number = 22, colour: Int = theme.text,
        background: Drawable? = glass(20, 0, edge = false), onClick: () -> Unit,
    ) = ImageView(context).apply {
        setImageDrawable(IconDrawable(icon, px(size), colour))
        scaleType = ImageView.ScaleType.CENTER
        contentDescription = label
        this.background = background
        tap(onClick)
    }

    fun text(value: String, sp: Number = 15, colour: Int = theme.text, bold: Boolean = false) = TextView(context).apply {
        text = value
        textSize = sp.toFloat()
        setTextColor(colour)
        typeface = context.let { if (bold) Fonts.medium(it) else Fonts.regular(it) }
    }

    fun oneLine(view: TextView) = view.apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }

    fun chip(value: String, selected: Boolean = false, onClick: () -> Unit) =
        text(value, 14, if (selected) theme.onFill else theme.text, bold = selected).apply {
            gravity = Gravity.CENTER
            setPadding(px(14), 0, px(14), 0)
            maxLines = 1
            background = glass(18, if (selected) theme.fill else theme.key)
            tap(onClick)
        }

    fun row(vararg views: View) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        views.forEach(::addView)
    }

    fun column(vararg views: View) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        views.forEach(::addView)
    }

    private fun View.tap(onClick: () -> Unit) = setOnClickListener {
        it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
        onClick()
    }
}

const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

fun <V : View> V.sized(width: Int, height: Int, weight: Float = 0f, margin: Int = 0): V = apply {
    layoutParams = LinearLayout.LayoutParams(width, height, weight).apply { setMargins(margin, margin, margin, margin) }
}
