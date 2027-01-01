package com.onewave.onekey.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.BuildConfig
import com.onewave.onekey.R
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.net.Updater
import kotlin.math.sin

// The marks of GitHub and X, used only to point to the maker's pages there.
private const val GITHUB = "M8 0C3.58 0 0 3.58 0 8c0 3.54 2.29 6.53 5.47 7.59.4.07.55-.17.55-.38 0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82.72 1.21 1.87.87 2.33.66.07-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 0 0 .67-.21 2.2.82.64-.18 1.32-.27 2-.27.68 0 1.36.09 2 .27 1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82 2.15 0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8.013 8.013 0 0 0 16 8c0-4.42-3.58-8-8-8z"
private const val X = "M14.234 10.162 22.977 0h-2.072l-7.591 8.824L7.251 0H.258l9.168 13.343L.258 24H2.33l8.016-9.318L16.749 24h6.993zm-2.837 3.299-.929-1.329L3.076 1.56h3.182l5.965 8.532.929 1.329 7.754 11.09h-3.182z"

@Composable
private fun Mark(data: String, grid: Float, colour: Color, size: Int) {
    val path = remember(data) { PathParser().parsePathString(data).toPath() }
    Box(Modifier.size(size.dp).drawBehind { scale(this.size.width / grid, pivot = Offset.Zero) { drawPath(path, colour) } })
}

