package com.onewave.onekey.keyboard

import kotlin.math.hypot

/** Scale gesture classification to physical key geometry; short thumb drift stays a tap. */
internal object SwipeIntent {
    fun isGlide(dx: Float, dy: Float, travelled: Float, keyWidth: Float, rowHeight: Float, samples: Int, otherLetter: Boolean): Boolean {
        if (!otherLetter || keyWidth <= 0f || rowHeight <= 0f) return false
        val relative = hypot(dx / keyWidth, dy / rowHeight)
        val minimum = if (samples >= 3) 0.70f else 0.90f
        return relative >= minimum && travelled >= minOf(keyWidth, rowHeight) * 0.62f
    }
}
