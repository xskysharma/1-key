package com.onewave.onekey.bridge

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Low-level JNI declarations bound 1:1 to `rust/onekey-jni/src/lib.rs` (`libonekey_jni.so`).
 */
object OneKeyNative {
    @Volatile
    var isLoaded: Boolean = false
        private set

    init {
        try {
            System.loadLibrary("onekey_jni")
            isLoaded = true
        } catch (_: UnsatisfiedLinkError) {
            isLoaded = false
        }
    }

    external fun nativeInit(masterSeed: ByteArray?): Boolean
    external fun nativeGetConfig(): String
    external fun nativeUpdateConfig(configJson: String): String
    external fun nativeUpdateMetrics(metricsJson: String): String
    external fun nativeGetLayout(): String
    external fun nativeOnStartField(fieldJson: String, nowMs: Long): String
    external fun nativeHandleTap(xDp: Float, yDp: Float, nowMs: Long): String
    external fun nativeHandleFlickUp(xDp: Float, yDp: Float, nowMs: Long): String
    external fun nativeHandleSwipe(traceJson: String, nowMs: Long): String
    external fun nativeHandleBackspaceSwipe(wordCount: Int, nowMs: Long): String
    external fun nativeApplySuggestion(suggestionJson: String, nowMs: Long): String
    external fun nativeSetPanel(panelJson: String, nowMs: Long): String
    external fun nativeUndo(nowMs: Long): String
    external fun nativeRedo(nowMs: Long): String
    external fun nativeAnalyzeWritingAssist(text: String): String
    external fun nativeVaultPush(text: String, nowMs: Long, sensitive: Boolean): String
    external fun nativeVaultList(nowMs: Long, query: String): String
    external fun nativeVaultTogglePin(id: Long): Boolean
    external fun nativeVaultDelete(id: Long): Boolean
    external fun nativeVaultWipe()
    external fun nativeVaultExportEncrypted(nowMs: Long): String
    external fun nativeVaultImportEncrypted(blob: String): Int
    external fun nativeSearchEmoji(query: String, category: String): String
    external fun nativeListSnippets(): String
    external fun nativeUpsertSnippet(trigger: String, expansion: String, desc: String)
    external fun nativeRemoveSnippet(trigger: String): Boolean
    external fun nativeGetStats(): String
    external fun nativeGetPrivacyStatus(): String
    external fun nativeSetManualIncognito(enabled: Boolean): String
    external fun nativeListPersonalWords(): String
    external fun nativeWipePersonalData()
    external fun nativeTranslateOffline(reqJson: String): String
    external fun nativeCompareTranslations(reqJson: String): String
    external fun nativeBuildTranslateHttpRequest(reqJson: String, credsJson: String): String
    external fun nativeParseTranslateHttpResponse(
        providerJson: String,
        rawResponseJson: String,
        reqJson: String,
        redactionJson: String,
    ): String
    external fun nativeDetectLanguage(text: String): String
}

/**
 * High-level reactive bridge shared across the IME service and the Liquid Glass Settings companion app.
 */
object OneKeyRepository {
    private const val PREFS_NAME = "onekey_local_config_v1"
    private const val KEY_CONFIG_JSON = "config_json"

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val _config = MutableStateFlow(EngineConfigDto())
    val config: StateFlow<EngineConfigDto> = _config.asStateFlow()

    private val _layout = MutableStateFlow(ComputedKeyboardDto())
    val layout: StateFlow<ComputedKeyboardDto> = _layout.asStateFlow()

    private val _privacy = MutableStateFlow(PrivacyStatusDto())
    val privacy: StateFlow<PrivacyStatusDto> = _privacy.asStateFlow()

    private val _stats = MutableStateFlow(LocalStatsDto())
    val stats: StateFlow<LocalStatsDto> = _stats.asStateFlow()

    private var appContext: Context? = null

