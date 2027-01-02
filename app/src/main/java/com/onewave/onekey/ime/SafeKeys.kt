package com.onewave.onekey.ime

import android.util.Log
import com.onewave.onekey.keyboard.KeyboardView
import com.onewave.onekey.keyboard.Kind
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Stands between the keys and everything clever. If any feature fails, the key
 * is still typed in the plainest way, so the keyboard never stops working.
 */
class SafeKeys(private val keys: KeyboardView.Listener, private val plain: Plain) : KeyboardView.Listener {
    interface Plain {
        /** Forget any half-finished word so the next key starts clean. */
        fun recover()
        fun plainText(text: String)
        fun plainKey(kind: Kind)
    }

    private inline fun guard(fallback: () -> Unit = {}, work: () -> Unit) {
        try {
            work()
        } catch (e: Exception) {
            // Only the kind of fault is noted, never what was typed.
            Log.e("1-key", "A feature failed, typing continues: ${e.javaClass.simpleName} at ${e.stackTrace.firstOrNull()}")
            runCatching { plain.recover() }
            runCatching { fallback() }
        }
    }

    override fun onText(text: String) = guard({ plain.plainText(text) }) { keys.onText(text) }
    override fun onKey(kind: Kind) = guard({ plain.plainKey(kind) }) { keys.onKey(kind) }
    override fun onMoveCursor(steps: Int) = guard { keys.onMoveCursor(steps) }
    override fun onStick(right: Int, down: Int) = guard { keys.onStick(right, down) }
    override fun onStickUndo() = guard { keys.onStickUndo() }
    override fun onGlide(path: FloatArray) = guard { keys.onGlide(path) }
    override fun onHold(kind: Kind) = guard { keys.onHold(kind) }
    override fun onDeleteWord(count: Int) = guard { keys.onDeleteWord(count) }
    override fun onPress(kind: Kind, held: Boolean) = guard { keys.onPress(kind, held) }
}

/** One background thread that survives a failed job. Work that arrives after the keyboard has closed is dropped. */
fun steadyWorker(name: String): ExecutorService = ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, LinkedBlockingQueue(), { job ->
    Thread(job, name).apply {
        setUncaughtExceptionHandler { _, e -> Log.e("1-key", "$name failed and carries on: ${e.javaClass.simpleName} at ${e.stackTrace.firstOrNull()}") }
    }
}, ThreadPoolExecutor.DiscardPolicy())
