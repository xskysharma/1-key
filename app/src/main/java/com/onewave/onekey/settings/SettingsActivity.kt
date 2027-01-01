package com.onewave.onekey.settings

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.keyboard.Icon

class SettingsActivity : ComponentActivity() {
    val prefs by lazy { Prefs(this) }
    /** Goes up when a choice changes something that is drawn elsewhere on the page. */
    var changes by mutableIntStateOf(0)
    var tab by mutableIntStateOf(0)
    /** Set when About asks the home page to look for an update. */
    var checkNow = false

    /** The section showing inside a tab. */
    var part by mutableIntStateOf(0)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        tab = state?.getInt("tab") ?: 0
        part = state?.getInt("part") ?: 0
        if (state == null) open(intent)
        setContent {
            changes
            val theme = currentTheme(this, prefs)
            LaunchedEffect(theme.dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (theme.dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
            }
            CompositionLocalProvider(LocalGlass provides theme, androidx.compose.material3.LocalTextStyle provides androidx.compose.ui.text.TextStyle(fontFamily = Figtree), LocalClock provides rememberClock(prefs.animations)) { if (prefs.setUp) Screen() else Backdrop { Welcome() } }
        }
    }

    override fun onSaveInstanceState(state: Bundle) { super.onSaveInstanceState(state); state.putInt("tab", tab); state.putInt("part", part) }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); open(intent) }
    override fun onResume() { super.onResume(); changes++ }

    private fun open(intent: Intent) {
        when (intent.getStringExtra("page")) { "themes" -> { tab = 1; part = 0 }; "shortcuts" -> { tab = 2; part = 3 }; "tools" -> { tab = 3; part = 0 }; "" -> { tab = 0; part = 0 } }
    }

    /** Coming back from an Android dialog can change what is set up. */
    override fun onWindowFocusChanged(focus: Boolean) { super.onWindowFocusChanged(focus); if (focus) changes++ }

    fun say(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    fun visit(link: String) = try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
    } catch (e: ActivityNotFoundException) {
        say("No browser is installed")
    }
}

private val PARTS = listOf(emptyList(), listOf("Colour", "Scene", "Keys", "Place"), listOf("Languages", "Writing", "Touch", "Words"), listOf("Translate", "Offline", "Voice", "More"), emptyList())
private val TABS = listOf(Icon.KEYBOARD to "Home", Icon.THEME to "Look", Icon.EDIT to "Typing", Icon.TOOLS to "Tools", Icon.INFO to "About")


/** Cards that scroll under the title fade out instead of being cut. */
private fun Modifier.fadeTop(scroll: androidx.compose.foundation.ScrollState) = graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val soft = minOf(scroll.value.toFloat(), 26.dp.toPx())
    if (soft > 0) drawRect(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.graphics.Color.Black), 0f, soft), size = androidx.compose.ui.geometry.Size(size.width, soft), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
}

/**
 * Every section is a page that follows the finger. A swipe goes through the
 * parts of a section first and then on to the next one, so a person can
 * reach all of settings without lifting the thumb to a button.
 */
