package com.onewave.onekey.service

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowMetricsCalculator
import com.onewave.onekey.bridge.DeviceMetricsDto
import com.onewave.onekey.bridge.EngineResponseDto
import com.onewave.onekey.bridge.FieldContextDto
import com.onewave.onekey.bridge.InputCommandDto
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.bridge.SuggestionItemDto
import com.onewave.onekey.bridge.SwipePointDto
import com.onewave.onekey.ui.keyboard.OneKeyKeyboardRoot
import com.onewave.onekey.ui.settings.MainActivity
import com.onewave.onekey.ui.theme.OneKeyLiquidGlassTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * 1-Key Rust-Powered Android InputMethodService.
 *
 * Bridges Android InputConnection, Jetpack WindowManager Foldable/Flip/Passport geometry,
 * local Encrypted Clipboard listener, micro-haptics, and Offline Voice Mode directly to `libonekey_jni.so`.
 */
class OneKeyImeService : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private val suggestionsFlow = MutableStateFlow<List<SuggestionItemDto>>(emptyList())
    private val activePanelFlow = MutableStateFlow("Keys")
    private val liveGrammarCountFlow = MutableStateFlow(0)

    private lateinit var voiceController: OfflineVoiceController
    private var clipboardManager: ClipboardManager? = null
    private var audioManager: AudioManager? = null

    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener {
        val cm = clipboardManager ?: return@OnPrimaryClipChangedListener
        val clip = cm.primaryClip ?: return@OnPrimaryClipChangedListener
        if (clip.itemCount == 0) return@OnPrimaryClipChangedListener
        val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
        if (text.isBlank()) return@OnPrimaryClipChangedListener

        val isSensitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
        } else {
            false
        }
        OneKeyRepository.vaultPush(text, isSensitive)
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        voiceController = OfflineVoiceController(
            context = this,
            onCommitFinal = { text ->
                currentInputConnection?.commitText(text, 1)
                triggerHaptic("SwipeCommit")
            },
            onVoiceCommand = { cmd ->
                when (cmd) {
                    "DELETE_WORD" -> executeResponse(OneKeyRepository.handleBackspaceSwipe(1))
                    "CLEAR_ALL" -> {
                        currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
                        currentInputConnection?.commitText("", 1)
                    }
                }
            },
        )

        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        runCatching { clipboardManager?.addPrimaryClipChangedListener(clipboardListener) }
    }

    override fun onCreateInputView(): View {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        window?.window?.let { win ->
            WindowCompat.setDecorFitsSystemWindows(win, false)
            win.decorView.setViewTreeLifecycleOwner(this)
            win.decorView.setViewTreeSavedStateRegistryOwner(this)
        }

        pushCurrentDeviceMetrics()
        observeFoldablePosture()

        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OneKeyImeService)
            setViewTreeSavedStateRegistryOwner(this@OneKeyImeService)
            setContent {
                val cfg by OneKeyRepository.config.collectAsState()
                val layout by OneKeyRepository.layout.collectAsState()
                val privacy by OneKeyRepository.privacy.collectAsState()
                val suggestions by suggestionsFlow.collectAsState()
                val activePanel by activePanelFlow.collectAsState()
                val grammarIssues by liveGrammarCountFlow.collectAsState()
                val voiceState by voiceController.state.collectAsState()

                OneKeyLiquidGlassTheme(
                    themeName = cfg.theme,
                    clearGlass = cfg.clear_glass,
                    focusMode = cfg.focus_mode,
                ) {
                    OneKeyKeyboardRoot(
                        config = cfg,
                        layout = layout,
                        privacy = privacy,
                        suggestions = suggestions,
                        activePanel = activePanel,
                        liveGrammarIssues = grammarIssues,
                        voiceState = voiceState,
                        getCurrentFieldText = { readFieldTextForAssist() },
                        onTap = { xDp, yDp ->
                            executeResponse(OneKeyRepository.handleTap(xDp, yDp))
                        },
                        onFlickUp = { xDp, yDp ->
                            executeResponse(OneKeyRepository.handleFlickUp(xDp, yDp))
                        },
                        onSwipe = { trace: List<SwipePointDto> ->
                            executeResponse(OneKeyRepository.handleSwipe(trace))
                        },
                        onBackspaceSwipeWords = { count ->
                            executeResponse(OneKeyRepository.handleBackspaceSwipe(count))
                        },
                        onCursorMove = { dx, dy ->
                            moveCursor(dx, dy)
                            triggerHaptic("CursorTick")
                        },
                        onApplySuggestion = { item ->
                            executeResponse(OneKeyRepository.applySuggestion(item))
                        },
                        onSelectPanel = { panel ->
                            if (panel != "Voice") voiceController.stopListening()
                            executeResponse(OneKeyRepository.setPanel(panel))
                        },
                        onCommitRawText = { text ->
                            currentInputConnection?.commitText(text, 1)
                            triggerHaptic("KeyTap")
                        },
                        onReplaceFieldText = { text ->
                            replaceEntireFieldText(text)
                            triggerHaptic("GrammarFix")
                        },
                        onCopyText = { text ->
                            OneKeyRepository.vaultPush(text, sensitive = false)
                            triggerHaptic("ModifierTap")
                        },
                        onEditAction = { action -> handleTextEditDeckAction(action) },
                        onVoiceToggle = {
                            if (voiceState.isListening) {
                                voiceController.stopListening()
                            } else {
                                voiceController.startListening()
                            }
                        },
                        onToggleStealth = {
                            OneKeyRepository.setManualIncognito(!privacy.incognito_active)
                            triggerHaptic("ModifierTap")
                        },
                        onOpenSettings = {
                            val intent = Intent(this@OneKeyImeService, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            startActivity(intent)
                        },
                        onSendAction = {
                            performEditorEnter()
                        },
                        onHideKeyboard = {
                            requestHideSelf(0)
                        },
                        onCycleLanguage = {
                            val langs = cfg.active_languages
                            if (langs.size > 1) {
                                val nextIdx = (langs.indexOf(cfg.primary_language) + 1) % langs.size
                                OneKeyRepository.updateConfig(cfg.copy(primary_language = langs[nextIdx]))
                                triggerHaptic("ModifierTap")
                            }
                        },
                        onToggleOneHanded = {
                            val isAlready = layout.mode in listOf("OneHandedRight", "OneHandedLeft", "LumiaArcRight", "LumiaArcLeft")
                            val target = if (isAlready) {
                                null
                            } else if (cfg.layout.handedness == "LeftHanded") {
                                "OneHandedLeft"
                            } else {
                                "OneHandedRight"
                            }
                            OneKeyRepository.updateConfig(
                                cfg.copy(layout = cfg.layout.copy(forced_mode = target))
                            )
                            triggerHaptic("ModifierTap")
                        },
                        onToggleFloating = {
                            val target = if (layout.mode == "Floating") null else "Floating"
                            OneKeyRepository.updateConfig(
                                cfg.copy(layout = cfg.layout.copy(forced_mode = target))
                            )
                            triggerHaptic("ModifierTap")
                        },
                        onToggleSplit = {
                            val target = if (layout.mode == "Split") null else "Split"
                            OneKeyRepository.updateConfig(
                                cfg.copy(layout = cfg.layout.copy(forced_mode = target))
                            )
                            triggerHaptic("ModifierTap")
                        },
                        onCycleTheme = {
                            val order = listOf(
                                "GboardMint",
                                "PureAmoled",
                                "PureWhite",
                                "OffWhite",
                                "LiquidGlassDark",
                                "MaterialYouGlass",
                                "LumiaMidnight",
                            )
                            val nextIdx = (order.indexOf(cfg.theme).let { if (it < 0) 0 else it } + 1) % order.size
                            OneKeyRepository.updateConfig(cfg.copy(theme = order[nextIdx]))
                            triggerHaptic("ModifierTap")
                        },
                        onToggleNumberRow = {
                            OneKeyRepository.updateConfig(
                                cfg.copy(layout = cfg.layout.copy(show_number_row = !cfg.layout.show_number_row))
                            )
                            triggerHaptic("ModifierTap")
                        },
                    )
                }
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        pushCurrentDeviceMetrics()

        val field = buildFieldContext(info)
        val resp = OneKeyRepository.onStartField(field)
        executeResponse(resp)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        pushCurrentDeviceMetrics()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        voiceController.stopListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        voiceController.stopListening()
        runCatching { clipboardManager?.removePrimaryClipChangedListener(clipboardListener) }
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }

    private fun observeFoldablePosture() {
        val ctx = window?.context ?: this
        serviceScope.launch {
            runCatching {
                WindowInfoTracker.getOrCreate(ctx).windowLayoutInfo(ctx).collect { layoutInfo ->
                    val fold = layoutInfo.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
                    pushCurrentDeviceMetrics(fold)
                }
            }
        }
    }

    private fun pushCurrentDeviceMetrics(foldingFeature: FoldingFeature? = null) {
        val dm = resources.displayMetrics
        val density = dm.density.coerceAtLeast(1f)
        val bounds = runCatching {
            WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(this).bounds
        }.getOrNull()

        val widthDp = (bounds?.width() ?: dm.widthPixels) / density
        val heightDp = (bounds?.height() ?: dm.heightPixels) / density
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val hasVerticalHinge = foldingFeature?.orientation == FoldingFeature.Orientation.VERTICAL
        val hasHorizontalHinge = foldingFeature?.orientation == FoldingFeature.Orientation.HORIZONTAL
        val isHalfFolded = foldingFeature?.state == FoldingFeature.State.HALF_OPENED

        val hingeLeftDp = if (hasVerticalHinge && foldingFeature != null) foldingFeature.bounds.left / density else 0f
        val hingeRightDp = if (hasVerticalHinge && foldingFeature != null) foldingFeature.bounds.right / density else 0f

        // Read REAL Android navigation-bar inset (gesture pill vs 3-button nav bar)
        val navInsetPx = window?.window?.decorView?.let { decor ->
            ViewCompat.getRootWindowInsets(decor)
                ?.getInsets(WindowInsetsCompat.Type.navigationBars())
                ?.bottom
        } ?: (16f * density).toInt()
        val bottomInsetDp = (navInsetPx / density).coerceIn(0f, 56f)

        OneKeyRepository.updateMetrics(
            DeviceMetricsDto(
                screen_width_dp = widthDp,
                screen_height_dp = heightDp,
                density = density,
                xdpi = dm.xdpi,
                ydpi = dm.ydpi,
                is_landscape = isLandscape,
                has_vertical_hinge = hasVerticalHinge,
                has_horizontal_hinge = hasHorizontalHinge,
                hinge_left_dp = hingeLeftDp,
                hinge_right_dp = hingeRightDp,
                is_half_folded = isHalfFolded,
                bottom_inset_dp = bottomInsetDp,
            )
        )
    }

    private fun buildFieldContext(info: EditorInfo?): FieldContextDto {
        val inputType = info?.inputType ?: 0
        val cls = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION

        val isPassword = cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            ) || (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)

        val noLearn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && info != null) {
            (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        } else {
            false
        }

        val enterLabel = when (info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)) {
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            else -> "↵"
        }

        val before = currentInputConnection?.getTextBeforeCursor(200, 0)?.toString().orEmpty()

        return FieldContextDto(
            package_name = info?.packageName.orEmpty(),
            is_password = isPassword,
            is_no_personalized_learning = noLearn,
            is_email_field = variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            is_uri_field = variation == InputType.TYPE_TEXT_VARIATION_URI,
            is_numeric_field = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE,
            auto_cap_sentences = (inputType and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) != 0 ||
                (cls == InputType.TYPE_CLASS_TEXT && !isPassword),
            enter_label = enterLabel,
            text_before_cursor = before,
        )
    }

    private fun executeResponse(resp: EngineResponseDto) {
        suggestionsFlow.value = resp.suggestions
        activePanelFlow.value = resp.active_panel
        liveGrammarCountFlow.value = resp.live_grammar_issues

        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        try {
            for (cmd in resp.commands) {
                executeCommand(ic, cmd)
            }
        } finally {
            ic.endBatchEdit()
        }
    }

    private fun executeCommand(ic: android.view.inputmethod.InputConnection, cmd: InputCommandDto) {
        when (cmd.type) {
            "CommitText" -> cmd.text?.let { ic.commitText(it, 1) }
            "SetComposingText" -> ic.setComposingText(cmd.text.orEmpty(), 1)
            "FinishComposing" -> ic.finishComposingText()
            "DeleteSurrounding" -> ic.deleteSurroundingText(cmd.before_chars, cmd.after_chars)
            "ReplaceCurrentWord" -> {
                val rep = cmd.replacement.orEmpty()
                val text = if (cmd.append_space) "$rep " else rep
                ic.commitText(text, 1)
            }
            "ReplaceEntireField" -> replaceEntireFieldText(cmd.text.orEmpty())
            "MoveCursor" -> moveCursor(cmd.delta_chars, 0)
            "MoveCursorVertical" -> moveCursor(0, cmd.delta_lines)
            "PerformEnterAction" -> performEditorEnter()
            "SendKeyEvent" -> when (cmd.key_name) {
                "SELECT_ALL" -> ic.performContextMenuAction(android.R.id.selectAll)
                "ESCAPE" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_ESCAPE)
            }
            "Haptic" -> triggerHaptic(cmd.style.orEmpty())
            "OpenPanel" -> cmd.panel?.let { activePanelFlow.value = it }
            "UpdateSuggestions" -> suggestionsFlow.value = cmd.items
        }
    }

    private fun readFieldTextForAssist(): String {
        val ic = currentInputConnection ?: return ""
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)?.text?.toString()
        if (!extracted.isNullOrBlank()) return extracted
        val before = ic.getTextBeforeCursor(600, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(200, 0)?.toString().orEmpty()
        return before + after
    }

    private fun replaceEntireFieldText(replacement: String) {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        try {
            ic.finishComposingText()
            val before = ic.getTextBeforeCursor(2000, 0)?.length ?: 0
            val after = ic.getTextAfterCursor(2000, 0)?.length ?: 0
            if (before > 0 || after > 0) {
                ic.deleteSurroundingText(before, after)
                ic.commitText(replacement, 1)
            } else {
                ic.performContextMenuAction(android.R.id.selectAll)
                ic.commitText(replacement, 1)
            }
        } finally {
            ic.endBatchEdit()
        }
    }

    private fun performEditorEnter() {
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val isMultiLine = ((info?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        if (!isMultiLine && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(action)
        } else {
            currentInputConnection?.commitText("\n", 1)
        }
    }

    private fun moveCursor(dx: Int, dy: Int) {
        if (dx < 0) repeat(-dx) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT) }
        if (dx > 0) repeat(dx) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT) }
        if (dy < 0) repeat(-dy) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP) }
        if (dy > 0) repeat(dy) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN) }
    }

    private fun handleTextEditDeckAction(action: String) {
        val ic = currentInputConnection ?: return
        triggerHaptic("ModifierTap")
        when (action) {
            "LEFT" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
            "RIGHT" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
            "UP" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
            "DOWN" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
            "HOME" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME)
            "END" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END)
            "SELECT_ALL" -> ic.performContextMenuAction(android.R.id.selectAll)
            "COPY" -> ic.performContextMenuAction(android.R.id.copy)
            "CUT" -> ic.performContextMenuAction(android.R.id.cut)
            "PASTE" -> ic.performContextMenuAction(android.R.id.paste)
            "UNDO" -> executeResponse(OneKeyRepository.undo())
            "REDO" -> executeResponse(OneKeyRepository.redo())
        }
    }

    private fun triggerHaptic(style: String) {
        val cfg = OneKeyRepository.config.value

        // Optional subtle mechanical key click sound
        if (cfg.key_sound_enabled && style != "CursorTick") {
            val fx = when (style) {
                "DeleteTap" -> AudioManager.FX_KEYPRESS_DELETE
                "ModifierTap", "GrammarFix" -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            runCatching { audioManager?.playSoundEffect(fx, -1f) }
        }

        if (!cfg.haptics_enabled) return

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return

        val scale = cfg.haptic_strength.coerceIn(0.15f, 1.0f)

        // Check hardware primitive support BEFORE invoking Composition!
        // Fixes silent haptics on Oppo, Realme, OnePlus, Vivo & older Samsung linear motors.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val primitive = when (style) {
                "CursorTick" -> VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                "ModifierTap", "GrammarFix" -> VibrationEffect.Composition.PRIMITIVE_CLICK
                else -> VibrationEffect.Composition.PRIMITIVE_TICK
            }
            if (vibrator.areAllPrimitivesSupported(primitive)) {
                runCatching {
                    vibrator.vibrate(
                        VibrationEffect.startComposition().addPrimitive(primitive, scale).compose()
                    )
                    return
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val predefined = when (style) {
                "ModifierTap", "GrammarFix" -> VibrationEffect.EFFECT_CLICK
                else -> VibrationEffect.EFFECT_TICK
            }
            runCatching {
                vibrator.vibrate(VibrationEffect.createPredefined(predefined))
                return
            }
        }

        val ms = when (style) {
            "CursorTick" -> 5L
            "ModifierTap", "GrammarFix" -> 12L
            else -> 8L
        }
        val amp = (scale * 170).toInt().coerceIn(25, 255)
        runCatching { vibrator.vibrate(VibrationEffect.createOneShot(ms, amp)) }
    }
}
