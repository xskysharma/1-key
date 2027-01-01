package com.onewave.onekey.keyboard

import android.graphics.Rect
import android.os.Bundle
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper

/** Lets TalkBack and switch control read and press each key, although the keys are drawn as one picture. */
class KeyReader(private val view: KeyboardView, private val press: (Key) -> Unit) : ExploreByTouchHelper(view) {
    private fun keys() = view.board.rows.flatten()

    override fun getVirtualViewAt(x: Float, y: Float): Int = keys().indexOf(view.board.keyAt(x, y)).let { if (it < 0) INVALID_ID else it }

    override fun getVisibleVirtualViews(ids: MutableList<Int>) { ids += keys().indices }

    override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
        val key = keys().getOrNull(id)
        node.contentDescription = key?.let(::name) ?: "Key"
        node.className = "android.widget.Button"
        node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
        @Suppress("DEPRECATION")
        node.setBoundsInParent(key?.let { Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) } ?: Rect(0, 0, 1, 1))
    }

    override fun onPerformActionForVirtualView(id: Int, action: Int, arguments: Bundle?): Boolean {
        val key = keys().getOrNull(id)
        if (action != AccessibilityNodeInfoCompat.ACTION_CLICK || key == null) return false
        press(key)
        return true
    }

    private fun name(key: Key) = when (key.kind) {
        Kind.TEXT -> view.shown(key).let { NAMES[it] ?: if (it != it.lowercase()) "Capital $it" else it }
        Kind.SHIFT -> if (view.capsLock) "Caps lock on" else if (view.shifted) "Shift on" else "Shift"
        Kind.DELETE -> "Delete"
        Kind.SPACE -> "Space, ${view.spaceLabel}"
        Kind.ENTER -> view.enterLabel.ifEmpty { "New line" }
        Kind.EMOJI -> "Emoji"
        Kind.SYMBOLS -> "Numbers and symbols"
        Kind.MORE_SYMBOLS -> "More symbols"
        Kind.LETTERS -> "Letters"
        Kind.NUMPAD -> "Number pad"
    }

    private companion object {
        val NAMES = mapOf(HALF_SPACE to "Half-space", "." to "Full stop", "," to "Comma", "?" to "Question mark", "!" to "Exclamation mark", "'" to "Apostrophe", "\"" to "Quotation mark", ":" to "Colon", ";" to "Semicolon", "-" to "Hyphen", "(" to "Open bracket", ")" to "Close bracket", "•" to "Bullet", "|" to "Vertical bar", "।" to "Danda")
    }
}
