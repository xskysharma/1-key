package com.onewave.onekey.engine

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.Build
import android.os.DeadObjectException
import android.os.IBinder
import android.os.Parcel
import android.os.Process
import com.onewave.onekey.net.NetError
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Calls into Firefox's translation engine. Used only inside [TranslatorService]. */
internal object OfflineEngine {
    init { System.loadLibrary("onekey_translate") }

    @JvmStatic external fun run(first: String, second: String, text: String): String?
}

/**
 * Runs the translation engine in a process of its own. If it ever fails or
 * needs a lot of memory, the keyboard itself is not touched.
 */
class TranslatorService : Service() {
    private val binder = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != OfflineTranslator.TRANSLATE) return super.onTransact(code, data, reply, flags)
            val (first, second, text) = List(3) { data.readString().orEmpty() }
            reply?.writeString(runCatching { OfflineEngine.run(first, second, text) }.getOrNull())
            return true
        }
    }

    override fun onBind(intent: Intent): IBinder = binder

    override fun onDestroy() {
        super.onDestroy()
        // Gives all the memory back at once.
        Process.killProcess(Process.myPid())
    }
}

/** The keyboard's side of private translation. Call it away from the main thread. */
object OfflineTranslator {
    const val TRANSLATE = IBinder.FIRST_CALL_TRANSACTION

    /** The engine is built for 64-bit ARM, which is nearly every phone since 2017. */
    val available get() = Process.is64Bit() && Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a"

    private class Link : ServiceConnection {
        val ready = CountDownLatch(1)
        @Volatile var binder: IBinder? = null
        override fun onServiceConnected(name: ComponentName, service: IBinder) { binder = service; ready.countDown() }
        override fun onServiceDisconnected(name: ComponentName) { binder = null }
        override fun onBindingDied(name: ComponentName) { binder = null; ready.countDown() }
        override fun onNullBinding(name: ComponentName) { binder = null; ready.countDown() }
    }
    private var link: Link? = null

    @Synchronized
    fun translate(context: Context, folders: List<File>, text: String): String {
        if (folders.isEmpty()) return text
        // A second try starts the process again if it has gone away.
        repeat(2) {
            val binder = connect(context) ?: return@repeat
            val (data, reply) = Parcel.obtain() to Parcel.obtain()
            try {
                data.writeString(folders[0].path)
                data.writeString(folders.getOrNull(1)?.path.orEmpty())
                data.writeString(text)
                if (!binder.transact(TRANSLATE, data, reply, 0)) throw NetError("The translator did not respond.")
                reply.readString()?.takeIf(String::isNotBlank)?.let { return it }
                throw NetError("The translation did not work. Try downloading the language again.")
            } catch (e: DeadObjectException) {
                close(context)
            } finally {
                data.recycle()
                reply.recycle()
            }
        }
        throw NetError("The translator stopped. Please try again.")
    }

    private fun connect(context: Context): IBinder? {
        link?.let { old -> old.binder?.let { return it }; close(context) }
        val fresh = Link()
        if (!context.bindService(Intent(context, TranslatorService::class.java), fresh, Context.BIND_AUTO_CREATE)) return null
        link = fresh
        fresh.ready.await(10, TimeUnit.SECONDS)
        return fresh.binder.also { if (it == null) close(context) }
    }

    @Synchronized
    fun close(context: Context) {
        link?.let { runCatching { context.unbindService(it) } }
        link = null
    }
}
