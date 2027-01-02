package com.onewave.onekey.settings

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.BuildConfig
import com.onewave.onekey.R
import com.onewave.onekey.data.Secrets
import com.onewave.onekey.data.Shortcuts
import com.onewave.onekey.data.SnippetRules
import com.onewave.onekey.engine.OfflineModels
import com.onewave.onekey.engine.Service
import com.onewave.onekey.engine.Tongues
import com.onewave.onekey.engine.VoiceModels
import com.onewave.onekey.ime.OneKeyService
import com.onewave.onekey.keyboard.Colours
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.keyboard.KeyboardTheme
import com.onewave.onekey.keyboard.Language
import com.onewave.onekey.keyboard.Photo
import com.onewave.onekey.keyboard.Scene
import com.onewave.onekey.net.Updater
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Field(value: String, hint: String, modifier: Modifier = Modifier, secret: Boolean = false, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    BasicTextField(
        value, onChange, modifier.fillMaxWidth(), textStyle = TextStyle(c(glass.text), fontSize = 16.sp, fontFamily = Figtree), cursorBrush = SolidColor(c(glass.accent)),
        keyboardOptions = if (secret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        decorationBox = { inner ->
            Box(Modifier.clip(shape).background(c(glass.specialKey)).border(1.dp, c(glass.hint).copy(alpha = 0.45f), shape).padding(16.dp, 14.dp)) {
                if (value.isEmpty()) Text(hint, color = c(glass.hint), fontSize = 16.sp)
                inner()
            }
        },
    )
}

// Home --------------------------------------------------------------------

@Composable
@androidx.compose.runtime.NonSkippableComposable // The saved choices they show are not parameters.
fun SettingsActivity.HomePage() {
    val manager = getSystemService(InputMethodManager::class.java)
    val enabled = manager.enabledInputMethodList.any { it.packageName == packageName }
    val chosen = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty().startsWith("$packageName/")
    if (!enabled || !chosen) {
        Spacer(Modifier.height(12.dp))
        Card {
            Line(Icon.KEYBOARD, if (enabled) "Choose 1-key" else "Turn on 1-key", if (enabled) "Make it the keyboard that opens everywhere." else "One tap in the Android list.") {
                Action(if (enabled) "Choose" else "Turn on") { if (enabled) manager.showInputMethodPicker() else startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            }
        }
    }
    Heading("Personalise")
    Card {
        Line(Icon.THEME, "Appearance", "Finishes, colours and typography", onClick = { part = 0; tab = 1 })
        Line(Icon.KEYBOARD, "Typing experience", "Corrections, predictions and gestures", onClick = { part = 1; tab = 2 })
        Line(Icon.GLOBE, "Languages", prefs.languageList().joinToString { Language.find(it).name }, onClick = { part = 0; tab = 2 })
        Line(Icon.EDIT, "Layout & position", "Height, one hand, floating or split", onClick = { part = 3; tab = 1 })
        Line(Icon.EMOJI, "Emoji & GIFs", "Appearance, density and history", onClick = { part = 4; tab = 1 })
    }
    Heading("Work smarter")
    Card {
        Line(Icon.GRAMMAR, "Intelligence", "Corrections and writing suggestions", onClick = { part = 1; tab = 2 })
        Line(Icon.MIC, "Voice typing", "Offline dictation and punctuation", onClick = { part = 2; tab = 3 })
        Line(Icon.TRANSLATE, "Translate", Service.find(prefs.translateService).label, onClick = { part = 0; tab = 3 })
        Line(Icon.SHORTCUT, "Productivity", "Snippets, quicklinks and templates", onClick = { part = 4; tab = 2 })
        Line(Icon.CLIPBOARD, "Clipboard & toolbar", "History, Markdown and shortcuts", onClick = { part = 3; tab = 3 })
        Line(Icon.OPEN, "Android integration", "Selected text, sharing and Quick Settings", onClick = { part = 4; tab = 3 })
    }
    Heading("Privacy and storage")
    Card {
        Line(Icon.LOCK, "Privacy & personal dictionary", if (prefs.incognito) "Incognito is on" else "Learning and private data", onClick = { part = 3; tab = 2 })
        Line(Icon.DOWNLOAD, "Offline languages", "Manage downloaded translation models", onClick = { part = 1; tab = 3 })
    }
    Heading("Try it")
    var trial by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().liquid(26).padding(12.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text("Your keyboard", color = c(glass.text), fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text(if (chosen) "Ready to type" else "Preview your layout", color = c(glass.hint), fontSize = 13.sp)
            }
            Action("Customise", main = false) { tab = 1; part = 0 }
        }
        LiveKeyboard()
        Field(trial, "Try typing here") { trial = it }
    }
    Heading("Quick controls")
    Tiles {
        fun set(change: () -> Unit) { change(); changes++ }
        Toggle(Icon.INCOGNITO, "Incognito", "Pause word learning and clipboard history.", prefs.incognito) { set { prefs.incognito = it } }
        Toggle(Icon.GRAMMAR, "Grammar fixes", "Offered when you pause.", prefs.liveGrammar) { set { prefs.liveGrammar = it } }
        Toggle(Icon.SOUND, "Key sounds", "A soft click on each press.", value = prefs.sound) { set { prefs.sound = it } }
        Toggle(Icon.NUMBERS, "Number row", value = prefs.numberRow) { set { prefs.numberRow = it } }
    }
    Heading("Updates")
    Updates()
}

@Composable
private fun SettingsActivity.Updates() {
    val release = AppUpdates.release
    val status = AppUpdates.status
    val busy = AppUpdates.busy
    var automatic by remember { mutableStateOf(prefs.updateChecks) }
    val deep = c(glass.deep)
    val clock = LocalClock.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).drawBehind {
            drawRect(Brush.linearGradient(listOf(deep, androidx.compose.ui.graphics.lerp(deep, Color.Black, 0.42f))))
            // Rings of light turn slowly in the corner. They stay faint, so the words are always clear.
            for (i in 1..4) drawCircle(Color.White.copy(alpha = 0.07f), size.width * (0.13f * i + 0.012f * kotlin.math.sin(clock.floatValue * 0.8f + i)), androidx.compose.ui.geometry.Offset(size.width * 0.94f, size.width * 0.06f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        }.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp)).padding(vertical = 6.dp),
    ) {
        Row(Modifier.padding(18.dp, 14.dp, 18.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(58.dp).clip(RoundedCornerShape(17.dp)))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text("Updates", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                val last = if (prefs.lastUpdateCheck == 0L) "" else ", checked ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(prefs.lastUpdateCheck))}"
                Text("Version ${BuildConfig.VERSION_NAME}$last", color = Color.White, fontSize = 13.sp)
            }
        }
        if (status.isNotEmpty()) Text(status, Modifier.padding(horizontal = 18.dp, vertical = 4.dp), Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        val found = release
        Row(Modifier.padding(12.dp, 2.dp, 12.dp, 6.dp), Arrangement.spacedBy(10.dp)) {
            OnColour(if (found != null) "See what\u2019s new" else "Check now", Modifier.weight(1f), solid = true, enabled = !busy) { if (found != null) AppUpdates.sheet = true else AppUpdates.check(applicationContext, true) }
            OnColour(if (automatic) "Auto check on" else "Auto check off", Modifier.weight(1f), solid = false) { automatic = !automatic; prefs.updateChecks = automatic }
        }
    }
}

