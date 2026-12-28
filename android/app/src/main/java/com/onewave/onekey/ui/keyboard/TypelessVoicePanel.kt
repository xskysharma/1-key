package com.onewave.onekey.ui.keyboard

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.service.VoiceUiState
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Typeless-inspired 6x Faster Offline Voice Dictation Studio right inside the keyboard pane!
 * Features reactive waveform bars, giant tactile Liquid Glass Mic capsule, live WPM readout,
 * spoken punctuation commands, Send pill, Backspace, and 1-tap return to QWERTY.
 */
@Composable
fun TypelessVoicePanel(
    height: Dp,
    voiceState: VoiceUiState,
    languageCode: String,
    onToggleListen: () -> Unit,
    onBackspace: () -> Unit,
    onSend: () -> Unit,
    onSwitchToKeys: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    val pulseScale by animateFloatAsState(
        targetValue = if (voiceState.isListening) 1.0f + (voiceState.rmsDb * 0.16f) else 1.0f,
        label = "voicePulse",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top status bar: 1-Key Voice + WPM badge + Language pill + Back to QWERTY
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "1-Key Voice",
                    color = glass.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(glass.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (voiceState.estimatedWpm > 0) "${voiceState.estimatedWpm} WPM" else "Offline • $languageCode",
                        color = glass.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(glass.keyModifierFill)
                        .clickable(onClick = onBackspace)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("⌫", color = glass.textPrimary, fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(glass.keyModifierFill)
                        .clickable(onClick = onSwitchToKeys)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("ABC", color = glass.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Live transcript / hint + reactive waveform bars
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = voiceState.partialTranscript.ifBlank { voiceState.statusMessage },
                color = if (voiceState.partialTranscript.isNotBlank()) glass.textPrimary else glass.textSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(26.dp),
            ) {
                val weights = listOf(0.4f, 0.75f, 1.0f, 0.85f, 1.0f, 0.7f, 0.45f)
                weights.forEach { w ->
                    val barH by animateDpAsState(
                        targetValue = if (voiceState.isListening) (8f + 18f * voiceState.rmsDb * w).dp else 6.dp,
                        label = "waveBar",
                    )
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(barH)
                            .clip(CircleShape)
                            .background(if (voiceState.isListening) glass.accent else glass.textSecondary.copy(alpha = 0.4f))
                    )
                }
            }
        }

        // Giant tactile Mic Pill Capsule (matching Typeless screenshot!) + Send button
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .scale(pulseScale)
                    .width(156.dp)
                    .height(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (voiceState.isListening) {
                            Brush.horizontalGradient(listOf(glass.accent, glass.privacyGreen))
                        } else {
                            Brush.verticalGradient(listOf(glass.keyFill, glass.keyModifierFill))
                        }
                    )
                    .border(
                        width = 1.2.dp,
                        color = Color.White.copy(alpha = if (voiceState.isListening) 0.65f else 0.28f),
                        shape = CircleShape,
                    )
                    .clickable(onClick = onToggleListen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons1Key.Microphone,
                    contentDescription = "Toggle offline voice",
                    tint = if (voiceState.isListening) Color.White else glass.textPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(glass.keyFill.copy(alpha = 0.7f))
                    .border(0.8.dp, glass.sheetRimTop.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onSend)
                    .padding(horizontal = 28.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Send",
                    color = glass.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