    fun initialize(context: Context, masterSeed: ByteArray?) {
        appContext = context.applicationContext
        if (OneKeyNative.isLoaded) {
            OneKeyNative.nativeInit(masterSeed)
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedJson = prefs.getString(KEY_CONFIG_JSON, null)
        val initialCfg = if (savedJson != null) {
            runCatching { json.decodeFromString<EngineConfigDto>(savedJson) }
                .getOrElse { EngineConfigDto() }
        } else {
            EngineConfigDto()
        }
        updateConfig(initialCfg)
        refreshStatsAndPrivacy()
    }

    fun updateConfig(newConfig: EngineConfigDto): ComputedKeyboardDto {
        _config.value = newConfig
        val serialized = json.encodeToString(newConfig)
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_CONFIG_JSON, serialized)
            ?.apply()

        val computed = if (OneKeyNative.isLoaded) {
            runCatching {
                json.decodeFromString<ComputedKeyboardDto>(
                    OneKeyNative.nativeUpdateConfig(serialized)
                )
            }.getOrElse { _layout.value }
        } else {
            _layout.value
        }
        _layout.value = computed
        refreshStatsAndPrivacy()
        return computed
    }

    fun updateMetrics(metrics: DeviceMetricsDto): ComputedKeyboardDto {
        val computed = if (OneKeyNative.isLoaded) {
            runCatching {
                json.decodeFromString<ComputedKeyboardDto>(
                    OneKeyNative.nativeUpdateMetrics(json.encodeToString(metrics))
                )
            }.getOrElse { _layout.value }
        } else {
            _layout.value
        }
        _layout.value = computed
        return computed
    }

    fun refreshLayout(): ComputedKeyboardDto {
        if (!OneKeyNative.isLoaded) return _layout.value
        val computed = runCatching {
            json.decodeFromString<ComputedKeyboardDto>(OneKeyNative.nativeGetLayout())
        }.getOrElse { _layout.value }
        _layout.value = computed
        return computed
    }

    fun onStartField(field: FieldContextDto, nowMs: Long = System.currentTimeMillis()): EngineResponseDto {
        if (!OneKeyNative.isLoaded) return EngineResponseDto()
        val resp = runCatching {
            json.decodeFromString<EngineResponseDto>(
                OneKeyNative.nativeOnStartField(json.encodeToString(field), nowMs)
            )
        }.getOrElse { EngineResponseDto() }
        _privacy.value = resp.privacy
        refreshLayout()
        return resp
    }

    fun handleTap(xDp: Float, yDp: Float, nowMs: Long = System.currentTimeMillis()): EngineResponseDto {
        if (!OneKeyNative.isLoaded) return EngineResponseDto()
        val resp = runCatching {
            json.decodeFromString<EngineResponseDto>(
                OneKeyNative.nativeHandleTap(xDp, yDp, nowMs)
            )
        }.getOrElse { EngineResponseDto() }
        syncFromResponse(resp)
        return resp
    }

    fun handleFlickUp(xDp: Float, yDp: Float, nowMs: Long = System.currentTimeMillis()): EngineResponseDto {
        if (!OneKeyNative.isLoaded) return EngineResponseDto()
        val resp = runCatching {
            json.decodeFromString<EngineResponseDto>(
                OneKeyNative.nativeHandleFlickUp(xDp, yDp, nowMs)
            )
        }.getOrElse { EngineResponseDto() }
        syncFromResponse(resp)
        return resp
    }

    fun handleSwipe(trace: List<SwipePointDto>, nowMs: Long = System.currentTimeMillis()): EngineResponseDto {
        if (!OneKeyNative.isLoaded) return EngineResponseDto()
        val resp = runCatching {
            json.decodeFromString<EngineResponseDto>(
                OneKeyNative.nativeHandleSwipe(json.encodeToString(trace), nowMs)
            )
        }.getOrElse { EngineResponseDto() }
        syncFromResponse(resp)
        return resp
    }

    fun handleBackspaceSwipe(wordCount: Int, nowMs: Long = System.currentTimeMillis()): EngineResponseDto {
        if (!OneKeyNative.isLoaded) return EngineResponseDto()
        val resp = runCatching {
            json.decodeFromString<EngineResponseDto>(
                OneKeyNative.nativeHandleBackspaceSwipe(wordCount, nowMs)
            )
        }.getOrElse { EngineResponseDto() }
        syncFromResponse(resp)
        return resp
    }

