package com.onewave.onekey.ui.keyboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.PrivacyStatusDto
import com.onewave.onekey.bridge.SuggestionItemDto
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Extreme Gboard-Style Persistent Adaptive Toolbar + iOS 26 Writing Intelligence:
 * - Far Left: Iconic circular accent pill (`⊞` 4-square Tools Grid when on keys; `<` back chevron when any sub-panel is open!)
 * - Center (Auto-Adapts):
 *   - IDLE: Direct 1-tap Gboard quick-action icon row (Translate, Emoji, `=A` Proofread, Clipboard Vault, Cursor Deck, Incognito, Settings)
 *   - TYPING: Smoothly cross-fades to Gboard's balanced 3-slot bold prediction bar + smart OTP / Calculator / Grammar / Undo pills!
 * - Far Right: Subtle vertical hairline divider `|` + dedicated 1-tap Microphone trigger!
 */
@Composable
fun SuggestionToolbar(
    toolbarHeightDp: Float = 40f,
    suggestions: List<SuggestionItemDto>,
    activePanel: String,
    privacy: PrivacyStatusDto,
    liveGrammarIssues: Int,
    posture: String,
    onApplySuggestion: (SuggestionItemDto) -> Unit,
    onSelectPanel: (String) -> Unit,
    onToggleStealth: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    val isSubPanelOpen = activePanel != "Keys"
    val showPredictions = !isSubPanelOpen && suggestions.isNotEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(toolbarHeightDp.coerceIn(34f, 46f).dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 1. Far-Left Gboard Circular Accent Pill (`⊞` Tools Grid ↔ `<` Back to Keys)
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(glass.keyAccentFill)
                .clickable {
                    onSelectPanel(if (isSubPanelOpen) "Keys" else "ToolsGrid")
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isSubPanelOpen) Icons1Key.ChevronLeft else Icons1Key.ToolsGrid,
                contentDescription = if (isSubPanelOpen) "Back to keys" else "Tools",
                tint = glass.keyAccentIcon,
                modifier = Modifier.size(16.dp),
            )
        }

        Spacer(Modifier.width(6.dp))

        // 2. Center Adaptive Strip: Direct Gboard Quick Icons (idle) ↔ Balanced 3-Slot Predictions (typing)
        AnimatedContent(
            targetState = showPredictions,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f),
            label = "gboardStripCrossfade",
        ) { showingSuggestions ->
            if (!showingSuggestions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GboardStripIcon(
                        icon = Icons1Key.TranslateGlyph,
                        contentDescription = "Translate",
                        active = activePanel == "Translate",
                        onClick = { onSelectPanel(if (activePanel == "Translate") "Keys" else "Translate") },
                    )
                    GboardStripIcon(
                        icon = Icons1Key.Emoji,
                        contentDescription = "Emoji",
                        active = activePanel == "Emoji",
                        onClick = { onSelectPanel(if (activePanel == "Emoji") "Keys" else "Emoji") },
                    )
                    // iOS-26 / Gboard Proofread `=A` button right on the strip (lights up amber with issue count!)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    activePanel == "WritingAssist" -> glass.accentSoft
                                    liveGrammarIssues > 0 -> glass.grammarAmber.copy(alpha = 0.22f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable {
                                onSelectPanel(if (activePanel == "WritingAssist") "Keys" else "WritingAssist")
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "=A",
                                color = when {
                                    activePanel == "WritingAssist" -> glass.accent
                                    liveGrammarIssues > 0 -> glass.grammarAmber
                                    else -> glass.textPrimary.copy(alpha = 0.88f)
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.5).sp,
                            )
                            if (liveGrammarIssues > 0) {
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "$liveGrammarIssues",
                                    color = glass.grammarAmber,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    GboardStripIcon(
                        icon = Icons1Key.Clipboard,
                        contentDescription = "Clipboard Vault",
                        active = activePanel == "Clipboard",
                        onClick = { onSelectPanel(if (activePanel == "Clipboard") "Keys" else "Clipboard") },
                    )
                    GboardStripIcon(
                        icon = Icons1Key.CursorDeck,
                        contentDescription = "Text Edit",
                        active = activePanel == "TextEdit",
                        onClick = { onSelectPanel(if (activePanel == "TextEdit") "Keys" else "TextEdit") },
                    )
                    GboardStripIcon(
                        icon = Icons1Key.PrivacyShield,
                        contentDescription = "Incognito Shield",
                        active = privacy.incognito_active,
                        activeTint = glass.privacyGreen,
                        onClick = onToggleStealth,
                    )
                    GboardStripIcon(
                        icon = Icons1Key.Settings,
                        contentDescription = "Settings",
                        active = false,
                        onClick = onOpenSettings,
                    )
                }
            } else {
                // Active Typing Prediction Bar: Smart Chips + Balanced 3-Slot Gboard Word Candidates
                val specialItems = suggestions.filter {
                    it.kind in listOf("OtpCode", "Calculator", "GrammarFix", "UndoRestore", "Snippet")
                }
                val wordItems = suggestions.filter {
                    it.kind !in listOf("OtpCode", "Calculator", "GrammarFix", "UndoRestore", "Snippet")
                }

                if (specialItems.isEmpty() && wordItems.size in 1..3) {
                    // Pure Gboard 3-Slot Balanced Prediction Strip (primary candidate highlighted in center/bold!)
                    val ordered = if (wordItems.size == 3) {
                        listOf(wordItems[1], wordItems[0], wordItems[2])
                    } else {
                        wordItems
                    }
                    val primaryIdx = if (wordItems.size == 3) 1 else 0

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ordered.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(16.dp)
                                        .background(glass.divider)
                                )
                            }
                            val isPrimary = idx == primaryIdx
                            val isAutoCorrect = item.kind == "AutoCorrect"
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isPrimary && isAutoCorrect) glass.accentSoft else Color.Transparent
                                    )
                                    .clickable { onApplySuggestion(item) }
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.label,
                                    color = if (isPrimary && isAutoCorrect) glass.accent else glass.textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                    // Scrollable Mixed Strip (OTP Vault Pill, Calculator Pill, Grammar Fix Pill, Undo Restore + Word Candidates)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        suggestions.forEachIndexed { index, item ->
                            if (index > 0) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(16.dp)
                                        .background(glass.divider)
                                )
                            }
                            val isSpecial = item.kind in listOf("OtpCode", "Calculator", "GrammarFix", "UndoRestore", "Snippet")
                            val chipColor = when (item.kind) {
                                "OtpCode" -> glass.privacyGreen.copy(alpha = 0.18f)
                                "GrammarFix" -> glass.grammarAmber.copy(alpha = 0.20f)
                                "Calculator", "Snippet", "UndoRestore" -> glass.accentSoft
                                else -> Color.Transparent
                            }
                            val textColor = when (item.kind) {
                                "OtpCode" -> glass.privacyGreen
                                "GrammarFix" -> glass.grammarAmber
                                "AutoCorrect" -> glass.accent
                                else -> glass.textPrimary
                            }

                            Row(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(chipColor)
                                    .clickable { onApplySuggestion(item) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.label,
                                    color = textColor,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSpecial || index == 0) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!item.badge.isNullOrEmpty()) {
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = item.badge,
                                        color = textColor.copy(alpha = 0.78f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Subtle Gboard Vertical Divider + Dedicated Right-Anchored Microphone Button
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(18.dp)
                .background(glass.divider)
        )
        Spacer(Modifier.width(4.dp))

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (activePanel == "Voice") glass.accentSoft else Color.Transparent)
                .clickable {
                    onSelectPanel(if (activePanel == "Voice") "Keys" else "Voice")
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons1Key.Microphone,
                contentDescription = "Offline Voice Typing",
                tint = if (activePanel == "Voice") glass.accent else glass.textPrimary.copy(alpha = 0.88f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun GboardStripIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    activeTint: Color? = null,
    onClick: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    val resolvedTint = when {
        active -> activeTint ?: glass.accent
        else -> glass.textPrimary.copy(alpha = 0.86f)
    }
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (active) (activeTint ?: glass.accent).copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(18.dp),
        )
    }
}
