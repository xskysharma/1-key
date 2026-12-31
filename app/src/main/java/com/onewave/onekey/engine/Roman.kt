package com.onewave.onekey.engine

/** Writes Hindi in English letters the way people type it in chat. Mirrors tools/hinglish.py. */
object Roman {
    private val CONSONANTS = pairs("क k ख kh ग g घ gh ङ n च ch छ chh ज j झ jh ञ n ट t ठ th ड d ढ dh ण n त t थ th द d ध dh न n प p फ ph ब b भ bh म m य y र r ल l व v श sh ष sh स s ह h")
    private val DOTTED = pairs("क q ख kh ग g ज z ड d ढ dh फ f")
    private val SIGNS = pairs("ा a ि i ी i ु u ू u े e ै ai ो o ौ au ृ ri ॉ o")
    private val VOWELS = pairs("अ a आ aa इ i ई i उ u ऊ u ए e ऐ ai ओ o औ au ऋ ri ऑ o")
    /** Very common words with a settled chat spelling. */
    private val USUAL = "में mein|मैं main|हूँ hoon|हूं hoon|नहीं nahi|यह yeh|वह woh|ये ye|वे ve|क्या kya|क्यों kyun|कहाँ kahan|कहां kahan|यहाँ yahan|यहां yahan|वहाँ wahan|वहां wahan|हाँ haan|हां haan|अच्छा accha|अच्छी acchi|अच्छे acche|बहुत bahut|मुझे mujhe|तुम्हें tumhe|उन्हें unhe|हमें humein|पानी paani|खाना khana|जाना jaana|आना aana|भी bhi|ज़रूर zaroor|है hai|हैं hain|हम hum|शुक्रिया shukriya|धन्यवाद dhanyavaad|प्यार pyaar|पर par|कृपया kripya|दस das|घर ghar"
        .split('|').associate { it.substringBefore(' ') to it.substringAfter(' ') }

    private fun pairs(list: String) = list.split(' ').chunked(2).associate { it[0][0] to it[1] }

    fun write(text: String): String {
        val roman = Regex("[\\u0900-\\u0963\\u0970-\\u097F\\u200C\\u200D]+").replace(text) { USUAL[it.value] ?: word(it.value) }
            .replace("।", ".").map { if (it in '०'..'९') '0' + (it - '०') else it }.joinToString("")
        // लिए and गए are written "liye" and "gaye" in chat.
        val chat = Regex("([ia])e\\b").replace(roman, "$1ye")
        // Start each sentence with a capital letter.
        return Regex("(^|[.!?]\\s+)([a-z])").replace(chat) { it.groupValues[1] + it.groupValues[2].uppercase() }
    }

    private class Sound(val consonant: String, var vowel: String)

    fun word(word: String): String {
        val parts = ArrayList<Sound>()
        for ((i, c) in word.withIndex()) when {
            c in CONSONANTS -> parts += Sound(if (word.getOrNull(i + 1) == '\u093C') DOTTED[c] ?: CONSONANTS.getValue(c) else CONSONANTS.getValue(c), "A")
            c in SIGNS && parts.isNotEmpty() -> parts.last().vowel = SIGNS.getValue(c)
            c in VOWELS -> parts += Sound("", VOWELS.getValue(c))
            c == '\u094D' && parts.isNotEmpty() -> parts.last().vowel = ""
            (c == '\u0902' || c == '\u0901') && parts.isNotEmpty() -> parts += Sound("n", "")
        }
        // A final "a" is silent, and so is one between two sounded syllables.
        for (i in parts.lastIndex downTo 1) {
            if (parts[i].vowel != "A") continue
            val last = i == parts.lastIndex
            val between = !last && parts[i - 1].vowel != "" && parts[i + 1].vowel !in setOf("", "A") && parts[i + 1].consonant != ""
            val keeps = last && parts[i - 1].vowel == "" && parts[i].consonant in setOf("y", "r", "v")
            if ((last || between) && !keeps) parts[i].vowel = ""
        }
        return parts.joinToString("") { it.consonant + it.vowel }.replace('A', 'a').replace("chchh", "chh").replace("chch", "cch")
    }
}
