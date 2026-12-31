package com.onewave.onekey.net

import android.net.Uri

/** Dictionaries that open in the browser at one word. Nothing from them is stored in 1-key. */
enum class Dictionaries(val label: String, val detail: String, private val link: String) {
    CAMBRIDGE("Cambridge", "Clear meanings with British and American sound.", "https://dictionary.cambridge.org/dictionary/english/"),
    OXFORD("Oxford Learner's", "Simple meanings and examples from Oxford.", "https://www.oxfordlearnersdictionaries.com/search/english/?q="),
    OED("Oxford English Dictionary", "Word history. Full entries need their subscription.", "https://www.oed.com/search/dictionary/?scope=Entries&q="),
    MERRIAM("Merriam-Webster", "American English, with a thesaurus.", "https://www.merriam-webster.com/dictionary/"),
    COLLINS("Collins", "Meanings, synonyms and translations.", "https://www.collinsdictionary.com/dictionary/english/"),
    LONGMAN("Longman", "Contemporary English for learners.", "https://www.ldoceonline.com/search/english/direct/?q="),
    AMERICAN("American Heritage", "American English, with word roots.", "https://www.ahdictionary.com/word/search.html?q=");

    fun page(word: String): Uri = Uri.parse(link + Uri.encode(if (this == CAMBRIDGE || this == COLLINS) word.lowercase().replace(' ', '-') else word))

    companion object {
        fun find(name: String) = entries.find { it.name == name } ?: CAMBRIDGE
    }
}
