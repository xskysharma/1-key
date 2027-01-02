package com.onewave.onekey.settings

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.keyboard.Icon
import kotlin.math.roundToInt
import kotlin.math.cos
import kotlin.math.sin
import com.onewave.onekey.keyboard.KeyboardTheme

/** 1-key's own typeface. Android fills in every script it does not have. */
val Figtree = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(com.onewave.onekey.R.font.figtree_regular),
    androidx.compose.ui.text.font.Font(com.onewave.onekey.R.font.figtree_medium, FontWeight.Medium),
    androidx.compose.ui.text.font.Font(com.onewave.onekey.R.font.figtree_semibold, FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(com.onewave.onekey.R.font.figtree_bold, FontWeight.Bold),
)

val LocalGlass = compositionLocalOf<KeyboardTheme> { error("No theme") }
val glass @Composable get() = LocalGlass.current
fun c(value: Int) = Color(value)

@Composable
fun Glyph(icon: Icon, colour: Color, size: Int = 22) {
    Box(Modifier.size(size.dp).drawBehind { glyph(icon, colour, center, this.size.width) })
}

fun DrawScope.glyph(icon: Icon, colour: Color, middle: Offset, size: Float) {
    if (icon == Icon.EMOJI) {
        val r = size * 0.40f
        val ink = colour.luminance()
        val face = if (ink > 0.35f) Color(0xFF101216) else Color(0xFFF8F9FC)
        drawCircle(colour, r, middle)
        drawCircle(face, r * 0.103f, middle + Offset(-r * 0.31f, -r * 0.23f))
        drawCircle(face, r * 0.103f, middle + Offset(r * 0.31f, -r * 0.23f))
        drawArc(face, 25f, 130f, false, middle + Offset(-r * 0.39f, -r * 0.13f),
            androidx.compose.ui.geometry.Size(r * 0.78f, r * 0.57f), style = Stroke(r * 0.14f, cap = StrokeCap.Round))
    } else translate(middle.x - size / 2, middle.y - size / 2) {
        scale(size / 24f, pivot = Offset.Zero) { drawPath(icon.path.asComposePath(), colour, style = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
}

/** The rich colour of buttons and badges, deeper towards one corner. The label stays clear on both ends. */
val KeyboardTheme.rich get() = Brush.linearGradient(listOf(c(fill), androidx.compose.ui.graphics.lerp(c(fill), if (onFill == -1) Color.Black else Color.White, 0.2f)))

/** Soft moving light, with three slow ribbons at the top of the page. */
@Composable
fun Backdrop(content: @Composable () -> Unit) {
    val theme = glass
    val base = Color(theme.solidBack)
    val clock = LocalClock.current
    val waves = remember { com.onewave.onekey.keyboard.Waves() }
    Box(Modifier.fillMaxSize().background(base).drawBehind {
        val t = clock.floatValue * 0.22f
        fun light(colour: Color, x: Float, y: Float, reach: Float) = drawRect(Brush.radialGradient(listOf(colour, colour.copy(alpha = 0f)), Offset(size.width * x, size.height * y), size.maxDimension * reach))
        light(c(theme.glowLeft), 0.15f + 0.3f * sin(t), 0.08f + 0.1f * cos(t * 1.3f), 0.55f)
        light(c(theme.glowRight), 0.85f + 0.25f * cos(t * 0.9f), 0.9f + 0.08f * sin(t), 0.6f)
        light(c(theme.accent).copy(alpha = if (theme.dark) 0.11f else 0.09f), 0.5f + 0.45f * cos(t * 1.4f), 0.5f + 0.25f * sin(t * 0.8f), 0.34f)
        for (i in 0..2) {
            val high = size.width * (0.34f + 0.13f * i)
            fun edge(x: Float) = high + size.width * (0.075f * sin(x * 4.2f + t * 2f + i * 1.7f) + 0.035f * sin(x * 8.5f - t * 1.5f + i))
            waves.ribbon(drawContext.canvas.nativeCanvas, size.width, high * 1.25f, com.onewave.onekey.keyboard.Colours.withAlpha(theme.fill, if (theme.dark) 43 else 26), ::edge)
        }
    }) { content() }
}

/** Quiet, theme-aware satin surfaces, without a live shader for every settings row. */
@Composable
fun Modifier.settingsSurface(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    val base = c(glass.solid)
    return clip(shape).background(Brush.verticalGradient(listOf(
        androidx.compose.ui.graphics.lerp(base, c(glass.text), if (glass.dark) 0.025f else 0.015f), base
    ))).border(1.dp, c(glass.edge).copy(alpha = 0.55f), shape)
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.layoutId("wide").fillMaxWidth().settingsSurface(22).padding(vertical = 6.dp),
        content = content,
    )
}

@Composable
fun Heading(text: String) = Text(text, Modifier.layoutId("wide").padding(start = 6.dp, top = 24.dp, bottom = 12.dp), c(glass.accent), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

@Composable
fun Line(icon: Icon?, title: String, detail: String = "", onClick: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).heightIn(min = 68.dp).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(c(glass.accent).copy(alpha = 0.10f)), Alignment.Center) { Glyph(icon, c(glass.accent), 21) }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = c(glass.text), fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (detail.isNotEmpty()) Text(detail, Modifier.padding(top = 2.dp), c(glass.hint), fontSize = 14.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.width(10.dp))
        if (trailing != null) trailing() else if (onClick != null) Glyph(Icon.RIGHT, c(glass.hint), 18)
    }
}

