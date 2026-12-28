package com.onewave.onekey.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.PrivacyStatusDto
import com.onewave.onekey.bridge.SuggestionItemDto
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Unified Apple iOS-26 + Gboard + Samsung + Yandex Top Bar:
 * - Left: Collapsible Tool Ribbon toggle chevron (expands Clipboard, Text Edit Deck, Emoji, Stealth Shield, Settings)
 * - Center: Horizontally scrollable suggestions with hairline Apple dividers, OTP Vault Pill, Calculator Pill, Live Grammar Fix Pill!
 * - Far Right: Iconic iOS 26 Writing Tools `=A` trigger (with live issue counter badge when grammar improvements exist!)
 */
@Composable
fun SuggestionToolbar(
    toolbarHeightDp: Float = 38f,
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
    var showToolRibbon by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(toolbarHeightDp.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left Gboard-style Expand/Collapse Tool Pill
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (showToolRibbon) glass.accentSoft else glass.keyModifierFill.copy(alpha = 0.65f))
                .border(0.75.dp, glass.sheetRimTop.copy(alpha = 0.35f), CircleShape)
                .clickable { showToolRibbon = !showToolRibbon },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (showToolRibbon) "‹" else "⋮",
                color = glass.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(Modifier.width(6.dp))

        if (showToolRibbon) {
            // Expanded quick-action toolbar (Clipboard, Edit Deck, Emoji, Voice, Stealth, Settings)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolButton(Icons1Key.Globe, "Translate", activePanel == "Translate") {
                    onSelectPanel(if (activePanel == "Translate") "Keys" else "Translate")
                }
                ToolButton(Icons1Key.Clipboard, "Vault", activePanel == "Clipboard") {
                    onSelectPanel(if (activePanel == "Clipboard") "Keys" else "Clipboard")
                }
                ToolButton(Icons1Key.CursorDeck, "Cursor", activePanel == "TextEdit") {
                    onSelectPanel(if (activePanel == "TextEdit") "Keys" else "TextEdit")
                }
                ToolButton(Icons1Key.Emoji, "Emoji", activePanel == "Emoji") {
                    onSelectPanel(if (activePanel == "Emoji") "Keys" else "Emoji")
                }
                ToolButton(Icons1Key.Microphone, "Voice", activePanel == "Voice") {
                    onSelectPanel(if (activePanel == "Voice") "Keys" else "Voice")
                }
                ToolButton(Icons1Key.PrivacyShield, "Stealth", privacy.incognito_active) {
                    onToggleStealth()
                }
                ToolButton(Icons1Key.Settings, "Settings", false) {
                    onOpenSettings()
                }
            }
        } else {
            // Suggestion / Prediction / Grammar / OTP / Calculator strip with Apple hairline dividers
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (privacy.incognito_active) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(glass.privacyGreen.copy(alpha = 0.16f))
                            .border(0.75.dp, glass.privacyGreen.copy(alpha = 0.45f), CircleShape)
                            .clickable { onToggleStealth() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons1Key.PrivacyShield,
                            contentDescription = "Stealth active",
                            tint = glass.privacyGreen,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Private",
                            color = glass.privacyGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }

                if (suggestions.isEmpty()) {
                    Text(
                        text = when (posture) {
                            "FoldableUnfoldedSplit" -> "1-Key Split • Offline"
                            "PassportWide" -> "1-Key Passport • Offline"
                            "FlipCoverMicro" -> "1-Key Cover"
                            else -> "1-Key • Zero Tracking"
                        },
                        color = glass.textSecondary.copy(alpha = 0.58f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                } else {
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
                                    color = textColor.copy(alpha = 0.75f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.width(6.dp))

        // Far-right iOS-26 `=A` Writing Tools / Grammar Studio trigger
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(
                    when {
                        activePanel == "WritingAssist" -> glass.accent.copy(alpha = 0.30f)
                        liveGrammarIssues > 0 -> glass.grammarAmber.copy(alpha = 0.22f)
                        else -> Color.Transparent
                    }
                )
                .border(
                    width = 0.75.dp,
                    color = if (liveGrammarIssues > 0) glass.grammarAmber.copy(alpha = 0.55f) else glass.divider,
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable {
                    onSelectPanel(if (activePanel == "WritingAssist") "Keys" else "WritingAssist")
                }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "=A",
                    color = if (liveGrammarIssues > 0) glass.grammarAmber else glass.textPrimary.copy(alpha = 0.90f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp,
                )
                if (liveGrammarIssues > 0) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$liveGrammarIssues",
                        color = glass.grammarAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) glass.accent.copy(alpha = 0.26f) else glass.keyFill.copy(alpha = 0.55f))
            .border(0.75.dp, if (active) glass.accent else glass.cardBorder, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) glass.accent else glass.textPrimary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = glass.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
