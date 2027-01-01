package com.onewave.onekey.panels

/** Finds the one thing somebody usually wants from a copied message. */
object Useful {
    private val LINK = Regex("""https?://[^\s<>"]+[^\s<>".,;:!?)\]}'’”]""", RegexOption.IGNORE_CASE)
    private val MAIL = Regex("""[\w.+-]+@[\w-]+(\.[\w-]+)+""")
    private val PHONE = Regex("""(?<![\w.])\+?\(?\d[\d ()-]{7,17}\d(?!\w)""")
    /** A code is only a code when the message says so. */
    private val CODE = Regex("""(?<![\w.,₹$€£-])\d{4,8}(?![\w-]|[.,]\d)""")
    private val SAYS_CODE = Regex("""\b(otp|code|pin|password|verification|verify)\b""", RegexOption.IGNORE_CASE)

    /** The link, address, number or code inside [text], or null when there is none or it is everything. */
    fun part(text: String): String? {
        if (text.length > 2000) return null
        val found = CODE.find(text)?.value?.takeIf { SAYS_CODE.containsMatchIn(text) }
            ?: LINK.find(text)?.value ?: MAIL.find(text)?.value
            ?: PHONE.find(text)?.value?.trim()?.takeIf { it.count(Char::isDigit) in 8..15 }
        return found?.takeIf { it != text.trim() }
    }
}
