package com.onewave.onekey.ime

import android.text.InputType

/** Outer editor rules stay intact while search or translation has its own cursor. */
internal data class FieldMode(val type: Int, val password: Boolean, val literal: Boolean, val noWords: Boolean) {
    val numeric get() = type == InputType.TYPE_CLASS_NUMBER || type == InputType.TYPE_CLASS_PHONE || type == InputType.TYPE_CLASS_DATETIME
    val translationText get() = type == InputType.TYPE_CLASS_TEXT && !password && !literal

    companion object {
        fun from(input: Int, hint: String = "", compatible: Boolean = false): FieldMode {
            val type = input and InputType.TYPE_MASK_CLASS
            val variation = input and InputType.TYPE_MASK_VARIATION
            val password = Sensitive.field(hint) || when (type) {
                InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
                InputType.TYPE_CLASS_TEXT -> when (variation) {
                    InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD -> true
                    else -> false
                }
                else -> false
            }
            val literal = password || type != InputType.TYPE_CLASS_TEXT || when (variation) {
                InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> true
                else -> false
            }
            return FieldMode(type, password, literal, literal || !compatible && input and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
        }
    }
}

internal data class PreparedCorrection(val ticket: Int, val word: String, val fix: String) {
    fun forWord(current: Int, typed: String) = fix.takeIf { current == ticket && typed == word }
}

// Preserve acronyms, mixed-case names and long identifiers before lowercasing for lookup.
internal fun correctionEligible(word: String): Boolean =
    word.length in 2..48 && (1 until word.length).none { word[it].isUpperCase() || word[it].isDigit() }


internal object Sensitive {
    private val label = Regex("""(?i)(?:ओटीपी|सत्यापन कोड|ওটিপি|যাচাইকরণ কোড|验证码|驗證碼|確認コード|인증번호|رمز التحقق|código de verificación|code de vérification|bestätigungscode|\botp\b|one[ _-]?time|pass[ _-]?(?:word|code)|\bpin\b|(?:verification|login|security|auth|sms|confirmation|2fa)[ _-]?(?:code|pin)|\bcvv\b|\bcvc\b|totp|otp(?:input|code|field))""")
    private val digits = Regex("""(?<!\p{Nd})\p{Nd}(?:[ -]?\p{Nd}){3,7}(?!\p{Nd})""")
    fun field(hint: String) = label.containsMatchIn(hint.replace('_', ' '))
    fun code(text: String): Boolean {
        val trimmed = text.trim()
        return digits.containsMatchIn(trimmed) && (field(trimmed) || Regex("""(?i)\bcode\b""").containsMatchIn(trimmed) || trimmed.all { it.isDigit() || it == ' ' || it == '-' })
    }
}

internal object Writing {
    private val spoken = Regex("""(?i)\b(new paragraph|new line|question mark|exclamation mark|full stop|semicolon|colon|comma)\b""")
    private val marks = mapOf("new paragraph" to "\n\n", "new line" to "\n", "question mark" to "?",
        "exclamation mark" to "!", "full stop" to ".", "semicolon" to ";", "colon" to ":", "comma" to ",")
    fun dictation(text: String): String {
        if (!spoken.containsMatchIn(text)) return text
        val clean = spoken.replace(text) { marks.getValue(it.value.lowercase()) }
        return clean.replace(Regex(""" +([,.?!;:\n])"""), "$1").replace(Regex("""\n +"""), "\n")
            .replace(Regex("""([?!.])\.+"""), "$1")
            .replace(Regex("""(^|[.!?]\s+|\n)([a-z])""")) { it.groupValues[1] + it.groupValues[2].uppercase() }
    }
    /** Format the complete English transcript, not each recognition chunk in isolation. */
    fun speech(text: String, commands: Boolean, automatic: Boolean, finished: Boolean, sentenceStart: Boolean): String {
        var value = if (commands) dictation(text) else text
        if (!automatic || value.isBlank()) return value
        value = value.replace(Regex("""[ \t]+([,.!?;:])"""), "$1")
            .replace(Regex("""([!?;])(?=[A-Za-z])"""), "$1 ")
        if (sentenceStart) value = value.replaceFirstChar { it.uppercase() }
        value = value.replace(Regex("""([.!?]\s+|\n)([a-z])""")) {
            it.groupValues[1] + it.groupValues[2].uppercase()
        }
        if (finished) {
            value = value.trimEnd()
            // Only infer a question mark for familiar direct question openings.
            val question = Regex("""(?i)^(?:(?:who|what|where|when|why|how)\s+|(?:can|could|would|will|should|do|does|did|is|are|was|were|have|has)\s+(?:i|you|he|she|it|we|they)\b)""")
            if (value.isNotEmpty() && value.last().isLetterOrDigit())
                value += if (question.containsMatchIn(value)) "?" else "."
        }
        return value
    }

