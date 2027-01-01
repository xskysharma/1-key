package com.onewave.onekey.data

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import com.onewave.onekey.settings.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Clip(val text: String, val time: Long, val pinned: Boolean)

/** Copied text, kept only on this phone. Anything an app marks as sensitive is never kept. */
class ClipboardStore(private val context: Context, private val prefs: Prefs) {
    private val manager = context.getSystemService(ClipboardManager::class.java)
    private val file = File(context.filesDir, "clipboard.json")
    private val listener = ClipboardManager.OnPrimaryClipChangedListener { keep() }
    private var clips: List<Clip> = read()
    var onChange: (() -> Unit)? = null

    fun start() = manager.addPrimaryClipChangedListener(listener)
    fun stop() = manager.removePrimaryClipChangedListener(listener)

    fun all(): List<Clip> {
        val oldest = System.currentTimeMillis() - prefs.clipboardHours * 3_600_000L
        val fresh = clips.filter { it.pinned || it.time >= oldest }
        if (fresh.size != clips.size) save(fresh)
        return clips.sortedWith(compareByDescending<Clip> { it.pinned }.thenByDescending { it.time })
    }

    /** Text copied within the last minute, offered in the top bar. */
    fun justCopied() = if (!prefs.clipboard || prefs.incognito) null else
        clips.maxByOrNull { it.time }?.takeIf { !com.onewave.onekey.ime.Sensitive.code(it.text) && System.currentTimeMillis() - it.time in 0L until 60_000L }

    private fun keep() {
        if (!prefs.clipboard || prefs.incognito) return
        val clip = runCatching { manager.primaryClip }.getOrNull() ?: return
        val extras = clip.description.extras
        val key = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
        if (extras?.getBoolean(key) == true || clip.itemCount == 0) return
        val text = clip.getItemAt(0).text?.toString()?.take(MAX_LENGTH)?.takeIf(String::isNotBlank) ?: return
        if (com.onewave.onekey.ime.Sensitive.code(text)) return
        val pinned = clips.firstOrNull { it.text == text }?.pinned == true
        save((listOf(Clip(text, System.currentTimeMillis(), pinned)) + clips.filter { it.text != text }).let { list ->
            list.filter(Clip::pinned) + list.filterNot(Clip::pinned).take(MAX_CLIPS)
        })
    }

    fun togglePin(clip: Clip) = save(clips.map { if (it.text == clip.text) it.copy(pinned = !it.pinned) else it })
    fun remove(clip: Clip) = save(clips.filter { it.text != clip.text })
    fun clearUnpinned() = save(clips.filter(Clip::pinned))

    private fun read(): List<Clip> = runCatching {
        val list = JSONArray(file.readText())
        List(list.length()) { i -> list.getJSONObject(i).let { Clip(it.getString("text"), it.getLong("time"), it.getBoolean("pinned")) } }
    }.getOrDefault(emptyList())

    private fun save(next: List<Clip>) {
        clips = next
        val list = JSONArray(next.map { JSONObject().put("text", it.text).put("time", it.time).put("pinned", it.pinned) })
        runCatching { file.writeText(list.toString()) }
        onChange?.invoke()
    }

    private companion object {
        const val MAX_CLIPS = 40
        const val MAX_LENGTH = 20_000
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
