package com.onewave.onekey.engine

/** Writes Hinglish in Hindi script: "aap kaise ho" becomes "आप कैसे हो". */
class Devanagari(pairs: Sequence<String>) {
    private val exact = HashMap<String, String>()
    private val loose = HashMap<String, String>()

    init {
        // The list runs from the most to the least common word, so the first one wins.
        for (line in pairs) {
            val roman = line.substringBefore('\t')
            val hindi = line.substringAfter('\t', "")
            if (hindi.isEmpty()) continue
            exact.putIfAbsent(roman, hindi)
            loose.putIfAbsent(simplify(roman), hindi)
        }
        for (entry in CHAT.trim().split(Regex("\\s+"))) entry.split('=').let { exact[it[0]] = it[1] }
    }

    /** Null when this is not a word people write in Hinglish. */
    fun word(roman: String): String? = roman.lowercase().let { exact[it] ?: loose[simplify(it)] }

    /** [spellUnknown] writes names and English words by sound instead of leaving them. */
    fun convert(text: String, spellUnknown: Boolean = true): String =
        WORD.replace(text) { m -> word(m.value) ?: if (spellUnknown) spell(m.value.lowercase()) else m.value }
            .let { if (Regex("[\\u0900-\\u097F]\\.(\\s|$)").containsMatchIn(it)) it.replace(Regex("(?<=[\\u0900-\\u097F])\\.(?=\\s|$)"), "।") else it }

    /** People spell the same sound in many ways: nahi, nahee, naahi. */
    private fun simplify(roman: String): String {
        var s = roman
        for ((from, to) in SOUNDS) s = s.replace(from, to)
        // A doubled letter sounds the same as one here.
        return buildString { for (c in s) if (isEmpty() || last() != c) append(c) }.let { if (it.length > 3) it.removeSuffix("h") else it }
    }

    private fun spell(word: String): String {
        val out = StringBuilder()
        var i = 0
        var afterConsonant = false
        while (i < word.length) {
            val consonant = CONSONANTS.firstOrNull { word.startsWith(it.first, i) }
            if (consonant != null) {
                if (afterConsonant) out.append('्')
                out.append(consonant.second)
                i += consonant.first.length
                afterConsonant = true
                continue
            }
            val vowel = VOWELS.firstOrNull { word.startsWith(it.first, i) }
            if (vowel == null) { out.append(word[i]); i++; afterConsonant = false; continue }
            out.append(if (afterConsonant) vowel.third else vowel.second)
            i += vowel.first.length
            // A final "a" is nearly always long, as in "Rama".
            if (vowel.first == "a" && afterConsonant && i == word.length) out.append('ा')
            afterConsonant = false
        }
        return out.toString()
    }