    fun tidy(text: String) = text.lines().joinToString("\n") { line ->
        line.trim().replace(Regex("""[ \t]+"""), " ").replace(Regex(""" +([,!?;:])"""), "$1")
            .replace(Regex("""([,!?;:])(?=[a-zA-Z])"""), "$1 ")
    }
    /** Small transparent local writing options; never invent facts or use a cloud model. */
    fun tone(text: String, style: String): String {
        val clean = tidy(text)
        val transformed = when (style) {
            "Professional" -> clean.replace(Regex("""(?i)\bi'm\b"""), "I am")
                .replace(Regex("""(?i)\bcan't\b"""), "cannot")
                .replace(Regex("""(?i)\bwon't\b"""), "will not")
                .replace(Regex("""(?i)\bdon't\b"""), "do not")
                .replace(Regex("""(?i)\b(?:asap)\b"""), "as soon as possible")
                .replace(Regex("""(?i)^hey([, !])"""), "Hello$1")
            "Casual" -> clean.replace(Regex("""(?i)\bi am\b"""), "I'm")
                .replace(Regex("""(?i)\bdo not\b"""), "don't")
                .replace(Regex("""(?i)\bcannot\b"""), "can't")
            "Polite" -> clean.replace(Regex("""(?i)^(send|tell|share|confirm|check|reply|provide)\s+(.+?)[.!]?$""")) {
                "Could you please " + it.groupValues[1].lowercase() + " " + it.groupValues[2] + "?"
            }
            else -> clean
        }
        return transformed.replaceFirstChar { it.uppercase() }
    }

    fun shorten(text: String) = tidy(text).replace(Regex("(?i)\\bin order to\\b"), "to")
        .replace(Regex("(?i)\\bat this point in time\\b"), "now")
        .replace(Regex("(?i)\\bdue to the fact that\\b"), "because")
        .replace(Regex("(?i)\\bas soon as possible\\b"), "soon")
        .replaceFirstChar { it.uppercase() }
}

internal object ChatWords {
    private val following = mapOf(
        "kaise" to "ho hain hai", "kya" to "kar hua hai", "kar" to "rahe raha rahi",
        "rahe" to "ho hain the", "raha" to "hoon hai tha", "rahi" to "hoon hai thi",
        "aap" to "kaise kya kab", "tum" to "kya kaise kab", "main" to "bhi abhi ghar",
        "bahut" to "accha achha badhiya", "mujhe" to "bhi nahi laga", "ghar" to "par ja aa",
        "kal" to "milte subah ka", "ho" to "kya na tum", "milte" to "hain hai kal",
        "kahan" to "ho hai ja", "nahi" to "hai pata hua", "theek" to "hai hoon ho",
        "koi" to "baat nahi bhi", "baat" to "nahi kar hai", "aa" to "raha rahi gaya",
        "pata" to "hai nahi tha", "abhi" to "tak aa nahi", "kuch" to "nahi bhi aur"
    )
    private val phrases = mapOf(
        "aap kaise" to "hain ho", "tum kaise" to "ho", "main theek" to "hoon hu",
        "mujhe nahi" to "pata chahiye", "kya kar" to "rahe raha rahi",
        "aap kya" to "kar rahe soch", "main ghar" to "ja raha par",
        "kal subah" to "milte aana jaana", "koi baat" to "nahi",
        "bahut accha" to "hai laga", "kaam kar" to "raha rahe rahi",
        "mera phone" to "hai kahan", "aaj kya" to "karna hua",
        "abhi tak" to "nahi hua", "phir kab" to "milenge milna",
        "mujhe lagta" to "hai", "aap ko" to "kya kaise",
        "ghar par" to "ho hai hain", "main bhi" to "aa hoon kar",
        "sab theek" to "hai", "kitni der" to "lagegi baad"
    )
    private val common = "accha achha abhi aap bahut bhai bilkul badiya batao chahiye chalo dhanyavaad dost ghar haan hai hain hoon hu hum jaana jaldi kaise kahan kar kya kyun kab konsa main mein milte milenge mujhe mera meri nahi nahin nhi phir please raha rahi rahe samajh shukriya thik theek thoda tum tumhara waqt yaar zaroor".split(' ')
    fun predict(context: String, prefix: String): String? {
        val words = context.lowercase().split(Regex("[^a-z]+")).filter(String::isNotEmpty)
        val prior = words.lastOrNull().orEmpty()
        val next = (phrases[words.takeLast(2).joinToString(" ")].orEmpty().split(' ') +
            following[prior].orEmpty().split(' ')).filter(String::isNotEmpty).distinct()
        return next.firstOrNull { it.startsWith(prefix) && it != prefix }
            ?: if (prefix.length >= 2) common.firstOrNull { it.startsWith(prefix) && it != prefix } else null
    }
}

/** At most one queued prediction and one running prediction on the typing worker.
 * New input replaces obsolete work without delaying glide or dictionary learning tasks. */
internal class LatestWork(private val executor: java.util.concurrent.Executor) {
    private var next: (() -> Unit)? = null
    private var scheduled = false