/** A button for the coloured card: white, or a white outline. */
@Composable
private fun OnColour(label: String, modifier: Modifier, solid: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.heightIn(min = 46.dp).clip(shape).background(if (solid) Color.White else Color.Transparent).border(1.dp, Color.White.copy(alpha = 0.6f), shape)
            .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        Alignment.Center,
    ) { Text(label, color = if (solid) c(glass.deep) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

// Look --------------------------------------------------------------------

@Composable
@androidx.compose.runtime.NonSkippableComposable // The saved choices they show are not parameters.
fun SettingsActivity.LookPage(part: Int) {
    fun set(change: () -> Unit) { change(); changes++ }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) set { if (savePhoto(uri)) { prefs.photo = true; prefs.scene = "" } else say("This picture could not be opened") }
    }
    when (part) {
        0 -> {
            Choice(listOf("system" to "Automatic", "light" to "Light", "dark" to "Dark"), prefs.brightness) { set { prefs.brightness = it } }
            Spacer(Modifier.height(12.dp))
            val dark = glass.dark
            Choice(listOf("satin" to "Satin", "glass" to "Glass"), prefs.keyMaterial) { set { prefs.keyMaterial = it } }
            Spacer(Modifier.height(12.dp))
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = when { maxWidth >= 520.dp -> 3; maxWidth < 282.dp || resources.configuration.fontScale >= 1.6f -> 1; else -> 2 }
                val themes = KeyboardTheme.all.map { pair ->
                    (if (dark) pair.first else pair.second).let { if (prefs.keyMaterial == "satin") it.asSatin() else it }.let { if (prefs.oledBlack) it.onBlack() else it }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    themes.chunked(columns).forEach { line ->
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                            for (theme in line) ThemeTile(theme, !prefs.wallpaperColours && theme.name == prefs.accent, Modifier.weight(1f)) { set { prefs.accent = theme.name; prefs.wallpaperColours = false } }
                            repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Tiles {
                Toggle(Icon.THEME, "OLED black", "Pure black background in dark mode. Turn off photos and scenes for a solid background.", prefs.oledBlack) { set { prefs.oledBlack = it } }
                Toggle(Icon.THEME, "Your own colour", "Any shade, always easy to read.", prefs.accent == "Custom" && !prefs.wallpaperColours) { on -> set { prefs.accent = if (on) "Custom" else "Royal"; prefs.wallpaperColours = false } }
                if (Build.VERSION.SDK_INT >= 31) Toggle(Icon.SPARK, "Match wallpaper", "Follows your home screen.", prefs.wallpaperColours) { set { prefs.wallpaperColours = it } }
                if (prefs.accent == "Custom" && !prefs.wallpaperColours) Slide("Shade", prefs.hue, 0..355, "\u00B0") { set { prefs.hue = it } }
            }
        }
        1 -> {
            Scene.entries.chunked(3).forEach { row ->
                Row(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
                    for (scene in row) SceneTile(scene, prefs.photo && prefs.scene == scene.name, Modifier.weight(1f)) {
                        set {
                            if (prefs.photo && prefs.scene == scene.name) { prefs.photo = false; prefs.scene = "" } else {
                                Photo.file(this@LookPage).outputStream().use { scene.draw(1200, 860).compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
                                prefs.scene = scene.name
                                prefs.photo = true
                            }
                        }
                    }
                }
            }
            Tiles {
                Toggle(Icon.STICKER, "My own photo", "Every key stays clear on any picture.", prefs.photo && prefs.scene.isEmpty()) { on ->
                    if (on) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else set { prefs.photo = false; Photo.file(this@LookPage).delete() }
                }
                if (prefs.photo) Slide("Background tint", prefs.photoDim, 0..100, "%") { set { prefs.photoDim = it } }
            }
        }
        2 -> Tiles {
            Heading("Key lettering")
            Choice(listOf("system" to "Device font", "figtree" to "Figtree"), if (prefs.bundledFont) "figtree" else "system") { set { prefs.bundledFont = it == "figtree" } }
            Slide("Letter size", prefs.letterSize, 80..120, "%") { set { prefs.letterSize = it } }
            Slide("Keyboard height", prefs.height, 80..140, "%") { set { prefs.height = it } }
            Heading("Keys")
            Toggle(Icon.NUMBERS, "Number row", "Always above the letters.", prefs.numberRow) { set { prefs.numberRow = it } }
            Heading("Keycap finish")
            Choice(listOf("satin" to "Satin texture", "glass" to "Glass"), prefs.keyMaterial) { set { prefs.keyMaterial = it } }
            Toggle(Icon.KEYBOARD, "Key shapes", "Show a background behind each letter.", prefs.keyBorders) { set { prefs.keyBorders = it } }
            Toggle(Icon.SYMBOL, "Symbol hints", "Touch and hold a letter to type its symbol.", prefs.holdSymbols) { set { prefs.holdSymbols = it; if (!it) prefs.flickSymbols = false } }
            Heading("Punctuation")
            Toggle(Icon.EDIT, "Comma key", "Next to the space bar.", value = prefs.commaKey) { set { prefs.commaKey = it } }
            Toggle(Icon.EDIT, "Full stop key", "Next to the space bar.", value = prefs.periodKey) { set { prefs.periodKey = it } }
            Heading("Feedback")
            Toggle(Icon.UP, "Letter pop-up", "Shows what you press.", prefs.preview) { set { prefs.preview = it } }
            Toggle(Icon.SPARK, "Smooth motion", value = prefs.animations) { set { prefs.animations = it } }
        }
        4 -> EmojiSettings()
        else -> {
            Choice(listOf("full" to "Full", "left" to "Left", "right" to "Right", "floating" to "Float"), prefs.mode) { set { prefs.mode = it } }
            Spacer(Modifier.height(12.dp))
            Tiles { Toggle(Icon.FLOAT, "Split when wide", "For foldables, tablets and landscape.", prefs.splitOnWide) { set { prefs.splitOnWide = it } } }
        }
    }
}

@Composable
private fun SettingsActivity.EmojiSettings() {
    fun set(change: () -> Unit) { change(); changes++ }
    Heading("GIF search")
    Tiles {
        Toggle(Icon.GIF, "Search GifSnap online", "Only submitted searches leave this device. Incognito keeps search offline.", prefs.onlineGifs) { set { prefs.onlineGifs = it } }
    }
    Heading("Emoji appearance")
    val store = remember { com.onewave.onekey.data.EmojiStore(applicationContext) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ready = withContext(Dispatchers.IO) { runCatching { store.load(); true }.getOrDefault(false) } }
    val size = if (prefs.emojiDensity == "large") 38 else if (prefs.emojiDensity == "compact") 28 else 33
    val style = prefs.emojiStyle
    Card {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            listOf("😊", "😂", "🥰", "🔥", "👍").forEach { face ->
                val bitmap = remember(ready, style, face) { if (ready) store.find(face)?.let(store::picture) else null }
                if (bitmap != null) Image(bitmap.asImageBitmap(), face, Modifier.size(size.dp))
                else Text(face, fontSize = size.sp)
            }
        }
        Text("Choose the artwork inside 1-key. Other apps display emoji using their own fonts.", Modifier.padding(horizontal = 16.dp, vertical = 6.dp), c(glass.hint), fontSize = 13.sp)
    }
    Spacer(Modifier.height(8.dp))
    Choice(listOf("artwork" to "3D artwork", "device" to "Device emoji"), prefs.emojiStyle) { set { prefs.emojiStyle = it } }
    Heading("Grid density")
    Choice(listOf("compact" to "Compact", "balanced" to "Balanced", "large" to "Large"), prefs.emojiDensity) { set { prefs.emojiDensity = it } }
    Heading("Typing")
    Tiles {
        Toggle(Icon.EMOJI, "Emoji key", "Open emoji with one tap.", prefs.emojiKey) { set { prefs.emojiKey = it } }
        Toggle(Icon.EMOJI, "Emoji row", "Recent emoji above the keys.", prefs.emojiRow) { set { prefs.emojiRow = it } }
        if (prefs.emojiRow) Slide("Emoji per row", prefs.emojiCount, 6..10, "", 1) { set { prefs.emojiCount = it } }
        Toggle(Icon.SPARK, "Emoji suggestions", "Suggest relevant emoji as you type.", prefs.emojiSuggestions) { set { prefs.emojiSuggestions = it } }
    }
    Heading("History & skin tones")
    var confirm by remember { mutableStateOf(false) }
    Card {
        Line(Icon.CLOCK, "Clear recent emoji", "Remove your local emoji history.", { confirm = true })
        Line(Icon.PERSON, "Reset skin tones", "Restore the default tones.", { set { prefs.skinTones = "" }; say("Skin tones reset") })
    }
    if (confirm) androidx.compose.material3.AlertDialog(
        containerColor = c(glass.solid),
        onDismissRequest = { confirm = false }, title = { Text("Clear recent emoji?") },
        text = { Text("This cannot be undone.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { set { prefs.recentEmoji = "" }; confirm = false }) { Text("Clear") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}

/** A compact miniature of the actual key material rather than an abstract colour dot. */
@Composable
private fun ThemeTile(theme: KeyboardTheme, chosen: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.clip(shape).background(c(glass.solid))
        .border(if (chosen) 2.dp else 1.dp, c(if (chosen) glass.accent else glass.edge), shape)
        .clickable(role = Role.RadioButton, onClick = onPick).semantics { selected = chosen }
        .padding(9.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(13.dp)).background(c(theme.solidBack))
            .drawBehind {
                val gap = size.width * 0.025f
                val w = (size.width - gap * 11f) / 10f
                val h = (size.height - gap * 5f) / 4f
                val radius = androidx.compose.ui.geometry.CornerRadius(w * 0.23f)
                for (row in 0..2) {
                    val n = 10 - row
                    val x = (size.width - (w * n + gap * (n - 1))) / 2f
                    for (i in 0 until n) drawRoundRect(c(Colours.over(theme.key, theme.solidBack)),
                        androidx.compose.ui.geometry.Offset(x + i * (w + gap), gap + row * (h + gap)),
                        androidx.compose.ui.geometry.Size(w, h), radius)
                }
                val y = gap + 3 * (h + gap)
                drawRoundRect(c(Colours.over(theme.specialKey, theme.solidBack)), androidx.compose.ui.geometry.Offset(gap, y), androidx.compose.ui.geometry.Size(w * 2 + gap, h), radius)
                drawRoundRect(c(Colours.over(theme.key, theme.solidBack)), androidx.compose.ui.geometry.Offset(w * 2 + gap * 3, y), androidx.compose.ui.geometry.Size(w * 5 + gap * 4, h), radius)
                drawRoundRect(c(theme.fill), androidx.compose.ui.geometry.Offset(size.width - w * 2 - gap * 2, y), androidx.compose.ui.geometry.Size(w * 2 + gap, h), radius)
            })
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(theme.name, Modifier.weight(1f), c(glass.text), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (chosen) Glyph(Icon.CHECK, c(glass.accent), 20)
        }
    }
}

private fun SettingsActivity.savePhoto(uri: Uri): Boolean = runCatching {
    val picture = if (Build.VERSION.SDK_INT >= 28) android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        val scale = 1600f / maxOf(info.size.width, info.size.height)
        if (scale < 1) decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
    } else contentResolver.openInputStream(uri).use { android.graphics.BitmapFactory.decodeStream(it) }
    Photo.file(this).outputStream().use { picture!!.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
}.getOrDefault(false)

@Composable
private fun SceneTile(scene: Scene, chosen: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val picture = remember(scene) { scene.draw(300, 200).asImageBitmap() }
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.clip(shape).clickable(role = Role.RadioButton, onClick = onPick).semantics { selected = chosen }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(74.dp).clip(shape).border(if (chosen) 2.5.dp else 1.dp, if (chosen) c(glass.accent) else c(glass.hint).copy(alpha = 0.35f), shape), Alignment.Center) {
            Image(picture, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            if (chosen) Box(Modifier.size(30.dp).clip(RoundedCornerShape(50)).background(c(glass.fill)), Alignment.Center) { Glyph(Icon.CHECK, c(glass.onFill), 18) }
        }
        Text(scene.label, Modifier.padding(4.dp), c(glass.text), fontSize = 12.sp, maxLines = 1)
    }
}

/** A letter each language is known by. */
private val MARKS = mapOf("en-hi" to "A\u0905", "en" to "A", "hi" to "\u0905", "bn" to "\u0985", "zh" to "\u4E2D", "ja" to "\u3042", "ar" to "\u0639", "ur" to "\u0627", "ru" to "\u042F", "ko" to "\uD55C", "mr" to "म", "te" to "త", "ta" to "த", "gu" to "ગ", "kn" to "ಕ", "ml" to "മ", "pa" to "ਪ", "ne" to "न", "el" to "Ω", "uk" to "Ї", "bg" to "Ж", "mk" to "Ѓ", "sr" to "Ђ", "fa" to "پ", "he" to "א")

// Typing ------------------------------------------------------------------

@Composable
@androidx.compose.runtime.NonSkippableComposable // The saved choices they show are not parameters.
fun SettingsActivity.TypingPage(part: Int, onEditSnippet: () -> Unit = {}) {
    fun set(change: () -> Unit) { change(); changes++ }
    val chosen = prefs.languageList()
    val contacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> set { prefs.contacts = ok } }
    when (part) {
        0 -> {
            var wanted by remember { mutableStateOf("") }
            // The ones in use come first. The order is fixed while the page is open, so nothing jumps under a finger.
            val inOrder = remember { Language.all.sortedBy { it.code !in chosen } }
            val shown = inOrder.filter { wanted.isBlank() || it.name.contains(wanted.trim(), true) || it.english.contains(wanted.trim(), true) }
            Text("Hold Space or tap the globe. Choose Banglish for Bengali suggestions, ABC → Marathi for Roman typing, or a native layout.", Modifier.padding(8.dp), c(glass.hint), fontSize = 14.sp, lineHeight = 20.sp)
            Field(wanted, "Find one of ${Language.all.size} languages") { wanted = it }
            Spacer(Modifier.height(12.dp))
            if (shown.isEmpty()) Text("No language with that name yet.", Modifier.padding(6.dp), c(glass.hint), fontSize = 14.sp)
            Tiles {
                for (language in shown) Toggle(Icon.GLOBE, language.name, if (language.code == "en-hi") "Both at once, no switching." else language.english.takeIf { it != language.name } ?: "On its own.", language.code in chosen, mark = MARKS[language.code] ?: language.code.take(2).uppercase()) { on ->
                    val next = if (on) chosen + language.code else chosen - language.code
                    if (next.isEmpty()) say("Keep at least one language") else set {
                        prefs.languages = next.joinToString(",")
                        if (prefs.language !in next) { prefs.language = next.first(); prefs.romanTarget = "" }
                    }
                }
            }
        }
        1 -> Tiles {
            Toggle(Icon.CHECK, "Correct mistakes", "Press Delete to undo the last correction.", prefs.autocorrect) { set { prefs.autocorrect = it } }
            if (prefs.autocorrect) Toggle(Icon.CHECK, "Conservative correction", "Only fix common mistakes automatically. Review other predictions with a tap.", prefs.cautiousTyping) { set { prefs.cautiousTyping = it } }
            Toggle(Icon.MARKDOWN, "Format selected text", "Show five shortcuts when you select text in an editable field.", prefs.selectionTools) { set { prefs.selectionTools = it } }
            Toggle(Icon.GRAMMAR, "Grammar fixes", "Review suggested changes before replacing your text.", prefs.liveGrammar) { set { prefs.liveGrammar = it } }
            Heading("Suggestions")
            Toggle(Icon.KEYBOARD, "App compatibility", "Allow local suggestions, grammar and glide in regular text boxes that suppress predictions. Excludes passwords, detected codes and addresses.", prefs.compatibleFields) { set { prefs.compatibleFields = it } }
            Toggle(Icon.SPARK, "Suggest words", "Up to three, above the keys.", value = prefs.suggestions) { set { prefs.suggestions = it } }
            if (prefs.suggestions) Toggle(Icon.MORE, "Next-word suggestions", "Before you type a letter.", prefs.nextWords) { set { prefs.nextWords = it } }
            Toggle(Icon.EMOJI, "Suggest emoji", "When a word has one.", value = prefs.emojiSuggestions) { set { prefs.emojiSuggestions = it } }
            Toggle(Icon.LOCK, "Filter offensive words", "Never suggested. You can still type them.", prefs.hideOffensive) { set { prefs.hideOffensive = it } }
            Toggle(Icon.PERSON, "Contact names", "Read on this phone, never saved or sent.", prefs.contacts) { on ->
                if (on && checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) contacts.launch(android.Manifest.permission.READ_CONTACTS) else set { prefs.contacts = on }
            }
            Heading("Writing shortcuts")
            Toggle(Icon.UP, "Auto-capitalisation", "Capitalise the first word of each sentence.", prefs.autocapital) { set { prefs.autocapital = it } }
            Toggle(Icon.KEYBOARD, "Double-space full stop", "Tap Space twice to insert a full stop and a space.", prefs.doubleSpace) { set { prefs.doubleSpace = it } }
            Toggle(Icon.EDIT, "Auto-space after punctuation", "Add a space before the next word.", prefs.autoSpace) { set { prefs.autoSpace = it } }
            Toggle(Icon.SYMBOL, "Back to letters", "After an apostrophe.", prefs.backToLetters) { set { prefs.backToLetters = it } }
        }
        2 -> Tiles {
            Toggle(Icon.KEYBOARD, "Adaptive touch", "Adjust nearby letter hit zones using confident taps during this session. No text saved; paused in private fields.", prefs.adaptiveTouch) { set { prefs.adaptiveTouch = it } }
            Line(Icon.EDIT, "Reset touch calibration", "Forget the current session’s finger offsets.", { OneKeyService.resetTouchCalibration(); say("Touch calibration reset") })
            Toggle(Icon.SHORTCUT, "Glide typing", "Slide from letter to letter.", prefs.glide) { set { prefs.glide = it } }
            if (prefs.glide) Toggle(Icon.SPARK, "Glide trail", "Shows your finger's path.", value = prefs.glideTrail) { set { prefs.glideTrail = it } }
            Toggle(Icon.DELETE, "Swipe on Delete", "Drag left to count words, then release to delete. Slide back to cancel. Swipe right on Delete within eight seconds to undo.", prefs.glideDelete) { set { prefs.glideDelete = it } }
            Heading("Cursor control")
            Toggle(Icon.EDIT, "TrackPoint", "Show a cursor dot on the keyboard. Hold and slide to move. Return to the centre to stop.", prefs.stick) { set { prefs.stick = it } }
            if (prefs.stick) Choice(listOf("shift" to "Above Shift", "centre" to "Centre", "delete" to "Above Delete"), prefs.stickPosition) {
                set { prefs.stickPosition = it }
            }
            Toggle(Icon.EDIT, "Slide on Space", "Moves the cursor.", prefs.glideCursor) { set { prefs.glideCursor = it } }
            Toggle(Icon.DOWN, "Flick for symbols", "Pull down on a marked key. Turning this on also shows the symbols.", prefs.flickSymbols) { set { prefs.flickSymbols = it; if (it) prefs.holdSymbols = true } }
            Heading("Key feedback")
            Toggle(Icon.SOUND, "Key sounds", "Local key clicks · respects silent mode and system volume.", value = prefs.sound) { set { prefs.sound = it }; if (it) com.onewave.onekey.keyboard.Feel(this@TypingPage, prefs).sound(com.onewave.onekey.keyboard.Kind.TEXT) }
            val feedback = remember { com.onewave.onekey.keyboard.Feel(this@TypingPage, prefs) }
            if (prefs.sound) Slide("Volume", prefs.volume, 5..100, "%") { prefs.volume = it; feedback.sound(com.onewave.onekey.keyboard.Kind.TEXT) }
            Toggle(Icon.KEYBOARD, "Device haptics", "Use the phone’s keyboard feedback. Turn off for custom strength.", prefs.systemHaptics && prefs.vibration > 0) {
                set { prefs.systemHaptics = it; if (it && prefs.vibration == 0) prefs.vibration = 65 }
            }
            if (android.os.Build.VERSION.SDK_INT >= 29 && prefs.systemHaptics && prefs.vibration > 0)
                Toggle(Icon.KEYBOARD, "Crisp click", "Use a firmer tap tuned for your phone’s vibration motor.", prefs.crispClick) {
                    set { prefs.crispClick = it }
                    if (it) feedback.previewClick()
                }
            if (!prefs.systemHaptics || prefs.vibration == 0) Slide("Vibration strength", prefs.vibration, 0..100, "%") {
                prefs.systemHaptics = false
                prefs.vibration = it
                feedback.preview()
            }
            Slide("Touch and hold duration", prefs.holdDelay, 150..700, " ms", 10) { prefs.holdDelay = it }
        }
        3 -> {
            var sure by remember { mutableStateOf(false) }
            Tiles {
                Toggle(Icon.LOCK, "Learn my style", "Kept only on this phone.", prefs.learn) { set { prefs.learn = it } }
                Toggle(Icon.INCOGNITO, "Incognito", "Pause word learning and clipboard history.", prefs.incognito) { set { prefs.incognito = it } }
                Card {
                    Line(Icon.BIN, "Forget learned words", if (sure) "This cannot be undone." else "Start again with the built-in words.") {
                        Action(if (sure) "Forget" else "Clear", main = sure) { if (sure) { OneKeyService.forgetAll(this@TypingPage); say("Learned words are gone") }; sure = !sure }
                    }
                }
            }
        }
        else -> ShortcutEditor(onEditSnippet)
    }
}

@Composable
private fun SettingsActivity.ShortcutEditor(onEdit: () -> Unit) {
    val shortcuts = remember { Shortcuts(prefs) }
    var short by remember { mutableStateOf("") }
    var full by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<String?>(null) }
    var list by remember { mutableStateOf(shortcuts.all()) }
    val valid = SnippetRules.valid(short.trim()) && full.isNotBlank() &&
        (SnippetRules.key(short) !in list || SnippetRules.key(short) == editing)
    Tiles {
        Toggle(Icon.SHORTCUT, "Live snippet suggestions", "Type ! followed by a few letters to see matching shortcuts.", prefs.snippetSuggestions) { prefs.snippetSuggestions = it; changes++ }
        Toggle(Icon.CHECK, "Expand on Space", "Exact shortcuts expand only at a word boundary.", prefs.snippetAutoExpand) { prefs.snippetAutoExpand = it; changes++ }
    }
    Heading(if (editing == null) "New snippet" else "Edit $editing")
    Card {
        Column(Modifier.padding(16.dp, 12.dp), Arrangement.spacedBy(10.dp)) {
            Text("Trigger", color = c(glass.hint), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Field(short, "e.g. !email or omw") { short = it.filterNot(Char::isWhitespace).take(SnippetRules.MAX_TRIGGER) }
            if (short.isNotEmpty() && !SnippetRules.valid(short)) Text("Use letters, digits, _ or -, optionally starting with !, ; or /.", color = c(glass.hint), fontSize = 13.sp)
            else if (SnippetRules.key(short) in list && SnippetRules.key(short) != editing) Text("This trigger is already saved.", color = c(glass.hint), fontSize = 13.sp)
            Text("Expansion", color = c(glass.hint), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text("Use {{date}} for today’s date and {{time}} for local time.", color = c(glass.hint), fontSize = 13.sp)
            Field(full, "Write a reply, address, template or link") { full = it.take(SnippetRules.MAX_BODY) }
            if (full.isNotBlank()) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c(glass.specialKey)).padding(8.dp)) {
                    Text("${short.ifBlank { "!trigger" }}  →  ${SnippetRules.preview(SnippetRules.render(full))}", color = c(glass.text), fontSize = 13.sp)
                }
            }
            Action(if (editing == null) "Save snippet" else "Save changes", Modifier.fillMaxWidth(), enabled = valid) {
                if (shortcuts.set(short, full, editing)) {
                    list = shortcuts.all(); editing = null; short = ""; full = ""; say("Snippet saved")
                }
            }
            if (editing != null) Action("Cancel editing", Modifier.fillMaxWidth(), main = false) { editing = null; short = ""; full = "" }
        }
    }
    Heading("Saved snippets · ${list.size}")
    Field(query, "Find by trigger or text") { query = it }
    val found = remember(list, query) { SnippetRules.find(list, query) }
    if (found.isEmpty()) Card {
        Line(Icon.SHORTCUT, if (list.isEmpty()) "No snippets yet" else "No matches",
            if (list.isEmpty()) "Add a reusable message above. Your snippets stay on this device." else "Try another word or trigger.")
    }
    else Card {
        for ((from, to) in found) {
            Line(Icon.SHORTCUT, from, SnippetRules.preview(to), onClick = { editing = from; short = from; full = to; onEdit() }) {
                Action("Delete", main = false) { removing = from }
            }
        }
    }
    removing?.let { trigger ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Delete $trigger?", color = c(glass.text)) },
            text = { Text("This removes the saved expansion from this device.", color = c(glass.hint)) },
            containerColor = c(glass.solid),
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                shortcuts.remove(trigger); list = shortcuts.all()
                if (editing == trigger) { editing = null; short = ""; full = "" }
                removing = null
            }) { Text("Delete", color = c(glass.accent)) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { removing = null }) { Text("Cancel", color = c(glass.text)) } }
        )
    }
}

