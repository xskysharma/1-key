package com.onewave.onekey.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.util.LruCache
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class Emoji(val text: String, val group: String, val tones: List<Emoji>, val words: String, private val offset: Int, private val length: Int) {
    val picture get() = offset to length
}

/** The open Noto 3D emoji: one file of pictures, read in place without copying it into memory. */
class EmojiStore(private val context: Context) {
    private var file: MappedByteBuffer? = null
    private val pictures = LruCache<Int, Bitmap>(500)
    private val hint = HashMap<String, List<String>>()

    @Volatile var all: List<Emoji> = emptyList()
        private set
    private var byText: Map<String, Emoji> = emptyMap()

    /** Slow, so call this away from the main thread. */
    fun load() {
        if (all.isNotEmpty()) return
        context.assets.openFd("emoji/emoji.bin").use { fd ->
            FileInputStream(fd.fileDescriptor).channel.use {
                file = it.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.length)
            }
        }
        val paint = Paint()
        val found = ArrayList<Emoji>(2000)
        context.assets.open("emoji/emoji.txt").bufferedReader().useLines { lines ->
            for (line in lines) {
                val (group, text, offset, length, tones) = line.split('\t', limit = 6)
                // An emoji this phone cannot show would reach the other app as an empty box.
                if (!paint.hasGlyph(text)) continue
                val variants = tones.split(' ').filter(String::isNotEmpty).map {
                    val (t, o, l) = it.split(':')
                    Emoji(t, group, emptyList(), "", o.toInt(), l.toInt())
                }
                found += Emoji(text, group, variants, line.substringAfterLast('\t'), offset.toInt(), length.toInt())
            }
        }
        context.assets.open("emoji/suggest.txt").bufferedReader().useLines { lines ->
            for (line in lines) {
                val (words, emoji) = line.split('\t').takeIf { it.size == 2 } ?: continue
                for (word in words.split(' ')) hint[word] = emoji.split(' ')
            }
        }
        for ((words, faces) in listOf(
            "haha hahaha lol hasi hasna mazak" to "😂 🤣", "pyaar pyar love dil jaan" to "❤️ 😍",
            "thanks thank shukriya dhanyavaad dhanyavad namaste" to "🙏 😊",
            "badhiya mast zabardast awesome badiya" to "🔥 👌", "haan theek thik okay" to "👍 ✅",
            "birthday janamdin mubarak" to "🎂 🎉", "sorry maaf udaas" to "🥺 🙏",
            "bhalo valo khushi ভালো" to "😊 😄", "bhalobashi ভালোবাসি" to "❤️ 🥰",
            "dhonnobad ধন্যবাদ" to "🙏 😊",
        )) for (word in words.split(' ')) hint.putIfAbsent(word, faces.split(' '))
        byText = found.flatMap { listOf(it) + it.tones }.associateBy(Emoji::text)
        all = found
    }

    fun find(text: String) = byText[text]

    fun picture(emoji: Emoji): Bitmap? {
        val (offset, length) = emoji.picture
        pictures.get(offset)?.let { return it }
        val source = file ?: return null
        val bytes = ByteArray(length)
        source.duplicate().apply { position(offset) }.get(bytes)
        return BitmapFactory.decodeByteArray(bytes, 0, length)?.also { pictures.put(offset, it) }
    }

    fun suggest(word: String): List<Emoji> =
        if (all.isEmpty()) emptyList() else hint[word.lowercase()].orEmpty().mapNotNull(byText::get)

    fun search(query: String, limit: Int = 60): List<Emoji> {
        val parts = query.lowercase().split(' ').filter(String::isNotBlank)
        if (parts.isEmpty()) return emptyList()
        val relevant = if (parts.size > 1) parts.flatMap(::suggest) else suggest(parts.last())
        val phrases = mapOf("sorry im late" to listOf("🙏", "😅", "⏰"), "thank you" to listOf("🙏", "😊", "❤️"),
            "good morning" to listOf("☀️", "☕"), "happy birthday" to listOf("🎂", "🥳", "🎉"),
            "grabbing coffee" to listOf("☕"), "well done" to listOf("👏", "🎉"))
        val clean = query.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), "").trim()
        val top = (phrases.entries.filter { clean.contains(it.key) }.flatMap { it.value }.mapNotNull(byText::get) + relevant).distinct()
        return (top + all.mapNotNull { e ->
            val words = e.words.split(' ')
            // Whole words first, then beginnings. Every part must match.
            val score = parts.sumOf { p -> when { p in words -> words.indexOf(p); words.any { it.startsWith(p) } -> 100; else -> 10_000 } }
            if (score < 10_000) score to e else null
        }.sortedBy { it.first }.map { it.second }).distinct().take(limit)
    }
}
