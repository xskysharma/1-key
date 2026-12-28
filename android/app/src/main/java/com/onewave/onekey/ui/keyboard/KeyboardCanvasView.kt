package com.onewave.onekey.ui.keyboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.ComputedKeyboardDto
import com.onewave.onekey.bridge.KeyGeometryDto
import com.onewave.onekey.bridge.SwipePointDto
import com.onewave.onekey.ui.theme.Icons1Key
import com.onewave.onekey.ui.theme.LocalLiquidGlass
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Ultra-low-latency Liquid Glass Keyboard Renderer & Gesture Engine.
 *
 * Supports:
 * - Multi-form-factor dp-exact geometry computed by Rust `onekey-layout`
 * - Word Flow / Gboard continuous Glide Swipe with glowing Liquid Glass ribbon trail
 * - Yandex / BlackBerry Flick-Up instant secondary symbol entry
 * - iOS / Gboard / Yandex Spacebar 2D Trackpad cursor scrubbing
 * - Microsoft Lumia Virtual TrackPoint 360° Joystick Cursor Nub
 * - SwiftKey Backspace Swipe-Left word deletion
 * - Long-press alternate accent/symbol glass popup strip
 * - Tactile iOS-style floating key magnification pop-up
 */
@Composable
fun KeyboardCanvasView(
    layout: ComputedKeyboardDto,
    swipeEnabled: Boolean,
    flickEnabled: Boolean,
    onTap: (Float, Float) -> Unit,
    onFlickUp: (Float, Float) -> Unit,
    onSwipe: (List<SwipePointDto>) -> Unit,
    onBackspaceSwipeWords: (Int) -> Unit,
    onCursorMove: (Int, Int) -> Unit,
    onCommitAlternate: (String) -> Unit,
) {
    val glass = LocalLiquidGlass.current
    val density = LocalDensity.current

    var pressedKey by remember { mutableStateOf<KeyGeometryDto?>(null) }
    var activeAlternatesKey by remember { mutableStateOf<KeyGeometryDto?>(null) }
    var trackpointOffset by remember { mutableStateOf(Offset.Zero) }
    val glideTrailPx = remember { mutableStateListOf<Offset>() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(layout.total_height_dp.coerceAtLeast(180f).dp)
            .pointerInput(layout, swipeEnabled, flickEnabled) {
                val pxPerDp = density.density
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downXdp = down.position.x / pxPerDp
                    val downYdp = down.position.y / pxPerDp
                    val downTimeMs = System.currentTimeMillis()

                    // Dismiss open alternate popup on outside tap
                    if (activeAlternatesKey != null) {
                        activeAlternatesKey = null
                    }

                    // 1. Check Lumia Virtual TrackPoint Cursor Nub hit first!
                    val tp = layout.trackpoint
                    val hitTrackPoint = tp.enabled &&
                        hypot((downXdp - tp.center.x).toDouble(), (downYdp - tp.center.y).toDouble()) <= (tp.radius_dp + 6f)

                    if (hitTrackPoint) {
                        var accumX = 0f
                        var accumY = 0f
                        var prevPos = down.position
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = (change.position.x - prevPos.x) / pxPerDp
                            val dy = (change.position.y - prevPos.y) / pxPerDp
                            prevPos = change.position
                            accumX += dx
                            accumY += dy
                            trackpointOffset = Offset(
                                (change.position.x - tp.center.x * pxPerDp).coerceIn(-18f * pxPerDp, 18f * pxPerDp),
                                (change.position.y - tp.center.y * pxPerDp).coerceIn(-18f * pxPerDp, 18f * pxPerDp),
                            )
                            val stepX = (accumX / 9f).toInt()
                            val stepY = (accumY / 14f).toInt()
                            if (stepX != 0 || stepY != 0) {
                                onCursorMove(stepX, stepY)
                                accumX -= stepX * 9f
                                accumY -= stepY * 14f
                            }
                            change.consume()
                        }
                        trackpointOffset = Offset.Zero
                        return@awaitEachGesture
                    }

                    val initialKey = findKeyAt(layout.keys, downXdp, downYdp)
                    pressedKey = initialKey

                    val traceDp = mutableListOf(SwipePointDto(downXdp, downYdp, downTimeMs))
                    glideTrailPx.clear()
                    if (initialKey?.role == "Letter" && swipeEnabled) {
                        glideTrailPx.add(down.position)
                    }

                    var totalMoveDp = 0f
                    var spaceCursorAccumX = 0f
                    var spaceCursorAccumY = 0f
                    var lastPos = down.position
                    var isSpaceTrackpad = false
                    var isBackspaceSwipe = false
                    var isSwipeActive = false
                    var longPressTriggered = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val now = System.currentTimeMillis()
                        val dxDp = (change.position.x - lastPos.x) / pxPerDp
                        val dyDp = (change.position.y - lastPos.y) / pxPerDp
                        val stepDp = hypot(dxDp.toDouble(), dyDp.toDouble()).toFloat()
                        totalMoveDp += stepDp
                        lastPos = change.position

                        if (!change.pressed) {
                            val totalDxDp = (change.position.x - down.position.x) / pxPerDp
                            val totalDyDp = (change.position.y - down.position.y) / pxPerDp

                            when {
                                longPressTriggered -> {
                                    // Alternates popup already surfaced
                                }
                                isSpaceTrackpad -> {
                                    // Cursor already moved live during drag
                                }
                                isBackspaceSwipe -> {
                                    val words = (abs(totalDxDp) / 34f).roundToInt().coerceIn(1, 8)
                                    onBackspaceSwipeWords(words)
                                }
                                isSwipeActive && swipeEnabled && traceDp.size >= 4 -> {
                                    onSwipe(traceDp)
                                }
                                flickEnabled && initialKey?.flick_up != null &&
                                    totalDyDp < -18f && abs(totalDyDp) > abs(totalDxDp) * 1.4f -> {
                                    onFlickUp(downXdp, downYdp)
                                }
                                else -> {
                                    onTap(downXdp, downYdp)
                                }
                            }
                            pressedKey = null
                            glideTrailPx.clear()
                            break
                        }

                        // Spacebar 2D Cursor Scrubbing (iOS + Gboard + Yandex!)
                        if (initialKey?.role == "Space" && totalMoveDp > 10f) {
                            isSpaceTrackpad = true
                            spaceCursorAccumX += dxDp
                            spaceCursorAccumY += dyDp
                            val moveX = (spaceCursorAccumX / 11f).toInt()
                            val moveY = (spaceCursorAccumY / 24f).toInt()
                            if (moveX != 0 || moveY != 0) {
                                onCursorMove(moveX, moveY)
                                spaceCursorAccumX -= moveX * 11f
                                spaceCursorAccumY -= moveY * 24f
                            }
                            change.consume()
                            continue
                        }

                        // SwiftKey Backspace Swipe-Left Word Delete
                        if (initialKey?.role == "Backspace" && (change.position.x - down.position.x) / pxPerDp < -24f) {
                            isBackspaceSwipe = true
                            change.consume()
                            continue
                        }

                        // Long-press popup alternates when finger holds still on a key with alternates
                        if (!isSwipeActive && totalMoveDp < 10f && (now - downTimeMs) >= 280L &&
                            !initialKey?.alternates.isNullOrEmpty()
                        ) {
                            activeAlternatesKey = initialKey
                            longPressTriggered = true
                            pressedKey = null
                            break
                        }

                        // Word Flow / Gboard Glide Swipe tracking on Letter keys
                        if (initialKey?.role == "Letter" && swipeEnabled && totalMoveDp > 22f) {
                            val totalDx = abs((change.position.x - down.position.x) / pxPerDp)
                            val totalDy = (change.position.y - down.position.y) / pxPerDp
                            // Don't hijack crisp vertical flick-up as a swipe
                            if (!(totalDy < -18f && abs(totalDy) > totalDx * 1.6f && totalMoveDp < 44f)) {
                                isSwipeActive = true
                                pressedKey = null
                                traceDp.add(
                                    SwipePointDto(
                                        x = change.position.x / pxPerDp,
                                        y = change.position.y / pxPerDp,
                                        t_ms = now,
                                    )
                                )
                                glideTrailPx.add(change.position)
                                if (glideTrailPx.size > 48) {
                                    glideTrailPx.removeAt(0)
                                }
                            }
                        }
                    }
                }
            },
    ) {
        // 1. Render all Rust-computed keys with Apple Liquid Glass specular caps
        layout.keys.forEach { key ->
            val isPressed = pressedKey?.id == key.id
            LiquidGlassKeyCap(
                key = key,
                isPressed = isPressed,
                isUpperLayer = layout.layer == "AlphaUpper" || layout.layer == "AlphaCapsLock",
                showSpacebarSlider = layout.show_spacebar_slider,
                calibratedFontSp = layout.key_font_sp,
            )
        }

        // 2. Render Microsoft Lumia Virtual TrackPoint Cursor Nub between G / H / B
        if (layout.trackpoint.enabled) {
            val tp = layout.trackpoint
            val sizeDp = (tp.radius_dp * 2f).dp
            Box(
                modifier = Modifier
                    .offset(
                        x = (tp.center.x - tp.radius_dp).dp + with(density) { trackpointOffset.x.toDp() },
                        y = (tp.center.y - tp.radius_dp).dp + with(density) { trackpointOffset.y.toDp() },
                    )
                    .size(sizeDp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                glass.accent.copy(alpha = 0.92f),
                                glass.accent.copy(alpha = 0.45f),
                            )
                        )
                    )
                    .border(1.2.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.9f))
                )
            }
        }

        // 3. Render 120Hz Tapered Liquid Glass Glide / Swipe Trail
        if (glideTrailPx.size >= 2) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val path = Path().apply {
                    moveTo(glideTrailPx.first().x, glideTrailPx.first().y)
                    for (i in 1 until glideTrailPx.size) {
                        lineTo(glideTrailPx[i].x, glideTrailPx[i].y)
                    }
                }
                // Soft outer glass glow
                drawPath(
                    path = path,
                    color = glass.swipeTrail.copy(alpha = 0.28f),
                    style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                // Crisp luminous ribbon core
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        listOf(
                            glass.swipeTrail.copy(alpha = 0.35f),
                            glass.swipeTrail,
                            Color.White.copy(alpha = 0.92f),
                        )
                    ),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }

        // 4. iOS-Style Floating Key Magnification Pop-up on Letter Tap
        pressedKey?.takeIf { it.role == "Letter" || it.role == "Number" || it.role == "Symbol" }?.let { pk ->
            val popW = (pk.rect.width + 14f).coerceAtLeast(46f)
            val popH = 58f
            val popX = (pk.rect.x + (pk.rect.width - popW) * 0.5f).coerceIn(4f, layout.total_width_dp - popW - 4f)
            val popY = (pk.rect.y - popH - 6f).coerceAtLeast(0f)

            Box(
                modifier = Modifier
                    .offset(x = popX.dp, y = popY.dp)
                    .width(popW.dp)
                    .height(popH.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.keyPressedFill.copy(alpha = 0.94f))
                    .border(1.2.dp, Color.White.copy(alpha = 0.52f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = pk.label,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // 5. Long-Press Alternate Accent / Symbol Liquid Glass Ribbon
        activeAlternatesKey?.let { ak ->
            val alts = ak.alternates.take(8)
            val stripY = (ak.rect.y - 54f).coerceAtLeast(4f)
            Row(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (ak.rect.x.coerceIn(8f, (layout.total_width_dp - 240f).coerceAtLeast(8f)) * density.density).roundToInt(),
                            y = (stripY * density.density).roundToInt(),
                        )
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .background(glass.cardFill.copy(alpha = 0.95f))
                    .border(1.dp, glass.sheetRimTop, RoundedCornerShape(18.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                alts.forEach { alt ->
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(glass.keyFill.copy(alpha = 0.6f))
                            .clickable {
                                onCommitAlternate(alt)
                                activeAlternatesKey = null
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = alt,
                            color = glass.keyText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassKeyCap(
    key: KeyGeometryDto,
    isPressed: Boolean,
    isUpperLayer: Boolean,
    showSpacebarSlider: Boolean,
    calibratedFontSp: Float,
) {
    val glass = LocalLiquidGlass.current
    val isDockIcon = key.id.startsWith("dock_")
    val isAccentEnter = key.role == "Enter"
    val isModifier = key.role in listOf("Shift", "Backspace", "LayerSwitch", "SpineTool", "RailMacro", "OneHandedControl")

    val corner = when {
        isDockIcon -> 18.dp
        key.role == "Space" -> 12.dp
        isAccentEnter -> 12.dp
        else -> 10.dp
    }
    val shape = RoundedCornerShape(corner)

    val bgColor = when {
        isDockIcon -> if (isPressed) glass.accentSoft else Color.Transparent
        isPressed -> glass.keyPressedFill
        isAccentEnter -> glass.keyAccentFill
        isModifier -> glass.keyModifierFill
        else -> glass.keyFill
    }

    val textColor = when {
        isAccentEnter -> if (glass.focusModeEnabled) Color(0xFF0A0C10) else Color.White
        else -> glass.keyText
    }

    Box(
        modifier = Modifier
            .offset(x = key.rect.x.dp, y = key.rect.y.dp)
            .width(key.rect.width.dp)
            .height(key.rect.height.dp)
            .rotate(key.rotation_deg)
            .clip(shape)
            .background(bgColor)
            .then(
                if (!isDockIcon) {
                    Modifier.border(
                        width = 0.85.dp,
                        brush = Brush.verticalGradient(listOf(glass.keyBorderTop, glass.keyBorderBottom)),
                        shape = shape,
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Secondary flick-up symbol/number hint in top-right corner (SwiftKey / Samsung / Yandex precision!)
        if (!key.secondary_label.isNullOrEmpty() && !isDockIcon) {
            Text(
                text = key.secondary_label,
                color = glass.keyHintText.copy(alpha = 0.78f),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 4.dp),
            )
        }

        when {
            key.role == "Voice" -> Icon(
                imageVector = Icons1Key.Microphone,
                contentDescription = "Offline Voice",
                tint = glass.keyText.copy(alpha = 0.88f),
                modifier = Modifier.size(21.dp),
            )

            key.role == "Emoji" -> Icon(
                imageVector = Icons1Key.Emoji,
                contentDescription = "Emoji",
                tint = glass.keyText.copy(alpha = 0.88f),
                modifier = Modifier.size(21.dp),
            )

            key.role == "Space" -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showSpacebarSlider) {
                    Text(
                        text = "‹",
                        color = glass.keyHintText.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                    )
                }
                Text(
                    text = key.label,
                    color = glass.keyHintText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp,
                )
                if (showSpacebarSlider) {
                    Text(
                        text = "›",
                        color = glass.keyHintText.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                    )
                }
            }

            else -> {
                val baseSp = calibratedFontSp.coerceIn(16f, 22.5f)
                val fontSize = when {
                    key.role == "Letter" -> if (isUpperLayer) (baseSp - 0.6f).sp else baseSp.sp
                    key.role == "Number" -> (baseSp * 0.80f).sp
                    key.role == "RailMacro" || key.role == "SpineTool" -> 11.5.sp
                    key.label.length > 2 -> 12.5.sp
                    else -> (baseSp * 0.88f).sp
                }
                Text(
                    text = key.label,
                    color = textColor,
                    fontSize = fontSize,
                    fontWeight = if (key.role == "Letter") FontWeight.Normal else FontWeight.Medium,
                )
            }
        }
    }
}

private fun findKeyAt(keys: List<KeyGeometryDto>, xDp: Float, yDp: Float): KeyGeometryDto? {
    return keys.firstOrNull { k ->
        xDp >= k.rect.x && xDp <= k.rect.x + k.rect.width &&
            yDp >= k.rect.y && yDp <= k.rect.y + k.rect.height
    }
}
