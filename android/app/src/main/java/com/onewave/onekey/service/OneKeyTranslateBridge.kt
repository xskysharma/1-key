package com.onewave.onekey.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.bridge.ProviderCredentialsDto
import com.onewave.onekey.bridge.TranslateRequestDto
import com.onewave.onekey.bridge.TranslateResultDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Multi-Engine Translation Orchestrator bridging:
 * 1. 1-Key Built-In Pure Rust Offline Engine (Default, 0 bytes network)
 * 2. Proton Private Zero-Knowledge Shield (Rust PII Redaction + Zero-Log Relay)
 * 3. DeepL API v2 (Formality + Context Window + Preserve Formatting)
 * 4. Google Translate (On-Device / BYOK API v2)
 * 5. Microsoft Bing Translator v3.0 (Multi-Script Latin Transliteration)
 *
 * Strictly honors 1-Key's zero-network kernel guarantee in the default offline build:
 * if `Manifest.permission.INTERNET` is not present OR no BYOK key is set, executes 100% locally in Rust!
 */
object OneKeyTranslateBridge {
    private const val PREFS_NAME = "onekey_translate_byok_v1"
    private const val KEY_CREDS = "creds_json"

    fun loadCredentials(context: Context): ProviderCredentialsDto {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CREDS, null)
            ?: return ProviderCredentialsDto()
        return runCatching {
            OneKeyRepository.json.decodeFromString<ProviderCredentialsDto>(raw)
        }.getOrElse { ProviderCredentialsDto() }
    }

    fun saveCredentials(context: Context, creds: ProviderCredentialsDto) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CREDS, OneKeyRepository.json.encodeToString(creds))
            .apply()
    }

    fun hasNetworkCapability(context: Context): Boolean {
        return context.packageManager.checkPermission(
            Manifest.permission.INTERNET,
            context.packageName,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Executes translation through the selected provider with automatic Rust PII shielding
     * and seamless offline fallback.
     */
    suspend fun translate(
        context: Context,
        request: TranslateRequestDto,
    ): TranslateResultDto = withContext(Dispatchers.IO) {
        if (request.provider == "OneKeyOffline" || !hasNetworkCapability(context)) {
            return@withContext OneKeyRepository.translateOffline(request)
        }

        val creds = loadCredentials(context)
        val httpSpec = OneKeyRepository.buildTranslateHttpRequest(request, creds)
            ?: return@withContext OneKeyRepository.translateOffline(request)

        // Optional BYOK TLS transport (zero cookies, zero tracking headers, PII already scrubbed in Rust!)
        val responseBody = runCatching {
            val conn = (URL(httpSpec.url).openConnection() as HttpURLConnection).apply {
                requestMethod = httpSpec.method
                connectTimeout = 5000
                readTimeout = 7000
                useCaches = false
                doOutput = true
                setRequestProperty("User-Agent", "1-Key-Privacy-IME/1.0")
                httpSpec.headers.forEach { pair ->
                    if (pair.size >= 2) setRequestProperty(pair[0], pair[1])
                }
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(httpSpec.body_json)
                writer.flush()
            }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()
            if (conn.responseCode in 200..299) body else null
        }.getOrNull()

        if (responseBody != null) {
            val parsed = OneKeyRepository.parseTranslateHttpResponse(
                provider = request.provider,
                rawResponseJson = responseBody,
                req = request,
                redactionMap = httpSpec.redaction_map,
            )
            if (parsed != null) return@withContext parsed
        }

        // Seamless instant offline Rust fallback if offline or key invalid
        OneKeyRepository.translateOffline(request)
    }
}