// Tools -------------------------------------------------------------------

@Composable
@androidx.compose.runtime.NonSkippableComposable // The saved choices they show are not parameters.
fun SettingsActivity.ToolsPage(part: Int) {
    fun set(change: () -> Unit) { change(); changes++ }
    val secrets = remember { Secrets(applicationContext) }
    val service = Service.find(prefs.translateService)
    if (part == 0) {
    Card {
        for (option in Service.entries) Line(
            if (option == Service.OFFLINE) Icon.LOCK else Icon.GLOBE, option.label,
            if (option == Service.OFFLINE) "Free, private and works without internet." else "Uses your own key. What you translate is sent to them.", { set { prefs.translateService = option.id } },
        ) { if (option == service) Glyph(Icon.CHECK, c(glass.accent), 24) }
    }
    if (service != Service.OFFLINE) {
        Spacer(Modifier.height(12.dp))
        var key by remember(service) { mutableStateOf("") }
        var saved by remember(service) { mutableStateOf(secrets[service.id].isNotEmpty()) }
        Card {
            Column(Modifier.padding(12.dp, 8.dp), Arrangement.spacedBy(8.dp)) {
                Text(if (saved) "Your ${service.label} key is saved, locked by this phone." else "Paste your ${service.label} key.", Modifier.padding(6.dp, 0.dp), c(glass.text), fontSize = 14.sp)
                Field(key, if (saved) "Replace the key" else "Key", secret = true) { key = it }
                if (service == Service.BING) { var region by remember { mutableStateOf(prefs.bingRegion) }; Field(region, "Region, such as centralindia") { region = it; prefs.bingRegion = it } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Action("Save key", Modifier.weight(1f), enabled = key.isNotBlank()) { secrets[service.id] = key; key = ""; saved = true }
                    if (saved) Action("Remove", Modifier.weight(1f), main = false) { secrets[service.id] = ""; saved = false } else Action("Get a key", Modifier.weight(1f), main = false) { visit(service.keyPage) }
                }
            }
        }
    }
    }
    if (part == 1) {
    val models = remember { OfflineModels(applicationContext) }
    Card { for (tongue in Tongues.all) if (tongue.code != "en-hi" && models.offered(tongue.code)) {
        val pairs = listOf("${tongue.code}-en", "en-${tongue.code}")
        Download("text ${tongue.code}", tongue.name + if (tongue.code == "hi") " and Hinglish" else "", { models.installed(tongue.code) }, { models.size(pairs) }, { models.download(pairs, onProgress = it) }) { models.remove(tongue.code) }
    } }
    }
    if (part == 2) {
    Heading("Dictation and translation")
    Tiles {
        Toggle(Icon.EDIT, "Review before inserting", "Edit, expand and insert a draft with the arrow. Voice translations always open for review.", prefs.reviewVoice) { set { prefs.reviewVoice = it } }
        Line(Icon.TRANSLATE, "Offline translation", "Pick a voice and destination in the microphone panel. Download each language once on supported phones.")
    }
    val voices = remember { VoiceModels(applicationContext) }
    var vocabulary by remember { mutableStateOf(prefs.voiceVocabulary) }
    Tiles {
        Line(Icon.MIC, "Personal spellings", "After dictation, replace whole phrases on this device. Separate pairs with commas. Leave blank to switch off.")
    }
    Field(vocabulary, "one key=1-key, sky sharma=Sky Sharma") { vocabulary = it.take(1500); prefs.voiceVocabulary = vocabulary }
    Spacer(Modifier.height(12.dp))
    Tiles {
        Toggle(Icon.MIC, "Voice formatting", "Say new paragraph, comma, question mark or full stop in English. Pause before a command.", prefs.speechCommands) { set { prefs.speechCommands = it } }
        Toggle(Icon.MIC, "Automatic punctuation", "Adds sentence capitals and a final full stop or question mark in English.", prefs.automaticSpeechPunctuation) { set { prefs.automaticSpeechPunctuation = it } }
        Toggle(Icon.MIC, "Tidy speech", "Leaves out um, uh and repeated words.", prefs.tidySpeech) { set { prefs.tidySpeech = it } } }
    Spacer(Modifier.height(12.dp))
    Card { for ((code, name) in listOf("hi" to "हिन्दी, Hinglish and اردو", "en" to "English, Español, Português and Italiano", "fr" to "Français and Deutsch", "ar" to "العربية", "bn" to "বাংলা", "ru" to "Русский and Українська", "id" to "Indonesia", "ja" to "日本語", "zh" to "中文", "tr" to "Türkçe", "vi" to "Tiếng Việt", "ko" to "한국어")) {
        Download("voice $code", name, { voices.speech(code) != null }, { voices.size(code) }, { voices.download(code, onProgress = it) }) { voices.remove(code) }
    } }
    }
    if (part == 4) {
        Heading("Writing studio")
        Card {
            Line(Icon.SPARK, "Open writing studio", "Grammar, tone, cleanup and private translation.", onClick = { startActivity(Intent(this@ToolsPage, com.onewave.onekey.integration.WritingActivity::class.java)) })
            Line(Icon.EDIT, "Selected-text tools", "Select text in a supported app, then choose 1-key writing tools. Editable selections can be replaced.")
            Line(Icon.OPEN, "Android sharesheet", "Share plain text to 1-key for review and copy or share the result.")
        }
        Heading("Quick access")
        Card {
            Line(Icon.TOOLS, "Quick Settings tile", "Open the studio from the notification shade.") {
                Action("Add", main = false) { com.onewave.onekey.integration.SystemActions.addTile(this@ToolsPage) }
            }
            Line(Icon.SHORTCUT, "Launcher shortcuts", "Touch and hold the 1-key icon to open Writing, Snippets or Keycap design on supported launchers.")
        }
    }
    if (part == 3) {
        Heading("Toolbar shortcuts")
        Choice(listOf("standard" to "Standard", "edit" to "Editing", "compact" to "Compact"), prefs.toolbar) { set { prefs.toolbar = it } }
        Text(when (prefs.toolbar) {
            "edit" -> "Undo, redo, clipboard, text editing, Markdown and settings. Undo and redo depend on the app."
            "compact" -> "Clipboard, translation, voice and settings with larger tap targets."
            else -> "Tap the arrow beside dictation to hide or show shortcuts. All tools remain available from the menu."
        }, Modifier.padding(12.dp), c(glass.hint), fontSize = 14.sp, lineHeight = 20.sp)
        if (prefs.toolbar == "standard") Tiles {
            Toggle(Icon.TOOLS, "Show shortcut row", "Keep suggestions visible while saving space.", !prefs.toolbarFolded) { set { prefs.toolbarFolded = !it } }
        }
        for (rail in if (prefs.toolbar == "standard") listOf("quick", "standard") else listOf(prefs.toolbar)) {
            Heading(if (rail == "quick") "Shortcut order" else "Toolbar order")
            val tools = com.onewave.onekey.panels.orderedTools(prefs.toolOrder, rail)
            fun saveOrder(names: String) {
                val rest = prefs.toolOrder.split(";").filter { it.isNotEmpty() && !it.startsWith("$rail=") }
                set { prefs.toolOrder = (rest + "$rail=$names").joinToString(";") }
            }
            tools.forEachIndexed { index, tool ->
                fun move(to: Int) {
                    val next = tools.toMutableList()
                    next.add(to, next.removeAt(index))
                    saveOrder(next.joinToString(",") { it.name })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tool.label, Modifier.weight(1f), c(glass.hint), fontSize = 15.sp)
                    Action("↑", Modifier.width(52.dp), main = false, enabled = index > 0) { move(index - 1) }
                    Action("↓", Modifier.width(52.dp), main = false, enabled = index < tools.lastIndex) { move(index + 1) }
                }
            }
            Action("Reset order", Modifier.fillMaxWidth(), main = false) { saveOrder("") }
        }
        Heading("Clipboard")
        Tiles {
            Toggle(Icon.CLIPBOARD, "Keep what I copy", "Only while typing in an eligible field; sensitive copies are skipped.", prefs.clipboard) { set { prefs.clipboard = it } }
        }
        if (prefs.clipboard) {
            Heading("Keep unpinned copies for")
            val durations = com.onewave.onekey.data.ClipboardRetention.choices.entries.toList()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (pair in durations.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((hours, name) in pair) Action(name, Modifier.weight(1f), main = prefs.clipboardHours == hours) {
                        set { prefs.clipboardHours = hours }
                    }
                }
            }
            Text("Up to 40 recent copies. Pinned items stay until removed. Shorter periods can clear older items.", Modifier.padding(12.dp), c(glass.hint), fontSize = 13.sp)
        }
        var clearClipboard by remember { mutableStateOf(false) }
        Card { Line(Icon.BIN, "Clear clipboard history", "Deletes all saved copies, including pins.", { clearClipboard = true }) }
        if (clearClipboard) androidx.compose.material3.AlertDialog(
            containerColor = c(glass.solid), onDismissRequest = { clearClipboard = false },
            title = { Text("Clear all saved copies?", color = c(glass.text)) },
            text = { Text("Pinned items will be removed too. Android’s system clipboard is not changed.", color = c(glass.hint)) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                OneKeyService.clearClipboard(this@ToolsPage); clearClipboard = false; say("Saved clipboard history cleared")
            }) { Text("Clear all", color = c(glass.accent)) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { clearClipboard = false }) { Text("Cancel") } }
        )
        Heading("Writing tools · Browser assistant")
        Choice(listOf("duck" to "Duck.ai", "lumo" to "Lumo by Proton"), prefs.assistant) { set { prefs.assistant = it } }
        Heading("Meaning opens")
        Card {
            val chosen = com.onewave.onekey.net.Dictionaries.find(prefs.dictionary)
            for (book in com.onewave.onekey.net.Dictionaries.entries) Line(Icon.BOOK, book.label, book.detail, { set { prefs.dictionary = book.name } }) { if (book == chosen) Glyph(Icon.CHECK, c(glass.accent)) }
        }
    }
}

