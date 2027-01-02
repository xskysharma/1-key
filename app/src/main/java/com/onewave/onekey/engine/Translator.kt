package com.onewave.onekey.engine

import android.content.Context
import com.onewave.onekey.data.Secrets
import com.onewave.onekey.net.Net
import com.onewave.onekey.net.NetError
import com.onewave.onekey.settings.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A language that can be translated, with its own name for itself. */
class Tongue(val code: String, val name: String)

object Tongues {
    val all = listOf(
        Tongue("en", "English"), Tongue("en-hi", "Hinglish"), Tongue("hi", "हिन्दी"), Tongue("es", "Español"), Tongue("fr", "Français"),
        Tongue("ar", "العربية"), Tongue("bn", "বাংলা"), Tongue("pt", "Português"), Tongue("ru", "Русский"), Tongue("ur", "اردو"),
        Tongue("id", "Indonesia"), Tongue("de", "Deutsch"), Tongue("ja", "日本語"), Tongue("zh", "中文"), Tongue("tr", "Türkçe"),
        Tongue("vi", "Tiếng Việt"), Tongue("it", "Italiano"), Tongue("ko", "한국어"), Tongue("nl", "Nederlands"), Tongue("pl", "Polski"),
        Tongue("uk", "Українська"), Tongue("fa", "فارسی"), Tongue("ta", "தமிழ்"), Tongue("te", "తెలుగు"), Tongue("gu", "ગુજરાતી"),
        Tongue("kn", "ಕನ್ನಡ"), Tongue("ml", "മലയാളം"),
        Tongue("bg", "Български"), Tongue("ca", "Català"), Tongue("cs", "Čeština"), Tongue("da", "Dansk"), Tongue("el", "Ελληνικά"),
        Tongue("fi", "Suomi"), Tongue("he", "עברית"), Tongue("hr", "Hrvatski"), Tongue("hu", "Magyar"), Tongue("is", "Íslenska"),
        Tongue("lt", "Lietuvių"), Tongue("lv", "Latviešu"), Tongue("ms", "Bahasa Melayu"), Tongue("nb", "Norsk"), Tongue("ro", "Română"),
        Tongue("sk", "Slovenčina"), Tongue("sl", "Slovenščina"), Tongue("sr", "Српски"), Tongue("sv", "Svenska"),
        // These have no private model yet, so they need an online service.
        Tongue("mr", "मराठी"), Tongue("pa", "ਪੰਜਾਬੀ"), Tongue("ne", "नेपाली"), Tongue("mk", "Македонски"), Tongue("fil", "Filipino"),
    )
    fun name(code: String) = all.firstOrNull { it.code == code }?.name ?: code

    /** The language of [text] when its letters alone settle it, otherwise null. */
    fun byLetters(text: String): String? {
        val counts = HashMap<String, Int>()
        for (c in text) SCRIPTS.firstOrNull { c.code in it.first }?.let { counts.merge(it.second, 1, Int::plus) }
        // Japanese mixes its own letters with Chinese ones.
        if (counts["ja"] != null) return "ja"
        return counts.maxByOrNull { it.value }?.key
    }

    private val SCRIPTS = listOf(
        0x0900..0x097F to "hi", 0x0980..0x09FF to "bn", 0x0A00..0x0A7F to "pa", 0x0A80..0x0AFF to "gu", 0x0B80..0x0BFF to "ta", 0x0C00..0x0C7F to "te",
        0x0C80..0x0CFF to "kn", 0x0D00..0x0D7F to "ml", 0x0600..0x06FF to "ar", 0x0370..0x03FF to "el", 0x0590..0x05FF to "he", 0x0400..0x04FF to "ru", 0x3040..0x30FF to "ja",
        0xAC00..0xD7AF to "ko", 0x4E00..0x9FFF to "zh",
    )
}

/** Languages downloaded for private translation, each direction in its own folder. */
class OfflineModels(private val context: Context) {
    private class Part(val kind: String, val path: String, val size: Long, val sha256: String) {
        /** The engine tells file types apart by their endings. */
        val file get() = kind + if (kind.endsWith("ocab")) ".spm" else ".bin"
    }

