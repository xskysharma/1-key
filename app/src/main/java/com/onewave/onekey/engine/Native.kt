package com.onewave.onekey.engine

/** Direct calls into the Rust engine. Use [TypingEngine], which is safe to call from any thread. */
internal object Native {
    init {
        System.loadLibrary("onekey")
    }

    @JvmStatic external fun create(words: String, phrases: String, letters: String, sounds: String): Long
    @JvmStatic external fun destroy(handle: Long)
    @JvmStatic external fun suggest(handle: Long, previous: String, typed: String, count: Int): String?
    @JvmStatic external fun autocorrect(handle: Long, typed: String): String?
    @JvmStatic external fun glide(
        handle: Long,
        letters: String,
        centres: FloatArray,
        path: FloatArray,
        keyWidth: Float,
        rowHeight: Float,
    ): String?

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
class TypingEngine(words: String, phrases: String, private val letters: String, sounds: String = "", private val korean: Boolean = false) : AutoCloseable {
    private val lock = Any()
    private var handle = Native.create(into(words), into(phrases), letters, sounds)

    private inline fun <T> use(empty: T, work: (Long) -> T): T =
        synchronized(lock) { if (handle == 0L) empty else work(handle) }

    /** Korean goes through the engine as single letters, so half a syllable still finds its word. */
    private fun into(text: String) = if (korean) Hangul.keys(text) else text
    private fun out(text: String) = if (korean) Hangul.join(text) else text
    private fun String?.toWords() = this?.split('\n')?.filter(String::isNotEmpty)?.map(::out).orEmpty()

    fun suggest(previous: String, typed: String, count: Int = 3): List<String> =
        use(emptyList()) { Native.suggest(it, into(previous), into(typed), count).toWords() }

    /** The replacement to insert on Space, or null to keep what was typed. */
    fun autocorrect(typed: String): String? =
        use(null) { Native.autocorrect(it, into(typed))?.takeIf(String::isNotEmpty)?.let(::out) }

    /** [centres] holds x and y for each key in the order of [keys]. */
    fun glide(
        keys: String,
        centres: FloatArray,
        path: FloatArray,
        keyWidth: Float,
        rowHeight: Float,
    ): List<String> = use(emptyList()) {
        Native.glide(it, keys, centres, path, keyWidth, rowHeight).toWords()
    }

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
}