@Composable
fun Premium() = Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f)).border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50)).padding(12.dp, 4.dp)) {
    Text("Premium", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
}

/** The maker's initials inside a slowly turning ring of light. */
@Composable
private fun Initials(size: Int) {
    val clock = LocalClock.current
    val (fill, deep) = c(glass.fill) to c(glass.deep)
    Box(Modifier.size(size.dp).drawBehind {
        val turn = clock.floatValue * 40f % 360f
        drawCircle(Brush.linearGradient(listOf(lerp(deep, Color(0xFF7A4DFF), 0.45f), deep)))
        androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()).let { line ->
            drawArc(fill.copy(alpha = 0.5f), 0f, 360f, false, style = line)
            drawArc(Color.White, turn, 80f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(line.width, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
    }, Alignment.Center) { Text("AS", color = Color.White, fontSize = (size * 0.36f).sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Banner(name: String, mark: String, grid: Float, ink: Color, link: String, modifier: Modifier, open: (String) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.sinks(source).clip(shape).then(modifier).border(1.2.dp, ink.copy(alpha = 0.22f), shape)
            .clickable(source, null, role = Role.Button) { open(link) }.semantics { contentDescription = "Open $name, xskysharma" }.heightIn(min = 156.dp).padding(18.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Mark(mark, grid, ink, 38)
            Spacer(Modifier.weight(1f))
            Glyph(Icon.OPEN, ink.copy(alpha = 0.8f), 22)
        }
        Spacer(Modifier.height(20.dp).weight(1f))
        Text(name, color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("@xskysharma", color = ink.copy(alpha = 0.86f), fontSize = 14.sp, maxLines = 1)
    }
}

/** Who made 1-key, with a banner for each of their pages. */
@Composable
fun SettingsActivity.Maker() {
    val clock = LocalClock.current
    val dark = glass.dark
    val deep = c(glass.deep)
    Column(Modifier.fillMaxWidth().liquid(28).padding(16.dp)) {
        Row(Modifier.padding(start = 4.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Initials(60)
            Column(Modifier.padding(start = 16.dp)) {
                Text("Designed and developed by", color = c(glass.hint), fontSize = 14.sp)
                Text("Aakash Sharma", color = c(glass.text), fontSize = 23.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
            // Small squares glow one after another, like a year of work on GitHub.
            Banner("GitHub", GITHUB, 16f, Color.White, "https://github.com/xskysharma", Modifier.weight(1f).fillMaxHeight().drawBehind {
                drawRect(Brush.linearGradient(listOf(lerp(deep, Color.White, 0.06f), lerp(deep, Color.Black, 0.55f))))
                val step = size.width / 11
                for (x in 0..10) for (y in 0..(size.height / step).toInt()) {
                    val near = (x / 10f) * (0.3f + 0.7f * y * step / size.height)
                    val glow = 0.5f + 0.5f * sin(clock.floatValue * 1.1f + x * 1.9f + y * 2.7f)
                    drawRoundRect(Color.White.copy(alpha = 0.13f * near * glow), Offset(x * step + step * 0.14f, y * step + step * 0.14f), Size(step * 0.72f, step * 0.72f), CornerRadius(step * 0.18f))
                }
            }, ::visit)
            val (paper, ink) = if (dark) Color.White to Color(0xFF0A0D1A) else Color(0xFF0A0D1A) to Color.White
            // Two soft beams cross, like the letter itself.
            Banner("X", X, 24f, ink, "https://x.com/xskysharma", Modifier.weight(1f).fillMaxHeight().drawBehind {
                drawRect(paper)
                val move = size.width * 0.18f * sin(clock.floatValue * 0.6f)
                for (way in listOf(1f, -1f)) {
                    val middle = size.width * 0.72f + move * way
                    drawLine(Brush.verticalGradient(listOf(ink.copy(alpha = 0f), ink.copy(alpha = 0.07f), ink.copy(alpha = 0f))), Offset(middle - size.height * 0.45f * way, 0f), Offset(middle + size.height * 0.45f * way, size.height), size.width * 0.17f)
                }
            }, ::visit)
        }
    }
}

/** The logo among moving waves, with the name and version. */
@Composable
fun SettingsActivity.Hero() {
    Column(Modifier.fillMaxWidth().liquid(28).padding(horizontal = 20.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(210.dp), Alignment.Center) {
            Ripples(Modifier.fillMaxSize())
            Image(painterResource(R.drawable.logo), "1-key logo", Modifier.size(112.dp).clip(RoundedCornerShape(32.dp)).border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(32.dp)))
        }
        Text("1-key", color = c(glass.text), fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).background(glass.rich).padding(16.dp, 5.dp)) { Text("Premium", color = c(glass.onFill), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        Text("Version ${BuildConfig.VERSION_NAME}\nNo adverts and no account.\nWhat 1-key learns stays on this phone.", Modifier.padding(top = 14.dp), c(glass.hint), fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
    }
}

/** What a new version brings, before anything is downloaded. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet(release: Updater.Release, status: String, progress: Int, busy: Boolean, ready: Boolean, downloading: Boolean, onLater: () -> Unit, onDownload: () -> Unit) {
    val theme = glass
    ModalBottomSheet(onLater, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color(theme.solidBack), contentColor = c(theme.text), shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 16.dp)) {
            val deep = c(theme.deep)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(deep, lerp(deep, Color.Black, 0.5f)))).border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(28.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.logo), null, Modifier.size(70.dp).clip(RoundedCornerShape(21.dp)))
                Column(Modifier.padding(start = 16.dp), Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("1-key", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Premium()
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Version(BuildConfig.VERSION_NAME, false)
                        Glyph(Icon.MORE, Color.White, 16)
                        Version(release.version, true)
                    }
                }
            }
            Row(Modifier.padding(top = 10.dp).fillMaxWidth().liquid(50).padding(8.dp, 8.dp, 18.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Initials(46)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Aakash Sharma", color = c(theme.text), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Made this version for you", color = c(theme.hint), fontSize = 13.sp)
                }
                Text("@xskysharma", color = c(theme.text), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Row(Modifier.padding(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("What\u2019s new", Modifier.weight(1f), c(theme.text), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("%.1f MB".format(release.size / 1_000_000.0), color = c(theme.hint), fontSize = 14.sp)
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 6.dp)) {
                val notes = remember(release) { Updater.notes(release.notes) }
                if (notes.isEmpty()) Text("Improvements and fixes.", Modifier.padding(bottom = 8.dp), c(theme.text), fontSize = 15.sp)
                for ((point, text) in notes) {
                    if (point) Row(Modifier.padding(bottom = 11.dp)) {
                        Box(Modifier.padding(top = 1.dp).size(20.dp).clip(RoundedCornerShape(50)).background(theme.rich), Alignment.Center) { Glyph(Icon.CHECK, c(theme.onFill), 13) }
                        Text(text, Modifier.padding(start = 12.dp), c(theme.text), fontSize = 15.sp, lineHeight = 21.sp)
                    } else Text(text, Modifier.padding(top = 4.dp, bottom = 9.dp), c(theme.text), fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (status.isNotEmpty()) Text(status, Modifier.padding(6.dp, 8.dp, 6.dp, 0.dp), c(theme.text), fontSize = 14.sp)
            if (downloading) Box(Modifier.padding(6.dp, 10.dp, 6.dp, 0.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(c(theme.specialKey))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(2, 100) / 100f).clip(RoundedCornerShape(50)).background(theme.rich))
            }
            Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
                Action("Later", Modifier.weight(1f), main = false, onClick = onLater)
                Action(when { downloading -> "Cancel $progress%"; busy -> "Checking…"; ready -> "Install"; else -> "Download" }, Modifier.weight(1.6f), enabled = !busy || downloading, onClick = onDownload)
            }
        }
    }
}

@Composable
private fun Version(name: String, new: Boolean) = Box(Modifier.clip(RoundedCornerShape(50)).background(if (new) Color.White else Color.White.copy(alpha = 0.16f)).padding(13.dp, 5.dp)) {
    Text(name, color = if (new) c(glass.deep) else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
}