    private val index: Map<String, List<Part>> by lazy {
        context.assets.open("translate/models.txt").bufferedReader().useLines { lines ->
            lines.filter(String::isNotBlank).map { it.split('\t') }.groupBy({ it[0] }) { Part(it[1], it[2], it[3].toLong(), it[4]) }
        }
    }
    private val root = File(context.filesDir, "translate")

    /** Is there a private model for this language in both directions? */
    fun offered(code: String) = "$code-en" in index && "en-$code" in index
    fun folder(pair: String) = File(root, pair)
    fun has(pair: String) = index[pair]?.let { parts -> parts.isNotEmpty() && parts.all { File(folder(pair), it.file).let { file -> file.isFile && file.length() > 0 } } } == true
    fun size(pairs: List<String>) = pairs.distinct().sumOf { pair ->
        index[pair].orEmpty().filterNot { File(folder(pair), it.file).let { file -> file.isFile && file.length() > 0 } }.sumOf { it.size }
    }
    fun installed(code: String) = has("$code-en") && has("en-$code")

    /** The steps between two languages. Everything meets at English. */
    fun route(from: String, to: String): List<String> = when {
        from == to -> emptyList()
        from == "en" || to == "en" -> listOf("$from-$to")
        else -> listOf("$from-en", "en-$to")
    }

    fun download(pairs: List<String>, stopped: () -> Boolean = { false }, onProgress: (Int) -> Unit) = synchronized(DOWNLOAD_LOCK) {
        val parts = pairs.distinct().map { pair ->
            pair to (index[pair] ?: throw NetError("This translation direction is unavailable offline."))
        }.flatMap { (pair, files) -> files.map { File(folder(pair), it.file) to it } }
            .filterNot { (file, _) -> file.isFile && file.length() > 0 }
        val total = parts.sumOf { it.second.size }.coerceAtLeast(1)
        var before = 0L
        for ((file, part) in parts) {
            if (stopped()) throw NetError("Download cancelled.")
            Net.download(HOST + part.path, file, part.sha256, unzip = true, stopped = stopped,
                expectedBytes = part.size) { onProgress(((before + it) * 100 / total).toInt().coerceIn(0, 100)) }
            before += part.size
        }
        onProgress(100)
    }

    /** Explicit repair only: never replace a working model in the background. */
    fun repair(pairs: List<String>, stopped: () -> Boolean = { false }, onProgress: (Int) -> Unit) = synchronized(DOWNLOAD_LOCK) {
        if (stopped()) throw NetError("Repair cancelled.")
        if (pairs.any { it !in index }) throw NetError("This translation direction is unavailable offline.")
        OfflineTranslator.close(context)
        for (pair in pairs.distinct()) if (!folder(pair).deleteRecursively()) throw NetError("Could not remove the damaged model.")
        download(pairs, stopped, onProgress)
    }

    fun remove(code: String) = synchronized(DOWNLOAD_LOCK) {
        OfflineTranslator.close(context)
        folder("$code-en").deleteRecursively()
        folder("en-$code").deleteRecursively()
    }

    private companion object {
        val DOWNLOAD_LOCK = Any()
        const val HOST = "https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/"
    }
}

enum class Service(val id: String, val label: String, val keyPage: String) {
    OFFLINE("offline", "On this phone", ""),
    PROTON("proton", "Proton Translate", "https://developer.proton.me/translate-api"),
    DEEPL("deepl", "DeepL", "https://www.deepl.com/pro-api"),
    GOOGLE("google", "Google Translate", "https://cloud.google.com/translate/docs/setup"),
    BING("bing", "Microsoft Bing", "https://azure.microsoft.com/products/ai-services/ai-translator");

    companion object { fun find(id: String) = entries.firstOrNull { it.id == id } ?: OFFLINE }
}

/** Languages are missing for this translation: [pairs] add up to [bytes]. */
class NeedsDownload(val pairs: List<String>, val bytes: Long) : Exception()
class NeedsRepair(val pairs: List<String>) : Exception()

