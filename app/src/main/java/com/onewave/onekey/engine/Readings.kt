package com.onewave.onekey.engine

import kotlin.math.min

/** Writes Japanese sounds typed in English letters: "konnichiha" becomes "こんにちは". */
object Romaji {
    private val table = HashMap<String, String>()

    init {
        fun row(start: String, vararg kana: String) = kana.forEachIndexed { i, k -> if (k.isNotEmpty()) table[start + "aiueo"[i]] = k }
        for (line in ("' あいうえお,k かきくけこ,s さしすせそ,t たちつてと,n なにぬねの,h はひふへほ,m まみむめも,r らりるれろ," +
            "g がぎぐげご,z ざじずぜぞ,d だぢづでど,b ばびぶべぼ,p ぱぴぷぺぽ,x ぁぃぅぇぉ,l ぁぃぅぇぉ").split(',')) {
            val (start, kana) = line.split(' ')
            row(start.trim('\''), *kana.map(Char::toString).toTypedArray())
        }
        for (line in "k き,g ぎ,n に,h ひ,m み,r り,b び,p ぴ,s し,z じ,j じ,t ち,c ち,d ぢ".split(',')) {
            val (start, kana) = line.split(' ')
            row("${start}y", "${kana}ゃ", "${kana}ぃ", "${kana}ゅ", "${kana}ぇ", "${kana}ょ")
        }
        row("y", "や", "い", "ゆ", "いぇ", "よ")
        row("w", "わ", "うぃ", "う", "うぇ", "を")
        row("f", "ふぁ", "ふぃ", "ふ", "ふぇ", "ふぉ")
        row("v", "ゔぁ", "ゔぃ", "ゔ", "ゔぇ", "ゔぉ")
        row("j", "じゃ", "じ", "じゅ", "じぇ", "じょ")
        row("sh", "しゃ", "し", "しゅ", "しぇ", "しょ")
        row("ch", "ちゃ", "ち", "ちゅ", "ちぇ", "ちょ")
        row("ts", "つぁ", "つぃ", "つ", "つぇ", "つぉ")
        row("th", "てゃ", "てぃ", "てゅ", "てぇ", "てょ")
        row("dh", "でゃ", "でぃ", "でゅ", "でぇ", "でょ")
        for (small in "xl") {
            table["${small}tu"] = "っ"; table["${small}tsu"] = "っ"
            table["${small}ya"] = "ゃ"; table["${small}yu"] = "ゅ"; table["${small}yo"] = "ょ"
        }
        table["-"] = "ー"; table["ー"] = "ー"; table["n'"] = "ん"
    }

    /** [ends] tells how many typed letters each kana took, counted from the start. */
    class Kana(val text: String, val ends: IntArray, val rest: String)

    /**
     * "nn" before a vowel is read as ん + n when [friendly], as people type "konnichiha".
     * Without it, "nn" is always just ん, the older rule, as in "rennai".
     */
    fun read(raw: String, friendly: Boolean = true, finished: Boolean = false): Kana {
        val out = StringBuilder()
        val ends = ArrayList<Int>()
        fun put(kana: String, end: Int) { out.append(kana); repeat(kana.length) { ends += end } }
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            val next = raw.getOrNull(i + 1)
            if (c == 'n' && next == 'n') {
                val vowelAfter = raw.getOrNull(i + 2)?.let { it in "aiueoy" } == true
                i += if (friendly && vowelAfter) 1 else 2
                put("ん", i)
                continue
            }
            val size = min(4, raw.length - i).downTo(1).firstOrNull { table.containsKey(raw.substring(i, i + it)) }
            if (size != null) { put(table.getValue(raw.substring(i, i + size)), i + size); i += size; continue }
            if (c == 'n' && (next == null && finished || next != null && next !in "aiueoy'")) { put("ん", ++i); continue }
            if (next == c && c in 'a'..'z' || c == 't' && next == 'c') { put("っ", ++i); continue }
            // Letters still waiting for their vowel.
            if (raw.length - i <= 3 && !finished) break
            put(c.toString(), ++i)
        }
        return Kana(out.toString(), ends.toIntArray(), raw.substring(i))
    }

    fun katakana(kana: String) = buildString { for (c in kana) append(if (c in 'ぁ'..'ゖ') c + 0x60 else c) }
}

