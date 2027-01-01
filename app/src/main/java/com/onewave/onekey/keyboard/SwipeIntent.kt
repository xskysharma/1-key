package com.onewave.onekey.keyboard

import kotlin.math.hypot

/** Scale gesture classification to physical key geometry; short thumb drift stays a tap. */
internal object SwipeIntent {
    fun anchor(path: FloatArray, i: Int, x: Float, y: Float, w: Float, h: Float) {
        if (w <= 0 || h <= 0) return
        val dx = x - path[i]
        val dy = y - path[i + 1]
        val distance = hypot(dx / w, dy / h)
        if (distance >= 0.42f) return
        val pull = 0.65f * (1f - distance / 0.42f)
        path[i] += pull * dx
        path[i + 1] += pull * dy
    }

    fun isGlide(dx: Float, dy: Float, travelled: Float, keyWidth: Float, rowHeight: Float, samples: Int, otherLetter: Boolean): Boolean {
        if (!otherLetter || keyWidth <= 0f || rowHeight <= 0f) return false
        val relative = hypot(dx / keyWidth, dy / rowHeight)
        val minimum = if (samples >= 3) 0.70f else 0.90f
        return relative >= minimum && travelled >= minOf(keyWidth, rowHeight) * 0.62f
    }
}
