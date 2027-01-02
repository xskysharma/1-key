package com.onewave.onekey.keyboard

import kotlin.math.abs

/** A bounded, session-local model of confident touches. No typed words or touch history. */
internal class TouchProfile {
    private data class Offset(var x: Float = 0f, var y: Float = 0f, var count: Int = 0)
    private val offsets = HashMap<String, Offset>()
    private fun id(layout: String, b: Board, k: Key) =
        "$layout:${b.rows.size}:${b.rows.indexOfFirst { k in it }}:${k.text}"
    fun clear() { offsets.clear() }
    private fun letter(k: Key) = k.kind == Kind.TEXT && k.text.any { it.isLetter() }

    fun observe(b: Board, layout: String, k: Key, x: Float, y: Float) {
        if (!letter(k) || b.keyWidth <= 0f || b.rowHeight <= 0f || b.touchAt(x, y) !== k) return
        val dx = (x - k.centreX) / b.keyWidth
        val dy = (y - k.centreY) / b.rowHeight
        // Only learn from confident central taps; never reinforce a guessed neighbour.
        if (abs(dx) > 0.29f || abs(dy) > 0.29f) return
        val name = id(layout, b, k)
        if (offsets.size >= 600 && !offsets.containsKey(name)) return
        val o = offsets.getOrPut(name) { Offset() }
        val rate = if (o.count < 20) 1f / (o.count + 1) else 0.035f
        o.x = (o.x + (dx - o.x) * rate).coerceIn(-0.14f, 0.14f)
        o.y = (o.y + (dy - o.y) * rate).coerceIn(-0.12f, 0.12f)
        o.count = minOf(o.count + 1, 500)
    }

    fun choose(b: Board, layout: String, x: Float, y: Float): Key? {
        val original = b.touchAt(x, y) ?: return null
        if (!letter(original) || offsets.isEmpty()) return original
        val dx = (x - original.centreX) / b.keyWidth
        val dy = (y - original.centreY) / b.rowHeight
        if (abs(dx) < 0.35f && abs(dy) < 0.35f) return original
        fun score(k: Key): Float {
            val o = offsets[id(layout, b, k)]?.takeIf { it.count >= 12 }
            val a = (x - k.centreX) / b.keyWidth - (o?.x ?: 0f)
            val z = (y - k.centreY) / b.rowHeight - (o?.y ?: 0f)
            return a * a + z * z
        }
        // Only immediate neighbours and ordinary gutters; no split crossing or control keys.
        val candidate = b.rows.asSequence().flatten().filter { k ->
            letter(k) && abs(x - k.centreX) <= b.keyWidth * 0.65f &&
                abs(y - k.centreY) <= b.rowHeight * 0.65f
        }.minByOrNull(::score) ?: return original
        val trained = listOf(candidate, original).any { (offsets[id(layout, b, it)]?.count ?: 0) >= 12 }
        return if (trained && score(candidate) + 0.035f < score(original)) candidate else original
    }
}
