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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.EngineConfigDto
import com.onewave.onekey.bridge.LocalStatsDto
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.ui.components.LiquidGlassCard
import com.onewave.onekey.ui.components.LiquidGlassChip
import com.onewave.onekey.ui.components.LiquidGlassSettingRow
import com.onewave.onekey.ui.theme.LocalLiquidGlass
import kotlin.math.roundToInt

/**
 * Offline Rust Intelligence, Grammar Engine, Lumia Bayesian Hitboxes, Tactile Haptics & Text Expanders.
 */
@Composable
fun IntelligenceScreen(
    config: EngineConfigDto,
    stats: LocalStatsDto,
    onUpdateConfig: (EngineConfigDto) -> Unit,
) {
    val glass = LocalLiquidGlass.current
    var snippetRefresh by remember { mutableIntStateOf(0) }
    val snippets = remember(snippetRefresh) { OneKeyRepository.listSnippets() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Intelligence & Grammar",
                    color = glass.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = "100% On-Device Rust NLP • Sub-3ms Latency • Zero Cloud Calls",
                    color = glass.textSecondary,
                    fontSize = 13.sp,
                )
            }
        }

        // Grammar & Precision Input
        item {
            LiquidGlassCard {
                Text(
                    text = "OFFLINE GRAMMAR & WRITING ASSIST",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                LiquidGlassSettingRow(
                    title = "Live Rust Grammar Engine",
                    subtitle = "Checks homophones, phonetic a/an, subject-verb, contractions, and clarity locally",
                    checked = config.grammar_check_live,
                    onCheckedChange = { onUpdateConfig(config.copy(grammar_check_live = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Smart Auto-Correction",
                    subtitle = "Repairs transpositions and common typos on spacebar",
                    checked = config.auto_correct,
                    onCheckedChange = { onUpdateConfig(config.copy(auto_correct = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Auto-Capitalization",
                    subtitle = "Capitalizes sentence starts and standalone 'I'",
                    checked = config.auto_capitalize,
                    onCheckedChange = { onUpdateConfig(config.copy(auto_capitalize = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Double-Space Period",
                    subtitle = "Double tap spacebar to insert '. '",
                    checked = config.double_space_period,
                    onCheckedChange = { onUpdateConfig(config.copy(double_space_period = it)) },
                )
            }
        }

        // Lumia Adaptive Hitboxes + Glide Swipe + Flicks + Inline Calculator
        item {
            LiquidGlassCard {
                Text(
                    text = "HUMAN-PERFECT TOUCH & GESTURES",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                LiquidGlassSettingRow(
                    title = "Lumia Bayesian Dynamic Hitboxes",
                    subtitle = "Invisibly expands probable next-letter hit zones (${stats.calibrated_keys_count} keys calibrated)",
                    checked = config.adaptive_hitboxes,
                    onCheckedChange = { onUpdateConfig(config.copy(adaptive_hitboxes = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Glide / Word Flow Swipe Typing",
                    subtitle = "DTW + shape + language-model fusion with glowing glass trail",
                    checked = config.swipe_typing,
                    onCheckedChange = { onUpdateConfig(config.copy(swipe_typing = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Flick-Up Instant Symbols",
                    subtitle = "Quick upward micro-flick inserts secondary symbol without long-press wait",
                    checked = config.flick_gestures,
                    onCheckedChange = { onUpdateConfig(config.copy(flick_gestures = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Inline Calculator & Unit Converter",
                    subtitle = "Type '24*7=' or '100km to mi=' for instant suggestion-bar evaluation",
                    checked = config.inline_calculator,
                    onCheckedChange = { onUpdateConfig(config.copy(inline_calculator = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Inline Emoji Predictions",
                    subtitle = "Surfaces matching emoji while typing keywords like 'fire' or 'thanks'",
                    checked = config.emoji_predictions,
                    onCheckedChange = { onUpdateConfig(config.copy(emoji_predictions = it)) },
                )
            }
        }

        // Multi-Engine Translation (1-Key Offline, Proton Shield, DeepL, Google, Microsoft Bing)
        item {
            LiquidGlassCard {
                Text(
                    text = "MULTI-ENGINE TRANSLATION STUDIO",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Built-in offline Rust engine by default; deeply integrates Proton PII Shield, DeepL Formality, Google Translate, and Microsoft Bing Transliteration.",
                    color = glass.textSecondary,
                    fontSize = 12.5.sp,
                )
                Spacer(Modifier.height(10.dp))
                val providers = listOf(
                    "OneKeyOffline" to "1-Key Offline",
                    "ProtonPrivate" to "Proton Shield",
                    "DeepL" to "DeepL",
                    "GoogleTranslate" to "Google",
                    "MicrosoftBing" to "Bing v3",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    providers.forEach { (id, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = config.translate_provider == id,
                            onClick = { onUpdateConfig(config.copy(translate_provider = id)) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Default", "Formal", "Informal").forEach { f ->
                        LiquidGlassChip(
                            label = "Tone: $f",
                            selected = config.translate_formality == f,
                            onClick = { onUpdateConfig(config.copy(translate_formality = f)) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LiquidGlassSettingRow(
                    title = "Proton Zero-Knowledge PII Scrubber",
                    subtitle = "Masks emails, OTPs, phones & URLs in Rust before translation and restores locally",
                    checked = config.translate_scrub_pii,
                    onCheckedChange = { onUpdateConfig(config.copy(translate_scrub_pii = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Microsoft Bing Script Transliteration",
                    subtitle = "Displays readable phonetic Latin romanization for Hindi, Arabic, Russian & Japanese",
                    checked = config.translate_include_transliteration,
                    onCheckedChange = { onUpdateConfig(config.copy(translate_include_transliteration = it)) },
                )
            }
        }

        // Tactile Micro-Haptics & Timing
        item {
            LiquidGlassCard {
                Text(
                    text = "TACTILE HAPTICS & TIMING",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                LiquidGlassSettingRow(
                    title = "Precision Linear Haptics",
                    subtitle = "Hardware-verified mechanical tick compositions with fallback for Oppo/Realme/Vivo/Samsung",
                    checked = config.haptics_enabled,
                    onCheckedChange = { onUpdateConfig(config.copy(haptics_enabled = it)) },
                )
                LiquidGlassSettingRow(
                    title = "Subtle Key Click Sound",
                    subtitle = "Zero-latency system key tap acoustics (respects phone silent mode)",
                    checked = config.key_sound_enabled,
                    onCheckedChange = { onUpdateConfig(config.copy(key_sound_enabled = it)) },
                )
                if (config.haptics_enabled) {
                    Text(
                        text = "Haptic Crispness: ${(config.haptic_strength * 100).roundToInt()}%",
                        color = glass.textPrimary,
                        fontSize = 13.sp,
                    )
                    Slider(
                        value = config.haptic_strength,
                        onValueChange = { onUpdateConfig(config.copy(haptic_strength = it)) },
                        valueRange = 0.2f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent),
                    )
                }
                Text(
                    text = "Long-Press Delay: ${config.long_press_delay_ms} ms",
                    color = glass.textPrimary,
                    fontSize = 13.sp,
                )
                Slider(
                    value = config.long_press_delay_ms.toFloat(),
                    onValueChange = { onUpdateConfig(config.copy(long_press_delay_ms = it.roundToInt())) },
                    valueRange = 140f..500f,
                    colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent),
                )
            }
        }

        // Text Expanders / Macros
        item {
            LiquidGlassCard {
                Text(
                    text = "TEXT EXPANDERS & MACROS",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snippets.forEach { snip ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.keyFill.copy(alpha = 0.45f))
                                .border(0.75.dp, glass.cardBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${snip.trigger}  →  ${snip.expansion}",
                                    color = glass.textPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = snip.description,
                                    color = glass.textSecondary,
                                    fontSize = 11.5.sp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        OneKeyRepository.removeSnippet(snip.trigger)
                                        snippetRefresh++
                                    }
                                    .padding(6.dp),
                            ) {
                                Text("✕", color = glass.textSecondary, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