@Composable
private fun SettingsActivity.Screen() {
    val page = rememberGraphicsLayer()
    val sections = rememberPagerState(tab) { TABS.size }
    val parts = PARTS.mapIndexed { i, names -> rememberPagerState(if (i == tab) part else 0) { maxOf(1, names.size) } }
    // A button, the Back key or a link asked for a page.
    LaunchedEffect(tab, part) {
        if (sections.currentPage != tab) {
            parts[tab].requestScrollToPage(part)
            sections.animateScrollToPage(tab, animationSpec = spring(0.9f, 380f))
        } else if (parts[tab].currentPage != part) parts[tab].animateScrollToPage(part, animationSpec = spring(0.9f, 380f))
    }
    // A finger moved the pages. Remember where they came to rest.
    LaunchedEffect(Unit) {
        snapshotFlow { if (sections.isScrollInProgress || parts.any { it.isScrollInProgress }) null else sections.currentPage to parts[sections.currentPage].currentPage }.collect { rest ->
            if (rest == null) return@collect
            tab = rest.first
            part = rest.second
            // Going on starts the next section at its first part. Going back enters the one before at its last.
            parts.forEachIndexed { i, state -> if (i != tab) state.requestScrollToPage(if (i < tab) state.pageCount - 1 else 0) }
        }
    }
    BackHandler(tab != 0) { part = 0; tab = 0 }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().drawWithContent {
            page.record { this@drawWithContent.drawContent() }
            drawLayer(page)
        }) {
            Backdrop {
                HorizontalPager(sections, Modifier.fillMaxSize().imePadding().statusBarsPadding(), key = { it }) { shown ->
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        val inside = parts[shown]
                        // A swipe that starts on the title or the preview goes through the parts too.
                        val swipe = Modifier.scrollable(inside, Orientation.Horizontal, reverseDirection = LocalLayoutDirection.current == LayoutDirection.Ltr, flingBehavior = PagerDefaults.flingBehavior(inside))
                        Column(swipe.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            val compact = LocalConfiguration.current.screenHeightDp < 500
                            Row(
                                Modifier.widthIn(max = 652.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = if (compact) 2.dp else 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (shown != 0) androidx.compose.material3.IconButton(onClick = { part = 0; tab = 0 }) {
                                    Box(Modifier.semantics { contentDescription = "Back to keyboard settings" }) { Glyph(Icon.BACK, c(glass.text)) }
                                }
                                val title = when (shown) {
                                    0 -> "1-key settings"
                                    1 -> listOf("Theme", "Background", "Keys and layout", "Position")[inside.currentPage]
                                    2 -> listOf("Languages", "Corrections and suggestions", "Glide and feedback", "Personal dictionary")[inside.currentPage]
                                    3 -> listOf("Translation", "Offline tools", "Voice typing", "More tools")[inside.currentPage]
                                    else -> "About 1-key"
                                }
                                Text(title, Modifier.weight(1f).semantics { heading() }, c(glass.text),
                                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(16.sp, if (compact) 21.sp else 26.sp, 0.5.sp),
                                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            }
                            val wide = Modifier.widthIn(max = 652.dp).padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                            // On a short screen the preview would leave no room for the choices.
                            if (shown == 1 && LocalConfiguration.current.screenHeightDp >= 650) LiveKeyboard(wide)
                            if (PARTS[shown].isNotEmpty()) Choice(PARTS[shown].mapIndexed { i, name -> i.toString() to name }, inside.currentPage.toString(), wide, { inside.currentPage + inside.currentPageOffsetFraction }) { part = it.toInt() }
                        }
                        HorizontalPager(inside, Modifier.weight(1f), key = { it }) { shownPart ->
                            val scroll = rememberScrollState()
                            Column(Modifier.fillMaxSize().fadeTop(scroll).padding(horizontal = 16.dp).verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
                                Column(Modifier.widthIn(max = 620.dp).fillMaxWidth()) {
                                    changes
                                    when (shown) { 0 -> HomePage(); 1 -> LookPage(shownPart); 2 -> TypingPage(shownPart); 3 -> ToolsPage(shownPart); else -> AboutPage() }
                                    Spacer(Modifier.navigationBarsPadding().height(112.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        // The page melts away under the glass bar, so nothing half shown sits around it.
        val base = androidx.compose.ui.graphics.Color(glass.solidBack)
        Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(132.dp).drawBehind { drawRect(Brush.verticalGradient(0f to base.copy(alpha = 0f), 0.62f to base.copy(alpha = 0.9f), 1f to base)) })
        GlassNav(TABS, sections.currentPage, { sections.currentPage + sections.currentPageOffsetFraction }, page, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp).widthIn(max = 520.dp)) { part = 0; tab = it }
    }
}
