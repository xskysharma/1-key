package com.onewave.onekey.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * ChaCha20-Poly1305 Hardware-Keyed Local Encrypted Clipboard Vault inside the keyboard.
 */
@Composable
fun ClipboardVaultPanel(
    height: Dp,
    onPaste: (String) -> Unit,
    onClose: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val clips = remember(refreshTick) { OneKeyRepository.vaultList() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Encrypted Vault",
                    color = glass.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "ChaCha20 • Local Only",
                    color = glass.privacyGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (clips.isNotEmpty()) {
                    Text(
                        text = "Wipe",
                        color = glass.grammarAmber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                OneKeyRepository.vaultWipe()
                                refreshTick++
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = "Done",
                    color = glass.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onClose)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (clips.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Copied text & OTP codes appear here privately and auto-shred when sensitive.",
                    color = glass.textSecondary,
                    fontSize = 13.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(clips, key = { it.id }) { clip ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.cardFill)
                            .border(
                                width = 0.9.dp,
                                color = if (clip.pinned) glass.accent.copy(alpha = 0.6f) else glass.cardBorder,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clickable { onPaste(clip.content) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (clip.pinned) {
                                    Text("PINNED", color = glass.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                if (clip.category == "OtpCode") {
                                    Text("OTP • AUTO-SHRED", color = glass.privacyGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                } else if (clip.category == "Link") {
                                    Text("LINK", color = glass.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = clip.preview,
                                color = glass.textPrimary,
                                fontSize = 13.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (clip.pinned) "★" else "☆",
                            color = if (clip.pinned) glass.accent else glass.textSecondary,
                            fontSize = 17.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    OneKeyRepository.vaultTogglePin(clip.id)
                                    refreshTick++
                                }
                                .padding(6.dp),
                        )
                        Text(
                            text = "✕",
                            color = glass.textSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    OneKeyRepository.vaultDelete(clip.id)
                                    refreshTick++
                                }
                                .padding(6.dp),
                        )
                    }
                }
            }
        }
    }
}
