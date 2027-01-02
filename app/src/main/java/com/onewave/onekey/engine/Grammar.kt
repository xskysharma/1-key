package com.onewave.onekey.engine

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Fixes grammar on the phone. Loaded only when first used, so typing starts fast. */
object Grammar {
    private var handle = 0L

    @JvmStatic private external fun create(english: String, hinglish: String): Long
    @JvmStatic private external fun fix(handle: Long, text: String): String?

    class Result(val text: String, val notes: List<String>)

    /** Slow the first time, so call this away from the main thread. */
    @Synchronized
    fun fix(context: Context, text: String): Result? {
        if (handle == 0L) {
            System.loadLibrary("onekey_grammar")
            fun words(name: String) = context.assets.open("dict/$name.txt").bufferedReader().use { it.readText() }
            handle = create(words("en"), words("en-hi"))
        }
        val clean = com.onewave.onekey.ime.InstantEnglish.proofread(text)
        val parts = fix(handle, clean)?.split('\u0001') ?: return if (clean == text) null else Result(clean, emptyList())
        return Result(parts[0], parts.drop(1))
    }
}

/** One piece of a comparison: unchanged, taken out or put in. */
class Change(val text: String, val kind: Kind) {
    enum class Kind { SAME, OLD, NEW }

    companion object {
        /** Compare two texts word by word. */
        fun between(old: String, new: String): List<Change> {
            val (a, b) = split(old) to split(new)
            // Long texts would need a large table, so show those as one replacement.
            if (a.size.toLong() * b.size > 4_000_000) return listOf(Change(old, Kind.OLD), Change(new, Kind.NEW))
            val table = Array(a.size + 1) { IntArray(b.size + 1) }
            for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
                table[i][j] = if (a[i] == b[j]) table[i + 1][j + 1] + 1 else maxOf(table[i + 1][j], table[i][j + 1])
            }
            val out = ArrayList<Change>()
            fun add(text: String, kind: Kind) {
                val last = out.lastOrNull()
                if (last?.kind == kind) out[out.size - 1] = Change(last.text + text, kind) else out += Change(text, kind)
            }
            var i = 0
            var j = 0
            while (i < a.size || j < b.size) when {
                i < a.size && j < b.size && a[i] == b[j] -> { add(a[i], Kind.SAME); i++; j++ }
                j >= b.size || i < a.size && table[i + 1][j] >= table[i][j + 1] -> add(a[i++], Kind.OLD)
                else -> add(b[j++], Kind.NEW)
            }
            return out
        }

        private fun split(text: String) = Regex("\\s+|[\\p{L}\\p{M}\\p{N}']+|[^\\s\\p{L}\\p{M}\\p{N}']").findAll(text).map { it.value }.toList()
    }
}