/** Turns typed sounds into Chinese or Japanese words. Not safe to share between threads. */
class Readings(list: String, private val japanese: Boolean) {
    /** A choice for the bar. [used] is how many typed letters it stands for. */
    data class Candidate(val text: String, val used: Int)

    private val reads: Array<String>
    private val words: Array<String>
    private val costs: IntArray
    /** First letters of Chinese words: "nh" finds 你好. */
    private val short = HashMap<String, MutableList<Int>>()
    private val favourites = LinkedHashMap<String, Int>()

    init {
        val lines = list.split('\n').filter(String::isNotEmpty)
        reads = Array(lines.size) { "" }
        words = Array(lines.size) { "" }
        costs = IntArray(lines.size)
        // The list is sorted by reading, so every lookup is a quick search.
        lines.forEachIndexed { i, line ->
            val part = line.split('\t')
            reads[i] = part[0]; words[i] = part[1]; costs[i] = part[2].toInt()
            if (part.size > 3) short.getOrPut(part[3]) { ArrayList(4) } += i
        }
        for (found in short.values) found.sortBy { costs[it] }
    }

    private fun start(reading: String): Int {
        var (low, high) = 0 to reads.size
        while (low < high) { val mid = (low + high) ushr 1; if (reads[mid] < reading) low = mid + 1 else high = mid }
        return low
    }

    private fun cost(i: Int) = costs[i] - 25 * min(favourites["${reads[i]}\t${words[i]}"] ?: 0, 4)

    private fun exact(reading: String): List<Int> {
        var i = start(reading)
        val out = ArrayList<Int>()
        while (i < reads.size && reads[i] == reading) out += i++
        return out.apply { sortBy(::cost) }
    }

    private class Path(val cost: Int, val from: Int, val word: String)

    /** The cheapest way to read the whole of [key] as words, or as much of it as possible. */
    private fun sentence(key: String): Pair<Candidate, Int> {
        val best = arrayOfNulls<Path>(key.length + 1)
        best[0] = Path(0, 0, "")
        for (i in key.indices) {
            val here = best[i] ?: continue
            fun offer(end: Int, cost: Int, word: String) {
                val total = here.cost + cost
                if (best[end].let { it == null || it.cost > total }) best[end] = Path(total, i, word)
            }
            if (japanese) offer(i + 1, 140, key[i].toString())
            for (end in i + 1..min(key.length, i + LONGEST)) {
                val piece = key.substring(i, end)
                val at = start(piece)
                if (at == reads.size || !reads[at].startsWith(piece)) break
                var j = at
                while (j < reads.size && reads[j] == piece) { offer(end, cost(j), words[j]); j++ }
            }
        }
        val end = best.indices.last { best[it] != null }
        val out = ArrayList<String>()
        var at = end
        while (at > 0) { val p = best[at]!!; out += p.word; at = p.from }
        return Candidate(out.asReversed().joinToString(""), end) to best[end]!!.cost
    }

    fun candidates(raw: String, limit: Int = 40): List<Candidate> {
        if (raw.isEmpty()) return emptyList()
        if (!japanese) {
            val typed = raw.indices.filter { raw[it] != '\'' }
            val key = String(CharArray(typed.size) { raw[typed[it]] })
            return find(key, limit) { used -> if (used == key.length) raw.length else typed[used] }.map { it.first }
        }
        val readings = listOf(true, false).map { Romaji.read(raw, friendly = it, finished = true) }.distinctBy { it.text }
        val found = readings.map { r -> find(r.text, limit) { used -> r.ends.getOrElse(used - 1) { raw.length } } }.sortedBy { it.firstOrNull()?.second ?: Int.MAX_VALUE }
        val kana = readings.first().text
        // The plain sounds are always on offer, for names and new words.
        val plain = listOf(Candidate(kana, raw.length), Candidate(Romaji.katakana(kana), raw.length))
        val all = found.flatten().map { it.first }
        return (all.take(6) + plain + all.drop(6)).distinctBy { it.text }.take(limit)
    }

