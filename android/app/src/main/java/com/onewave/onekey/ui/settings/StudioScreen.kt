package com.onewave.onekey.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.EngineConfigDto
import com.onewave.onekey.bridge.LocalStatsDto
import com.onewave.onekey.ui.components.LiquidGlassCard
import com.onewave.onekey.ui.components.LiquidGlassChip
import com.onewave.onekey.ui.components.LiquidGlassSettingRow
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass

@Composable
fun StudioScreen(
    config: EngineConfigDto,
    postureName: String,
    activeModeName: String,
    stats: LocalStatsDto,
    zeroNetVerified: Boolean,
    onUpdateConfig: (EngineConfigDto) -> Unit,
    onOpenImeSettings: () -> Unit,
    onShowImePicker: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    var testText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Editorial Studio Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "1-Key Studio",
                        color = glass.textPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                    )
                    Text(
                        text = "Rust Core • Zero Tracking • Android Precision",
                        color = glass.textSecondary,
                        fontSize = 13.sp,
                    )
                }

                // Kernel Offline Verification Pill
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(glass.privacyGreen.copy(alpha = 0.16f))
                        .border(0.9.dp, glass.privacyGreen.copy(alpha = 0.5f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons1Key.PrivacyShield,
                        contentDescription = null,
                        tint = glass.privacyGreen,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (zeroNetVerified) "0 B Sent" else "Offline",
                        color = glass.privacyGreen,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Quick 2-Step Activation Card
        item {
            LiquidGlassCard {
                Text(
                    text = "Activate 1-Key",
                    color = glass.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Enable 1-Key in Android Input Settings, then select it as your default keyboard.",
                    color = glass.textSecondary,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.accent)
                            .clickable(onClick = onOpenImeSettings)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("1. Enable IME", color = glass.keyAccentIcon, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.keyFill)
                            .border(0.8.dp, glass.sheetRimTop.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onShowImePicker)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("2. Select 1-Key", color = glass.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Video-inspired Preferences Card: Clear Glass + Focus Mode + Theme Picker
        item {
            LiquidGlassCard {
                Text(
                    text = "APPEARANCE",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                LiquidGlassSettingRow(
                    title = "Gboard pill keycaps",
                    subtitle = "Full stadium-pill ?123 & Enter keys, quick-action bar & tapered swipe ribbon",
                    icon = Icons1Key.ToolsGrid,
                    checked = config.gboard_pill_style,
                    onCheckedChange = { onUpdateConfig(config.copy(gboard_pill_style = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Clear glass",
                    subtitle = "High-translucency frosted refraction with bright specular rims",
                    icon = Icons1Key.ClearGlassDrop,
                    checked = config.clear_glass,
                    onCheckedChange = { onUpdateConfig(config.copy(clear_glass = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Focus mode",
                    subtitle = "Strips distractions, hides suggestions, and engages silent Stealth privacy",
                    icon = Icons1Key.FocusMoon,
                    checked = config.focus_mode,
                    onCheckedChange = { onUpdateConfig(config.copy(focus_mode = it)) },
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val themes = listOf(
                        "GboardMint" to "Gboard Mint",
                        "PureAmoled" to "AMOLED Black",
                        "PureWhite" to "Pure White",
                        "OffWhite" to "Off-White",
                        "LiquidGlassDark" to "Liquid Dark",
                        "MaterialYouGlass" to "Material You",
                        "LumiaMidnight" to "Lumia OLED",
                        "FocusMonolith" to "Monolith",
                    )
                    themes.forEach { (id, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = config.theme == id,
                            onClick = { onUpdateConfig(config.copy(theme = id)) },
                        )
                    }
                }
            }
        }

        // Live Interactive Sandbox Test Pad
        item {
            LiquidGlassCard {
                Text(
                    text = "Live Test Pad",
                    color = glass.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.canvasBg.copy(alpha = 0.55f))
                        .border(0.8.dp, glass.cardBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    if (testText.isEmpty()) {
                        Text(
                            text = "Tap here to test glide typing, 24*7=, ;shrug, or tap =A for offline grammar & tone rewrite…",
                            color = glass.textSecondary.copy(alpha = 0.7f),
                            fontSize = 14.sp,
                        )
                    }
                    BasicTextField(
                        value = testText,
                        onValueChange = { testText = it },
                        textStyle = TextStyle(color = glass.textPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(glass.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Local-Only Telemetry & Form-Factor Telemetry Card (matching Overview cards in uploaded video!)
        item {
            LiquidGlassCard {
                Text(
                    text = "LOCAL ENGINE OVERVIEW",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MetricBlock("Words", "${stats.total_words_typed}")
                    MetricBlock("Typos Saved", "${stats.typos_saved_by_hitbox}")
                    MetricBlock("Grammar", "${stats.grammar_fixes_applied}")
                    MetricBlock("Swipes", "${stats.swipes_decoded}")
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Detected Hardware: $postureName  •  Active Ergonomics: $activeModeName",
                    color = glass.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun MetricBlock(label: String, value: String) {
    val glass = LocalLiquidGlass.current
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = value,
            color = glass.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            color = glass.textSecondary,
            fontSize = 11.5.sp,
        )
    }
}
