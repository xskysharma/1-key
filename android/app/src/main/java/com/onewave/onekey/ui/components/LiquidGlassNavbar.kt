package com.onewave.onekey.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass

enum class SettingsTab(
    val title: String,
    val icon: ImageVector,
    val badgeMonogram: String? = null,
) {
    Studio("Studio", Icons1Key.StudioHome),
    Layouts("Layouts", Icons1Key.Layouts),
    Intelligence("Intelligence", Icons1Key.Intelligence),
    Privacy("Privacy", Icons1Key.PrivacyShield, badgeMonogram = "1K"),
}

/**
 * Peak Apple iOS-26 Floating Liquid Glass Pill Bottom Navigation Bar.
 * Features directional specular glass rim, frosted depth gradient, spring-sliding active glass bubble,
 * and crisp optical monochrome vector icons.
 */
@Composable
fun LiquidGlassFloatingNavbar(
    selectedTab: SettingsTab,
    onSelectTab: (SettingsTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalLiquidGlass.current
    val tabs = SettingsTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    val outerShape = RoundedCornerShape(36.dp)
    val rimGradient = Brush.verticalGradient(
        colors = if (glass.isDark) {
            listOf(
                Color.White.copy(alpha = if (glass.clearGlassEnabled) 0.58f else 0.44f),
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.28f),
            )
        } else {
            listOf(
                Color.White,
                Color(0xFF0F172A).copy(alpha = 0.16f),
                Color(0xFF0F172A).copy(alpha = 0.20f),
            )
        }
    )
    val capsuleFill = Brush.verticalGradient(
        colors = listOf(
            glass.pillNavBg.copy(alpha = (glass.pillNavBg.alpha + 0.10f).coerceAtMost(0.95f)),
            glass.pillNavBg,
            glass.pillNavBg.copy(alpha = (glass.pillNavBg.alpha + 0.06f).coerceAtMost(0.92f)),
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = 24.dp,
                    shape = outerShape,
                    ambientColor = Color.Black.copy(alpha = 0.55f),
                    spotColor = Color.Black.copy(alpha = 0.65f),
                )
                .clip(outerShape)
                .background(capsuleFill)
                .border(width = 1.25.dp, brush = rimGradient, shape = outerShape)
                .padding(5.dp),
        ) {
            val slotWidth = maxWidth / tabs.size
            val bubbleOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.76f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "pillBubbleOffset",
            )

            // Active frosted specular liquid bubble gliding behind the selected tab
            val bubbleShape = RoundedCornerShape(30.dp)
            Box(
                modifier = Modifier
                    .offset(x = bubbleOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(bubbleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                glass.pillNavActiveBubble.copy(alpha = (glass.pillNavActiveBubble.alpha + 0.08f).coerceAtMost(0.9f)),
                                glass.pillNavActiveBubble,
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            if (glass.isDark) {
                                listOf(
                                    Color.White.copy(alpha = 0.48f),
                                    Color.White.copy(alpha = 0.10f),
                                    Color.White.copy(alpha = 0.24f),
                                )
                            } else {
                                listOf(
                                    glass.accent.copy(alpha = 0.42f),
                                    glass.accent.copy(alpha = 0.18f),
                                    glass.accent.copy(alpha = 0.26f),
                                )
                            }
                        ),
                        shape = bubbleShape,
                    )
            )

            // Foreground monochrome crisp tabs
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelectTab(tab) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (tab.badgeMonogram != null && !isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (glass.isDark) glass.textSecondary.copy(alpha = 0.28f) else Color(0xFF0F172A).copy(alpha = 0.12f))
                                    .border(0.85.dp, if (glass.isDark) Color.White.copy(alpha = 0.34f) else Color(0xFF0F172A).copy(alpha = 0.22f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.badgeMonogram,
                                    color = glass.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = if (isSelected) glass.textPrimary else glass.textPrimary.copy(alpha = if (glass.clearGlassEnabled) 0.86f else 0.72f),
                                modifier = Modifier.size(25.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