/** Downloads belong to the app, not to a page, so swiping away or turning the phone never stops one. */
private object Downloads {
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main)
    /** How far each one is, by its id. One that is not here is not running. */
    val running = androidx.compose.runtime.mutableStateMapOf<String, Int>()
    val problems = androidx.compose.runtime.mutableStateMapOf<String, String>()

    fun start(id: String, fetch: ((Int) -> Unit) -> Unit) {
        if (id in running) return
        running[id] = 0
        problems.remove(id)
        scope.launch {
            val done = withContext(Dispatchers.IO) { runCatching { fetch { percent -> scope.launch { if (id in running) running[id] = percent } } } }
            done.exceptionOrNull()?.let { problems[id] = it.message ?: "The download did not work." }
            running.remove(id)
        }
    }
}

/** One thing to download, with its size, progress and a way to remove it. */
@Composable
private fun SettingsActivity.Download(id: String, name: String, installed: () -> Boolean, size: () -> Long, fetch: ((Int) -> Unit) -> Unit, remove: () -> Unit) {
    val percent = Downloads.running[id]
    var removed by remember { mutableIntStateOf(0) }
    val here = remember(percent == null, removed) { installed() }
    val problem = Downloads.problems[id].orEmpty()
    val detail = when {
        percent != null -> "Downloading\u2026 $percent%"
        problem.isNotEmpty() -> problem
        here -> "Ready to use"
        else -> "${(size() / 1_000_000).coerceAtLeast(1)} MB"
    }
    Line(null, name, detail) {
        if (percent == null) Action(if (here) "Remove" else "Get", main = !here) {
            if (here) { remove(); removed++ } else Downloads.start(id, fetch)
        }
    }
}

