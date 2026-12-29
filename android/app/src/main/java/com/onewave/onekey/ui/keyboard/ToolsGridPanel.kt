package com.onewave.onekey.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.EngineConfigDto
import com.onewave.onekey.bridge.PrivacyStatusDto
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass

private data class GboardToolTile(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val active: Boolean = false,
    val badge: String? = null,
    val onClick: () -> Unit,
)

/**
 * Extreme Gboard-Style 4-Column Tools Grid Drawer (`⊞`).
 * Instant 1-tap ergonomic switching (One-Handed, Floating, Split, Number Row, Theme Cycle,
 * Offline Translate, Writing Proofread, Encrypted Clipboard Vault, Text Edit, Voice, Stealth, Settings).
 */
@Composable
fun ToolsGridPanel(
    height: Dp,
    config: EngineConfigDto,
    activeMode: String,
    privacy: PrivacyStatusDto,
    liveGrammarIssues: Int,
    onSelectPanel: (String) -> Unit,
    onToggleOneHanded: () -> Unit,
    onToggleFloating: () -> Unit,
    onToggleSplit: () -> Unit,
    onCycleTheme: () -> Unit,
    onToggleNumberRow: () -> Unit,
    onToggleStealth: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val glass = LocalLiquidGlass.current

    val themeShort = when (config.theme) {
        "GboardMint" -> "Mint"
        "PureAmoled" -> "AMOLED"
        "PureWhite", "LiquidGlassLight" -> "White"
        "OffWhite" -> "Cream"
        "LiquidGlassDark" -> "Glass"
        "MaterialYouGlass" -> "You"
        "LumiaMidnight" -> "Lumia"
        else -> "Focus"
    }

    val isOneHanded = activeMode in listOf("OneHandedRight", "OneHandedLeft", "LumiaArcRight", "LumiaArcLeft")
    val isFloating = activeMode == "Floating"
    val isSplit = activeMode == "Split"

    val tiles = listOf(
        GboardToolTile(
            id = "translate",
            label = "Translate",
            icon = Icons1Key.TranslateGlyph,
            onClick = { onSelectPanel("Translate") },
        ),
        GboardToolTile(
            id = "proofread",
            label = "Proofread",
            icon = Icons1Key.Intelligence,
            badge = if (liveGrammarIssues > 0) "$liveGrammarIssues" else null,
            onClick = { onSelectPanel("WritingAssist") },
        ),
        GboardToolTile(
            id = "clipboard",
            label = "Clipboard",
            icon = Icons1Key.Clipboard,
            onClick = { onSelectPanel("Clipboard") },
        ),
        GboardToolTile(
            id = "text_edit",
            label = "Text Edit",
            icon = Icons1Key.CursorDeck,
            onClick = { onSelectPanel("TextEdit") },
        ),
        GboardToolTile(
            id = "one_handed",
            label = "One-Hand",
            icon = Icons1Key.OneHanded,
            active = isOneHanded,
            onClick = {
                onToggleOneHanded()
                onClose()
            },
        ),
        GboardToolTile(
            id = "floating",
            label = "Floating",
            icon = Icons1Key.FloatingBoard,
            active = isFloating,
            onClick = {
                onToggleFloating()
                onClose()
            },
        ),
        GboardToolTile(
            id = "split",
            label = "Split",
            icon = Icons1Key.SplitBoard,
            active = isSplit,
            onClick = {
                onToggleSplit()
                onClose()
            },
        ),
        GboardToolTile(
            id = "theme",
            label = "Theme",
            icon = Icons1Key.ThemePalette,
            badge = themeShort,
            onClick = onCycleTheme,
        ),
        GboardToolTile(
            id = "num_row",
            label = "Numbers",
            icon = Icons1Key.NumberRowIcon,
            active = config.layout.show_number_row,
            onClick = onToggleNumberRow,
        ),
        GboardToolTile(
            id = "stealth",
            label = "Incognito",
            icon = Icons1Key.PrivacyShield,
            active = privacy.incognito_active,
            onClick = onToggleStealth,
        ),
        GboardToolTile(
            id = "voice",
            label = "Voice",
            icon = Icons1Key.Microphone,
            onClick = { onSelectPanel("Voice") },
        ),
        GboardToolTile(
            id = "settings",
            label = "Settings",
            icon = Icons1Key.Settings,
            onClick = onOpenSettings,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Tools",
                    color = glass.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$themeShort • $activeMode",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(glass.keySecondaryPillFill)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Keys",
                    color = glass.keySecondaryPillText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(tiles, key = { it.id }) { tile ->
                val tileBg = when {
                    tile.active -> glass.accentSoft
                    else -> glass.keyFill.copy(alpha = 0.78f)
                }
                val tileBorder = when {
                    tile.active -> glass.accent
                    else -> glass.cardBorder
                }
                val iconTint = when {
                    tile.id == "stealth" && tile.active -> glass.privacyGreen
                    tile.active -> glass.accent
                    else -> glass.textPrimary
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(tileBg)
                        .border(0.9.dp, tileBorder, RoundedCornerShape(16.dp))
                        .clickable(onClick = tile.onClick)
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (tile.active) glass.keyAccentFill else glass.keyModifierFill
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = tile.icon,
                                contentDescription = tile.label,
                                tint = if (tile.active) glass.keyAccentIcon else iconTint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = tile.label,
                            color = glass.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = if (tile.active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }

                    if (!tile.badge.isNullOrEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (tile.id == "proofread") glass.grammarAmber else glass.accentSoft
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = tile.badge,
                                color = if (tile.id == "proofread") glass.keyAccentIcon else glass.accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
