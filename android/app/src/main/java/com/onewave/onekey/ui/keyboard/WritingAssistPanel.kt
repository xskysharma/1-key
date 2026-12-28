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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Samsung Galaxy AI + Apple Writing Tools-inspired Offline Writing Studio Deck.
 * Runs 100% locally inside Rust `onekey-grammar` with zero network calls!
 * Displays Grammar Score + Tone Rewrite cards (Proofread, Professional, Casual, Concise, Polite, Email Polish, Summarize)
 * with instant 1-tap `Copy` and `Insert` actions.
 */
@Composable
fun WritingAssistPanel(
    height: Dp,
    initialText: String,
    onInsert: (String) -> Unit,
    onCopy: (String) -> Unit,
    onClose: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    val bundle = remember(initialText) {
        OneKeyRepository.analyzeWritingAssist(initialText)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Writing Assist",
                    color = glass.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(glass.privacyGreen.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "100% Offline • Score ${bundle.grammar_report.quality_score}",
                        color = glass.privacyGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Text(
                text = "Done",
                color = glass.accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        Spacer(Modifier.height(8.dp))

        if (initialText.isBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Type a sentence to proofread, change tone, or polish offline.",
                    color = glass.textSecondary,
                    fontSize = 13.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Highlight individual grammar issues if any were caught
                if (bundle.grammar_report.issues.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(glass.grammarAmber.copy(alpha = 0.12f))
                                .border(1.dp, glass.grammarAmber.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = "Grammar & Clarity (${bundle.grammar_report.issues.size} caught)",
                                color = glass.grammarAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            bundle.grammar_report.issues.take(3).forEach { iss ->
                                Text(
                                    text = "• \"${iss.original}\" → \"${iss.replacement}\" — ${iss.message}",
                                    color = glass.textPrimary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                        }
                    }
                }

                // Samsung/iOS Gradient-Rimmed Liquid Glass Tone Cards
                items(bundle.rewrite_cards) { card ->
                    val cardBorder = Brush.horizontalGradient(
                        listOf(glass.accent.copy(alpha = 0.72f), glass.privacyGreen.copy(alpha = 0.65f))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(glass.cardFill)
                            .border(1.1.dp, cardBorder, RoundedCornerShape(20.dp))
                            .padding(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = card.label,
                                color = glass.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = card.engine_source,
                                color = glass.textSecondary.copy(alpha = 0.7f),
                                fontSize = 10.sp,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = card.output,
                            color = glass.textPrimary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Text(
                                text = "Copy",
                                color = glass.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onCopy(card.output) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(glass.accent)
                                    .clickable { onInsert(card.output) }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Insert",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