// About -------------------------------------------------------------------

@Composable
@androidx.compose.runtime.NonSkippableComposable // The saved choices they show are not parameters.
fun SettingsActivity.AboutPage() {
    Hero()
    Spacer(Modifier.height(12.dp))
    Maker()
    Spacer(Modifier.height(12.dp))
    Card {
        Line(Icon.DOWNLOAD, "Look for a new version", if (prefs.updateFound.isEmpty()) "Installed version ${BuildConfig.VERSION_NAME}." else "Version ${prefs.updateFound} is ready.", { AppUpdates.check(applicationContext, true); part = 0; tab = 0 }) { Glyph(Icon.MORE, c(glass.hint)) }
        Line(Icon.SPARK, "Share 1-key", "Send the download page to a friend.", {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "1-key, a free keyboard for English and Hinglish: https://github.com/xskysharma/1-key/releases/latest"), "Share 1-key"))
        }) { Glyph(Icon.MORE, c(glass.hint)) }
        Line(Icon.BULB, "Help and feedback", "Ask a question or report a problem.", { visit("https://github.com/xskysharma/1-key/issues") }) { Glyph(Icon.MORE, c(glass.hint)) }
    }
    Heading("Your privacy")
    Card {
        Line(Icon.LOCK, "What you type stays yours", "No adverts, no tracking and no account. Learned words, copied text and your voice stay on this phone.")
        Line(Icon.GLOBE, "When 1-key goes online", "Only to check for updates, download languages you ask for, open a search or a dictionary, or translate with an online service you turned on.")
    }
    Heading("Thanks to")
    var open by remember { mutableStateOf("") }
    Card {
        for ((name, text) in CREDITS) Line(null, name, if (open == name) text.second else text.first, { open = if (open == name) "" else name }) { Glyph(if (open == name) Icon.UP else Icon.DOWN, c(glass.hint), 20) }
        Line(null, "Licence texts and source code", "1-key is free software under GPL-3.0.", { visit("https://github.com/xskysharma/1-key/blob/main/NOTICE.md") }) { Glyph(Icon.MORE, c(glass.hint)) }
    }
}