    @Synchronized fun submit(action: () -> Unit) {
        next = action
        if (!scheduled) {
            scheduled = true
            enqueue()
        }
    }

    @Synchronized fun clear() { next = null }

    private fun enqueue() {
        try { executor.execute(::runOne) }
        catch (_: java.util.concurrent.RejectedExecutionException) { scheduled = false; next = null }
    }

    private fun runOne() {
        val action = synchronized(this) { next.also { next = null } }
        try { action?.invoke() } finally {
            synchronized(this) {
                if (next == null) scheduled = false
                else enqueue() // yields to glide, layout and learning already queued
            }
        }
    }
}

/** Main thread only. A suggestion may be superseded, a typed gesture may not. */
internal class GlideQueue {
    private val waiting = ArrayDeque<() -> Unit>()
    private var serial = 0L
    var pending = false
        private set

    fun defer(action: () -> Unit) { waiting.addLast(action) }
    fun start(): Long { pending = true; return ++serial }
    fun cancel() { serial++; pending = false; waiting.clear() }
    fun finish(token: Long, insert: () -> Unit) {
        if (token != serial || !pending) return
        pending = false
        try { insert() } finally {
            while (!pending && waiting.isNotEmpty()) waiting.removeFirst().invoke()
        }
    }
}

internal fun sentenceStart(prefix: CharSequence?): Boolean {
    if (prefix == null) return false
    if (prefix.isEmpty()) return true
    var i = prefix.lastIndex
    while (i >= 0 && prefix[i].isWhitespace()) {
        if (prefix[i] == '\n') return true
        i--
    }
    if (i < 0) return false
    val separated = i < prefix.lastIndex
    while (i >= 0 && prefix[i] in "\"'”’)]}»") i--
    if (i < 0) return false
    return prefix[i] in "!?।॥…。！？۔؟" || prefix[i] == '.' && (separated || i == 0 || !prefix[i-1].isDigit())
}

/** Apply literal whole phrases once so replacements cannot trigger each other. */
internal object VoiceSpellings {
    fun apply(text: String, rules: String): String {
        if (rules.isBlank() || text.isBlank()) return text
        val words = sortedMapOf<String, String>(String.CASE_INSENSITIVE_ORDER)
        rules.take(1500).split(',', '\n').forEach {
            val key = it.substringBefore('=').trim()
            val value = it.substringAfter('=', "").trim()
            if (key.length in 1..80 && value.length in 1..100) words[key] = value
        }
        if (words.isEmpty()) return text
        val alternatives = words.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
        val token = "[\\p{L}\\p{N}\\p{M}_]"
        return Regex("(?<!$token)(?:$alternatives)(?!$token)", RegexOption.IGNORE_CASE)
            .replace(text) { words[it.value] ?: it.value }
    }
}

/** A small, conservative dictionary of unambiguous spellings; never waits for JNI. */
internal object InstantEnglish {
    private val forms = mapOf(
        "i" to "I", "whats" to "what's", "wheres" to "where's", "whens" to "when's",
        "whos" to "who's", "hows" to "how's", "whys" to "why's", "thats" to "that's",
        "theres" to "there's", "heres" to "here's", "youre" to "you're", "theyre" to "they're",
        "youve" to "you've", "weve" to "we've", "theyve" to "they've", "ive" to "I've",
        "youll" to "you'll", "theyll" to "they'll", "im" to "I'm",
        "mustnt" to "mustn't", "neednt" to "needn't", "couldve" to "could've",
        "wouldve" to "would've", "shouldve" to "should've", "mightve" to "might've",
        "maam" to "ma'am", "isnt" to "isn't", "arent" to "aren't",
        "wasnt" to "wasn't", "werent" to "weren't", "doesnt" to "doesn't",
        "didnt" to "didn't", "couldnt" to "couldn't", "wouldnt" to "wouldn't",
        "shouldnt" to "shouldn't", "havent" to "haven't", "hasnt" to "hasn't",
        "hadnt" to "hadn't", "dont" to "don't",
        "teh" to "the", "thsi" to "this", "taht" to "that", "jsut" to "just",
        "keybaord" to "keyboard", "keyborad" to "keyboard", "recieve" to "receive",
        "recieved" to "received", "becuase" to "because", "becasue" to "because",
        "tomorow" to "tomorrow", "tommorow" to "tomorrow", "tommorrow" to "tomorrow",
        "thnaks" to "thanks", "tahnks" to "thanks", "freind" to "friend",
        "adn" to "and", "definately" to "definitely", "definatly" to "definitely",
        "diffrent" to "different", "langauge" to "language", "sugestion" to "suggestion"
    )
    private val commonChat = setOf("whats", "maam", "dont", "doesnt", "isnt", "didnt", "thats", "youre")
    private val ambiguous = setOf("im", "ive", "whos", "heres", "theres", "adn", "i")
    fun safe(language: String, typed: String): Boolean {
        val key = typed.lowercase()
        if (key !in forms || key in ambiguous && !(key == "i" && language == "en")) return false
        if (language == "en-hi" && key !in commonChat) return false
        return language.startsWith("en") && (typed.first().isLowerCase() || forms.getValue(key).contains(39.toChar()))
    }
    private val optional = mapOf("cant" to "can't", "wont" to "won't", "its" to "it's",
        "lets" to "let's", "were" to "we're", "well" to "we'll", "ill" to "I'll", "id" to "I'd",
        "shell" to "she'll", "hell" to "he'll", "wed" to "we'd", "shed" to "she'd")
    fun suggest(language: String, typed: String): String? {
        if (!language.startsWith("en") || typed.drop(1).any(Char::isUpperCase)) return null
        return fix(language, typed) ?: optional[typed.lowercase()]?.let {
            if (typed.first().isUpperCase()) it.replaceFirstChar(Char::uppercaseChar) else it
        }
    }
    fun protect(language: String, typed: String) = language.startsWith("en") &&
        (typed.lowercase() in optional || typed.equals("so", true))

