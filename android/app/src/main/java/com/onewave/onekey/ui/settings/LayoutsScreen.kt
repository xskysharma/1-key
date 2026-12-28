package com.onewave.onekey.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.EngineConfigDto
import com.onewave.onekey.ui.components.LiquidGlassCard
import com.onewave.onekey.ui.components.LiquidGlassChip
import com.onewave.onekey.ui.components.LiquidGlassSettingRow
import com.onewave.onekey.ui.theme.LocalLiquidGlass
import kotlin.math.roundToInt

/**
 * Multi-Form-Factor & Handedness Ergonomics Studio:
 * Standard Phone, Book Foldable Split, Flip Cover Micro, Wide Passport Rails,
 * Left/Right Handedness, Lumia Radial Arc, Simultaneous Multilingual, and Precision Dimensions.
 */
@Composable
fun LayoutsScreen(
    config: EngineConfigDto,
    postureName: String,
    activeModeName: String,
    onUpdateConfig: (EngineConfigDto) -> Unit,
) {
    val glass = LocalLiquidGlass.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Layouts & Ergonomics",
                    color = glass.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = "Auto-calibrated for Phone, Foldable, Flip & Wide Passport ($postureName → $activeModeName)",
                    color = glass.textSecondary,
                    fontSize = 13.sp,
                )
            }
        }

        // Handedness (Left / Balanced / Right)
        item {
            LiquidGlassCard {
                Text(
                    text = "HANDEDNESS & MIRRORING",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Mirrors bottom dock (Emoji/Mic), punctuation priority, Passport side rails, and one-handed defaults.",
                    color = glass.textSecondary,
                    fontSize = 12.5.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("LeftHanded" to "Left-Handed", "Balanced" to "Balanced", "RightHanded" to "Right-Handed").forEach { (id, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = config.layout.handedness == id,
                            onClick = {
                                onUpdateConfig(config.copy(layout = config.layout.copy(handedness = id)))
                            },
                        )
                    }
                }
            }
        }

        // Form-Factor Ergonomic Mode Override
        item {
            LiquidGlassCard {
                Text(
                    text = "FORM-FACTOR ERGONOMIC MODE",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(10.dp))
                val modes = listOf(
                    null to "Auto Hardware",
                    "Standard" to "Standard",
                    "Split" to "Foldable Split",
                    "PassportRails" to "Passport Rails",
                    "OneHandedLeft" to "1-Hand Left",
                    "OneHandedRight" to "1-Hand Right",
                    "LumiaArcLeft" to "Lumia Arc L",
                    "LumiaArcRight" to "Lumia Arc R",
                    "Floating" to "Floating Glass",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    modes.forEach { (id, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = config.layout.forced_mode == id,
                            onClick = {
                                onUpdateConfig(config.copy(layout = config.layout.copy(forced_mode = id)))
                            },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                LiquidGlassSettingRow(
                    title = "Foldable Center Utility Spine",
                    subtitle = "Places =A, Vault, Undo & Cursor inside the hinge-safe split gap",
                    checked = config.layout.split_center_spine,
                    onCheckedChange = {
                        onUpdateConfig(config.copy(layout = config.layout.copy(split_center_spine = it)))
                    },
                )
                LiquidGlassSettingRow(
                    title = "Wide Passport Productivity Rails",
                    subtitle = "Keeps QWERTY in thumb sweet spot with flanking ESC/TAB/AI/Voice rails",
                    checked = config.layout.passport_side_rails,
                    onCheckedChange = {
                        onUpdateConfig(config.copy(layout = config.layout.copy(passport_side_rails = it)))
                    },
                )
            }
        }

        // Key-Grid Elements (Samsung + Yandex + iOS + Lumia)
        item {
            LiquidGlassCard {
                Text(
                    text = "PRECISION KEY ELEMENTS",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                LiquidGlassSettingRow(
                    title = "Dedicated Number Row",
                    subtitle = "Always-visible 1–0 row with symbol flick hints (Yandex / Samsung)",
                    checked = config.layout.show_number_row,
                    onCheckedChange = {
                        onUpdateConfig(config.copy(layout = config.layout.copy(show_number_row = it)))
                    },
                )
                LiquidGlassSettingRow(
                    title = "Lumia Virtual TrackPoint Nub",
                    subtitle = "360° joystick cursor nub anchored between G, H, and B",
                    checked = config.layout.show_trackpoint_nub,
                    onCheckedChange = {
                        onUpdateConfig(config.copy(layout = config.layout.copy(show_trackpoint_nub = it)))
                    },
                )
                LiquidGlassSettingRow(
                    title = "iOS Bottom Utility Chin",
                    subtitle = "Ergonomic bottom lift with dedicated Emoji and Offline Mic dock",
                    checked = config.layout.show_bottom_utility_dock,
                    onCheckedChange = {
                        onUpdateConfig(config.copy(layout = config.layout.copy(show_bottom_utility_dock = it)))
                    },
                )
                LiquidGlassSettingRow(
                    title = "Spacebar Cursor Slider Indicator",
                    subtitle = "Yandex-style ‹ › trackpad cue on the spacebar",
                    checked = config.layout.show_spacebar_slider_hint,
                    onCheckedChange = {
                        onUpdateConfig(config.copy(layout = config.layout.copy(show_spacebar_slider_hint = it)))
                    },
                )
            }
        }

        // Simultaneous Multilingual Typing (SwiftKey / Gboard) + Key Layout Variant
        item {
            LiquidGlassCard {
                Text(
                    text = "SIMULTANEOUS LANGUAGES (UP TO 4)",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(8.dp))
                val langs = listOf("English", "Hinglish", "Hindi", "Spanish", "French", "German", "Russian", "Arabic")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    langs.forEach { lang ->
                        val active = config.active_languages.contains(lang)
                        LiquidGlassChip(
                            label = lang,
                            selected = active,
                            onClick = {
                                val next = config.active_languages.toMutableList()
                                if (active && next.size > 1) {
                                    next.remove(lang)
                                } else if (!active && next.size < 4) {
                                    next.add(lang)
                                }
                                onUpdateConfig(
                                    config.copy(
                                        primary_language = next.first(),
                                        active_languages = next,
                                    )
                                )
                            },
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "KEY ARRANGEMENT",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(8.dp))
                val variants = listOf(
                    "Qwerty" to "QWERTY",
                    "Azerty" to "AZERTY",
                    "Qwertz" to "QWERTZ",
                    "Colemak" to "Colemak",
                    "Dvorak" to "Dvorak",
                    "Workman" to "Workman",
                    "Programmer" to "Programmer",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    variants.forEach { (id, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = config.layout_variant == id,
                            onClick = { onUpdateConfig(config.copy(layout_variant = id)) },
                        )
                    }
                }
            }
        }

        // Sub-Millimeter Geometry Sliders
        item {
            LiquidGlassCard {
                Text(
                    text = "DIMENSION PRECISION (PHYSICAL MM AUTO-CALIBRATED)",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Normalized via hardware PPI (xdpi/ydpi) so 6.8\" Oppo/Realme/OnePlus (363dp), Vivo (380dp), and Pixel/Samsung (412dp) stay in the exact 51–56mm (32–37% screen) sweet spot.",
                    color = glass.textSecondary,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Keyboard Height: ${(config.layout.height_scale * 100).roundToInt()}%",
                    color = glass.textPrimary,
                    fontSize = 13.5.sp,
                )
                Slider(
                    value = config.layout.height_scale,
                    onValueChange = {
                        onUpdateConfig(config.copy(layout = config.layout.copy(height_scale = it)))
                    },
                    valueRange = 0.80f..1.25f,
                    colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent),
                )

                Text(
                    text = "Horizontal Key Gap: ${config.layout.key_gap_h_dp.roundToInt()} dp",
                    color = glass.textPrimary,
                    fontSize = 13.5.sp,
                )
                Slider(
                    value = config.layout.key_gap_h_dp,
                    onValueChange = {
                        onUpdateConfig(config.copy(layout = config.layout.copy(key_gap_h_dp = it)))
                    },
                    valueRange = 2.0f..8.0f,
                    colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent),
                )

                Text(
                    text = "Foldable Split Gap: ${(config.layout.split_gap_ratio * 100).roundToInt()}%",
                    color = glass.textPrimary,
                    fontSize = 13.5.sp,
                )
                Slider(
                    value = config.layout.split_gap_ratio,
                    onValueChange = {
                        onUpdateConfig(config.copy(layout = config.layout.copy(split_gap_ratio = it)))
                    },
                    valueRange = 0.14f..0.32f,
                    colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent),
                )
            }
        }
    }
}
