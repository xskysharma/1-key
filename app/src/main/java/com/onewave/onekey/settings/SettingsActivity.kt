package com.onewave.onekey.settings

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.keyboard.Icon
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {
    val prefs by lazy { Prefs(this) }
    /** Goes up when a choice changes something that is drawn elsewhere on the page. */
    var changes by mutableIntStateOf(0)
    var tab by mutableIntStateOf(0)
    /** The section showing inside a tab. */
    var part by mutableIntStateOf(0)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        com.onewave.onekey.integration.SystemActions.register(this)
        tab = (state?.getInt("tab") ?: 0).coerceIn(0, 4)
        part = (state?.getInt("part") ?: 0).coerceIn(0, SettingsIndex.parts[tab].lastIndex.coerceAtLeast(0))
        if (state == null) open(intent)
        setContent {
            changes
            val theme = currentTheme(this, prefs)
            LaunchedEffect(theme.dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (theme.dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
            }
            CompositionLocalProvider(LocalGlass provides theme, androidx.compose.material3.LocalTextStyle provides androidx.compose.ui.text.TextStyle(fontFamily = Figtree), LocalClock provides rememberClock(prefs.animations && !prefs.setUp)) { if (prefs.setUp) { Screen(); UpdateOverlay() } else Backdrop { Welcome() } }
        }
    }

    override fun onSaveInstanceState(state: Bundle) { super.onSaveInstanceState(state); state.putInt("tab", tab); state.putInt("part", part) }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); open(intent) }
    override fun onResume() { super.onResume(); changes++ }

    private fun open(intent: Intent) {
        when (intent.getStringExtra("page")) { "update" -> { tab = 0; part = 0; AppUpdates.sheet = true; AppUpdates.check(applicationContext, true) }; "themes" -> { tab = 1; part = 0 }; "keys" -> { tab = 1; part = 2 }; "android" -> { tab = 3; part = 4 }; "shortcuts" -> { tab = 2; part = 4 }; "tools" -> { tab = 3; part = 0 }; "emoji" -> { tab = 1; part = 4 }; "" -> { tab = 0; part = 0 } }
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

private val TABS = listOf(Icon.KEYBOARD to "Home", Icon.THEME to "Look", Icon.EDIT to "Typing", Icon.TOOLS to "Tools", Icon.INFO to "About")

@Composable
private fun SettingsActivity.Screen() {
    val selected = tab.coerceIn(0, TABS.lastIndex)
    val sections = SettingsIndex.parts[selected]
    val section = part.coerceIn(0, sections.lastIndex.coerceAtLeast(0))
    val positions = rememberSaveable { IntArray(32) }
    val pageId = selected * 6 + section
    val pageScroll = key(pageId) { rememberScrollState(positions[pageId]) }
    androidx.compose.runtime.DisposableEffect(pageId) {
        onDispose { positions[pageId] = pageScroll.value }
    }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    fun closeSearch() { searching = false; query = "" }
    fun navigate(to: Int, sub: Int = 0) { closeSearch(); tab = to; part = sub }
    BackHandler(searching || selected != 0) {
        if (searching) closeSearch() else navigate(0)
    }

    // Static satin wash; no screen-sized blur, GPU readback or per-frame background animation.
    val base = c(glass.solidBack)
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
        androidx.compose.ui.graphics.lerp(base, c(glass.accent), if (glass.dark) 0.055f else 0.035f), base
    ))).statusBarsPadding().navigationBarsPadding().imePadding()) {
        val wide = maxWidth >= 720.dp && maxHeight >= 380.dp
        val compact = maxHeight < 460.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
            if (wide) {
                Column(Modifier.width(192.dp).fillMaxHeight().padding(start = 16.dp, end = 12.dp, top = 18.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1-key", Modifier.padding(12.dp, 10.dp), color = c(glass.text), fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    TABS.forEachIndexed { n, (icon, title) ->
                        NavItem(icon, title, selected == n && !searching, Modifier.fillMaxWidth(), true) { navigate(n) }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight().widthIn(max = 760.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (compact) 4.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (searching || selected != 0) {
                        HeaderButton(Icon.BACK, "Back") { if (searching) closeSearch() else navigate(0) }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (searching) "Search settings" else if (sections.isNotEmpty()) sections[section] else if (selected == 0) "Keyboard settings" else "About 1-key",
                            Modifier.semantics { heading() }, color = c(glass.text), fontSize = if (compact) 22.sp else 27.sp,
                            fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (!searching && AppUpdates.release != null && !compact)
                        HeaderButton(Icon.DOWNLOAD, "View software update") { AppUpdates.sheet = true }
                    if (!searching) HeaderButton(Icon.SEARCH, "Search settings") { searching = true }
                }
                if (searching) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                        Field(query, "Find emoji, haptics, themes…") { query = it }
                        Spacer(Modifier.height(12.dp))
                        val found = remember(query) { SettingsIndex.search(query) }
                        if (found.isEmpty()) Text("No matching settings", Modifier.padding(12.dp), c(glass.hint), fontSize = 15.sp)
                        else Card { found.forEach { target -> Line(null, target.title, target.description, { navigate(target.tab, target.part) }) } }
                        Spacer(Modifier.height(16.dp))
                    }
                } else {
                    if (sections.isNotEmpty()) {
                        val strip = rememberLazyListState(initialFirstVisibleItemIndex = section)
                        LaunchedEffect(selected, section) {
                            if (strip.layoutInfo.visibleItemsInfo.none { it.index == section }) strip.scrollToItem(section)
                        }
                        LazyRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), state = strip,
                            contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(sections) { n, label ->
                                val on = section == n
                                val shape = RoundedCornerShape(16.dp)
                                Box(Modifier.clip(shape).background(c(if (on) glass.fill else glass.key))
                                    .border(1.dp, c(glass.edge).copy(alpha = 0.35f), shape)
                                    .clickable(role = Role.RadioButton) { part = n }.semantics { this.selected = on }
                                    .heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp), Alignment.Center) {
                                    Text(label, color = c(if (on) glass.onFill else glass.text), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                    key(selected, section) {
                        val scroll = pageScroll
                        val scope = rememberCoroutineScope()
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Column(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                                changes
                                Spacer(Modifier.height(8.dp))
                                // Scrolls with the controls instead of permanently blocking half the screen.
                                if (selected == 1 && section != 1 && section != 4 && !compact) {
                                    LiveKeyboard(Modifier.padding(bottom = 12.dp))
                                }
                                when (selected) {
                                    0 -> HomePage()
                                    1 -> LookPage(section)
                                    2 -> TypingPage(section) { scope.launch { scroll.animateScrollTo(0) } }
                                    3 -> ToolsPage(section)
                                    else -> AboutPage()
                                }
                                Spacer(Modifier.height(20.dp))
                            }
                        }
                    }
                }
                if (!wide && !(compact && searching)) {
                    // Reachable thumb dock, no transparent overlay on top of controls.
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().widthIn(max = 620.dp)
                        .clip(RoundedCornerShape(24.dp)).background(c(glass.solid))
                        .border(1.dp, c(glass.edge).copy(alpha = 0.55f), RoundedCornerShape(24.dp)).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TABS.forEachIndexed { n, (icon, label) ->
                            NavItem(icon, label, selected == n && !searching, Modifier.weight(1f), false) { navigate(n) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderButton(icon: Icon, label: String, action: () -> Unit) {
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(c(glass.key))
        .clickable(role = Role.Button, onClickLabel = label, onClick = action)
        .semantics { contentDescription = label }, Alignment.Center) {
        Glyph(icon, c(glass.text), 23)
    }
}

@Composable
private fun NavItem(icon: Icon, label: String, current: Boolean, modifier: Modifier, rail: Boolean, action: () -> Unit) {
    val ink = c(if (current) glass.onFill else glass.text)
    val shape = RoundedCornerShape(19.dp)
    val frame = modifier.heightIn(min = 52.dp).clip(shape)
        .background(c(if (current) glass.fill else glass.solid).copy(alpha = if (current) 1f else 0f))
        .clickable(role = Role.Tab, onClick = action).semantics { selected = current }.padding(5.dp)
    if (rail) Row(frame.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Glyph(icon, ink, 23)
        Text(label, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    } else Column(frame, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Glyph(icon, ink, 21)
        Text(label, color = ink, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