    fun applySuggestion(item: SuggestionItemDto, nowMs: Long = System.currentTimeMillis()): EngineResponseDto {
        if (!OneKeyNative.isLoaded) return EngineResponseDto()
        val resp = runCatching {
            json.decodeFromString<EngineResponseDto>(
                OneKeyNative.nativeApplySuggestion(json.encodeToString(item), nowMs)
            )
        }.getOrElse { EngineResponseDto() }
        syncFromResponse(resp)
        return resp
    }

    fun setPanel(panel: String, nowMs: Long = System.currentTimeMillis()): EngineResponseDto {
        if (!OneKeyNative.isLoaded) return EngineResponseDto(active_panel = panel)
        val resp = runCatching {
            json.decodeFromString<EngineResponseDto>(
                OneKeyNative.nativeSetPanel("\"$panel\"", nowMs)
            )
        }.getOrElse { EngineResponseDto(active_panel = panel) }
        syncFromResponse(resp)
        return resp
    }

    fun undo(nowMs: Long = System.currentTimeMillis()): EngineResponseDto {
        if (!OneKeyNative.isLoaded) return EngineResponseDto()
        val resp = runCatching {
            json.decodeFromString<EngineResponseDto>(OneKeyNative.nativeUndo(nowMs))
        }.getOrElse { EngineResponseDto() }
        syncFromResponse(resp)
        return resp
    }

    fun redo(nowMs: Long = System.currentTimeMillis()): EngineResponseDto {
        if (!OneKeyNative.isLoaded) return EngineResponseDto()
        val resp = runCatching {
            json.decodeFromString<EngineResponseDto>(OneKeyNative.nativeRedo(nowMs))
        }.getOrElse { EngineResponseDto() }
        syncFromResponse(resp)
        return resp
    }

    fun analyzeWritingAssist(text: String): WritingAssistBundleDto {
        if (!OneKeyNative.isLoaded) return WritingAssistBundleDto()
        return runCatching {
            json.decodeFromString<WritingAssistBundleDto>(
                OneKeyNative.nativeAnalyzeWritingAssist(text)
            )
        }.getOrElse { WritingAssistBundleDto() }
    }

    fun vaultPush(text: String, sensitive: Boolean, nowMs: Long = System.currentTimeMillis()): ClipItemDto? {
        if (!OneKeyNative.isLoaded) return null
        val raw = OneKeyNative.nativeVaultPush(text, nowMs, sensitive)
        if (raw == "null" || raw.isBlank()) return null
        return runCatching { json.decodeFromString<ClipItemDto>(raw) }.getOrNull()
    }

    fun vaultList(query: String = "", nowMs: Long = System.currentTimeMillis()): List<ClipItemDto> {
        if (!OneKeyNative.isLoaded) return emptyList()
        return runCatching {
            json.decodeFromString<List<ClipItemDto>>(OneKeyNative.nativeVaultList(nowMs, query))
        }.getOrElse { emptyList() }
    }

    fun vaultTogglePin(id: Long): Boolean =
        if (OneKeyNative.isLoaded) OneKeyNative.nativeVaultTogglePin(id) else false

    fun vaultDelete(id: Long): Boolean =
        if (OneKeyNative.isLoaded) OneKeyNative.nativeVaultDelete(id) else false

    fun vaultWipe() {
        if (OneKeyNative.isLoaded) OneKeyNative.nativeVaultWipe()
    }

    fun vaultExportEncrypted(nowMs: Long = System.currentTimeMillis()): String =
        if (OneKeyNative.isLoaded) OneKeyNative.nativeVaultExportEncrypted(nowMs) else ""

    fun vaultImportEncrypted(blob: String): Int =
        if (OneKeyNative.isLoaded) OneKeyNative.nativeVaultImportEncrypted(blob) else -1

    fun searchEmoji(query: String, category: String = ""): List<EmojiEntryDto> {
        if (!OneKeyNative.isLoaded) return emptyList()
        return runCatching {
            json.decodeFromString<List<EmojiEntryDto>>(OneKeyNative.nativeSearchEmoji(query, category))
        }.getOrElse { emptyList() }
    }

    fun listSnippets(): List<SnippetEntryDto> {
        if (!OneKeyNative.isLoaded) return emptyList()
        return runCatching {
            json.decodeFromString<List<SnippetEntryDto>>(OneKeyNative.nativeListSnippets())
        }.getOrElse { emptyList() }
    }

