package com.onewave.onekey.panels

internal object EmojiGrid {
    fun cellDp(density: String) = when (density) {
        "compact" -> 42
        "large" -> 56
        else -> 48
    }
    fun columns(widthDp: Int, density: String) = (widthDp / cellDp(density)).coerceIn(1, 20)
    fun faceSpans(columns: Int, short: Int, long: Int): List<Int> =
        listOf(short to columns / 2, long to columns / 4).flatMap { (size, fit) ->
            val across = fit.coerceIn(1, columns)
            List(size) { columns / across + if (it % across < columns % across) 1 else 0 }
        }
}
