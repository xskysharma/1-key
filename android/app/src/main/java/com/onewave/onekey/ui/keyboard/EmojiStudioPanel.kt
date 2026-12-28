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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Offline Emoji, Kaomoji & Math/Currency Symbol Studio powered by Rust fuzzy search.
 */
@Composable
fun EmojiStudioPanel(
    height: Dp,
    onPickEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
    onClose: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    val categories = listOf("all" to "All", "smileys" to "Smileys", "gestures" to "Hands", "hearts" to "Hearts", "objects" to "Tech", "symbols" to "Math", "kaomoji" to "Kaomoji")
    var selectedCat by remember { mutableStateOf("all") }

    val items = remember(selectedCat) {
        OneKeyRepository.searchEmoji("", selectedCat)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            categories.forEach { (id, label) ->
                LiquidGlassChip(
                    label = label,
                    selected = selectedCat == id,
                    onClick = { selectedCat = id },
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (selectedCat == "kaomoji") 108.dp else 46.dp),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(items) { entry ->
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(glass.keyFill.copy(alpha = 0.55f))
                        .border(0.7.dp, glass.cardBorder, RoundedCornerShape(12.dp))
                        .clickable { onPickEmoji(entry.symbol) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = entry.symbol,
                        color = glass.textPrimary,
                        fontSize = if (selectedCat == "kaomoji") 12.sp else 23.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(glass.keyModifierFill)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text("ABC", color = glass.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(glass.keyModifierFill)
                    .clickable(onClick = onBackspace)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text("⌫", color = glass.textPrimary, fontSize = 16.sp)
            }
        }
    }
}