private val CREDITS = listOf(
    "Noto Emoji" to ("Emoji pictures" to "By Google, under the SIL Open Font Licence 1.1."),
    "wordfreq and Wikipedia" to ("Word lists" to "wordfreq by Robyn Speer and contributors. The Korean, Nepali and six Indian lists were counted from Wikipedia, by its contributors. Both under CC BY-SA 4.0, shortened and cleaned for 1-key."),
    "Tatoeba" to ("Which words follow which" to "Counted from sentences by the contributors of tatoeba.org under CC BY 2.0."),
    "Figtree" to ("The typeface" to "By Erik Kennedy and the Figtree Project Authors, under the SIL Open Font Licence 1.1."),
    "pypinyin and UniDic" to ("Chinese and Japanese readings" to "pypinyin by mozillazg under MIT. UniDic by the UniDic Consortium, used under its BSD licence, with fugashi by Paul O\u2019Leary McCann."),
    "Unicode CLDR" to ("Emoji names" to "By Unicode, Inc., under the Unicode Licence."),
    "Harper" to ("English grammar" to "By Automattic and contributors, under Apache 2.0."),
    "Bergamot and Firefox Translations" to ("Private translation" to "By Mozilla and the Bergamot project, under MPL 2.0."),
    "TinyASR and Silero VAD" to ("Private voice typing" to "TinyASR by dkaraush under Apache 2.0, trained mainly on YODAS (CC BY 3.0). Silero VAD by the Silero Team under MIT."),
)