    private fun find(key: String, limit: Int, used: (Int) -> Int): List<Pair<Candidate, Int>> {
        if (key.isEmpty()) return emptyList()
        val out = ArrayList<Pair<Candidate, Int>>()
        val (whole, wholeCost) = sentence(key)
        val complete = whole.used == key.length
        val longer = ArrayList<Int>()
        if (key.length > 1) {
            var i = start(key)
            while (i < reads.size && reads[i].startsWith(key) && longer.size < 4000) { if (reads[i].length > key.length) longer += i; i++ }
        }
        val completions = longer.sortedBy(::cost).take(5).map { Candidate(words[it], used(key.length)) to cost(it) + 60 }
        if (complete) out += Candidate(whole.text, used(key.length)) to wholeCost
        out += exact(key).map { Candidate(words[it], used(key.length)) to cost(it) }
        out.sortBy { it.second }
        if (complete) out.addAll(min(3, out.size), completions) else {
            out += completions
            short[key]?.take(6)?.forEach { out += Candidate(words[it], used(key.length)) to cost(it) + 40 }
            if (whole.used > 0) out += Candidate(whole.text, used(whole.used)) to wholeCost + 200
        }
        for (end in key.length - 1 downTo 1) {
            if (out.size >= limit) break
            for (i in exact(key.substring(0, end)).take(if (end == 1) 4 else 12)) out += Candidate(words[i], used(end)) to cost(i) + 300
        }
        return out.distinctBy { it.first.text }
    }

    /** What Space or a full stop writes: the best choice for everything typed. */
    fun convert(raw: String): String {
        var left = raw
        val out = StringBuilder()
        while (left.isNotEmpty()) {
            val first = candidates(left, 8).firstOrNull()?.takeIf { it.used > 0 } ?: break
            out.append(first.text)
            left = left.drop(first.used)
        }
        return out.append(left).toString()
    }

    /** How unfinished typing looks in the text field. */
    fun display(raw: String) = if (japanese) Romaji.read(raw).let { it.text + it.rest } else raw

    /** One step back: a whole kana in Japanese, one letter in pinyin. */
    fun shorter(raw: String): String {
        if (!japanese) return raw.dropLast(1)
        val now = display(raw).length
        var next = raw.dropLast(1)
        while (next.isNotEmpty() && display(next).length >= now) next = next.dropLast(1)
        // Never leave half a sound behind, such as the "k" of か.
        val read = Romaji.read(raw)
        return if (read.rest.isEmpty() && read.text.length > 1) raw.take(read.ends[read.text.length - 2]) else if (read.rest.isEmpty()) "" else next
    }

    /** Remember a choice, so it comes sooner next time. */
    fun choose(raw: String, chosen: Candidate) {
        val typed = raw.take(chosen.used)
        val key = if (japanese) Romaji.read(typed, finished = true).text else typed.replace("'", "")
        // The choice may be a longer word that starts with what was typed.
        var i = start(key)
        while (i < reads.size && reads[i].startsWith(key) && words[i] != chosen.text) i++
        if (i == reads.size || words[i] != chosen.text) return
        val name = "${reads[i]}\t${words[i]}"
        favourites[name] = (favourites.remove(name) ?: 0) + 1
        if (favourites.size > 3000) favourites.remove(favourites.keys.first())
    }

    fun save() = favourites.entries.joinToString("\n") { "${it.key}\t${it.value}" }
    fun restore(saved: String) = saved.lines().map { it.split('\t') }.filter { it.size == 3 }.forEach { favourites["${it[0]}\t${it[1]}"] = it[2].toIntOrNull() ?: 1 }
    fun clear() = favourites.clear()

    private companion object { const val LONGEST = 24 }
}
