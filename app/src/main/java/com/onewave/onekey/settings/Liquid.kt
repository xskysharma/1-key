package com.onewave.onekey.settings

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.keyboard.KeyChoice
import com.onewave.onekey.keyboard.Kind
import com.onewave.onekey.keyboard.Language
import com.onewave.onekey.keyboard.Photo
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/** Seconds since the screen opened. Read only while drawing, so nothing is laid out again. */
val LocalClock = compositionLocalOf<FloatState> { mutableFloatStateOf(1f) }

/** One slow clock moves every light on the page. It stands still if Android's animations are off. */
@Composable
fun rememberClock(enabled: Boolean = true): FloatState {
    val clock = remember { mutableFloatStateOf(1f) }
    val resolver = LocalContext.current.contentResolver
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        if (Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) return@LaunchedEffect
        val start = withFrameNanos { it }
        // The light is slow, so 30 steps a second look the same as 120 and save battery.
        while (true) {
            withFrameNanos { clock.floatValue = 1f + (it - start) / 1_000_000_000f }
            kotlinx.coroutines.delay(26)
        }
    }
    return clock
}

/** Thick glass: lit from above, with a bright point that travels slowly along the rim. */
@Composable
fun Modifier.liquid(radius: Int, tint: Color = c(glass.key), lit: Color? = null): Modifier {
    val clock = LocalClock.current
    val edge = c(glass.edge)
    val dark = glass.dark
    return clip(RoundedCornerShape(radius.dp)).drawWithContent {
        val corner = CornerRadius(radius.dp.toPx())
        drawRect(Brush.verticalGradient(listOf(tint.copy(alpha = (tint.alpha * 1.15f).coerceAtMost(1f)), tint.copy(alpha = tint.alpha * 0.72f))))
        if (lit != null) drawRect(Brush.radialGradient(listOf(lit.copy(alpha = if (dark) 0.34f else 0.26f), lit.copy(alpha = 0.08f)), Offset.Zero, size.maxDimension))
        drawContent()
        val a = clock.floatValue * 0.35f + size.height * 0.01f
        val spot = Offset(size.width * (0.5f + 0.5f * cos(a)), size.height * (0.5f + 0.5f * sin(a)))
        val line = 1.2.dp.toPx()
        val (at, room) = Offset(line / 2, line / 2) to Size(size.width - line, size.height - line)
        drawRoundRect((lit ?: edge).copy(alpha = if (lit != null) 0.7f else 0.2f), at, room, corner, Stroke(line))
        drawRoundRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0f)), spot, size.maxDimension * 0.42f), at, room, corner, style = Stroke(line))
    }
}

/** Sinks a little under the finger. */
@Composable
fun Modifier.sinks(source: MutableInteractionSource): Modifier {
    val down by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) 0.95f else 1f, spring(0.55f, 700f), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Two or more columns of equal tiles. Children marked "wide" take a full row. */
@Composable
fun Tiles(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier.fillMaxWidth()) { parts, limits ->
        val gap = 8.dp.roundToPx()
        val columns = (limits.maxWidth / 165.dp.roundToPx()).coerceIn(1, 4)
        val narrow = (limits.maxWidth - gap * (columns - 1)) / columns
        val rows = ArrayList<List<androidx.compose.ui.layout.Measurable>>()
        var row = ArrayList<androidx.compose.ui.layout.Measurable>()
        for (part in parts) {
            if (part.layoutId == "wide") {
                if (row.isNotEmpty()) { rows += row; row = ArrayList() }
                rows += listOf(part)
            } else {
                row += part
                if (row.size == columns) { rows += row; row = ArrayList() }
            }
        }
        if (row.isNotEmpty()) rows += row
        var y = 0
        val placed = ArrayList<Triple<androidx.compose.ui.layout.Placeable, Int, Int>>()
        for (line in rows) {
            // A row that is not full shares the space, so there is never a hole.
            val width = if (line.size == columns) narrow else (limits.maxWidth - gap * (line.size - 1)) / line.size
            val height = line.maxOf { it.maxIntrinsicHeight(width) }
            line.forEachIndexed { i, part -> placed += Triple(part.measure(Constraints.fixed(width, height)), i * (width + gap), y) }
            y += height + gap
        }
        layout(limits.maxWidth, (y - gap).coerceAtLeast(0)) { placed.forEach { (part, x, top) -> part.placeRelative(x, top) } }
    }
}