    private val token = Regex("""(?<![\w'’@/.-])[a-zA-Z]+(?![\w'’@/-]|\.[a-zA-Z])""")
    fun proofread(text: String): String = if (text.contains("://") || text.contains('@') || text.contains(96.toChar())) text
        else token.replace(text) { fix("en", it.value) ?: it.value }

    fun fix(language: String, typed: String): String? {
        if (!language.startsWith("en") || typed.isEmpty() ||
            typed.drop(1).any { it.isUpperCase() }) return null
        val fix = forms[typed.lowercase()] ?: return null
        return if (typed.first().isUpperCase()) fix.replaceFirstChar(Char::uppercaseChar) else fix
    }
}


/** Shared snooze logic avoids repeated alerts, but a newer release is never hidden by an older snooze. */
internal object UpdatePrompt {
    fun snoozed(version: String, later: String, until: Long, now: Long) =
        version == later && until > now
}

/** A translation belongs to the exact draft, language direction and provider.
 * It must survive a rejected editor write so the user can retry or copy it. */
internal data class TranslationRequest(val text: String, val from: String, val to: String, val service: String)

internal class TranslationPreview {
    private var ready: Pair<TranslationRequest, String>? = null
    fun clear() { ready = null }
    fun accept(request: TranslationRequest, value: String): Boolean {
        if (request.text.isBlank() || value.isBlank()) return false
        ready = request to value
        return true
    }
    fun value(request: TranslationRequest): String? = ready?.takeIf { it.first == request }?.second
    fun insert(request: TranslationRequest, write: (String) -> Boolean): Boolean {
        val text = value(request) ?: return false
        if (!runCatching { write(text) }.getOrDefault(false)) return false
        clear()
        return true
    }
}


/** Per recording, used only on the main thread. Keep at most one queued translation. */
internal class TranslationQueue {
    data class Item(val text: String, val final: Boolean)
    private var active = false
    private var ended = false
    private var pending: Item? = null

    fun offer(text: String, final: Boolean): Item? {
        if (ended || text.isBlank()) return null
        ended = final
        val item = Item(text, final)
        if (active) { pending = item; return null }
        active = true
        return item
    }

    fun complete(): Item? {
        val next = pending
        pending = null
        active = next != null
        return next
    }
}
