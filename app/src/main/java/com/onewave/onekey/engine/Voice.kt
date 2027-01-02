package com.onewave.onekey.engine

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.onewave.onekey.net.Net
import java.io.File
import kotlin.math.sqrt

/** Voice typing that runs on the phone. Recordings are never saved or sent. */
object Voice {
    val available: Boolean by lazy { runCatching { System.loadLibrary("onekey_voice") }.isSuccess }

    @JvmStatic private external fun start(speech: String, silence: String, language: String, threads: Int): Boolean
    @JvmStatic private external fun push(sound: FloatArray, count: Int): String?
    @JvmStatic private external fun stop(): String?

    /** Settled words, words that may still change, and how loud the voice is from 0 to 1. */
    interface Listener {
        fun onWords(settled: String, open: String)
        fun onLevel(level: Float)
        fun onEnd(problem: String?)
    }

    /** Tests put a recording here in place of the microphone. */
    @Volatile internal var recording: ((ShortArray) -> Int)? = null
    @Volatile private var running: Thread? = null
    @Volatile private var stopRequested = false
    val listening get() = running != null && !stopRequested

    /** Listens until [finish], or until nobody has spoken for a while. Callbacks arrive on the voice thread. */
    @SuppressLint("MissingPermission")
    @Synchronized fun listen(speech: File, silence: File, language: String, listener: Listener): Boolean {
        if (running != null) return false
        stopRequested = false
        val thread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
            var problem: String? = null
            var recorder: AudioRecord? = null
            try {
                val size = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(RATE * 2)
                recorder = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size)
                // Record from the first moment, so no word is lost while the model opens.
                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw IllegalStateException("busy")
                if (!start(speech.path, silence.path, language, 2)) throw IllegalArgumentException("model")
                val raw = ShortArray(STEP)
                val sound = FloatArray(STEP)
                var last = ""
                var quiet = 0
                while (!stopRequested) {
                    val n = recording?.invoke(raw) ?: recorder.read(raw, 0, STEP)
                    if (n <= 0) throw IllegalStateException("busy")
                    var power = 0f
                    for (i in 0 until n) { sound[i] = raw[i] / 32768f; power += sound[i] * sound[i] }
                    listener.onLevel((sqrt(power / n) * 7).coerceAtMost(1f))
                    val now = push(sound, n) ?: throw IllegalArgumentException("model")
                    if (now != last) { last = now; quiet = 0; send(now, listener) } else if (++quiet > LONGEST_QUIET) break
                }
            } catch (e: IllegalArgumentException) {
                problem = "Voice typing could not start. Download the language again in settings."
            } catch (e: Exception) {
                problem = "Another app is using the microphone."
            } finally {
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                runCatching { stop() }.getOrNull()?.let { send(it, listener) }
                synchronized(Voice) { running = null }
                listener.onEnd(problem)
            }
        }, "voice")
        running = thread
        thread.start()
        return true
    }

    fun finish() { stopRequested = true }

    private fun send(answer: String, listener: Listener) = listener.onWords(answer.substringBefore('\u0001'), answer.substringAfter('\u0001', ""))

    private const val RATE = 16_000
    private const val STEP = 1_600
    /** Eight seconds of silence, in steps of a tenth of a second. */
    private const val LONGEST_QUIET = 80
}

/** Leaves out sounds people make while thinking, and words said twice by accident. */
object Speech {
    private val FILLERS = Regex("(?i)(?<![\\p{L}'])(?:u+m+|u+h+|e+r+m+|h+m+)(?![\\p{L}'])[,.\u2026]?\\s*")
    /** Only words nobody repeats on purpose. "Very very" and "dheere dheere" stay. */
    private val STUTTERS = Regex("(?i)\\b(i|the|a|an|and|to|we|is|in|of|my|it|but)(?:,? \\1\\b)+")

    fun tidy(text: String): String {
        val clean = STUTTERS.replace(FILLERS.replace(text, ""), "$1")
        return if (clean != text && text.firstOrNull()?.isUpperCase() == true) clean.replaceFirstChar(Char::uppercase) else clean
    }
}

/** Speech models, downloaded once for each group of languages. */
class VoiceModels(private val context: Context) {
    private class Model(val name: String, val languages: List<String>, val link: String, val size: Long, val sha256: String)

    private val all: List<Model> by lazy {
        context.assets.open("voice/models.txt").bufferedReader().readLines().map { it.split('\t') }.map { Model(it[0], it[1].split(' '), it[2], it[3].toLong(), it[4]) }
    }
    private val root = File(context.filesDir, "voice")
    private fun file(model: Model) = File(root, model.name)
    private fun find(language: String) = all.firstOrNull { language in it.languages }

    val silence get() = File(root, "vad")
    /** Hinglish is spoken Hindi, written afterwards in English letters. */
    fun spoken(code: String) = if (code == "en-hi") "hi" else code
    fun supports(code: String) = find(spoken(code)) != null
    fun speech(code: String) = find(spoken(code))?.let(::file)?.takeIf { it.isFile && silence.isFile }
    fun size(code: String) = listOfNotNull(find(spoken(code)), all.first()).filterNot { file(it).isFile }.sumOf { it.size }

    fun download(code: String, stopped: () -> Boolean = { false }, onProgress: (Int) -> Unit) {
        val total = size(code).coerceAtLeast(1)
        var before = 0L
        for (model in listOfNotNull(all.first(), find(spoken(code)))) {
            if (file(model).isFile) continue
            Net.download(model.link, file(model), model.sha256, unzip = true, stopped) { onProgress(((before + it) * 100 / total).toInt()) }
            before += model.size
        }
    }

    fun remove(code: String) { speech(code)?.delete() }
}
