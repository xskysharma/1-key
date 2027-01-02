package com.onewave.onekey.net

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest

/** A separate opt-in public-domain/CC0 library. No credentials, user IDs or editor contents. */
internal object OpenGifs {
    const val MAX_BYTES = 2_000_000
    data class Result(val title: String, val licence: String, val source: String, val url: String, val size: Int)
    fun search(query: String): List<Result> {
        val terms = query.replace(Regex("[^\\p{L}\\p{N} -]"), " ").trim().take(80)
        if (terms.isBlank()) return emptyList()
        val search = URLEncoder.encode(terms + " filemime:\"image/gif\" filesize:<1953 filew:<401 fileh:<401", "UTF-8")
        val endpoint = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrlimit=30&gsrsearch=$search" +
            "&iiextmetadatafilter=LicenseShortName%7CAttributionRequired&prop=imageinfo&iiprop=url%7Csize%7Cmime%7Cextmetadata&format=json&formatversion=2"
        val root = JSONObject(Net.commons(endpoint, "commons.wikimedia.org", 4_000_000).toString(Charsets.UTF_8))
        if (root.has("error")) throw NetError("The open GIF library could not complete the search.")
        val pages = root.optJSONObject("query")?.optJSONArray("pages") ?: return emptyList()
        val found = ArrayList<Result>()
        for (i in 0 until pages.length()) {
            val page = pages.optJSONObject(i) ?: continue
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val metadata = info.optJSONObject("extmetadata") ?: continue
            fun value(key: String) = metadata.optJSONObject(key)?.optString("value").orEmpty()
            val license = value("LicenseShortName")
            if (license !in setOf("CC0", "CC0 1.0", "Public domain") || value("AttributionRequired").equals("true", true)) continue
            val width = info.optInt("width"); val height = info.optInt("height"); val size = info.optInt("size")
            if (info.optString("mime") != "image/gif" || width !in 1..400 || height !in 1..400 || size !in 1..MAX_BYTES) continue
            val url = info.optString("url")
            val parsed = runCatching { java.net.URL(url) }.getOrNull() ?: continue
            if (parsed.protocol != "https" || parsed.host != "upload.wikimedia.org" || parsed.userInfo != null || (parsed.port != -1 && parsed.port != 443)) continue
            val id = page.optLong("pageid")
            if (id <= 0) continue
            found.add(Result(page.optString("title").removePrefix("File:").removeSuffix(".gif").take(100), license,
                "https://commons.wikimedia.org/?curid=$id", url, size))
        }
        return found.take(12)
    }

    fun fetch(context: Context, result: Result): File? {
        val key = MessageDigest.getInstance("SHA-256").digest(result.url.toByteArray()).joinToString("") { "%02x".format(it) }
        val dir = File(context.cacheDir, "reactions").apply { mkdirs() }
        val file = File(dir, "commons-$key.gif")
        if (file.isFile && file.length() == result.size.toLong() && validAnimation(file.readBytes())) return file
        val bytes = Net.commons(result.url, "upload.wikimedia.org", minOf(MAX_BYTES, result.size))
        if (bytes.size != result.size || !validAnimation(bytes)) return null
        val temp = File(dir, "commons-$key.part")
        try {
            temp.writeBytes(bytes)
            if (!temp.renameTo(file)) return null
        } finally { temp.delete() }
        // Retain recently shared attachments; old public GIF previews can safely expire.
        val old = System.currentTimeMillis() - 86_400_000L
        dir.listFiles()?.filter { it.name.startsWith("commons-") && it.lastModified() < old }?.forEach { it.delete() }
        return file
    }

    fun uri(context: Context, file: File): Uri =
        androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".reactions", file)

    /** Validate structure, frame count and decoded pixel budget before passing to an Android decoder.
     * A static GIF is not an animated reaction; an oversized or malformed animation is rejected.
     */
    internal fun validAnimation(bytes: ByteArray, expanded: Boolean = false): Boolean {
        if (bytes.size !in 14..(if (expanded) 6_000_000 else MAX_BYTES) || String(bytes, 0, 6, Charsets.US_ASCII) !in setOf("GIF87a", "GIF89a")) return false
        var at = 6
        fun u8(): Int { if (at >= bytes.size) throw IllegalArgumentException(); return bytes[at++].toInt() and 255 }
        fun u16(): Int = u8() or (u8() shl 8)
        fun skip(n: Int) { if (n < 0 || at + n > bytes.size) throw IllegalArgumentException(); at += n }
        fun blocks() { while (true) { val n = u8(); if (n == 0) return; skip(n) } }
        return runCatching {
            val w = u16(); val h = u16()
            val maximum = if (expanded) 800 else 400
            val budget = if (expanded) 48_000_000L else 12_000_000L
            val cap = if (expanded) 200 else 100
            if (w !in 1..maximum || h !in 1..maximum) return false
            val global = u8(); skip(2)
            if (global and 128 != 0) skip(3 * (2 shl (global and 7)))
            var frames = 0
            while (at < bytes.size) {
                when (u8()) {
                    0x3b -> return frames in 2..cap
                    0x21 -> { u8(); blocks() }
                    0x2c -> {
                        val x = u16(); val y = u16(); val fw = u16(); val fh = u16()
                        if (fw <= 0 || fh <= 0 || x + fw > w || y + fh > h) return false
                        val local = u8()
                        if (local and 128 != 0) skip(3 * (2 shl (local and 7)))
                        if (u8() !in 2..8) return false
                        blocks()
                        frames++
                        if (frames > cap || frames.toLong() * w * h > budget) return false
                    }
                    else -> return false
                }
            }
            false
        }.getOrDefault(false)
    }
}
