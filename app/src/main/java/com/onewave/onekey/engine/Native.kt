package com.onewave.onekey.engine

/** Direct calls into the Rust engine. Use [TypingEngine], which is safe to call from any thread. */
internal object Native {
    init {
        System.loadLibrary("onekey")
    }

    @JvmStatic external fun create(words: String, phrases: String, pairs: String, letters: String, sounds: String, careful: Boolean): Long
    @JvmStatic external fun destroy(handle: Long)
    @JvmStatic external fun suggest(handle: Long, previous: String, typed: String, touches: FloatArray, count: Int): String?
    @JvmStatic external fun analyze(handle: Long, previous: String, typed: String, touches: FloatArray, correct: Boolean, count: Int): String?
    @JvmStatic external fun autocorrect(handle: Long, previous: String, typed: String, touches: FloatArray): String?
    @JvmStatic external fun placeKeys(handle: Long, letters: String, centres: FloatArray, keyWidth: Float, rowHeight: Float)
    @JvmStatic external fun glide(handle: Long, previous: String, path: FloatArray): String?

    @JvmStatic external fun learn(handle: Long, previous: String, word: String)
    @JvmStatic external fun forget(handle: Long, word: String)
    @JvmStatic external fun clear(handle: Long)
    @JvmStatic external fun save(handle: Long): String?
    @JvmStatic external fun restore(handle: Long, saved: String)
}

/**
 * One language's typing engine.
 *
 * Every call holds a lock so that [close] can never free the engine while
 * another thread is still using it.
 */
class TypingEngine(words: String, phrases: String, pairs: String, private val letters: String, sounds: String = "", private val korean: Boolean = false, careful: Boolean = false) : AutoCloseable {
    private val lock = Any()
    private var handle = Native.create(into(words), into(phrases), pairs, letters, sounds, careful)

    private inline fun <T> use(empty: T, work: (Long) -> T): T =
        synchronized(lock) { if (handle == 0L) empty else work(handle) }

    /** Korean goes through the engine as single letters, so half a syllable still finds its word. */
    private fun into(text: String) = if (korean) Hangul.keys(text) else text
    private fun out(text: String) = if (korean) Hangul.join(text) else text
    private fun String?.toWords() = this?.split('\n')?.filter(String::isNotEmpty)?.map(::out).orEmpty()

    /** [touches] holds x and y of the tap for each typed letter, or nothing when that is not known. */
    fun suggest(previous: String, typed: String, touches: FloatArray = NONE, count: Int = 3): List<String> =
        use(emptyList()) { Native.suggest(it, into(previous), into(typed), if (korean) NONE else touches, count).toWords() }

    data class Analysis(val correction: String?, val words: List<String>)

    fun analyze(previous: String, typed: String, touches: FloatArray, correct: Boolean, count: Int): Analysis =
        use(Analysis(null, emptyList())) { handle ->
            val raw = Native.analyze(handle, into(previous), into(typed), if (korean) NONE else touches, correct, count).orEmpty()
            Analysis(raw.substringBefore('\n').takeIf { it.isNotEmpty() && '\n' in raw }?.let(::out),
                raw.substringAfter('\n', "").toWords())
        }

    /** The replacement to insert on Space, or null to keep what was typed. */
    fun autocorrect(previous: String, typed: String, touches: FloatArray = NONE): String? =
        use(null) { Native.autocorrect(it, into(previous), into(typed), if (korean) NONE else touches)?.takeIf(String::isNotEmpty)?.let(::out) }

    /** Where the keys are on screen. [centres] holds x and y for each key in the order of [keys]. */
    fun placeKeys(keys: String, centres: FloatArray, keyWidth: Float, rowHeight: Float) =
        use(Unit) { Native.placeKeys(it, keys, centres, keyWidth, rowHeight) }

    fun glide(previous: String, path: FloatArray): List<String> = use(emptyList()) { Native.glide(it, into(previous), path).toWords() }

    /** Never call this for passwords, private mode or fields that forbid learning. */
    fun learn(previous: String, word: String) = use(Unit) { Native.learn(it, into(previous), into(word)) }

    fun forget(word: String) = use(Unit) { Native.forget(it, into(word)) }

    fun clearLearning() = use(Unit) { Native.clear(it) }

    fun saveLearning(): String = use("") { Native.save(it).orEmpty() }

    fun restoreLearning(saved: String) = use(Unit) { Native.restore(it, saved) }

    override fun close() = synchronized(lock) {
        if (handle != 0L) Native.destroy(handle)
        handle = 0L
    }

    private companion object { val NONE = FloatArray(0) }
}
