package com.onewave.onekey.ui.keyboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerId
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
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 1-Key v1.1 Redesigned Liquid Glass Keyboard Renderer & Multi-Touch Engine.
 *
 * Clean-room fixes for every major mobile keyboard flaw:
 * - True Two-Thumb Rollover Multi-Touch (overlapping rapid thumb taps never get dropped!)
 * - Slide-to-select Long-Press Accent / Symbol Strip (zero second tap needed)
 * - Accelerated Hold-to-Delete Backspace + Live Swipe-Left Word Delete Preview Badge
 * - iOS-style Glass Trackpad Dimming Mode during Spacebar & Lumia TrackPoint scrubbing
 * - Real 3D Liquid Glass Keycaps (bottom drop-lip + directional specular inner bevel)
 * - SF-Symbols-grade Vector Icons for ALL modifiers & dynamic Enter actions (never ugly OEM emojis!)
 * - High-contrast Active Shift & Caps Lock indicator state
 * - Luminous tapered 120Hz Glide Swipe ribbon trail
 */
@Composable
fun KeyboardCanvasView(
    layout: ComputedKeyboardDto,
    swipeEnabled: Boolean,
    flickEnabled: Boolean,
    longPressDelayMs: Int = 260,
    gboardPillStyle: Boolean = true,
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
    var altHighlight by remember { mutableIntStateOf(0) }
    var trackpointOffset by remember { mutableStateOf(Offset.Zero) }
    var isTrackpadActive by remember { mutableStateOf(false) }
    var backspaceDeleteCount by remember { mutableIntStateOf(0) }
    val glideTrailPx = remember { mutableStateListOf<Offset>() }

    // Smooth iOS 18/26 Trackpad fade when scrubbing cursor via Spacebar or Lumia TrackPoint
    val keyOpacity by animateFloatAsState(
        targetValue = if (isTrackpadActive) 0.14f else 1.0f,
        animationSpec = tween(durationMillis = 120),
        label = "trackpadDim",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(layout.total_height_dp.coerceAtLeast(180f).dp)
            .pointerInput(layout, swipeEnabled, flickEnabled, longPressDelayMs) {
                val pxPerDp = density.density
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    var activeId: PointerId = firstDown.id
                    var downPos = firstDown.position
                    var downXdp = downPos.x / pxPerDp
                    var downYdp = downPos.y / pxPerDp
                    var downTimeMs = System.currentTimeMillis()

                    if (activeAlternatesKey != null) {
                        activeAlternatesKey = null
                    }

                    // 1. Check Microsoft Lumia Virtual TrackPoint Cursor Nub (compact dot, generous 17dp hit ring!)
                    val tp = layout.trackpoint
                    val hitTrackPoint = tp.enabled &&
                        hypot((downXdp - tp.center.x).toDouble(), (downYdp - tp.center.y).toDouble()) <= (tp.radius_dp + 8.5f)

                    if (hitTrackPoint) {
                        isTrackpadActive = true
                        var accumX = 0f
                        var accumY = 0f
                        var prevPos = downPos
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == activeId } ?: break
                            if (!change.pressed) break
                            val dx = (change.position.x - prevPos.x) / pxPerDp
                            val dy = (change.position.y - prevPos.y) / pxPerDp
                            prevPos = change.position
                            accumX += dx
                            accumY += dy
                            trackpointOffset = Offset(
                                (change.position.x - tp.center.x * pxPerDp).coerceIn(-16f * pxPerDp, 16f * pxPerDp),
                                (change.position.y - tp.center.y * pxPerDp).coerceIn(-16f * pxPerDp, 16f * pxPerDp),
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
                        isTrackpadActive = false
                        return@awaitEachGesture
                    }

                    var initialKey = findKeyAt(layout.keys, downXdp, downYdp)
                    pressedKey = initialKey

                    val traceDp = mutableListOf(SwipePointDto(downXdp, downYdp, downTimeMs))
                    glideTrailPx.clear()
                    if (initialKey?.role == "Letter" && swipeEnabled) {
                        glideTrailPx.add(downPos)
                    }

                    var totalMoveDp = 0f
                    var spaceCursorAccumX = 0f
                    var spaceCursorAccumY = 0f
                    var lastPos = downPos
                    var isSpaceTrackpad = false
                    var isBackspaceSwipe = false
                    var isSwipeActive = false
                    var longPressTriggered = false
                    var repeatFired = false
                    var nextRepeatAt = downTimeMs + 360L
                    var repeatStartedAt = 0L
                    val lpDelay = longPressDelayMs.coerceIn(140, 600).toLong()

                    fun tick(now: Long) {
                        val isBackspaceKey = initialKey?.role == "Backspace"
                        val altsAvailable = !initialKey?.alternates.isNullOrEmpty()
                        if (isBackspaceKey && !isBackspaceSwipe && now >= nextRepeatAt) {
                            if (repeatStartedAt == 0L) repeatStartedAt = now
                            if (now - repeatStartedAt > 1400L) {
                                onBackspaceSwipeWords(1)
                                nextRepeatAt = now + 135L
                            } else {
                                onTap(downXdp, downYdp)
                                nextRepeatAt = now + 52L
                            }
                            repeatFired = true
                        } else if (!longPressTriggered && altsAvailable && !isSwipeActive &&
                            totalMoveDp < 10f && now - downTimeMs >= lpDelay
                        ) {
                            activeAlternatesKey = initialKey
                            altHighlight = 0
                            longPressTriggered = true
                            pressedKey = null
                        }
                    }

                    while (true) {
                        val event = withTimeoutOrNull(16L) { awaitPointerEvent() }
                        val now = System.currentTimeMillis()
                        if (event == null) {
                            tick(now)
                            continue
                        }

                        // TRUE TWO-THUMB ROLLOVER: If a second thumb touches down while thumb 1 is doing
                        // a simple tap (not swiping, scrubbing trackpad, or holding alternates),
                        // immediately commit thumb 1 and transfer tracking cleanly to thumb 2!
                        val secondDown = event.changes.firstOrNull {
                            it.id != activeId && it.pressed && !it.previousPressed
                        }
                        if (secondDown != null && !isSpaceTrackpad && !isBackspaceSwipe &&
                            !isSwipeActive && !longPressTriggered && !repeatFired
                        ) {
                            val totalDy = (lastPos.y - downPos.y) / pxPerDp
                            val totalDx = (lastPos.x - downPos.x) / pxPerDp
                            if (flickEnabled && initialKey?.flick_up != null &&
                                totalDy < -18f && abs(totalDy) > abs(totalDx) * 1.4f
                            ) {
                                onFlickUp(downXdp, downYdp)
                            } else {
                                onTap(downXdp, downYdp)
                            }
                            activeId = secondDown.id
                            downPos = secondDown.position
                            lastPos = secondDown.position
                            downXdp = downPos.x / pxPerDp
                            downYdp = downPos.y / pxPerDp
                            downTimeMs = now
                            initialKey = findKeyAt(layout.keys, downXdp, downYdp)
                            pressedKey = initialKey
                            totalMoveDp = 0f
                            repeatStartedAt = 0L
                            nextRepeatAt = now + 360L
                            traceDp.clear()
                            traceDp.add(SwipePointDto(downXdp, downYdp, now))
                            glideTrailPx.clear()
                            if (initialKey?.role == "Letter" && swipeEnabled) {
                                glideTrailPx.add(downPos)
                            }
                            secondDown.consume()
                            continue
                        }

                        val change = event.changes.firstOrNull { it.id == activeId } ?: break
                        val dxDp = (change.position.x - lastPos.x) / pxPerDp
                        val dyDp = (change.position.y - lastPos.y) / pxPerDp
                        val stepDp = hypot(dxDp.toDouble(), dyDp.toDouble()).toFloat()
                        totalMoveDp += stepDp
                        lastPos = change.position

                        if (!change.pressed) {
                            val totalDxDp = (change.position.x - downPos.x) / pxPerDp
                            val totalDyDp = (change.position.y - downPos.y) / pxPerDp

                            when {
                                longPressTriggered -> {
                                    val ak = activeAlternatesKey
                                    if (ak != null && altHighlight in ak.alternates.indices) {
                                        onCommitAlternate(ak.alternates[altHighlight])
                                    }
                                    activeAlternatesKey = null
                                }
                                repeatFired -> Unit
                                isSpaceTrackpad -> Unit
                                isBackspaceSwipe -> {
                                    val words = backspaceDeleteCount.coerceAtLeast(1)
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
                            isTrackpadActive = false
                            backspaceDeleteCount = 0
                            glideTrailPx.clear()
                            break
                        }

                        // Slide across long-press alternate strip to pick effortlessly on release
                        if (longPressTriggered) {
                            activeAlternatesKey?.let { ak ->
                                altHighlight = altIndexFor(
                                    ak,
                                    change.position.x / pxPerDp,
                                    layout.total_width_dp,
                                )
                            }
                            change.consume()
                            continue
                        }

                        tick(now)

                        // Spacebar 2D Trackpad Scrubbing (iOS 18/26 + Gboard + Yandex!)
                        if (initialKey?.role == "Space" && totalMoveDp > 9f) {
                            isSpaceTrackpad = true
                            isTrackpadActive = true
                            pressedKey = null
                            spaceCursorAccumX += dxDp
                            spaceCursorAccumY += dyDp
                            val moveX = (spaceCursorAccumX / 10.5f).toInt()
                            val moveY = (spaceCursorAccumY / 22f).toInt()
                            if (moveX != 0 || moveY != 0) {
                                onCursorMove(moveX, moveY)
                                spaceCursorAccumX -= moveX * 10.5f
                                spaceCursorAccumY -= moveY * 22f
                            }
                            change.consume()
                            continue
                        }

                        // SwiftKey Backspace Swipe-Left Word Delete with live counter badge
                        if (initialKey?.role == "Backspace") {
                            val dragLeftDp = (downPos.x - change.position.x) / pxPerDp
                            if (dragLeftDp > 22f) {
                                isBackspaceSwipe = true
                                backspaceDeleteCount = (dragLeftDp / 34f).roundToInt().coerceIn(1, 8)
                                change.consume()
                                continue
                            } else if (isBackspaceSwipe) {
                                backspaceDeleteCount = 0
                                isBackspaceSwipe = false
                            }
                        }

                        // Word Flow / Gboard Glide Swipe tracking on Letter keys
                        if (initialKey?.role == "Letter" && swipeEnabled && totalMoveDp > 21f) {
                            val totalDx = abs((change.position.x - downPos.x) / pxPerDp)
                            val totalDy = (change.position.y - downPos.y) / pxPerDp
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
        // 1. All Rust-computed Gboard + Liquid Glass keys (dim smoothly during Spacebar/TrackPoint Trackpad mode!)
        Box(modifier = Modifier.fillMaxSize().alpha(keyOpacity)) {
            layout.keys.forEach { key ->
                val isPressed = pressedKey?.id == key.id
                LiquidGlassKeyCap(
                    key = key,
                    isPressed = isPressed,
                    layer = layout.layer,
                    showSpacebarSlider = layout.show_spacebar_slider,
                    calibratedFontSp = layout.key_font_sp,
                    gboardPillStyle = gboardPillStyle,
                )
            }
        }

        // 2. Centered frosted Trackpad Mode HUD when dragging on Spacebar or TrackPoint nub
        if (isTrackpadActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(glass.cardFill.copy(alpha = 0.88f))
                    .border(1.dp, glass.sheetRimTop, CircleShape)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons1Key.CursorDeck,
                        contentDescription = null,
                        tint = glass.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Cursor Trackpad",
                        color = glass.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // 3. Refined Microsoft Lumia Virtual TrackPoint Cursor Nub (compact ghost ring — illuminates on touch!)
        if (layout.trackpoint.enabled) {
            val tp = layout.trackpoint
            val sizeDp = (tp.radius_dp * 2f).dp
            val isDraggingTp = trackpointOffset != Offset.Zero || isTrackpadActive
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
                                glass.accent.copy(alpha = if (isDraggingTp) 0.96f else 0.42f),
                                glass.accent.copy(alpha = if (isDraggingTp) 0.45f else 0.14f),
                            )
                        )
                    )
                    .border(
                        width = if (isDraggingTp) 1.5.dp else 1.0.dp,
                        color = Color.White.copy(alpha = if (isDraggingTp) 0.85f else 0.42f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isDraggingTp) 6.dp else 4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (isDraggingTp) 0.95f else 0.65f))
                )
            }
        }

        // 4. 120Hz True Variable-Width Tapered Gboard Glide Swipe Ribbon
        if (glideTrailPx.size >= 2) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = glideTrailPx.size
                val denom = (count - 1).coerceAtLeast(1).toFloat()
                for (i in 1 until count) {
                    val t = i / denom
                    val p0 = glideTrailPx[i - 1]
                    val p1 = glideTrailPx[i]
                    // Soft luminous outer bloom
                    drawLine(
                        color = glass.swipeTrail.copy(alpha = 0.05f + t * 0.24f),
                        start = p0,
                        end = p1,
                        strokeWidth = (4.5f + t * 14.5f).dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    // Silky tapered Gboard ribbon core (slender tail -> lush fingertip head!)
                    drawLine(
                        color = glass.swipeTrail.copy(alpha = 0.22f + t * 0.74f),
                        start = p0,
                        end = p1,
                        strokeWidth = (2.2f + t * 8.4f).dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                // Crisp fingertip highlight cap
                drawCircle(
                    color = glass.swipeTrail.copy(alpha = 0.96f),
                    radius = 5.4.dp.toPx(),
                    center = glideTrailPx.last(),
                )
            }
        }

        // 5. SwiftKey Live Backspace Swipe-Left Word Delete Preview Pill
        if (backspaceDeleteCount > 0) {
            val label = if (backspaceDeleteCount == 1) "−1 word" else "−$backspaceDeleteCount words"
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 12.dp)
                    .clip(CircleShape)
                    .background(glass.grammarAmber.copy(alpha = 0.92f))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = label,
                    color = Color(0xFF1A1200),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 6. iOS-Style Floating Key Magnification Balloon on Letter / Number / Symbol Tap
        pressedKey?.takeIf { it.role == "Letter" || it.role == "Number" || it.role == "Symbol" }?.let { pk ->
            val popW = (pk.rect.width + 14f).coerceAtLeast(46f)
            val popH = 56f
            val popX = (pk.rect.x + (pk.rect.width - popW) * 0.5f).coerceIn(4f, layout.total_width_dp - popW - 4f)
            val popY = (pk.rect.y - popH - 6f).coerceAtLeast(0f)

            Box(
                modifier = Modifier
                    .offset(x = popX.dp, y = popY.dp)
                    .width(popW.dp)
                    .height(popH.dp)
                    .shadow(14.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                glass.keyPressedFill.copy(alpha = 0.97f),
                                glass.keyFill.copy(alpha = 0.96f),
                            )
                        )
                    )
                    .border(1.2.dp, Color.White.copy(alpha = 0.58f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = pk.label,
                    color = glass.textPrimary,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // 7. Long-Press Slide-to-Select Alternate Accent / Symbol Liquid Glass Ribbon
        activeAlternatesKey?.let { ak ->
            val alts = ak.alternates.take(8)
            val stripY = (ak.rect.y - 54f).coerceAtLeast(4f)
            val stripX = altStripX(ak, layout.total_width_dp)
            Row(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (stripX * density.density).roundToInt(),
                            y = (stripY * density.density).roundToInt(),
                        )
                    }
                    .shadow(16.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(glass.cardFill.copy(alpha = 0.96f))
                    .border(1.dp, glass.sheetRimTop, RoundedCornerShape(18.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                alts.forEachIndexed { idx, alt ->
                    val isHot = idx == altHighlight
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isHot) glass.accent else glass.keyFill.copy(alpha = 0.6f))
                            .clickable {
                                onCommitAlternate(alt)
                                activeAlternatesKey = null
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = alt,
                            color = if (isHot) Color.White else glass.keyText,
                            fontSize = 18.sp,
                            fontWeight = if (isHot) FontWeight.SemiBold else FontWeight.Medium,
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
    layer: String,
    showSpacebarSlider: Boolean,
    calibratedFontSp: Float,
    gboardPillStyle: Boolean,
) {
    val glass = LocalLiquidGlass.current
    val isDockIcon = key.id.startsWith("dock_")
    val isAccentEnter = key.role == "Enter"
    val isLayerPill = key.role == "LayerSwitch"
    val isShiftKey = key.role == "Shift" && layer in listOf("AlphaLower", "AlphaUpper", "AlphaCapsLock")
    val isShiftActive = isShiftKey && (layer == "AlphaUpper" || layer == "AlphaCapsLock")
    val isUpperLayer = layer == "AlphaUpper" || layer == "AlphaCapsLock"
    val isModifier = key.role in listOf("Shift", "Backspace", "LayerSwitch", "SpineTool", "RailMacro", "OneHandedControl")

    val shape = when {
        isDockIcon -> CircleShape
        gboardPillStyle && (isAccentEnter || isLayerPill) -> CircleShape
        gboardPillStyle && (key.role == "Shift" || key.role == "Backspace") -> RoundedCornerShape(14.dp)
        gboardPillStyle && key.role == "Space" -> RoundedCornerShape(12.dp)
        gboardPillStyle -> RoundedCornerShape(8.5.dp)
        key.role == "Space" || isAccentEnter -> RoundedCornerShape(11.dp)
        else -> RoundedCornerShape(9.5.dp)
    }

    val bgBrush = when {
        isDockIcon -> Brush.verticalGradient(
            listOf(
                if (isPressed) glass.accentSoft else Color.Transparent,
                if (isPressed) glass.accentSoft else Color.Transparent,
            )
        )
        isPressed -> Brush.verticalGradient(listOf(glass.keyPressedFill, glass.keyPressedFill))
        isShiftActive -> Brush.verticalGradient(
            if (gboardPillStyle) {
                listOf(glass.keyAccentFill, glass.keyAccentFill.copy(alpha = 0.90f))
            } else if (glass.isDark) {
                listOf(Color.White.copy(alpha = 0.96f), Color.White.copy(alpha = 0.84f))
            } else {
                listOf(glass.accent, glass.accent.copy(alpha = 0.86f))
            }
        )
        isAccentEnter -> Brush.verticalGradient(
            listOf(
                glass.keyAccentFill.copy(alpha = 1.0f),
                glass.keyAccentFill.copy(alpha = 0.90f),
            )
        )
        gboardPillStyle && isLayerPill -> Brush.verticalGradient(
            listOf(
                glass.keySecondaryPillFill,
                glass.keySecondaryPillFill.copy(alpha = 0.92f),
            )
        )
        isModifier -> Brush.verticalGradient(
            listOf(
                glass.keyModifierFill.copy(alpha = (glass.keyModifierFill.alpha + 0.04f).coerceAtMost(0.98f)),
                glass.keyModifierFill,
            )
        )
        else -> Brush.verticalGradient(
            listOf(
                glass.keyFill.copy(alpha = (glass.keyFill.alpha + 0.05f).coerceAtMost(0.98f)),
                glass.keyFill,
            )
        )
    }

    val iconTint = when {
        isShiftActive -> if (gboardPillStyle) glass.keyAccentIcon else if (glass.isDark) Color(0xFF0E121B) else Color.White
        isAccentEnter -> glass.keyAccentIcon
        gboardPillStyle && isLayerPill -> glass.keySecondaryPillText
        else -> glass.keyText
    }

    Box(
        modifier = Modifier
            .offset(x = key.rect.x.dp, y = key.rect.y.dp)
            .width(key.rect.width.dp)
            .height(key.rect.height.dp)
            .rotate(key.rotation_deg)
            .then(
                if (!isDockIcon) {
                    Modifier.shadow(
                        elevation = if (isPressed) 0.dp else 1.5.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.45f),
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(bgBrush)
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
        // Subtle secondary flick-up symbol/number hint in top-right corner
        if (!key.secondary_label.isNullOrEmpty() && !isDockIcon) {
            Text(
                text = key.secondary_label,
                color = glass.keyHintText.copy(alpha = 0.72f),
                fontSize = 9.sp,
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
                tint = iconTint.copy(alpha = 0.90f),
                modifier = Modifier.size(20.dp),
            )

            key.role == "Emoji" -> Icon(
                imageVector = Icons1Key.Emoji,
                contentDescription = "Emoji",
                tint = iconTint.copy(alpha = 0.90f),
                modifier = Modifier.size(20.dp),
            )

            isShiftKey -> Icon(
                imageVector = when (layer) {
                    "AlphaCapsLock" -> Icons1Key.CapsLock
                    "AlphaUpper" -> Icons1Key.ShiftFilled
                    else -> Icons1Key.ShiftOutline
                },
                contentDescription = "Shift",
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )

            key.role == "Backspace" -> Icon(
                imageVector = Icons1Key.Backspace,
                contentDescription = "Backspace",
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )

            isAccentEnter -> Icon(
                imageVector = when (key.label) {
                    "Search" -> Icons1Key.SearchKey
                    "Send" -> Icons1Key.SendKey
                    "Done" -> Icons1Key.DoneCheck
                    "Next", "Go" -> Icons1Key.NextArrow
                    else -> Icons1Key.ReturnKey
                },
                contentDescription = key.label,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )

            key.id == "spine_clip" -> Icon(
                imageVector = Icons1Key.Clipboard,
                contentDescription = "Vault",
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )

            key.id == "spine_undo" || key.id == "rail_undo" -> Icon(
                imageVector = Icons1Key.UndoIcon,
                contentDescription = "Undo",
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )

            key.id == "spine_edit" -> Icon(
                imageVector = Icons1Key.CursorDeck,
                contentDescription = "Cursor Deck",
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )

            key.id == "onehand_expand" -> Icon(
                imageVector = Icons1Key.ExpandIcon,
                contentDescription = "Expand keyboard",
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )

            key.id == "onehand_flip" -> Icon(
                imageVector = if (key.label == "←") Icons1Key.ArrowLeft else Icons1Key.NextArrow,
                contentDescription = "Switch side",
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )

            key.role == "Space" -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showSpacebarSlider) {
                    Text(
                        text = "‹",
                        color = glass.keyHintText.copy(alpha = 0.62f),
                        fontSize = 13.sp,
                    )
                }
                Text(
                    text = key.label,
                    color = glass.keyHintText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                )
                if (showSpacebarSlider) {
                    Text(
                        text = "›",
                        color = glass.keyHintText.copy(alpha = 0.62f),
                        fontSize = 13.sp,
                    )
                }
            }

            else -> {
                val baseSp = calibratedFontSp.coerceIn(16f, 22.5f)
                val fontSize = when {
                    key.role == "Letter" -> if (isUpperLayer) (baseSp - 0.5f).sp else baseSp.sp
                    key.role == "Number" -> (baseSp * 0.80f).sp
                    key.role == "RailMacro" || key.role == "SpineTool" -> 11.sp
                    key.label.length > 2 -> 12.5.sp
                    else -> (baseSp * 0.88f).sp
                }
                Text(
                    text = key.label,
                    color = iconTint,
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

private fun altStripX(ak: KeyGeometryDto, totalWidthDp: Float): Float {
    val count = ak.alternates.size.coerceIn(1, 8)
    val stripW = (count * 42f + 12f).coerceAtMost(totalWidthDp - 12f)
    val centered = ak.rect.x + ak.rect.width * 0.5f - stripW * 0.5f
    return centered.coerceIn(6f, (totalWidthDp - stripW - 6f).coerceAtLeast(6f))
}

private fun altIndexFor(ak: KeyGeometryDto, touchXdp: Float, totalWidthDp: Float): Int {
    val count = ak.alternates.size.coerceIn(1, 8)
    val startX = altStripX(ak, totalWidthDp) + 6f
    val raw = ((touchXdp - startX) / 42f).toInt()
    return raw.coerceIn(0, count - 1)
}