    private companion object {
        val WORD = Regex("[A-Za-z]+")
        val SOUNDS = listOf("aa" to "a", "ee" to "i", "ii" to "i", "oo" to "u", "ou" to "au", "w" to "v", "ph" to "f", "z" to "j", "chh" to "ch", "x" to "ks", "ey" to "e", "y" to "i")
        val CONSONANTS = listOf(
            "ksh" to "क्ष", "chh" to "छ", "kh" to "ख", "gh" to "घ", "ch" to "च", "jh" to "झ", "th" to "थ", "dh" to "ध", "ph" to "फ", "bh" to "भ", "sh" to "श",
            "k" to "क", "c" to "क", "q" to "क़", "g" to "ग", "j" to "ज", "z" to "ज़", "t" to "ट", "d" to "ड", "n" to "न", "p" to "प", "f" to "फ़", "b" to "ब",
            "m" to "म", "y" to "य", "r" to "र", "l" to "ल", "v" to "व", "w" to "व", "s" to "स", "h" to "ह", "x" to "क्स",
        )
        /** Sound, letter at the start, sign after a consonant. */
        val VOWELS = listOf(
            Triple("aa", "आ", "ा"), Triple("ai", "ऐ", "ै"), Triple("au", "औ", "ौ"), Triple("ee", "ई", "ी"), Triple("oo", "ऊ", "ू"),
            Triple("a", "अ", ""), Triple("i", "इ", "ि"), Triple("u", "उ", "ु"), Triple("e", "ए", "े"), Triple("o", "ओ", "ो"),
        )
        /** Chat spellings that the word list alone would miss or get wrong. */
        const val CHAT = """
            hai=है hain=हैं hu=हूँ hun=हूँ hoon=हूँ ho=हो main=मैं mai=मैं me=में mein=में mei=में nahi=नहीं nahin=नहीं nhi=नहीं ni=नहीं na=ना
            kya=क्या kyu=क्यों kyun=क्यों kyon=क्यों kyunki=क्योंकि kaise=कैसे kaisa=कैसा kaisi=कैसी kab=कब kahan=कहाँ kaha=कहाँ yahan=यहाँ yaha=यहाँ
            wahan=वहाँ waha=वहाँ aap=आप ap=आप tum=तुम tu=तू hum=हम ham=हम wo=वो woh=वो vo=वो ye=ये yeh=यह is=इस us=उस jo=जो koi=कोई kuch=कुछ kuchh=कुछ
            ka=का ki=की ke=के ko=को se=से par=पर pe=पे ne=ने bhi=भी hi=ही to=तो toh=तो aur=और ya=या kal=कल aaj=आज aj=आज ab=अब abhi=अभी tab=तब jab=जब
            raha=रहा rahi=रही rahe=रहे rha=रहा rhi=रही rhe=रहे tha=था thi=थी the=थे gaya=गया gayi=गई gaye=गए gya=गया gyi=गई kar=कर kr=कर karo=करो kro=करो
            karna=करना krna=करना karta=करता karti=करती karte=करते kiya=किया diya=दिया liya=लिया hua=हुआ hui=हुई hue=हुए hoga=होगा hogi=होगी honge=होंगे
            bahut=बहुत bohot=बहुत bahot=बहुत bht=बहुत acha=अच्छा accha=अच्छा achha=अच्छा achi=अच्छी acchi=अच्छी ache=अच्छे theek=ठीक thik=ठीक haan=हाँ han=हाँ ha=हाँ ji=जी
            mera=मेरा meri=मेरी mere=मेरे tera=तेरा teri=तेरी tere=तेरे mujhe=मुझे mje=मुझे tujhe=तुझे tumhe=तुम्हें unhe=उन्हें humein=हमें hame=हमें apna=अपना apni=अपनी apne=अपने
            ghar=घर kaam=काम khana=खाना pani=पानी paani=पानी chai=चाय bhai=भाई bhaiya=भैया behen=बहन didi=दीदी mummy=मम्मी papa=पापा yaar=यार dost=दोस्त beta=बेटा
            pyaar=प्यार pyar=प्यार dil=दिल zindagi=ज़िंदगी namaste=नमस्ते shukriya=शुक्रिया dhanyavaad=धन्यवाद dhanyavad=धन्यवाद chahiye=चाहिए zaroor=ज़रूर zarur=ज़रूर
            aana=आना jana=जाना jaana=जाना aa=आ ja=जा jaa=जा aao=आओ jao=जाओ lo=लो do=दो de=दे le=ले bolo=बोलो bol=बोल dekho=देखो dekh=देख suno=सुनो sun=सुन ruko=रुको
            office=ऑफिस phone=फ़ोन mobile=मोबाइल school=स्कूल college=कॉलेज doctor=डॉक्टर please=प्लीज़ sorry=सॉरी ok=ओके okay=ओके time=टाइम bus=बस train=ट्रेन
            aaunga=आऊँगा aaungi=आऊँगी aunga=आऊँगा jaunga=जाऊँगा jaungi=जाऊँगी karunga=करूँगा karungi=करूँगी pahunch=पहुँच sirf=सिर्फ़ log=लोग din=दिन raat=रात subah=सुबह shaam=शाम
        """
    }
}