/** Slides across and fills with colour when it is on. */
@Composable
private fun Switch(on: Boolean) {
    val at by animateFloatAsState(if (on) 1f else 0f, spring(0.7f, 600f), label = "switch")
    val (fill, thumb, rim) = Triple(c(glass.fill), c(glass.onFill), c(glass.hint))
    Box(Modifier.size(46.dp, 27.dp).drawBehind {
        val round = CornerRadius(size.height / 2)
        val line = 1.6.dp.toPx()
        drawRoundRect(fill.copy(alpha = at.coerceIn(0f, 1f)), cornerRadius = round)
        drawRoundRect(rim.copy(alpha = (1f - at).coerceIn(0f, 1f)), Offset(line / 2, line / 2), Size(size.width - line, size.height - line), round, Stroke(line))
        val r = size.height * (0.28f + 0.08f * at)
        drawCircle(androidx.compose.ui.graphics.lerp(rim, thumb, at.coerceIn(0f, 1f)), r, Offset(size.height / 2 + (size.width - size.height) * at, size.height / 2))
    })
}

/** A tile with a switch that lights up when it is on. */
@Composable
fun Toggle(icon: Icon, title: String, detail: String = "", value: Boolean, mark: String = "", onChange: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val ink by animateColorAsState(if (value) c(glass.accent) else c(glass.hint), label = "icon")
    Row(
        Modifier.layoutId("wide").fillMaxWidth().settingsSurface(20)
            .toggleable(value, source, null, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 66.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(c(glass.accent).copy(alpha = 0.10f)), Alignment.Center) {
            if (mark.isEmpty()) Glyph(icon, ink, 23) else Text(mark, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = c(glass.text), fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 21.sp)
            if (detail.isNotEmpty()) Text(detail, Modifier.padding(top = 3.dp), c(glass.hint), fontSize = 14.sp, lineHeight = 19.sp)
        }
        Switch(value)
    }
}

/** A large tile that opens a page of its own. */
@Composable
fun Door(icon: Icon, title: String, now: String, onOpen: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(Modifier.sinks(source).liquid(28).clickable(source, null, role = Role.Button, onClick = onOpen).heightIn(min = 138.dp).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(glass.rich), Alignment.Center) { Glyph(icon, c(glass.onFill), 25) }
            Spacer(Modifier.weight(1f))
            Glyph(Icon.MORE, c(glass.hint), 18)
        }
        Spacer(Modifier.height(20.dp).weight(1f, fill = false))
        Text(title, color = c(glass.text), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(now, Modifier.padding(top = 3.dp), c(glass.hint), fontSize = 13.sp, lineHeight = 17.sp)
    }
}

/**
 * The user's own keyboard with every choice applied, and a wave of light
 * rolling across the keys.
 */
