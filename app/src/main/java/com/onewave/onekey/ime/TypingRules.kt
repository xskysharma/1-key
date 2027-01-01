package com.onewave.onekey.ime

import android.text.InputType

/** Outer editor rules stay intact while search or translation has its own cursor. */
internal data class FieldMode(val type: Int, val password: Boolean, val literal: Boolean, val noWords: Boolean) {
    val numeric get() = type == InputType.TYPE_CLASS_NUMBER || type == InputType.TYPE_CLASS_PHONE || type == InputType.TYPE_CLASS_DATETIME

    companion object {
        fun from(input: Int): FieldMode {
            val type = input and InputType.TYPE_MASK_CLASS
            val variation = input and InputType.TYPE_MASK_VARIATION
            val password = when (type) {
                InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
                InputType.TYPE_CLASS_TEXT -> when (variation) {
                    InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD -> true
                    else -> false
                }
                else -> false
            }
            val literal = password || type != InputType.TYPE_CLASS_TEXT || when (variation) {
                InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> true
                else -> false
            }
            return FieldMode(type, password, literal, literal || input and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
        }
    }
}

internal data class PreparedCorrection(val ticket: Int, val word: String, val fix: String) {
    fun forWord(current: Int, typed: String) = fix.takeIf { current == ticket && typed == word }
}

// Preserve acronyms, mixed-case names and long identifiers before lowercasing for lookup.
internal fun correctionEligible(word: String): Boolean =
    word.length in 2..48 && (1 until word.length).none { word[it].isUpperCase() || word[it].isDigit() }
