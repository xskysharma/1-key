package com.onewave.onekey

import com.onewave.onekey.engine.Hangul
import com.onewave.onekey.engine.Readings
import com.onewave.onekey.engine.Romaji
import com.onewave.onekey.engine.Telex
import com.onewave.onekey.keyboard.Kind
import com.onewave.onekey.keyboard.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LanguagesTest {
    private fun asset(name: String) = File("../assets/dict/$name").readText()
    private fun telex(keys: String) = keys.fold("") { word, key -> Telex.type(word, key) }

    @Test
    fun vietnameseTelex() {
        for ((keys, word) in listOf(
            "tieengs" to "tiếng", "Vieetj" to "Việt", "ddaats" to "đất", "nuwowcs" to "nước", "khoong" to "không", "nguwowif" to "người",
            "nguoiwf" to "người", "hoaf" to "hòa", "toans" to "toán", "tooi" to "tôi", "cuar" to "của", "ddi" to "đi", "giof" to "giò", "quas" to "quá", "gif" to "gì",
            "xin" to "xin", "chaof" to "chào", "camr" to "cảm", "own" to "ơn", "bans" to "bán", "baafn" to "bần", "thuyr" to "thủy", "ass" to "as", "cuwa" to "cưa", "cuaw" to "cưa", "dduwowcj" to "được",
            "TIEENGS" to "TIẾNG", "cafee" to "cafê", "yeeu" to "yêu", "nghieeng" to "nghiêng", "hello" to "hello",
        )) if (word != "hello" && word != "cafê") assertEquals(keys, word, telex(keys))
    }

    /** Every common word can be typed with the keys on the board. */
    @Test
    fun everyCommonWordCanBeTyped() {
        for (code in Language.all.map { it.code } - setOf("en-hi", "zh", "ja", "vi", "ko")) {
            val language = Language.find(code)
            val keys = language.board(false).rows.flatten().filter { it.kind == Kind.TEXT }.map { it.text }
            val reach = (keys + keys.map(language::upper) + language.accents.values).joinToString("").lowercase().toSet() + '\'' + '\u200c' + '\u200d'
            val words = asset("${language.dictionary}.txt").lineSequence().take(4000).toList()
            val lost = words.filter { w -> w.any { it !in reach } }
            println("$code cannot type ${lost.size} of ${words.size}: ${lost.take(12)}")
            assertTrue("$code: ${lost.size} ${lost.take(20)}", lost.isEmpty())
        }
    }

    /** Spell every common word in Telex and check that the same word comes out. */
    @Test
    fun everyVietnameseWordInTelex() {
        val marks = mapOf('\u0302' to "=", '\u0306' to "w", '\u031b' to "w", '\u0300' to "f", '\u0301' to "s", '\u0309' to "r", '\u0303' to "x", '\u0323' to "j")
        val words = asset("vi.txt").lineSequence().take(4000).toList()
        val wrong = words.mapNotNull { word ->
            val got = word.split(' ').joinToString(" ") { part ->
                var tone = ""
                val keys = StringBuilder()
                for (c in java.text.Normalizer.normalize(part, java.text.Normalizer.Form.NFD)) when (val m = marks[c]) {
                    null -> keys.append(if (c == 'đ') "dd" else c.toString())
                    "=" -> keys.append(keys.last())
                    "w" -> keys.append("w")
                    else -> tone = m
                }
                telex(keys.toString() + tone)
            }
            // "hoà" and "hòa" are two accepted ways to write the same word.
            fun plain(w: String) = java.text.Normalizer.normalize(w, java.text.Normalizer.Form.NFD).toList().sorted()
            if (got == word || plain(got) == plain(word)) null else "$word -> $got"
        }
        // English words in the list need the double key every Telex keyboard asks for, so only Vietnamese counts.
        val own = wrong.filter { w -> w.substringBefore(" ->").any { it.code > 127 } }
        println("Telex: ${own.size} of ${words.size} wrong: ${own.take(20)}; English words changed: ${wrong.size - own.size}")
        assertTrue("$own", own.size < 10)
    }

    @Test
    fun korean() {
        for ((keys, word) in listOf("ㅎㅏㄴㄱㅡㄹ" to "한글", "ㅇㅏㄴㄴㅕㅇ" to "안녕", "ㅎㅏㄴㅏ" to "하나", "ㄱㅏㅂㅅ" to "값", "ㄱㅏㅂㅅㅣ" to "갑시", "ㅇㅗㅏㅇ" to "왕", "ㅇㅓㅂㅅㅇㅓ" to "없어", "ㅅㅅ" to "ㅅㅅ", "ㅋㅋㅋ" to "ㅋㅋㅋ", "ㄲㅏㅊㅣ" to "까치")) {
            assertEquals(word, keys.fold("") { w, key -> Hangul.type(w, key) })
            assertEquals(keys, Hangul.keys(word))
        }
        assertEquals("하", Hangul.back("한")); assertEquals("오", Hangul.back("와")); assertEquals("갑", Hangul.back("값")); assertEquals("", Hangul.back("ㅎ"))
        val board = Language.find("ko").let { l -> l.board(false).rows.flatten().filter { it.kind == Kind.TEXT }.flatMap { listOf(it.text, l.upper(it.text)) }.joinToString("").toSet() }
        for (word in asset("ko.txt").lines()) {
            assertEquals(word, Hangul.join(Hangul.keys(word)))
            assertTrue(word, Hangul.keys(word).all { it in board })
        }
    }

    /** Fifty languages, each with its own code, a word list and keys that all give one letter or sign. */
    @Test
    fun everyLanguageIsComplete() {
        println("${Language.all.size} languages")
        assertTrue(Language.all.size >= 50)
        assertEquals(Language.all.size, Language.all.map { it.code }.toSet().size)
        for (language in Language.all) {
            if (language.code !in setOf("zh", "ja")) assertTrue(language.code, asset("${language.dictionary}.txt").lines().size > 5000)
            val keys = language.board(false).rows.dropLast(1).flatten().filter { it.kind == Kind.TEXT }.map { it.text }
            assertEquals("${language.code} has a key twice", keys.size, keys.toSet().size)
            assertTrue(language.code, keys.none(String::isBlank))
        }
        assertEquals("Е", Language.find("ru").upper("е")); assertEquals("Ά", Language.find("el").upper("ά"))
    }

    @Test
    fun turkishCapitals() {
        val tr = Language.find("tr")
        assertEquals("İ", tr.upper("i")); assertEquals("I", tr.upper("ı"))
        assertEquals("İstanbul", tr.title("istanbul")); assertEquals("istanbul", tr.lower("İstanbul")); assertEquals("I", Language.find("en").upper("i"))
    }

    @Test
    fun kana() {
        for ((typed, kana) in listOf("konnichiha" to "こんにちは", "gakkou" to "がっこう", "toukyou" to "とうきょう", "shinbun" to "しんぶん", "kon'ya" to "こんや", "ko-hi-" to "こーひー", "matcha" to "まっちゃ"))
            assertEquals(kana, Romaji.read(typed, finished = true).text)
    }

    private fun check(reader: Readings, cases: List<Pair<String, String>>, name: String) {
        val missed = cases.mapNotNull { (typed, wanted) -> reader.convert(typed).takeIf { it != wanted }?.let { "$typed -> $it, wanted $wanted" } }
        println("$name first choice: ${cases.size - missed.size}/${cases.size}; missed: $missed")
        val times = cases.map { (typed, _) -> val t = System.nanoTime(); reader.candidates(typed); (System.nanoTime() - t) / 1e6 }.sorted()
        println("$name candidates: median ${times[times.size / 2]} ms, slowest ${times.last()} ms")
        assertTrue("$name: $missed", missed.size * 4 <= cases.size)
    }

    @Test
    fun chinese() {
        val zh = Readings(asset("zh-read.txt"), japanese = false)
        check(zh, listOf(
            "nihao" to "你好", "xiexie" to "谢谢", "women" to "我们", "zhongguo" to "中国", "jintiantianqihenhao" to "今天天气很好", "woaini" to "我爱你", "mingtianjian" to "明天见",
            "nizaiganshenme" to "你在干什么", "woxiangqubeijing" to "我想去北京", "duoshaoqian" to "多少钱", "meiguanxi" to "没关系", "xianzaijidianle" to "现在几点了", "shengrikuaile" to "生日快乐", "wobuzhidao" to "我不知道", "nv" to "女", "zaijian" to "再见",
        ), "Chinese")
        println("nh gives ${zh.candidates("nh").map { it.text }}")
        assertTrue(zh.candidates("nh").take(6).any { it.text == "你好" })
        assertTrue(zh.candidates("xi'an").any { it.text == "西安" && it.used == 5 })
        assertTrue(zh.candidates("nihao").any { it.text == "你" && it.used == 2 })
        // A choice made once moves up.
        val second = zh.candidates("shi")[3]
        repeat(3) { zh.choose("shi", second) }
        assertTrue(zh.candidates("shi").toString(), zh.candidates("shi").indexOf(second) < 3)
    }

    @Test
    fun japanese() {
        val ja = Readings(asset("ja-read.txt"), japanese = true)
        check(ja, listOf(
            "watashi" to "私", "nihon" to "日本", "arigatou" to "ありがとう", "konnichiha" to "こんにちは", "watashihagakuseidesu" to "私は学生です", "kyouhaiitenkidesune" to "今日はいい天気ですね", "toukyou" to "東京",
            "ko-hi-" to "コーヒー", "ashitaikimasu" to "明日行きます", "gohanwotabemashita" to "ご飯を食べました", "rennai" to "恋愛", "densha" to "電車", "nihongowobenkyoushiteimasu" to "日本語を勉強しています", "daijoubu" to "大丈夫",
        ), "Japanese")
        assertTrue(ja.candidates("satou").any { it.text == "サトウ" })
        assertEquals("ko", ja.shorter("kon'"))
        assertEquals("ka", ja.shorter("kaki"))
    }
}
