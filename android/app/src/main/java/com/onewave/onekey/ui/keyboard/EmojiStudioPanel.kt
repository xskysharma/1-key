package com.onewave.onekey.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.ui.components.LiquidGlassChip
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Gboard-Style Offline Emoji, Kaomoji & Symbol Studio with Instant Mood Search Chips
 * and Recent Picks, powered 100% offline by Rust fuzzy search.
 */
@Composable
fun EmojiStudioPanel(
    height: Dp,
    onPickEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
    onClose: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    val categories = listOf(
        "all" to "All",
        "smileys" to "Smileys",
        "gestures" to "Hands",
        "hearts" to "Hearts",
        "objects" to "Tech",
        "symbols" to "Math",
        "kaomoji" to "Kaomoji",
    )
    val quickTags = listOf("happy", "love", "fire", "laugh", "ok", "sad", "party", "star", "shrug", "check")

    var selectedCat by remember { mutableStateOf("all") }
    var activeQuery by remember { mutableStateOf("") }
    val recentEmojis = remember { mutableStateListOf("😂", "❤️", "🔥", "👍", "🙏", "✨") }

    val items = remember(selectedCat, activeQuery) {
        OneKeyRepository.searchEmoji(activeQuery, if (activeQuery.isNotEmpty()) "" else selectedCat)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        // Gboard-Style Instant Mood Search Bar + Quick Tag Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(glass.keyModifierFill)
                .border(0.75.dp, glass.cardBorder, CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons1Key.SearchKey,
                contentDescription = "Search emojis",
                tint = glass.textSecondary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(7.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                quickTags.forEach { tag ->
                    val hot = activeQuery == tag
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (hot) glass.keyAccentFill else glass.keyFill.copy(alpha = 0.72f))
                            .clickable { activeQuery = if (hot) "" else tag }
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = tag,
                            color = if (hot) glass.keyAccentIcon else glass.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = if (hot) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
            if (activeQuery.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "✕",
                    color = glass.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { activeQuery = "" }
                        .padding(horizontal = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Category strip + quick recent strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            categories.forEach { (id, label) ->
                LiquidGlassChip(
                    label = label,
                    selected = activeQuery.isEmpty() && selectedCat == id,
                    onClick = {
                        activeQuery = ""
                        selectedCat = id
                    },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (selectedCat == "kaomoji" && activeQuery.isEmpty()) 108.dp else 44.dp),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            items(items) { entry ->
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(glass.keyFill.copy(alpha = 0.55f))
                        .border(0.7.dp, glass.cardBorder, RoundedCornerShape(11.dp))
                        .clickable {
                            onPickEmoji(entry.symbol)
                            recentEmojis.remove(entry.symbol)
                            recentEmojis.add(0, entry.symbol)
                            if (recentEmojis.size > 8) recentEmojis.removeAt(recentEmojis.lastIndex)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = entry.symbol,
                        color = glass.textPrimary,
                        fontSize = if (entry.symbol.length > 3) 11.5.sp else 22.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Bottom Gboard Emoji Navigation Row: [ABC Pill] [Quick Recents] [Vector Backspace]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(glass.keySecondaryPillFill)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Text("ABC", color = glass.keySecondaryPillText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                recentEmojis.forEach { sym ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { onPickEmoji(sym) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(sym, fontSize = 18.sp)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(glass.keyModifierFill)
                    .clickable(onClick = onBackspace)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons1Key.Backspace,
                    contentDescription = "Backspace",
                    tint = glass.textPrimary,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}
