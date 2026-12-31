package com.onewave.onekey.settings

import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.keyboard.Waves

/** "Hi" inside rippling rings, then the two steps Android needs. */
@Composable
fun SettingsActivity.Welcome() {
    changes
    val manager = getSystemService(InputMethodManager::class.java)
    val enabled = manager.enabledInputMethodList.any { it.packageName == packageName }
    val chosen = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty().startsWith("$packageName/")
    var here by remember { mutableStateOf(false) }
    val shown by animateFloatAsState(if (here) 1f else 0f, tween(900), label = "hi")
    LaunchedEffect(Unit) { here = true }
    fun done() { prefs.setUp = true; changes++ }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).systemBarsPadding().padding(24.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(270.dp), Alignment.Center) {
            Ripples(Modifier.fillMaxSize())
            Text("Hi", Modifier.alpha(shown), c(glass.text), fontSize = 64.sp, fontWeight = FontWeight.Light)
        }
        val (title, detail) = when {
            !enabled -> "Welcome to 1-key" to "Two quick steps and it is yours. First, turn on 1-key in the list. Android shows a standard warning there for every keyboard."
            !chosen -> "One more step" to "Now choose 1-key as the keyboard you type with."
            else -> "You are all set" to "Type in English and Hinglish together. Everything 1-key learns from you stays on this phone."
        }
        Text(title, Modifier.padding(top = 10.dp), c(glass.text), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(detail, Modifier.padding(top = 10.dp).widthIn(max = 420.dp), c(glass.hint), fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            when {
                !enabled -> Action("Turn on 1-key", Modifier.fillMaxWidth()) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
                !chosen -> Action("Choose 1-key", Modifier.fillMaxWidth()) { manager.showInputMethodPicker() }
                else -> Action("Start typing", Modifier.fillMaxWidth()) { done() }
            }
            if (!enabled || !chosen) Action("Look around first", Modifier.fillMaxWidth(), main = false) { done() }
        }
    }
}

@Composable
fun SettingsActivity.Ripples(modifier: Modifier) {
    val waves = remember { Waves() }
    var time by remember { mutableFloatStateOf(0.6f) }
    // People who turn animations off in Android see still rings.
    val moving = remember { Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0 }
    if (moving) LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time = 0.6f + (it - start) / 1_000_000_000f }
    }
    val colour = c(glass.accent)
    Box(modifier.drawBehind {
        val base = size.minDimension * 0.33f
        for (layer in 3 downTo 0) {
            val radius = base + size.minDimension * 0.035f * layer
            val path = waves.ring(center.x, center.y, radius, size.minDimension * (0.012f + 0.008f * layer), time, layer).asComposePath()
            if (layer == 0) drawPath(path, colour, style = androidx.compose.ui.graphics.drawscope.Stroke(size.minDimension * 0.022f))
            else drawPath(path, colour.copy(alpha = 0.26f / layer))
        }
    })
}
