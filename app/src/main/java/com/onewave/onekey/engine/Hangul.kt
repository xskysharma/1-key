package com.onewave.onekey.engine

/**
 * Joins Korean letters into syllable blocks: ㅎ ㅏ ㄴ becomes 한. Every word is kept as
 * the keys that type it, so typing, deleting and correcting all work letter by letter.
 */
object Hangul {
    private const val FIRST = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"
    private const val VOWELS = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ"
    /** The space stands for a syllable that ends in a vowel. */
    private const val LAST = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ"
    /** Letters typed with two keys. */
    private val PAIRS = mapOf(
        'ㅘ' to "ㅗㅏ", 'ㅙ' to "ㅗㅐ", 'ㅚ' to "ㅗㅣ", 'ㅝ' to "ㅜㅓ", 'ㅞ' to "ㅜㅔ", 'ㅟ' to "ㅜㅣ", 'ㅢ' to "ㅡㅣ",
        'ㄳ' to "ㄱㅅ", 'ㄵ' to "ㄴㅈ", 'ㄶ' to "ㄴㅎ", 'ㄺ' to "ㄹㄱ", 'ㄻ' to "ㄹㅁ", 'ㄼ' to "ㄹㅂ", 'ㄽ' to "ㄹㅅ",
        'ㄾ' to "ㄹㅌ", 'ㄿ' to "ㄹㅍ", 'ㅀ' to "ㄹㅎ", 'ㅄ' to "ㅂㅅ",
    )
    private val JOINED = PAIRS.entries.associate { it.value to it.key }

    fun type(word: String, key: Char) = join(keys(word) + key)
    fun back(word: String) = join(keys(word).dropLast(1))

    /** The keys that type [text]. Anything that is not Korean stays as it is. */
    fun keys(text: String) = buildString(text.length * 3) {
        fun put(c: Char) { if (c != ' ') append(PAIRS[c] ?: c) }
        for (c in text) {
            val at = c - '가'
            if (at !in 0 until 11172) { append(PAIRS[c] ?: c); continue }
            put(FIRST[at / 588]); put(VOWELS[at % 588 / 28]); put(LAST[at % 28])
        }
    }

    fun join(keys: String): String = buildString(keys.length) {
        var first = ' '
        var vowel = ' '
        var last = ' '
        fun finish() {
            if (first != ' ' && vowel != ' ') append('가' + FIRST.indexOf(first) * 588 + VOWELS.indexOf(vowel) * 28 + LAST.indexOf(last))
            else if (first != ' ') append(first) else if (vowel != ' ') append(vowel)
            first = ' '; vowel = ' '; last = ' '
        }
        for (k in keys) when {
            k in VOWELS -> when {
                last != ' ' -> {
                    // The end of this syllable begins the next one: 한 and ㅏ give 하나.
                    val pair = PAIRS[last]
                    val moved = pair?.get(1) ?: last
                    last = pair?.get(0) ?: ' '
                    finish()
                    first = moved
                    vowel = k
                }
                vowel == ' ' -> vowel = k
                "$vowel$k" in JOINED -> vowel = JOINED.getValue("$vowel$k")
                else -> { finish(); vowel = k }
            }
            k in FIRST -> when {
                first != ' ' && vowel != ' ' && last == ' ' && k in LAST -> last = k
                last != ' ' && "$last$k" in JOINED -> last = JOINED.getValue("$last$k")
                else -> { finish(); first = k }
            }
            else -> { finish(); append(k) }
        }
        finish()
    }
}
