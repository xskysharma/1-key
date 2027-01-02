package com.onewave.onekey.net

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest

/** Search only after explicit submission. Never use the user's surrounding text. */
internal object GifSearch {
    data class Hit(val title: String, val url: String, val source: String)
    private val media = Regex("""https://media\.gifsnap\.com/gifs/[A-Za-z0-9_-]{1,220}\.(gif|webp)""")
    fun allowed(url: String) = media.matches(url)
    fun endpoint(query: String) = "https://gifsnap.com/api/v1/gifs/search?limit=16&q=" +
        URLEncoder.encode(query.trim(), "UTF-8")

    fun search(query: String): List<Hit> {
        val root = JSONObject(Net.commons(endpoint(query), "gifsnap.com", 512_000).toString(Charsets.UTF_8))
        val data = root.getJSONArray("data")
        return (0 until minOf(16, data.length())).mapNotNull { i ->
            val obj = data.optJSONObject(i) ?: return@mapNotNull null
            val url = obj.optString("url")
            if (!allowed(url) || obj.optString("id").startsWith("ugc_")) return@mapNotNull null
            Hit(obj.optString("title").take(80).ifBlank { query }, url, obj.optString("source").take(24))
        }.distinctBy { it.url }
    }

    fun validWebp(b: ByteArray): Boolean {
        if (b.size !in 42..6_000_000) return false
        fun tag(i: Int) = String(b, i, 4, Charsets.US_ASCII)
        fun little(i: Int, n: Int) = (0 until n).fold(0) { sum, k -> sum or ((b[i+k].toInt() and 255) shl (8*k)) }
        if (tag(0) != "RIFF" || tag(8) != "WEBP" || tag(12) != "VP8X" ||
            little(4,4) != b.size-8 || little(16,4) != 10 || little(20,1) and 2 == 0) return false
        val w = little(24,3)+1
        val h = little(27,3)+1
        if (w > 800 || h > 800) return false
        var at = 30
        var frames = 0
        var anim = false
        while (at <= b.size-8) {
            val len = little(at+4,4)
            if (len !in 0..(b.size-at-8)) return false
            when (tag(at)) {
                "ANIM" -> anim = len == 6
                "ANMF" -> {
                    if (!anim || len < 24 || ++frames > 200 || frames.toLong()*w*h > 48_000_000L) return false
                    if (2*little(at+8,3)+little(at+14,3)+1 > w || 2*little(at+11,3)+little(at+17,3)+1 > h) return false
                }
            }
            at += 8 + len + (len and 1)
        }
        return at == b.size && frames >= 2
    }

    fun fetch(context: Context, hit: Hit): File? {
        require(allowed(hit.url))
        val webp = hit.url.endsWith(".webp")
        if (webp && android.os.Build.VERSION.SDK_INT < 28) return null
        val dir = File(context.cacheDir, "reactions").apply { mkdirs() }
        val key = MessageDigest.getInstance("SHA-256").digest(hit.url.toByteArray()).joinToString("") { "%02x".format(it) }
        val file = File(dir, "snap-$key." + if (webp) "webp" else "gif")
        fun valid(data: ByteArray) = if (webp) validWebp(data) else OpenGifs.validAnimation(data, true)
        if (file.isFile && file.length() in 42..6_000_000L && valid(file.readBytes())) {
            file.setLastModified(System.currentTimeMillis())
            return file
        }
        val bytes = Net.commons(hit.url, "media.gifsnap.com", 6_000_000)
        if (!valid(bytes)) return null
        val tmp = File.createTempFile("download", ".part", dir)
        try { tmp.writeBytes(bytes); check(tmp.renameTo(file)) } finally { tmp.delete() }
        var used = 0L
        for (entry in dir.listFiles().orEmpty().filter { it.name.startsWith("snap-") }.sortedByDescending { it.lastModified() }) {
            used += entry.length()
            if (entry != file && (used > 64_000_000L || System.currentTimeMillis()-entry.lastModified() > 86400000L)) entry.delete()
        }
        return file
    }
}