/** Translates with whichever service the user picked. Call it away from the main thread. */
class Translator(private val context: Context, private val prefs: Prefs) {
    val models = OfflineModels(context)
    private val secrets = Secrets(context)
    private val script by lazy { hindiScript(context) }

    fun translate(text: String, from: String, to: String, allowOnline: Boolean = true): String {
        if (text.isBlank() || from == to) return text
        // Hinglish is Hindi in English letters, so it travels as Hindi.
        if (from == "en-hi") {
            val hindi = script.convert(text)
            return if (to == "hi") hindi else translate(hindi, "hi", to, allowOnline)
        }
        if (to == "en-hi") return Roman.write(if (from == "hi") text else translate(text, from, "hi", allowOnline))
        val service = if (allowOnline) Service.find(prefs.translateService) else Service.OFFLINE
        if (service == Service.OFFLINE) {
            if (!OfflineTranslator.available) throw NetError("This phone is too old for private translation. Pick an online service in settings.")
            val route = models.route(from, to)
            for (code in listOf(from, to)) if (code != "en" && !models.offered(code)) throw NetError("${Tongues.name(code)} needs an online service. You can choose one in settings.")
            val missing = route.filterNot(models::has)
            if (missing.isNotEmpty()) throw NeedsDownload(missing, models.size(missing))
            val translated = try { OfflineTranslator.translate(context, route.map(models::folder), text) }
                catch (_: NetError) { throw NeedsRepair(route) }
            if (translated.isBlank()) throw NeedsRepair(route)
            return translated
        }
        val key = secrets[service.id].ifEmpty { throw NetError("Add your ${service.label} key in settings first.") }
        return online(service, key, text, from, to).takeIf(String::isNotBlank)
            ?: throw NetError("The translation service returned no text. Nothing was inserted.")
    }

    private fun online(service: Service, key: String, text: String, from: String, to: String): String = try {
        when (service) {
            Service.PROTON, Service.DEEPL -> {
                val host = if (service == Service.PROTON) "https://translate-api.proton.me" else if (key.endsWith(":fx")) "https://api-free.deepl.com" else "https://api.deepl.com"
                val target = when (to) { "en" -> "EN-GB"; "pt" -> "PT-BR"; "zh" -> "ZH-HANS"; else -> to.uppercase() }
                val body = JSONObject().put("text", JSONArray().put(text)).put("source_lang", from.uppercase()).put("target_lang", target)
                val reply = Net.post("$host/v2/translate", mapOf("Authorization" to "DeepL-Auth-Key $key"), body.toString())
                JSONObject(reply).getJSONArray("translations").getJSONObject(0).getString("text")
            }
            Service.GOOGLE -> {
                val body = JSONObject().put("q", JSONArray().put(text)).put("source", from).put("target", to).put("format", "text")
                val reply = Net.post("https://translation.googleapis.com/language/translate/v2", mapOf("X-Goog-Api-Key" to key), body.toString())
                JSONObject(reply).getJSONObject("data").getJSONArray("translations").getJSONObject(0).getString("translatedText")
            }
            else -> {
                fun code(c: String) = if (c == "zh") "zh-Hans" else c
                val headers = buildMap {
                    put("Ocp-Apim-Subscription-Key", key)
                    if (prefs.bingRegion.isNotBlank()) put("Ocp-Apim-Subscription-Region", prefs.bingRegion.trim())
                }
                val reply = Net.post("https://api.cognitive.microsofttranslator.com/translate?api-version=3.0&from=${code(from)}&to=${code(to)}", headers, JSONArray().put(JSONObject().put("Text", text)).toString())
                JSONArray(reply).getJSONObject(0).getJSONArray("translations").getJSONObject(0).getString("text")
            }
        }
    } catch (e: org.json.JSONException) {
        throw NetError("${service.label} sent an answer 1-key could not read.")
    }
}

private var savedScript: Devanagari? = null

/** Shared by the script switch and the translator, and read only once. */
@Synchronized
fun hindiScript(context: Context): Devanagari = savedScript ?: context.assets.open("dict/roman-hi.txt").bufferedReader().useLines(::Devanagari).also { savedScript = it }
