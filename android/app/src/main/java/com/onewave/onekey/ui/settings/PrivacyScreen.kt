package com.onewave.onekey.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.EngineConfigDto
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.bridge.PrivacyStatusDto
import com.onewave.onekey.ui.components.LiquidGlassCard
import com.onewave.onekey.ui.components.LiquidGlassChip
import com.onewave.onekey.ui.components.LiquidGlassSettingRow
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Uncompromising Zero-Tracking Privacy Command Center.
 */
@Composable
fun PrivacyScreen(
    config: EngineConfigDto,
    privacy: PrivacyStatusDto,
    zeroNetVerified: Boolean,
    onUpdateConfig: (EngineConfigDto) -> Unit,
) {
    val glass = LocalLiquidGlass.current
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val personalWords = remember(refreshTick) { OneKeyRepository.listPersonalWords() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Zero-Tracking Privacy",
                    color = glass.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = "Hardware-Verified Offline • Zero Ads • Zero Cloud Telemetry",
                    color = glass.textSecondary,
                    fontSize = 13.sp,
                )
            }
        }

        // Cryptographic & OS Kernel Audit Proof Card
        item {
            LiquidGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons1Key.PrivacyShield,
                        contentDescription = null,
                        tint = glass.privacyGreen,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (zeroNetVerified) "Android Kernel Network Block Active" else "Offline Mode Active",
                            color = glass.privacyGreen,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "INTERNET permission is physically stripped from the APK manifest. Bytes transmitted: ${privacy.bytes_transmitted}.",
                            color = glass.textSecondary,
                            fontSize = 12.5.sp,
                        )
                    }
                }
            }
        }

        // Stealth & Learning Guards
        item {
            LiquidGlassCard {
                Text(
                    text = "PRIVACY GUARDS",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                LiquidGlassSettingRow(
                    title = "Always-On Stealth Incognito",
                    subtitle = "Disables local dictionary learning & clipboard capture globally",
                    icon = Icons1Key.PrivacyShield,
                    checked = privacy.incognito_active,
                    onCheckedChange = { OneKeyRepository.setManualIncognito(it) },
                )
                LiquidGlassSettingRow(
                    title = "Local-Only Personal Dictionary",
                    subtitle = "Remembers custom slang & names locally (auto-paused in passwords & banking apps)",
                    checked = config.learn_personal_words,
                    onCheckedChange = { onUpdateConfig(config.copy(learn_personal_words = it)) },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "OTP & Secret Auto-Shred Timer",
                    color = glass.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30L to "30s", 60L to "60s", 120L to "2 min", 300L to "5 min").forEach { (sec, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = config.otp_auto_shred_sec == sec,
                            onClick = { onUpdateConfig(config.copy(otp_auto_shred_sec = sec)) },
                        )
                    }
                }
            }
        }

        // Auto-Protected Private Apps
        item {
            LiquidGlassCard {
                Text(
                    text = "AUTO-INCOGNITO PRIVATE APPS",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "1-Key automatically engages Stealth Mode inside password managers, private browsers, and any password field.",
                    color = glass.textSecondary,
                    fontSize = 12.5.sp,
                )
                Spacer(Modifier.height(8.dp))
                config.private_app_packages.forEach { pkg ->
                    Text(
                        text = "• $pkg",
                        color = glass.textPrimary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }

        // Encrypted Vault & Nuclear Data Wipe
        item {
            LiquidGlassCard {
                Text(
                    text = "LOCAL DATA & ENCRYPTED VAULT",
                    color = glass.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Learned personal words on device: ${personalWords.size}. Vault encryption: ChaCha20-Poly1305 + Android Keystore StrongBox.",
                    color = glass.textSecondary,
                    fontSize = 12.5.sp,
                )
                if (statusBanner != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = statusBanner!!,
                        color = glass.privacyGreen,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.keyFill)
                            .border(0.8.dp, glass.cardBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                OneKeyRepository.vaultWipe()
                                statusBanner = "Encrypted clipboard vault shredded."
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Shred Vault", color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.grammarAmber.copy(alpha = 0.22f))
                            .border(0.8.dp, glass.grammarAmber.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .clickable {
                                OneKeyRepository.wipePersonalData()
                                refreshTick++
                                statusBanner = "Personal dictionary & hitbox calibration wiped cleanly."
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Wipe Learning", color = glass.grammarAmber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
