package com.onewave.onekey.keyboard

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Original short percussive clicks, prepared once off the input thread. */
internal object KeySounds {
    private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val started = java.util.concurrent.atomic.AtomicBoolean()
    @Volatile private var pool: SoundPool? = null
    private val ready = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val ids = java.util.concurrent.ConcurrentHashMap<Int, Int>()

    fun prepare(context: Context) {
        if (!started.compareAndSet(false, true)) return
        val app = context.applicationContext
        executor.execute {
            runCatching {
                val sound = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
                sound.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready.add(id) }
                pool = sound
                for (kind in 0..3) {
                    val file = File(app.cacheDir, "key-click-v1-$kind.wav")
                    if (!file.isFile) file.writeBytes(wav(kind))
                    ids[kind] = sound.load(file.absolutePath, 1)
                }
            }.onFailure { pool?.release(); pool = null; ready.clear(); ids.clear(); started.set(false) }
        }
    }

    fun play(context: Context, kind: Kind, volume: Float): Boolean {
        prepare(context)
        val id = ids[when (kind) { Kind.DELETE -> 1; Kind.SPACE -> 2; Kind.ENTER -> 3; else -> 0 }] ?: return false
        val sound = pool ?: return false
        if (id !in ready) return false
        return runCatching { sound.play(id, volume, volume, 1, 0, 1f) != 0 }.getOrDefault(false)
    }

    internal fun wav(kind: Int): ByteArray {
        val rate = 22050
        val count = if (kind == 3) 650 else 440
        val out = java.io.ByteArrayOutputStream(44 + count * 2)
        fun ascii(value: String) = out.write(value.toByteArray(Charsets.US_ASCII))
        fun le(value: Int, bytes: Int) { repeat(bytes) { out.write(value ushr (it * 8) and 255) } }
        ascii("RIFF"); le(36 + count * 2, 4); ascii("WAVEfmt "); le(16, 4)
        le(1, 2); le(1, 2); le(rate, 4); le(rate * 2, 4); le(2, 2); le(16, 2)
        ascii("data"); le(count * 2, 4)
        val base = listOf(1740.0, 1150.0, 980.0, 1380.0)[kind.coerceIn(0, 3)]
        for (i in 0 until count) {
            val t = i.toDouble() / rate
            val attack = (i / 12.0).coerceAtMost(1.0)
            val envelope = attack * exp(-t * 250)
            val signal = (sin(2 * PI * base * t) * 0.57 + sin(2 * PI * (base * 1.71) * t) * 0.23)
            le((signal * envelope * 13000).toInt(), 2)
        }
        return out.toByteArray()
    }
}
