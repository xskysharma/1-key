package com.onewave.onekey.ime

import android.text.InputType

/** Outer editor rules stay intact while search or translation has its own cursor. */
internal data class FieldMode(val type: Int, val password: Boolean, val literal: Boolean, val noWords: Boolean) {
    val numeric get() = type == InputType.TYPE_CLASS_NUMBER || type == InputType.TYPE_CLASS_PHONE || type == InputType.TYPE_CLASS_DATETIME

    companion object {
        fun from(input: Int, hint: String = "", compatible: Boolean = false): FieldMode {
            val type = input and InputType.TYPE_MASK_CLASS
            val variation = input and InputType.TYPE_MASK_VARIATION
            val password = Sensitive.field(hint) || when (type) {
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
            return FieldMode(type, password, literal, literal || !compatible && input and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
        }
    }
}

internal data class PreparedCorrection(val ticket: Int, val word: String, val fix: String) {
    fun forWord(current: Int, typed: String) = fix.takeIf { current == ticket && typed == word }
}

// Preserve acronyms, mixed-case names and long identifiers before lowercasing for lookup.
internal fun correctionEligible(word: String): Boolean =
    word.length in 2..48 && (1 until word.length).none { word[it].isUpperCase() || word[it].isDigit() }


internal object Sensitive {
    private val label = Regex("""(?i)(?:\botp\b|one[ _-]?time|pass[ _-]?(?:word|code)|\bpin\b|(?:verification|login|security|auth|sms|confirmation|2fa)[ _-]?(?:code|pin)|\bcvv\b|\bcvc\b|totp|otp(?:input|code|field))""")
    private val digits = Regex("""(?<!\p{Nd})\p{Nd}(?:[ -]?\p{Nd}){3,7}(?!\p{Nd})""")
    fun field(hint: String) = label.containsMatchIn(hint.replace('_', ' '))
    fun code(text: String): Boolean {
        val trimmed = text.trim()
        return digits.containsMatchIn(trimmed) && (field(trimmed) || Regex("""(?i)\bcode\b""").containsMatchIn(trimmed) || trimmed.all { it.isDigit() || it == ' ' || it == '-' })
    }
}

internal object Writing {
    private val spoken = Regex("""(?i)\b(new paragraph|new line|question mark|exclamation mark|full stop|comma)\b""")
    private val marks = mapOf("new paragraph" to "\n\n", "new line" to "\n", "question mark" to "?",
        "exclamation mark" to "!", "full stop" to ".", "comma" to ",")
    fun dictation(text: String): String {
        if (!spoken.containsMatchIn(text)) return text
        val clean = spoken.replace(text) { marks.getValue(it.value.lowercase()) }
        return clean.replace(Regex(""" +([,.?!\n])"""), "$1").replace(Regex("""\n +"""), "\n")
            .replace(Regex("""([?!.])\.+"""), "$1")
            .replace(Regex("""(^|[.!?]\s+|\n)([a-z])""")) { it.groupValues[1] + it.groupValues[2].uppercase() }
    }
    fun tidy(text: String) = text.lines().joinToString("\n") { line ->
        line.trim().replace(Regex("""[ \t]+"""), " ").replace(Regex(""" +([,!?;:])"""), "$1")
            .replace(Regex("""([,!?;:])(?=[a-zA-Z])"""), "$1 ")
    }
    fun shorten(text: String) = tidy(text).replace(Regex("(?i)\\bin order to\\b"), "to")
        .replace(Regex("(?i)\\bat this point in time\\b"), "now")
        .replace(Regex("(?i)\\bdue to the fact that\\b"), "because")
        .replace(Regex("(?i)\\bas soon as possible\\b"), "soon")
        .replaceFirstChar { it.uppercase() }
}

internal object ChatWords {
    private val following = mapOf(
        "kaise" to "ho hain hai", "kya" to "kar hua hai", "kar" to "rahe raha rahi",
        "rahe" to "ho hain the", "raha" to "hoon hai tha", "rahi" to "hoon hai thi",
        "aap" to "kaise kya kab", "tum" to "kya kaise kab", "main" to "bhi abhi ghar",
        "bahut" to "accha achha badhiya", "mujhe" to "bhi nahi laga", "ghar" to "par ja aa",
        "kal" to "milte subah ka", "ho" to "kya na tum", "milte" to "hain hai kal",
        "kahan" to "ho hai ja", "nahi" to "hai pata hua", "theek" to "hai hoon ho",
        "koi" to "baat nahi bhi", "baat" to "nahi kar hai", "aa" to "raha rahi gaya",
        "pata" to "hai nahi tha", "abhi" to "tak aa nahi", "kuch" to "nahi bhi aur"
    )
    private val common = "accha achha abhi aap bahut bhai bilkul dhanyavaad ghar haan hai hain hoon jaana kaise kahan kar kya kyun main milte mujhe nahi phir please raha rahi rahe thik theek thoda tum yaar zaroor".split(' ')
    fun predict(context: String, prefix: String): String? {
        val next = following[context.substringAfterLast(' ').lowercase()]?.split(' ').orEmpty()
        return next.firstOrNull { it.startsWith(prefix) && it != prefix }
            ?: if (prefix.length >= 2) common.firstOrNull { it.startsWith(prefix) && it != prefix } else null
    }
}

/** Main thread only. A suggestion may be superseded, a typed gesture may not. */
internal class GlideQueue {
    private val waiting = ArrayDeque<() -> Unit>()
    private var serial = 0L
    var pending = false
        private set

    fun defer(action: () -> Unit) { waiting.addLast(action) }
    fun start(): Long { pending = true; return ++serial }
    fun cancel() { serial++; pending = false; waiting.clear() }
    fun finish(token: Long, insert: () -> Unit) {
        if (token != serial || !pending) return
        pending = false
        try { insert() } finally {
            while (!pending && waiting.isNotEmpty()) waiting.removeFirst().invoke()
        }
    }
}

internal fun sentenceStart(prefix: CharSequence?): Boolean {
    if (prefix == null) return false
    if (prefix.isEmpty()) return true
    var i = prefix.lastIndex
    while (i >= 0 && prefix[i].isWhitespace()) {
        if (prefix[i] == '\n') return true
        i--
    }
    if (i < 0) return false
    val separated = i < prefix.lastIndex
    while (i >= 0 && prefix[i] in "\"'”’)]}»") i--
    if (i < 0) return false
    return prefix[i] in "!?।॥…。！？" || prefix[i] == '.' && (separated || i == 0 || !prefix[i-1].isDigit())
}
