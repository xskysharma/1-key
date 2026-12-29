package com.onewave.onekey.ui.keyboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.onewave.onekey.bridge.ComputedKeyboardDto
import com.onewave.onekey.bridge.EngineConfigDto
import com.onewave.onekey.bridge.PrivacyStatusDto
import com.onewave.onekey.bridge.SuggestionItemDto
import com.onewave.onekey.bridge.SwipePointDto
import com.onewave.onekey.service.VoiceUiState
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Root Gboard + Apple Liquid Glass IME Container rendered by `OneKeyImeService`.
 * Seamlessly transitions between the multi-form-factor QWERTY/Split/Arc/Passport canvas
 * and rich offline studios (Tools Grid, Writing Assist, Translate, Typeless Voice, Encrypted Vault, Emoji, Text Edit Deck).
 */
@Composable
fun OneKeyKeyboardRoot(
    config: EngineConfigDto,
    layout: ComputedKeyboardDto,
    privacy: PrivacyStatusDto,
    suggestions: List<SuggestionItemDto>,
    activePanel: String,
    liveGrammarIssues: Int,
    voiceState: VoiceUiState,
    getCurrentFieldText: () -> String,
    onTap: (Float, Float) -> Unit,
    onFlickUp: (Float, Float) -> Unit,
    onSwipe: (List<SwipePointDto>) -> Unit,
    onBackspaceSwipeWords: (Int) -> Unit,
    onCursorMove: (Int, Int) -> Unit,
    onApplySuggestion: (SuggestionItemDto) -> Unit,
    onSelectPanel: (String) -> Unit,
    onCommitRawText: (String) -> Unit,
    onReplaceFieldText: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onEditAction: (String) -> Unit,
    onVoiceToggle: () -> Unit,
    onToggleStealth: () -> Unit,
    onOpenSettings: () -> Unit,
    onSendAction: () -> Unit,
    onHideKeyboard: () -> Unit = {},
    onCycleLanguage: () -> Unit = {},
    onToggleOneHanded: () -> Unit = {},
    onToggleFloating: () -> Unit = {},
    onToggleSplit: () -> Unit = {},
    onCycleTheme: () -> Unit = {},
    onToggleNumberRow: () -> Unit = {},
) {
    val glass = LocalLiquidGlass.current
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val rimBrush = Brush.verticalGradient(
        colors = listOf(glass.sheetRimTop, glass.sheetRimBottom)
    )
    val sheetBg = Brush.verticalGradient(
        colors = listOf(
            glass.sheetFill.copy(alpha = (glass.sheetFill.alpha + 0.04f).coerceAtMost(0.98f)),
            glass.sheetFill,
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(sheetShape)
            .background(sheetBg)
            .border(width = 1.dp, brush = rimBrush, shape = sheetShape)
            .padding(top = 3.dp, bottom = 2.dp),
    ) {
        // Extreme Gboard Persistent Adaptive Toolbar (`⊞` Tools Grid ↔ Direct Quick Icons ↔ Balanced 3-Slot Predictions + Right Mic)
        if (!config.focus_mode) {
            SuggestionToolbar(
                toolbarHeightDp = layout.toolbar_height_dp.coerceIn(34f, 44f),
                suggestions = suggestions,
                activePanel = activePanel,
                privacy = privacy,
                liveGrammarIssues = liveGrammarIssues,
                posture = layout.posture,
                onApplySuggestion = onApplySuggestion,
                onSelectPanel = onSelectPanel,
                onToggleStealth = onToggleStealth,
                onOpenSettings = onOpenSettings,
            )
        }

        val panelHeightDp = layout.total_height_dp.coerceIn(180f, 360f).dp

        AnimatedContent(
            targetState = activePanel,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "keyboardPanelSwitch",
        ) { panel ->
            when (panel) {
                "ToolsGrid" -> ToolsGridPanel(
                    height = panelHeightDp,
                    config = config,
                    activeMode = layout.mode,
                    privacy = privacy,
                    liveGrammarIssues = liveGrammarIssues,
                    onSelectPanel = onSelectPanel,
                    onToggleOneHanded = onToggleOneHanded,
                    onToggleFloating = onToggleFloating,
                    onToggleSplit = onToggleSplit,
                    onCycleTheme = onCycleTheme,
                    onToggleNumberRow = onToggleNumberRow,
                    onToggleStealth = onToggleStealth,
                    onOpenSettings = onOpenSettings,
                    onClose = { onSelectPanel("Keys") },
                )

                "WritingAssist" -> WritingAssistPanel(
                    height = panelHeightDp,
                    initialText = getCurrentFieldText(),
                    onInsert = { text ->
                        onReplaceFieldText(text)
                        onSelectPanel("Keys")
                    },
                    onCopy = onCopyText,
                    onClose = { onSelectPanel("Keys") },
                )

                "Translate" -> TranslateStudioPanel(
                    height = panelHeightDp,
                    config = config,
                    initialText = getCurrentFieldText(),
                    onInsert = { text ->
                        onReplaceFieldText(text)
                        onSelectPanel("Keys")
                    },
                    onCopy = onCopyText,
                    onClose = { onSelectPanel("Keys") },
                )

                "Voice" -> TypelessVoicePanel(
                    height = panelHeightDp,
                    voiceState = voiceState,
                    languageCode = layout.language.take(2).uppercase(),
                    onToggleListen = onVoiceToggle,
                    onBackspace = { onBackspaceSwipeWords(1) },
                    onSend = onSendAction,
                    onSwitchToKeys = { onSelectPanel("Keys") },
                )

                "Clipboard" -> ClipboardVaultPanel(
                    height = panelHeightDp,
                    onPaste = { text ->
                        onCommitRawText(text)
                        onSelectPanel("Keys")
                    },
                    onClose = { onSelectPanel("Keys") },
                )

                "Emoji" -> EmojiStudioPanel(
                    height = panelHeightDp,
                    onPickEmoji = { sym -> onCommitRawText(sym) },
                    onBackspace = { onBackspaceSwipeWords(1) },
                    onClose = { onSelectPanel("Keys") },
                )

                "TextEdit" -> TextEditDeckPanel(
                    height = panelHeightDp,
                    onAction = onEditAction,
                    onClose = { onSelectPanel("Keys") },
                )

                else -> KeyboardCanvasView(
                    layout = layout,
                    swipeEnabled = config.swipe_typing,
                    flickEnabled = config.flick_gestures,
                    longPressDelayMs = config.long_press_delay_ms,
                    gboardPillStyle = config.gboard_pill_style,
                    onTap = onTap,
                    onFlickUp = onFlickUp,
                    onSwipe = onSwipe,
                    onBackspaceSwipeWords = onBackspaceSwipeWords,
                    onCursorMove = onCursorMove,
                    onCommitAlternate = { alt -> onCommitRawText(alt) },
                )
            }
        }

        // Clean zero-waste Android system navigation strip: Hide Keyboard chevron + Language switcher (when multilingual!)
        if (config.layout.show_bottom_utility_dock && activePanel == "Keys") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onHideKeyboard),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons1Key.HideKeyboard,
                        contentDescription = "Hide keyboard",
                        tint = glass.keyHintText.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp),
                    )
                }

                if (config.active_languages.size > 1) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onCycleLanguage),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons1Key.Globe,
                            contentDescription = "Switch language",
                            tint = glass.keyHintText.copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