@Composable
fun SettingsActivity.LiveKeyboard(modifier: Modifier = Modifier) {
    changes
    val theme = glass.let { if (prefs.photo) it.overPicture() else it }
    val clock = LocalClock.current
    val font = if (prefs.bundledFont) Figtree else androidx.compose.ui.text.font.FontFamily.Default
    val stickEnabled = prefs.stick
    val stickPosition = prefs.stickPosition
    val orderedIcons = com.onewave.onekey.panels.orderedTools(prefs.toolOrder, "quick").map { it.icon }
    val animate = prefs.animations
    val board = remember(changes) { Language.find(prefs.language).board(prefs.numberRow, KeyChoice(prefs.emojiKey, prefs.commaKey, prefs.periodKey, prefs.holdSymbols)) }
    val photo = remember(changes, theme) { if (prefs.photo) Photo.load(this, theme.dark) else null }
    val veil = remember(changes, theme) { photo?.let { Photo.tint(theme, it, prefs.photoDim * 255 / 100) } }
    val borders = prefs.keyBorders
    val letterSize = (16f * prefs.letterSize / 100f).sp
    val measurer = rememberTextMeasurer(80)
    val shape = RoundedCornerShape(24.dp)
    val row = (34 * prefs.height / 100f).dp
    val railHeight = if (prefs.toolbar == "standard" && !prefs.toolbarFolded) 65.dp else 32.dp
    val language = Language.find(prefs.language)
    val standard = prefs.toolbar == "standard" && !prefs.toolbarFolded
    Box(
        modifier.fillMaxWidth().height(row * board.rows.size + railHeight + 16.dp).clip(shape).background(c(theme.solidBack)).clearAndSetSemantics {}
            .drawBehind {
                if (photo != null && veil != null) {
                    val scale = maxOf(size.width / photo.width, size.height / photo.height)
                    val (w, h) = photo.width * scale to photo.height * scale
                    drawImage(photo.asImageBitmap(), dstOffset = androidx.compose.ui.unit.IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()), dstSize = IntSize(w.toInt(), h.toInt()))
                    drawRect(c(theme.backdrop).copy(alpha = veil / 255f))
                } else {
                    drawRect(Brush.radialGradient(listOf(c(theme.glowLeft), Color.Transparent), Offset.Zero, size.width * 0.8f))
                    drawRect(Brush.radialGradient(listOf(c(theme.glowRight), Color.Transparent), Offset(size.width, size.height), size.width * 0.8f))
                }
                val toolbarY = 18.dp.toPx()
                glyph(Icon.TOOLS, c(theme.text), Offset(22.dp.toPx(), toolbarY), 17.dp.toPx())
                val centre = size.width / 2
                val sample = listOf("the", "and", "you")
                sample.forEachIndexed { index, word ->
                    val x = centre + (index - 1) * (size.width * 0.20f)
                    val ink = measurer.measure(word, TextStyle(c(theme.text), 12.sp, fontFamily = font), maxLines = 1)
                    drawText(ink, topLeft = Offset(x - ink.size.width / 2, toolbarY - ink.size.height / 2))
                }
                drawCircle(c(theme.fill), 13.dp.toPx(), Offset(size.width - 22.dp.toPx(), toolbarY))
                glyph(Icon.VOICE_WAVE, c(theme.onFill), Offset(size.width - 22.dp.toPx(), toolbarY), 18.dp.toPx())
                if (standard) {
                    val railGap = 5.dp.toPx()
                    val count = when { size.width / density >= 365 -> 6; size.width / density >= 285 -> 5; else -> 4 }
                    val slot = (size.width - (count + 1) * railGap) / count
                    orderedIcons.take(count).forEachIndexed { i, ic ->
                        val at = Offset(railGap + i * (slot + railGap), 35.dp.toPx())
                        val room = Size(slot, 26.dp.toPx())
                        drawRoundRect(c(theme.specialKey), at, room, CornerRadius(12.dp.toPx()))
                        glyph(ic, c(theme.text), at + Offset(slot / 2, room.height / 2), 16.dp.toPx())
                    }
                }
                val pad = com.onewave.onekey.keyboard.KeyGrid.margin(size.width, density, board.rows.size == 4)
                val available = size.width - 2 * pad
                val width = available * (if (prefs.mode == "full") 1f else 0.82f)
                val left = pad + when (prefs.mode) { "right" -> available - width; "floating" -> (available - width) / 2; else -> 0f }
                val split = if (prefs.splitOnWide && available / density >= 600 && prefs.mode == "full") available * 0.20f else 0f
                board.place(left, railHeight.toPx() + 8.dp.toPx(), width, row.toPx(), split)
                val gap = com.onewave.onekey.keyboard.KeyGrid.inset(board.keyWidth)
                val vertical = com.onewave.onekey.keyboard.KeyGrid.vertical(board.rowHeight, board.rows.size == 4)
                val t = clock.floatValue
                // The wave drifts from corner to corner and never quite repeats.
                val light = Offset(size.width * (0.5f + 0.62f * sin(t * 0.7f)), size.height * (0.5f + 0.5f * cos(t * 0.53f)))
                for (keys in board.rows) for (key in keys) {
                    val near = if (!animate) 0f else exp(-hypot(key.centreX - light.x, (key.centreY - light.y) * 1.3f).let { it * it } / (size.width * size.width * 0.028f))
                    val special = key.kind != Kind.EMOJI && key.kind != Kind.SPACE && (key.kind != Kind.TEXT || key.top == board.rows.last().first().top)
                    val (at, room) = Offset(key.left + gap, key.top + vertical) to Size(key.right - key.left - 2 * gap, key.bottom - key.top - 2 * vertical)
                    val round = CornerRadius(if (theme.satin) minOf(room.width * 0.26f, room.height * 0.28f, 9.dp.toPx()) else if (key.kind == Kind.ENTER || key.kind == Kind.SYMBOLS) room.height / 2 else board.keyWidth * 0.17f)
                    val enter = key.kind == Kind.ENTER
                    if (borders || special) drawRoundRect(if (special) c(theme.specialKey) else c(theme.key), at, room, round)
                    // Text must stay clear, so the light is strongest on the rim.
                    if (!enter) drawRoundRect(c(theme.accent).copy(alpha = near * 0.2f), at, room, round)
                    drawRoundRect(c(theme.accent).copy(alpha = near * 0.9f), at, room, round, Stroke(1.2.dp.toPx()))
                    val label = when (key.kind) { Kind.TEXT -> key.text; Kind.SYMBOLS -> "?123"; Kind.NUMPAD -> "123"; else -> "" }
                    if (label.isNotEmpty()) {
                        val text = measurer.measure(label, TextStyle(c(theme.text), if (key.kind == Kind.TEXT) letterSize else 10.sp, fontFamily = font), maxLines = 1)
                        drawText(text, topLeft = Offset(key.centreX - text.size.width / 2, key.centreY - text.size.height / 2))
                    } else if (key.kind == Kind.EMOJI) {
                        val r = minOf(9.dp.toPx(), room.width * 0.35f, room.height * 0.36f)
                        glyph(Icon.EMOJI, c(theme.text), Offset(key.centreX, key.centreY), r / 0.40f)
                    } else if (key.kind == Kind.SPACE) {
                        val text = measurer.measure(language.name, TextStyle(c(theme.hint), 9.sp, fontFamily = font), maxLines = 1)
                        if (text.size.width < room.width - 4) drawText(text, topLeft = Offset(key.centreX - text.size.width / 2, key.centreY - text.size.height / 2))
                    } else {
                        val icon = when (key.kind) { Kind.SHIFT -> Icon.UP; Kind.DELETE -> Icon.DELETE; Kind.ENTER -> Icon.ENTER; else -> null }
                        if (icon != null) glyph(icon, if (enter) c(theme.accent) else c(theme.text), Offset(key.centreX, key.centreY), 17.dp.toPx())
                    }
                }
                if (stickEnabled) com.onewave.onekey.keyboard.Stick.place(board, stickPosition)?.let { (x, y) ->
                    drawCircle(c(theme.solid), 5.dp.toPx(), Offset(x, y))
                    drawCircle(c(theme.accent), 3.5.dp.toPx(), Offset(x, y))
                }
            },
    )
}