    fun upsertSnippet(trigger: String, expansion: String, description: String) {
        if (OneKeyNative.isLoaded) OneKeyNative.nativeUpsertSnippet(trigger, expansion, description)
    }

    fun removeSnippet(trigger: String): Boolean =
        if (OneKeyNative.isLoaded) OneKeyNative.nativeRemoveSnippet(trigger) else false

    fun setManualIncognito(enabled: Boolean): PrivacyStatusDto {
        if (!OneKeyNative.isLoaded) return _privacy.value
        val status = runCatching {
            json.decodeFromString<PrivacyStatusDto>(OneKeyNative.nativeSetManualIncognito(enabled))
        }.getOrElse { _privacy.value }
        _privacy.value = status
        return status
    }

    fun listPersonalWords(): List<String> {
        if (!OneKeyNative.isLoaded) return emptyList()
        return runCatching {
            json.decodeFromString<List<String>>(OneKeyNative.nativeListPersonalWords())
        }.getOrElse { emptyList() }
    }

    fun wipePersonalData() {
        if (OneKeyNative.isLoaded) {
            OneKeyNative.nativeWipePersonalData()
            refreshStatsAndPrivacy()
        }
    }

    fun translateOffline(req: TranslateRequestDto): TranslateResultDto {
        if (!OneKeyNative.isLoaded) return TranslateResultDto(original_text = req.text, translated_text = req.text)
        return runCatching {
            json.decodeFromString<TranslateResultDto>(
                OneKeyNative.nativeTranslateOffline(json.encodeToString(req))
            )
        }.getOrElse { TranslateResultDto(original_text = req.text, translated_text = req.text) }
    }

    fun compareTranslationsOffline(req: TranslateRequestDto): List<TranslateResultDto> {
        if (!OneKeyNative.isLoaded) return emptyList()
        return runCatching {
            json.decodeFromString<List<TranslateResultDto>>(
                OneKeyNative.nativeCompareTranslations(json.encodeToString(req))
            )
        }.getOrElse { emptyList() }
    }

    fun buildTranslateHttpRequest(
        req: TranslateRequestDto,
        creds: ProviderCredentialsDto,
    ): ExternalHttpRequestDto? {
        if (!OneKeyNative.isLoaded) return null
        val raw = OneKeyNative.nativeBuildTranslateHttpRequest(
            json.encodeToString(req),
            json.encodeToString(creds),
        )
        if (raw == "null" || raw.isBlank()) return null
        return runCatching { json.decodeFromString<ExternalHttpRequestDto>(raw) }.getOrNull()
    }

    fun parseTranslateHttpResponse(
        provider: String,
        rawResponseJson: String,
        req: TranslateRequestDto,
        redactionMap: PiiRedactionMapDto,
    ): TranslateResultDto? {
        if (!OneKeyNative.isLoaded) return null
        val raw = OneKeyNative.nativeParseTranslateHttpResponse(
            "\"$provider\"",
            rawResponseJson,
            json.encodeToString(req),
            json.encodeToString(redactionMap),
        )
        if (raw == "null" || raw.isBlank()) return null
        return runCatching { json.decodeFromString<TranslateResultDto>(raw) }.getOrNull()
    }

    fun detectLanguage(text: String): String {
        if (!OneKeyNative.isLoaded) return "English"
        return runCatching {
            json.decodeFromString<String>(OneKeyNative.nativeDetectLanguage(text))
        }.getOrElse { "English" }
    }

    fun refreshStatsAndPrivacy() {
        if (!OneKeyNative.isLoaded) return
        runCatching {
            _stats.value = json.decodeFromString(OneKeyNative.nativeGetStats())
        }
        runCatching {
            _privacy.value = json.decodeFromString(OneKeyNative.nativeGetPrivacyStatus())
        }
    }

    private fun syncFromResponse(resp: EngineResponseDto) {
        _privacy.value = resp.privacy
        if (resp.commands.any { it.type == "LayoutInvalidated" }) {
            refreshLayout()
        }
        refreshStatsAndPrivacy()
    }
}
