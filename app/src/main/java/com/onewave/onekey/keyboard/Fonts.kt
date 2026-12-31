package com.onewave.onekey.keyboard

import android.content.Context
import android.graphics.Typeface
import com.onewave.onekey.R

/** Figtree for Latin letters. Android fills in every other script by itself. */
object Fonts {
    private val kept = HashMap<Int, Typeface>()

    fun regular(context: Context) = get(context, R.font.figtree_regular)
    fun medium(context: Context) = get(context, R.font.figtree_medium)

    private fun get(context: Context, id: Int) = kept.getOrPut(id) { runCatching { context.resources.getFont(id) }.getOrDefault(Typeface.DEFAULT) }
}
