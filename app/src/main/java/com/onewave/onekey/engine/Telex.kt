package com.onewave.onekey.engine

/**
 * Vietnamese Telex: "tieengs vieetj" becomes "tiếng việt". Each key is applied to
 * the word as shown, so deleting and carrying on always works.
 */
object Telex {
    /** Each vowel with its tones: none, then the keys f s r x j. */
    private val TONED = listOf(
        "aàáảãạ", "ăằắẳẵặ", "âầấẩẫậ", "eèéẻẽẹ", "êềếểễệ", "iìíỉĩị",
        "oòóỏõọ", "ôồốổỗộ", "ơờớởỡợ", "uùúủũụ", "ưừứửữự", "yỳýỷỹỵ",
    )
    private const val TONE_KEYS = "fsrxj"
    private const val MARKED = "ăâêôơư"
    private val SYLLABLE = Regex("(ngh|ng|nh|ch|gh|gi|kh|ph|qu|th|tr|[bcdđghklmnprstvx])?([aăâeêioôơuưy]{1,3})(ng|nh|ch|[ckmnpt])?")
    private val START = Regex("(ngh|ng|nh|ch|gh|gi|kh|ph|qu|th|tr|[bcdđghklmnprstvx])?")

    private class Word(val letters: StringBuilder, val capitals: ArrayList<Boolean>, var tone: Int) {
        fun match() = SYLLABLE.matchEntire(letters)
        fun nucleus() = match()?.groups?.get(2)?.range
        fun add(c: Char) { letters.append(c.lowercaseChar()); capitals += c.isUpperCase() }

        fun write(): String {
            val spot = if (tone == 0) -1 else match()?.let { m ->
                val v = m.groups[2]!!
                val marked = v.value.indexOfLast { it in MARKED }
                v.range.first + when {
                    marked >= 0 -> marked
                    v.value.length == 3 -> 1
                    v.value.length == 2 && m.groups[3] != null -> 1
                    else -> 0
                }
            } ?: -1
            return buildString {
                letters.forEachIndexed { i, c ->
                    val out = if (i == spot) TONED.first { it[0] == c }[tone] else c
                    append(if (capitals[i]) out.uppercaseChar() else out)
                }
            }
        }
    }

    private fun read(word: String): Word {
        val out = Word(StringBuilder(), ArrayList(), 0)
        for (c in word) {
            val low = c.lowercaseChar()
            val row = TONED.firstOrNull { low in it }
            if (row != null && row.indexOf(low) > 0) out.tone = row.indexOf(low)
            out.letters.append(row?.get(0) ?: low)
            out.capitals += c.isUpperCase()
        }
        return out
    }

    fun type(word: String, key: Char): String {
        val w = read(word)
        val k = key.lowercaseChar()
        val vowels = w.nucleus()
        /** Swap letters, or undo the swap when the key is pressed once more. */
        fun swap(at: Int, plain: Char, marked: Char): String {
            if (w.letters[at] == marked) { w.letters[at] = plain; w.add(key) } else w.letters[at] = marked
            // A change that breaks the syllable was never meant.
            return if (w.tone != 0 && w.match() == null) word + key else w.write()
        }
        when {
            vowels != null && k in TONE_KEYS -> {
                val tone = TONE_KEYS.indexOf(k) + 1
                if (w.tone == tone) { w.tone = 0; return w.write() + key }
                w.tone = tone
                return w.write()
            }
            k == 'z' && w.tone != 0 -> { w.tone = 0; return w.write() }
            k == 'd' && w.letters.firstOrNull()?.let { it == 'd' || it == 'đ' } == true && (w.letters.length == 1 || vowels != null) -> return swap(0, 'd', 'đ')
            vowels != null && k in "aeo" -> {
                val round = "âêô"["aeo".indexOf(k)]
                val at = vowels.lastOrNull { w.letters[it] == k || w.letters[it] == round }
                if (at != null) return swap(at, k, round)
            }
            k == 'w' -> {
                // At the start of a word W stays, for "web" and names. "uw" gives ư there.
                if (vowels == null) return if (word.isNotEmpty() && START.matches(w.letters)) word + (if (key.isUpperCase()) 'Ư' else 'ư') else word + key
                val text = w.letters.substring(vowels)
                val undoPair = text.indexOf("uơ").takeIf { it >= 0 } ?: text.indexOf("ươ").takeIf { it >= 0 }
                if (undoPair != null) {
                    w.letters[vowels.first + undoPair] = 'u'
                    w.letters[vowels.first + undoPair + 1] = 'o'
                    return w.write() + key
                }
                val pair = text.indexOf("uo").takeIf { it >= 0 } ?: text.indexOf("ưo").takeIf { it >= 0 }
                if (pair != null) {
                    // "thuở" keeps its plain u. With anything after it, the pair becomes ươ, as in "nước".
                    if (text != "uo" || vowels.last < w.letters.length - 1) w.letters[vowels.first + pair] = 'ư'
                    w.letters[vowels.first + pair + 1] = 'ơ'
                    return w.write()
                }
                if (text.any { it in "ươă" }) {
                    for (i in vowels) w.letters[i] = when (w.letters[i]) { 'ư' -> 'u'; 'ơ' -> 'o'; 'ă' -> 'a'; else -> w.letters[i] }
                    w.add(key)
                    return w.write()
                }
                val at = if (text.startsWith("ua")) vowels.first else vowels.lastOrNull { w.letters[it] in "aou" }
                if (at != null) { w.letters[at] = when (w.letters[at]) { 'a' -> 'ă'; 'o' -> 'ơ'; else -> 'ư' }; return w.write() }
            }
        }
        val tone = w.tone
        w.add(key)
        w.nucleus()?.let { v ->
            if (w.letters.startsWith("uơ", v.first) && w.letters.length > v.first + 2) w.letters[v.first] = 'ư'
        }
        // Not a Vietnamese syllable any more, so leave everything as it was typed.
        return if (tone != 0 && w.match() == null) word + key else w.write()
    }
}