/** No Activity or view is held by the download. UI state is only mutated on Main. */
internal object AppUpdates {
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)
    var release by mutableStateOf<Updater.Release?>(null)
    var status by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var busy by mutableStateOf(false)
    var sheet by mutableStateOf(false)
    var downloading by mutableStateOf(false)
    var ready by mutableStateOf<java.io.File?>(null)
    private var stop = java.util.concurrent.atomic.AtomicBoolean()
    private val listeners = LinkedHashSet<() -> Unit>()
    fun addListener(listener: () -> Unit) { listeners.add(listener) }
    fun removeListener(listener: () -> Unit) { listeners.remove(listener) }
    private fun changed() { listeners.toList().forEach { runCatching { it() } } }

    fun check(app: android.content.Context, manual: Boolean, keyboard: Boolean = false) {
        if (busy) { if (manual && release != null) sheet = true; return }
        val prefs = Prefs(app)
        val api = Updater(app)
        if (!manual && !prefs.updateChecks) return
        val now = System.currentTimeMillis()
        fun offer(r: Updater.Release) {
            if (release != r) { ready = null; progress = 0 }
            release = r
            status = if (ready == null) "Version " + r.version + " is available." else "Verified and ready to install."
            sheet = manual || !com.onewave.onekey.ime.UpdatePrompt.snoozed(r.version, prefs.updateLater, prefs.updateLaterUntil, now)
            changed()
        }
        if (!manual && (now - prefs.lastUpdateAttempt in 0L until 900_000L || now - prefs.lastUpdateCheck in 0L until (if (keyboard) 900_000L else 86_400_000L))) {
            if (release == null) api.cached()?.let { offer(it) }
            return
        }
        busy = true
        status = "Checking for updates…"
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(api::check) }
            busy = false
            result.onSuccess { r ->
                if (r != null) offer(r) else {
                    ready = null; release = null; sheet = false; progress = 0
                    status = "You have the latest version."
                    changed()
                }
            }.onFailure {
                if (release == null) api.cached()?.let { offer(it) }
                if (manual && release != null) sheet = true
                status = if (release != null) "Check failed. Showing the last known release." else "Could not check for updates. Tap Check now to retry."
            }
        }
    }

    fun cancel() { if (downloading) { stop.set(true); status = "Stopping download…" } }

    fun runAction(app: android.content.Context, r: Updater.Release) {
        if (busy || release != r) return
        val api = Updater(app)
        val file = ready
        val token = java.util.concurrent.atomic.AtomicBoolean()
        stop = token
        busy = true
        downloading = file == null
        progress = 0
        status = if (file == null) "Downloading…" else "Checking the APK again…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (file != null) {
                        api.install(r, file, Intent(app, InstallActivity::class.java))
                        file
                    } else {
                        var last = -1
                        api.fetch(r, token::get) { percent ->
                            if (percent != last) {
                                last = percent
                                scope.launch {
                                    if (stop === token && downloading && !token.get()) {
                                        progress = percent
                                        if (percent == 100) status = "Verifying download…"
                                    }
                                }
                            }
                        }
                    }
                }
            }
            downloading = false
            busy = false
            ready = if (token.get()) null else result.getOrNull()
            status = when {
                token.get() -> "Download cancelled."
                result.isFailure -> "Could not complete the update. Tap Download to retry."
                file == null -> "Verified. Tap Install to continue."
                else -> "Confirm installation in Android."
            }
        }
    }
}

@Composable
internal fun SettingsActivity.UpdateOverlay() {
    LaunchedEffect(Unit) { AppUpdates.check(applicationContext, false) }
    val r = AppUpdates.release ?: return
    if (!AppUpdates.sheet) return
    val ready = AppUpdates.ready != null
    UpdateSheet(r, AppUpdates.status, AppUpdates.progress, AppUpdates.busy, ready, AppUpdates.downloading, {
        AppUpdates.sheet = false
        prefs.updateLater = r.version
        prefs.updateLaterUntil = System.currentTimeMillis() + 86_400_000L
    }) {
        when {
            AppUpdates.downloading -> AppUpdates.cancel()
            ready && !packageManager.canRequestPackageInstalls() -> {
                AppUpdates.status = "Allow installs in Android settings, then tap Install again."
                runCatching { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
                    .onFailure { say("Open Install unknown apps in Android settings.") }
            }
            else -> AppUpdates.runAction(applicationContext, r)
        }
    }
}
