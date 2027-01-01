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

/** Finds, checks and installs new versions from 1-key's own GitHub page. */
class Updater(private val context: Context) {
    class Release(val version: String, val notes: String, val link: String, val size: Long, val sha256: String)

    private val prefs = Prefs(context)

    /** The newest release, or null when this version is the newest. */
    fun check(): Release? {
        val reply = JSONObject(Net.get("https://api.github.com/repos/xskysharma/1-key/releases/latest", mapOf("Accept" to "application/vnd.github+json")))
        prefs.lastUpdateCheck = System.currentTimeMillis()
        val version = reply.getString("tag_name").removePrefix("v")
        if (!newer(version, BuildConfig.VERSION_NAME)) return null.also { prefs.updateFound = "" }
        val assets = reply.getJSONArray("assets")
        val apk = (0 until assets.length()).map(assets::getJSONObject).firstOrNull { it.getString("name") == "1-key-$version.apk" } ?: return null
        val digest = apk.optString("digest").removePrefix("sha256:")
        // Without a checksum the file cannot be trusted, so it is not offered.
        if (digest.length != 64) return null
        prefs.updateFound = version
        return Release(version, reply.optString("body").take(4000), apk.getString("browser_download_url"), apk.getLong("size"), digest)
    }

    /** Download, then make sure the file is 1-key, is newer and was signed by the same person. */
    fun fetch(release: Release, onProgress: (Int) -> Unit): File {
        val file = File(context.cacheDir, "update.apk").also { it.delete() }
        Net.download(release.link, file, release.sha256, unzip = false) { onProgress((it * 100 / release.size.coerceAtLeast(1)).toInt().coerceAtMost(100)) }
        val flag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val packages = context.packageManager
        val theirs = packages.getPackageArchiveInfo(file.path, flag)
        val ours = packages.getPackageInfo(context.packageName, flag)
        val trusted = theirs != null && theirs.packageName == context.packageName && signers(ours).isNotEmpty() && (signers(theirs) == signers(ours) || past(theirs).containsAll(signers(ours))) && code(theirs) > code(ours)
        if (!trusted) {
            file.delete()
            throw NetError("This file was not signed by 1-key's maker, so it was deleted.")
        }
        if ((theirs.applicationInfo?.minSdkVersion ?: 0) > Build.VERSION.SDK_INT) {
            file.delete()
            throw NetError("This version needs a newer Android. Your current version still works.")
        }
        return file
    }

    /** Keys the file's maker used before, proven by Android, so a future key change does not end updates. */
    private fun past(info: android.content.pm.PackageInfo): Set<String> =
        if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.signingCertificateHistory.orEmpty().map { it.toCharsString() }.toSet() else emptySet()

    private fun signers(info: android.content.pm.PackageInfo): Set<String> {
        val list = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else @Suppress("DEPRECATION") info.signatures
        return list.orEmpty().map { it.toCharsString() }.toSet()
    }

    private fun code(info: android.content.pm.PackageInfo) = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()

    /** Android always asks the user before it installs. */
    fun install(file: File, answer: Intent) {
        val installer = context.packageManager.packageInstaller
        val session = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(context.packageName); setSize(file.length()) })
        installer.openSession(session).use { open ->
            file.inputStream().use { input -> open.openWrite("1-key", 0, file.length()).use { input.copyTo(it); open.fsync(it) } }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            // Android 14 and later keep the confirmation hidden unless the app agrees to show it.
            val show = if (Build.VERSION.SDK_INT >= 34) ActivityOptions.makeBasic().setPendingIntentCreatorBackgroundActivityStartMode(
                if (Build.VERSION.SDK_INT >= 36) ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                else @Suppress("DEPRECATION") ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
            ).toBundle() else null
            open.commit(PendingIntent.getActivity(context, session, answer, flags, show).intentSender)
        }
    }

    companion object {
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
