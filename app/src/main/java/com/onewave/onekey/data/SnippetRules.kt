package com.onewave.onekey.data

import java.util.Locale

/** Exact token boundaries keep shortcuts out of emails, URLs, other words and mid-word edits. */
internal object SnippetRules {
    const val MAX_TRIGGER = 32
    const val MAX_BODY = 20_000
    private val valid = Regex("[!;/]?[\\p{L}\\p{N}_][\\p{L}\\p{M}\\p{N}_-]*")
    private val tail = Regex("(?:^|[\\s(\\[{])([!;/]?[\\p{L}\\p{N}_][\\p{L}\\p{M}\\p{N}_-]*)$")
    // No editor reads for unrelated ordinary words. Compound triggers can contain digits and separators.
    fun mightMatch(saved: Map<String, String>, typed: String): Boolean {
        if (saved.isEmpty() || typed.length > MAX_TRIGGER) return false
        val suffix = key(typed)
        return suffix.isEmpty() || suffix in saved || saved.keys.any {
            if (it.firstOrNull() in listOf('!', ';', '/')) it.contains(suffix) else it.endsWith(suffix)
        }
    }

    fun render(body: String, now: java.util.Date = java.util.Date()): String {
        if ("{{" !in body) return body
        return body.replace("{{date}}", java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(now))
            .replace("{{time}}", java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(now))
    }

    fun key(trigger: String) = trigger.trim().lowercase(Locale.ROOT)
    fun valid(trigger: String) = trigger.length in 1..MAX_TRIGGER && valid.matches(trigger)
    fun token(before: String, after: String): String? {
        if (after.firstOrNull()?.let { !it.isWhitespace() && it !in ".,!?;:)]}、。？！" } == true) return null
        return tail.find(before)?.groupValues?.get(1)?.takeIf(::valid)
    }
    fun matches(saved: Map<String,String>, prefix: String): List<Map.Entry<String,String>> {
        val needle = key(prefix)
        if (!valid(needle)) return emptyList()
        // Ordinary words should not displace predictions merely because of a shared prefix.
        val explicit = needle.first() in "!;/"
        return saved.entries.asSequence().filter {
            it.key == needle || (explicit && it.key.startsWith(needle))
        }.sortedWith(compareBy<Map.Entry<String,String>> { it.key != needle }.thenBy { it.key.length }.thenBy { it.key }).take(5).toList()
    }
    fun find(saved: Map<String,String>, query: String): List<Map.Entry<String,String>> {
        val q = query.trim()
        return saved.entries.filter { q.isBlank() || it.key.contains(q,true) || it.value.contains(q,true) }
            .sortedWith(compareBy<Map.Entry<String,String>> { !it.key.equals(q,true) }.thenBy { !it.key.startsWith(q,true) }.thenBy { it.key })
    }
    fun preview(body: String) = body.replace(Regex("\\s+"), " ").trim().take(80)
}
