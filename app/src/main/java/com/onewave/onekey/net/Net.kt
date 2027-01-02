package com.onewave.onekey.net

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/** A failure with a sentence the user can act on. */
class NetError(message: String) : IOException(message)

/** The only place in 1-key that opens a connection. HTTPS only, and nothing identifies the user. */
object Net {
    private fun open(link: String, timeout: Int): HttpURLConnection {
        require(link.startsWith("https://")) { "Only secure links are allowed" }
        return (URL(link).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = timeout
            setRequestProperty("User-Agent", "1-key")
        }
    }

    fun get(link: String, headers: Map<String, String> = emptyMap()): String = send(link, headers, null)
    fun post(link: String, headers: Map<String, String>, body: String): String = send(link, headers, body)

    /** Explicit media queries only. No redirects, credentials, referrers or unbounded response. */
    internal fun commons(link: String, host: String, limit: Int): ByteArray {
        val url = URL(link)
        require(url.protocol == "https" && url.host == host && url.userInfo == null &&
            (url.port == -1 || url.port == 443) && host in setOf("commons.wikimedia.org", "upload.wikimedia.org", "gifsnap.com", "media.gifsnap.com"))
        require(limit in 1..6_000_000)
        val connection = open(link, 8_000)
        connection.connectTimeout = 6_000
        try {
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "1-key Android keyboard (https://github.com/xskysharma/1-key)")
            val status = connection.responseCode
            if (status !in 200..299) throw NetError(reason(status))
            if (connection.contentLengthLong > limit) throw NetError("The GIF is too large.")
            return connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    if (Thread.currentThread().isInterrupted) throw NetError("Cancelled.")
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (out.size() + n > limit) throw NetError("The GIF is too large.")
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
        } finally { connection.disconnect() }
    }

    private fun send(link: String, headers: Map<String, String>, body: String?): String {
        val connection = open(link, 60_000)
        try {
            // A key must never follow a redirect to another site.
            connection.instanceFollowRedirects = body == null
            headers.forEach(connection::setRequestProperty)
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = connection.responseCode
            if (code !in 200..299) throw NetError(reason(code))
            return connection.inputStream.use { read(it.buffered(), MAX_TEXT) }
        } catch (e: NetError) {
            throw e
        } catch (e: IOException) {
            throw NetError("No connection. Check the internet and try again.")
        } finally {
            connection.disconnect()
        }
    }

    private fun read(input: java.io.InputStream, limit: Int): String {
        val out = ByteArrayOutputStream()
        val part = ByteArray(16_384)
        while (true) {
            val n = input.read(part)
            if (n < 0) return out.toString("UTF-8")
            out.write(part, 0, n)
            if (out.size() > limit) throw NetError("The reply was too long.")
        }
    }

    private fun reason(code: Int) = when (code) {
        400 -> "The service does not support this language or text."
        401, 403 -> "The key was refused. Check it in settings."
        404 -> "Not found."
        429 -> "Too many requests. Wait a moment and try again."
        456 -> "The allowance for this key is used up."
        in 500..599 -> "The service is having trouble. Try again later."
        else -> "The service answered with error $code."
    }

    /**
     * Download to [target], checking size and SHA-256 before the file is given its
     * real name, so a damaged or altered file is never opened.
     */
    fun download(link: String, target: File, sha256: String, unzip: Boolean, stopped: () -> Boolean = { false }, expectedBytes: Long? = null, onBytes: (Long) -> Unit) {
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        val connection = open(link, 30_000)
        try {
            if (connection.responseCode !in 200..299) throw NetError(reason(connection.responseCode))
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            connection.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(65_536)
                    while (true) {
                        if (stopped()) throw NetError("Stopped.")
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (expectedBytes != null && total > expectedBytes) throw NetError("The downloaded file is larger than expected.")
                        digest.update(buffer, 0, n)
                        out.write(buffer, 0, n)
                        onBytes(total)
                    }
                }
            }
            if (stopped()) throw NetError("Stopped.")
            if (expectedBytes != null && total != expectedBytes) throw NetError("The download is incomplete. Try again.")
            val found = digest.digest().joinToString("") { "%02x".format(it) }
            if (!found.equals(sha256, ignoreCase = true)) throw NetError("The download was damaged. Please try again.")
            if (unzip) {
                val plain = File(target.path + ".open")
                GZIPInputStream(part.inputStream().buffered()).use { zipped -> plain.outputStream().use(zipped::copyTo) }
                if (!plain.renameTo(target)) throw NetError("There is not enough space.")
            } else if (!part.renameTo(target)) {
                throw NetError("There is not enough space.")
            }
        } catch (e: NetError) {
            throw e
        } catch (e: IOException) {
            throw NetError("The download stopped. Check the internet and free space, then try again.")
        } finally {
            part.delete()
            File(target.path + ".open").delete()
            connection.disconnect()
        }
    }

    private const val MAX_TEXT = 4_000_000
}
