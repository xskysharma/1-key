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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Samsung + Gboard Precision Text Editing Deck:
 * 4-way D-pad, Home/End, Select All, Cut, Copy, Paste, and Local Multi-Step Undo/Redo!
 */
@Composable
fun TextEditDeckPanel(
    height: Dp,
    onAction: (String) -> Unit,
    onClose: () -> Unit,
) {
    val glass = LocalLiquidGlass.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Precision Text Deck",
                color = glass.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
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

        // Row 1: Undo / Up / Redo / Select All
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeckKey("↶ Undo", Modifier.weight(1f)) { onAction("UNDO") }
            DeckKey("↑", Modifier.weight(1f), accent = true) { onAction("UP") }
            DeckKey("↷ Redo", Modifier.weight(1f)) { onAction("REDO") }
            DeckKey("Select All", Modifier.weight(1f)) { onAction("SELECT_ALL") }
        }

        // Row 2: Left / Down / Right / Cut
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeckKey("←", Modifier.weight(1f), accent = true) { onAction("LEFT") }
            DeckKey("↓", Modifier.weight(1f), accent = true) { onAction("DOWN") }
            DeckKey("→", Modifier.weight(1f), accent = true) { onAction("RIGHT") }
            DeckKey("Cut", Modifier.weight(1f)) { onAction("CUT") }
        }

        // Row 3: Home / End / Copy / Paste
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeckKey("⇤ Home", Modifier.weight(1f)) { onAction("HOME") }
            DeckKey("End ⇥", Modifier.weight(1f)) { onAction("END") }
            DeckKey("Copy", Modifier.weight(1f)) { onAction("COPY") }
            DeckKey("Paste", Modifier.weight(1f), accent = true) { onAction("PASTE") }
        }

        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun DeckKey(
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (accent) glass.accentSoft else glass.keyFill)
            .border(0.9.dp, if (accent) glass.accent.copy(alpha = 0.55f) else glass.cardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = glass.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
