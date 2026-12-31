package com.onewave.onekey.keyboard

import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Soft rings whose edges ripple like water. Shared by the welcome and voice screens. */
class Waves {
    private val path = Path()

    /**
     * One closed ring. [layer] gives each ring its own rhythm, [time] is in
     * seconds and [swell] is how far the edge moves away from [radius].
     */
    fun ring(x: Float, y: Float, radius: Float, swell: Float, time: Float, layer: Int): Path {
        path.rewind()
        for (i in 0 until POINTS) {
            val a = i * 2 * PI.toFloat() / POINTS
            val turn = if (layer % 2 == 0) time else -time
            val wave = sin(a * (3 + layer) + turn * 1.7f + layer) * 0.6f + sin(a * (2 + layer) - turn * 1.1f + layer * 2) * 0.4f
            val r = radius + swell * wave
            if (i == 0) path.moveTo(x + r * cos(a), y + r * sin(a)) else path.lineTo(x + r * cos(a), y + r * sin(a))
        }
        path.close()
        return path
    }

    private companion object { const val POINTS = 120 }
}
