package com.onewave.onekey.data

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.AtomicFile
import com.onewave.onekey.settings.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Clip(val text: String, val time: Long, val pinned: Boolean)

/** Copied text, kept only on this phone. Anything an app marks as sensitive is never kept. */
class ClipboardStore(
    private val context: Context,
    private val prefs: Prefs,
    private val canCapture: () -> Boolean = { false },
) {
    private val manager = context.getSystemService(ClipboardManager::class.java)
    private val file = AtomicFile(File(context.filesDir, "clipboard.json"))
    private val main = Handler(Looper.getMainLooper())
    private var started = false
    private val listener = ClipboardManager.OnPrimaryClipChangedListener { keep() }
    private var clips: List<Clip> = read()
    private val expire = Runnable { prune(); scheduleExpiry() }
    var onChange: (() -> Unit)? = null

    fun start() {
        if (started) return
        started = true
        manager.addPrimaryClipChangedListener(listener)
        prune()
        scheduleExpiry()
    }
    fun stop() {
        if (started) manager.removePrimaryClipChangedListener(listener)
        started = false
        main.removeCallbacks(expire)
        onChange = null
    }

    private fun bounded(items: List<Clip>, now: Long = System.currentTimeMillis()): List<Clip> =
        ClipboardRetention.retain(items, now, prefs.clipboardHours)

    private fun prune(notify: Boolean = true) {
        val fresh = bounded(clips)
        if (fresh != clips) save(fresh, notify)
    }

    private fun scheduleExpiry() {
        main.removeCallbacks(expire)
        if (!started) return
        val next = clips.filterNot(Clip::pinned).minOfOrNull { ClipboardRetention.expires(it.time, prefs.clipboardHours) } ?: return
        main.postDelayed(expire, (next - System.currentTimeMillis() + 1).coerceIn(1, 60_000L))
    }

    fun all(): List<Clip> {
        prune(false)
        scheduleExpiry()
        return if (!prefs.clipboard || prefs.incognito || !canCapture()) emptyList()
        else clips.sortedWith(compareByDescending<Clip> { it.pinned }.thenByDescending { it.time })
    }

    /** Text copied within the last minute, offered only in an eligible editor. */
    fun justCopied(): Clip? {
        prune(false)
        if (!prefs.clipboard || prefs.incognito || !canCapture()) return null
        return clips.maxByOrNull { it.time }?.takeIf {
            !com.onewave.onekey.ime.Sensitive.code(it.text) && System.currentTimeMillis() - it.time in 0L until 60_000L
        }
    }

    private fun keep() {
        if (!prefs.clipboard || prefs.incognito || !canCapture()) return
        val clip = runCatching { manager.primaryClip }.getOrNull() ?: return
        val extras = clip.description.extras
        val key = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
        if (extras?.getBoolean(key) == true || clip.itemCount == 0) return
        val text = clip.getItemAt(0).text?.toString()?.take(MAX_LENGTH)?.takeIf(String::isNotBlank) ?: return
        if (com.onewave.onekey.ime.Sensitive.code(text)) return
        val pinned = clips.firstOrNull { it.text == text }?.pinned == true
        save(listOf(Clip(text, System.currentTimeMillis(), pinned)) + clips.filter { it.text != text })
    }

    fun togglePin(clip: Clip) {
        if (!clip.pinned && clips.count(Clip::pinned) >= ClipboardRetention.MAX_PINNED) return
        save(clips.map { if (it.text == clip.text) it.copy(pinned = !it.pinned) else it })
    }
    fun remove(clip: Clip) = save(clips.filter { it.text != clip.text })
    fun clearUnpinned() = save(clips.filter(Clip::pinned))
    fun clearAll() = save(emptyList())

    private fun read(): List<Clip> = runCatching {
        val list = JSONArray(file.readFully().toString(Charsets.UTF_8))
        List(list.length()) { i -> list.getJSONObject(i).let { Clip(it.getString("text"), it.getLong("time"), it.getBoolean("pinned")) } }
    }.getOrDefault(emptyList())

    private fun save(next: List<Clip>, notify: Boolean = true) {
        clips = bounded(next)
        val list = JSONArray(clips.map { JSONObject().put("text", it.text).put("time", it.time).put("pinned", it.pinned) })
        runCatching {
            val out = file.startWrite()
            try {
                out.write(list.toString().toByteArray(Charsets.UTF_8))
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                throw e
            }
        }
        scheduleExpiry()
        if (notify) onChange?.invoke()
    }

    private companion object {
        const val MAX_LENGTH = 20_000
    }
}

/** Pure retention policy, tested without Android storage. */
internal object ClipboardRetention {
    val choices = linkedMapOf(1 to "1 hour", 24 to "1 day", 168 to "1 week", 720 to "1 month",
        1440 to "2 months", 4320 to "6 months", 8760 to "1 year", 17520 to "24 months")
    private val months = mapOf(720 to 1L, 1440 to 2L, 4320 to 6L, 8760 to 12L, 17520 to 24L)
    fun expires(time: Long, hours: Int): Long {
        val count = months[hours] ?: return time + hours.coerceIn(1, 168) * 3_600_000L
        return java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneOffset.UTC)
            .plusMonths(count).toInstant().toEpochMilli()
    }

    const val MAX_PINNED = 40
    const val MAX_RECENT = 40

    fun retain(items: List<Clip>, now: Long, hours: Int): List<Clip> {
        val sorted = items.asSequence().filter { it.time in 0L..now && (it.pinned || expires(it.time, hours) > now) }
            .sortedByDescending(Clip::time).distinctBy(Clip::text)
            .filterNot { com.onewave.onekey.ime.Sensitive.code(it.text) }.toList()
        return sorted.filter(Clip::pinned).take(MAX_PINNED) +
            sorted.filterNot(Clip::pinned).take(MAX_RECENT)
    }
}

/** Local snippets. Existing shortcut preferences are preserved without a migration. */
class Shortcuts(private val prefs: Prefs) {
    private var cachedSource: String? = null
    private var cached: Map<String, String> = emptyMap()

    fun all(): Map<String, String> {
        val source = prefs.store.getString("shortcuts", "{}") ?: "{}"
        if (cachedSource != source) {
            cached = runCatching {
                val saved = JSONObject(source)
                saved.keys().asSequence().associateWith(saved::getString).toSortedMap()
            }.getOrDefault(emptyMap())
            cachedSource = source
        }
        return cached
    }

    fun set(short: String, full: String, previous: String? = null): Boolean {
        val name = SnippetRules.key(short)
        if (!SnippetRules.valid(name) || full.isBlank() || full.length > SnippetRules.MAX_BODY) return false
        val old = all()
        if (name != previous && name in old) return false
        save((if (previous == null) old else old - previous) + (name to full))
        return true
    }
    fun remove(short: String) = save(all() - short)
    fun expand(word: String) = all()[SnippetRules.key(word)]

    private fun save(next: Map<String, String>) =
        prefs.store.edit().putString("shortcuts", JSONObject(next).toString()).apply()
}
