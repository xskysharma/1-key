package com.onewave.onekey.ime

/** A bounded reverse index over the currently selected offline dictionary. */
internal class IndicIndex(val code: String, words: Sequence<String>) {
    private val index = HashMap<String, String>()
    private val base = scripts.getValue(code)
    init {
        aliases[code]?.split(' ')?.forEach { index[it.substringBefore('=')] = it.substringAfter('=') }
        for (word in words.take(24000)) {
            val value = word.trim()
            if (value.length !in 1..28) continue
            val key = latin(value)
            if (key.isEmpty()) continue
            index.putIfAbsent(key, value)
            index.putIfAbsent(simplify(key), value)
        }
    }
    fun find(key: String): String? = index[key] ?: index[simplify(key)]
    private fun simplify(s: String) = s.replace("aa","a").replace("ee","i").replace("ii","i").replace("oo","u").replace("uu","u").replace("sh","s")
    private fun latin(word: String): String = buildString {
        var consonant = false
        for (char in word) {
            val offset = char.code - base
            if (offset == 0x4d) { consonant = false; continue }
            if (offset == 0x3c) continue
            val mark = offset in 0x3e..0x4c
            if (consonant && !mark) append(if (code == "bn") "o" else "a")
            consonant = offset in 0x15..0x39
            when {
                consonant -> append(cons[offset - 0x15])
                offset in 5..20 -> append(vowels[offset - 5])
                mark -> append(signs[offset - 0x3e])
                offset == 2 -> append("n")
                offset == 1 -> append("n")
                offset == 3 -> append("h")
                offset == 0x5f -> append("y")
                else -> return ""
            }
        }
    }
    companion object {
        val scripts = linkedMapOf("hi" to 0x900, "mr" to 0x900, "bn" to 0x980, "gu" to 0xa80,
            "pa" to 0xa00, "ta" to 0xb80, "te" to 0xc00, "kn" to 0xc80, "ml" to 0xd00, "ne" to 0x900)
        private val vowels = "a aa i ii u uu ri li e e e ai o o o au".split(' ')
        private val signs = "aa i ii u uu ri ri e e e ai o o o au".split(' ')
        private val cons = "k kh g gh ng ch chh j jh ny t th d dh n t th d dh n n p ph b bh m y r r l l zh v sh sh s h".split(' ')
        private val aliases = mapOf(
            "hi" to "namaste=नमस्ते kaise=कैसे ho=हो bhai=भाई shukriya=शुक्रिया",
            "mr" to "namaskar=नमस्कार marathi=मराठी maza=माझा majha=माझा kay=काय kasa=कसा kashi=कशी ahe=आहे aahe=आहे ahes=आहेस mi=मी tumhi=तुम्ही mala=मला dhanyavad=धन्यवाद",
            "bn" to "bengali=বাংলা bangladesh=বাংলাদেশ kolkata=কলকাতা ki=কি kothay=কোথায় korcho=করছো korchi=করছি khub=খুব tomar=তোমার amra=আমরা amake=আমাকে aj=আজ ajke=আজকে kal=কাল ha=হ্যাঁ na=না hobe=হবে jabo=যাব dekha=দেখা hoye=হয়ে ekhane=এখানে bondhu=বন্ধু shubho=শুভ ekhon=এখন asbo=আসব ache=আছে kotha=কথা ami=আমি tumi=তুমি apni=আপনি amar=আমার bangla=বাংলা bhalo=ভালো valo=ভালো kemon=কেমন acho=আছো achi=আছি achhen=আছেন tomake=তোমাকে bhalobashi=ভালোবাসি dhonnobad=ধন্যবাদ",
            "gu" to "kem=કેમ cho=છો majama=મજામાં", "pa" to "sat=ਸਤ sri=ਸ੍ਰੀ akal=ਅਕਾਲ",
            "ta" to "vanakkam=வணக்கம் tamil=தமிழ் nandri=நன்றி", "te" to "namaskaram=నమస్కారం telugu=తెలుగు",
            "kn" to "namaskara=ನಮಸ್ಕಾರ kannada=ಕನ್ನಡ", "ml" to "namaskaram=നമസ്കാരം malayalam=മലയാളം",
            "ne" to "namaste=नमस्ते nepal=नेपाल"
        )
    }
}

internal object Banglish {
    private val next = mapOf("ami" to "bhalo achi tomake", "tumi" to "kemon ki kothay",
        "kemon" to "acho achhen", "apni" to "kemon ki", "bhalo" to "achi acho",
        "ki" to "korcho khobor", "tomake" to "bhalobashi", "dekha" to "hobe",
        "khub" to "bhalo", "amar" to "naam bari", "tomar" to "naam ki")
    private val common = "ami tumi apni amra amar amake achi acho ache achhen bangla bhalo bhalobashi bondhu dhonnobad ekhane ekhon hobe jabo kemon khub kothay korcho korchi shubho tomar tomake valo".split(' ')
    fun vocabulary() = (common + next.keys + next.values.flatMap { it.split(' ') }).distinct().joinToString("\n")
    fun predict(context: String, prefix: String): String? {
        val previous = context.trim().substringAfterLast(' ').lowercase()
        return next[previous]?.split(' ')?.firstOrNull { it != prefix && it.startsWith(prefix) }
            ?: if (prefix.length >= 2) common.firstOrNull { it != prefix && it.startsWith(prefix) } else null
    }
}
