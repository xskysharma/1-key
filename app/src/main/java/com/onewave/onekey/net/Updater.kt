package com.onewave.onekey.net

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import com.onewave.onekey.BuildConfig
import com.onewave.onekey.settings.Prefs
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Finds, checks and installs new versions from 1-key's own GitHub page. */
class Updater(private val context: Context) {
    data class Release(val version: String, val notes: String, val link: String, val size: Long, val sha256: String)

    private val prefs = Prefs(context)

    fun cached(): Release? = runCatching {
        val saved = JSONObject(prefs.updateMetadata)
        Release(saved.getString("version"), saved.getString("notes"), saved.getString("link"), saved.getLong("size"), saved.getString("sha256"))
            .takeIf { valid(it) && newer(it.version, BuildConfig.VERSION_NAME) }
    }.getOrNull()

    /** Only the signed stable channel is eligible; malformed metadata is an error, not up-to-date. */
    fun check(): Release? {
        prefs.lastUpdateAttempt = System.currentTimeMillis()
        val reply = JSONObject(Net.get("https://api.github.com/repos/xskysharma/1-key/releases/latest", mapOf("Accept" to "application/vnd.github+json")))
        val tag = reply.getString("tag_name")
        val version = tag.removePrefix("v")
        if (reply.optBoolean("draft") || reply.optBoolean("prerelease") || tag != "v$version" || versionCodeFor(version) == null)
            throw NetError("The release metadata is not a stable 1-key version.")
        if (!newer(version, BuildConfig.VERSION_NAME)) {
            prefs.updateMetadata = ""; prefs.updateFound = ""; prefs.lastUpdateCheck = System.currentTimeMillis()
            return null
        }
        val assets = reply.getJSONArray("assets")
        val apk = (0 until assets.length()).map(assets::getJSONObject).firstOrNull { it.getString("name") == "1-key-$version.apk" }
            ?: throw NetError("The update APK is not available yet.")
        val digest = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:").orEmpty()
        val release = Release(version, reply.optString("body").take(4000), apk.getString("browser_download_url"), apk.getLong("size"), digest)
        if (!valid(release)) throw NetError("The update metadata could not be verified.")
        prefs.updateMetadata = JSONObject().put("version", release.version).put("notes", release.notes)
            .put("link", release.link).put("size", release.size).put("sha256", release.sha256).toString()
        prefs.updateFound = version
        prefs.lastUpdateCheck = System.currentTimeMillis()
        return release
    }

    fun fetch(release: Release, stopped: () -> Boolean = { false }, onProgress: (Int) -> Unit): File {
        if (!valid(release)) throw NetError("Invalid update metadata.")
        val file = File(context.cacheDir, "1-key-update-${release.version}.apk")
        if (file.exists()) {
            if (runCatching { verify(release, file) }.isSuccess) { onProgress(100); return file }
            file.delete()
        }
        context.cacheDir.listFiles()?.filter { it.name.startsWith("1-key-update-") && it != file }?.forEach { it.delete() }
        File(context.cacheDir, "update.apk").delete()
        Net.download(release.link, file, release.sha256, unzip = false, stopped = stopped, expectedBytes = release.size) {
            onProgress((it * 100 / release.size).toInt().coerceAtMost(100))
        }
        try {
            if (stopped()) throw NetError("Stopped.")
            verify(release, file)
            return file
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    /** Verify cached bytes, exact package/version and exact installed signer(s) before staging. */
    fun verify(release: Release, file: File) {
        if (!valid(release) || file.length() != release.size) throw NetError("The downloaded file is incomplete.")
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val bytes = ByteArray(65_536)
            while (true) {
                val n = input.read(bytes)
                if (n < 0) break
                hash.update(bytes, 0, n)
            }
        }
        if (!hash.digest().joinToString("") { "%02x".format(it) }.equals(release.sha256, true))
            throw NetError("The download checksum did not match.")
        val flag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val packages = context.packageManager
        val theirs = packages.getPackageArchiveInfo(file.path, flag) ?: throw NetError("This is not a valid Android package.")
        val ours = packages.getPackageInfo(context.packageName, flag)
        if (theirs.packageName != context.packageName || signers(ours).isEmpty() || signers(theirs) != signers(ours))
            throw NetError("The update does not have the original installed signing certificate.")
        if (code(theirs) <= code(ours) || code(theirs) != versionCodeFor(release.version) || theirs.versionName != release.version)
            throw NetError("The APK version does not match this release.")
        if ((theirs.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) > Build.VERSION.SDK_INT)
            throw NetError("This version needs a newer Android. Your current version still works.")
    }

    private fun signers(info: android.content.pm.PackageInfo): Set<String> {
        val list = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else @Suppress("DEPRECATION") info.signatures
        return list.orEmpty().map { it.toCharsString() }.toSet()
    }

    private fun code(info: android.content.pm.PackageInfo) = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()

    /** Android always asks the user before it installs. */
    fun install(release: Release, file: File, answer: Intent) {
        if (!context.packageManager.canRequestPackageInstalls()) throw NetError("Allow 1-key to install updates in Android settings first.")
        verify(release, file)
        val installer = context.packageManager.packageInstaller
        val session = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName); setSize(file.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        })
        try { installer.openSession(session).use { open ->
            file.inputStream().use { input -> open.openWrite("1-key", 0, file.length()).use { input.copyTo(it); open.fsync(it) } }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            // Android 14 and later keep the confirmation hidden unless the app agrees to show it.
            val show = if (Build.VERSION.SDK_INT >= 34) ActivityOptions.makeBasic().setPendingIntentCreatorBackgroundActivityStartMode(
                if (Build.VERSION.SDK_INT >= 36) ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                else @Suppress("DEPRECATION") ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
            ).toBundle() else null
            open.commit(PendingIntent.getActivity(context, session, answer, flags, show).intentSender)
        } } catch (e: Exception) {
            runCatching { installer.abandonSession(session) }
            throw e
        }
    }

    companion object {
        fun versionCodeFor(version: String): Long? {
            if (!version.matches(Regex("""[1-9][0-9]{0,4}\.(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)"""))) return null
            val (major, minor, patch) = version.split('.').map(String::toLong)
            return (major * 10_000 + minor * 100 + patch).takeIf { it <= Int.MAX_VALUE }
        }

        fun valid(release: Release): Boolean =
            versionCodeFor(release.version) != null &&
            release.link == "https://github.com/xskysharma/1-key/releases/download/v${release.version}/1-key-${release.version}.apk" &&
            release.size in 1L..536_870_912L && release.sha256.matches(Regex("[0-9a-fA-F]{64}"))


        /** Release notes as headings (false) and points (true). Anything under a line of dashes is for GitHub only. */
        fun notes(text: String): List<Pair<Boolean, String>> = text.lines().map(String::trim).takeWhile { !it.matches(Regex("-{3,}")) }.filter(String::isNotEmpty).map { line ->
            val point = line.startsWith("- ") || line.startsWith("* ")
            point to line.trimStart('#', '-', '*', ' ').replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1").replace("**", "").replace("`", "")
        }

        fun newer(a: String, b: String): Boolean {
            val (x, y) = listOf(a, b).map { v -> v.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 } }
            for (i in 0 until maxOf(x.size, y.size)) {
                val difference = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
                if (difference != 0) return difference > 0
            }
            return false
        }
    }
}