@Composable
fun Slide(title: String, value: Int, range: IntRange, unit: String, step: Int = 5, onChange: (Int) -> Unit) {
    var now by remember(value) { mutableStateOf(value) }
    Column(Modifier.layoutId("wide").settingsSurface(22).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row {
            Text(title, Modifier.weight(1f), c(glass.text), fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text("$now$unit", color = c(glass.hint), fontSize = 14.sp)
        }
        Slider(
            now.toFloat(), { val next = (range.first + ((it - range.first) / step).roundToInt() * step).coerceIn(range); if (next != now) { now = next; onChange(now) } }, Modifier.semantics { contentDescription = title },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = c(glass.fill), activeTrackColor = c(glass.fill), inactiveTrackColor = c(glass.hint).copy(alpha = 0.35f)),
        )
    }
}

/** A few choices in one pill. The mark slides to the chosen one, or follows [position] while a page is dragged. */
@Composable
fun Choice(options: List<Pair<String, String>>, value: String, modifier: Modifier = Modifier, position: (() -> Float)? = null, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(50)
    val at = options.indexOfFirst { it.first == value }
    val slide by androidx.compose.animation.core.animateFloatAsState(at.toFloat(), spring(0.75f, 500f), label = "choice")
    val fill = c(glass.fill)
    Row(
        modifier.layoutId("wide").fillMaxWidth().clip(shape).background(c(glass.specialKey)).border(1.dp, c(glass.edge).copy(alpha = 0.25f), shape).padding(4.dp).drawBehind {
            if (at < 0) return@drawBehind
            val slot = size.width / options.size
            val x = (position?.invoke() ?: slide).coerceIn(0f, options.lastIndex.toFloat()) * slot
            drawRoundRect(fill, Offset(if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) size.width - slot - x else x, 0f), androidx.compose.ui.geometry.Size(slot, size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2))
        },
    ) {
        for ((id, label) in options) {
            val on = id == value
            val ink by animateColorAsState(c(if (on) glass.onFill else glass.text), label = "choice text")
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(shape).clickable(role = Role.RadioButton) { onChange(id) }.semantics { selected = on }.padding(horizontal = 3.dp),
                Alignment.Center,
                // On narrow screens a long name gets a little smaller instead of touching the edge.
            ) { Text(label, color = ink, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(10.sp, 14.sp, 0.5.sp), fontWeight = FontWeight.Medium, maxLines = 1) }
        }
    }
}

@Composable
fun Action(label: String, modifier: Modifier = Modifier, main: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.heightIn(min = 46.dp).clip(shape).then(if (main) Modifier.background(glass.rich) else Modifier.background(c(glass.specialKey)))
            .border(1.dp, c(glass.edge).copy(alpha = 0.3f), shape).clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
        Alignment.Center,
    ) { Text(label, color = c(if (main) glass.onFill else glass.text).copy(alpha = if (enabled) 1f else 0.42f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
}

/** Bends the picture near the rim, the way thick glass does. */
private const val LENS = """
uniform shader content;
uniform float2 size;
half4 main(float2 p) {
    float r = size.y / 2.0;
    float2 middle = float2(clamp(p.x, r, size.x - r), r);
    float2 away = p - middle;
    float d = length(away) / r;
    float bend = pow(clamp(d, 0.0, 1.0), 5.0);
    return content.eval(clamp(p - away * bend * 0.75, float2(1.0), size - 1.0));
}
"""

/**
 * The floating glass navigation. It shows the page moving behind it, blurred
 * and bent at the rim, under a tint strong enough to keep every icon clear.
 */
@Composable
fun GlassNav(tabs: List<Pair<Icon, String>>, current: Int, position: () -> Float, page: GraphicsLayer, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    val theme = glass
    val shape = RoundedCornerShape(50)
    var at by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(
        modifier.fillMaxWidth().height(68.dp).onGloballyPositioned { at = it.positionInRoot() }.clip(shape)
            .border(1.4.dp, Brush.linearGradient(0f to Color.White.copy(alpha = 0.65f), 0.35f to Color.White.copy(alpha = 0.08f), 0.7f to Color.White.copy(alpha = 0.08f), 1f to Color.White.copy(alpha = 0.45f)), shape),
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            if (Build.VERSION.SDK_INT >= 33) {
                val lens = RuntimeShader(LENS).apply { setFloatUniform("size", size.width, size.height) }
                val blur = android.graphics.RenderEffect.createBlurEffect(18f, 18f, android.graphics.Shader.TileMode.CLAMP)
                renderEffect = android.graphics.RenderEffect.createChainEffect(android.graphics.RenderEffect.createRuntimeShaderEffect(lens, "content"), blur).asComposeRenderEffect()
            } else if (Build.VERSION.SDK_INT >= 31) {
                renderEffect = android.graphics.RenderEffect.createBlurEffect(30f, 30f, android.graphics.Shader.TileMode.CLAMP).asComposeRenderEffect()
            }
            clip = true
        }.drawBehind { translate(-at.x, -at.y) { drawLayer(page) } })
        Box(Modifier.fillMaxSize().background(Color(theme.solidBack).copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.84f else 0.97f)))
        val slot = (maxWidth - 12.dp) / tabs.size
        Box(Modifier.offset { androidx.compose.ui.unit.IntOffset((6.dp + slot * position()).roundToPx(), 0) }.width(slot).fillMaxHeight().padding(vertical = 6.dp).clip(shape).background(theme.rich))
        Row(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
            tabs.forEachIndexed { i, (icon, label) ->
                val on = i == current
                Column(
                    Modifier.width(slot).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { onPick(i) }.semantics { selected = on },
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Glyph(icon, c(if (on) theme.onFill else theme.text), 23)
                    Text(label, Modifier.padding(top = 2.dp), c(if (on) theme.onFill else theme.text), autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(9.sp, 12.sp, 0.5.sp), fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}
