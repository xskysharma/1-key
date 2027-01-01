package com.onewave.onekey.integration

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.os.PersistableBundle
import android.text.InputFilter
import android.text.InputType
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged
import com.onewave.onekey.engine.Change
import com.onewave.onekey.engine.Grammar
import com.onewave.onekey.engine.OfflineTranslator
import com.onewave.onekey.engine.Tongues
import com.onewave.onekey.engine.Translator
import com.onewave.onekey.ime.Sensitive
import com.onewave.onekey.ime.Writing
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.panels.Ui
import com.onewave.onekey.settings.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Receives only text explicitly selected/shared by the user. No background capture, storage or network. */
class WritingActivity : ComponentActivity() {
    private val prefs by lazy { Prefs(this) }
    private val process get() = intent.action == Intent.ACTION_PROCESS_TEXT
    private val canReplace get() = process && !intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
    private val maxText = 6000

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val incoming = runCatching {
            when (intent.action) {
                Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
                Intent.ACTION_SEND -> if (intent.type?.startsWith("text/") == true) intent.getCharSequenceExtra(Intent.EXTRA_TEXT) else null
                else -> null
            }
        }.getOrNull()
        val problem = when {
            incoming != null && incoming.length > maxText -> "Select a shorter passage (up to 6,000 characters)."
            incoming != null && Sensitive.code(incoming.toString()) -> "Verification codes are not processed."
            process && incoming.isNullOrEmpty() -> "No selected text was received."
            else -> null
        }
        val initial = if (problem == null) incoming?.toString().orEmpty() else ""
        setContent {
            val theme = currentTheme(this, prefs)
            LaunchedEffect(theme.dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (theme.dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
            }
            CompositionLocalProvider(LocalGlass provides theme,
                LocalClock provides rememberClock(false),
                androidx.compose.material3.LocalTextStyle provides androidx.compose.ui.text.TextStyle(fontFamily = Figtree)) {
                Workspace(initial, problem)
            }
        }
    }

    @Composable
    private fun Workspace(initial: String, initialProblem: String?) {
        // Deliberately not rememberSaveable: incoming text and results are never put into saved state.
        var source by remember { mutableStateOf(initial) }
        var result by remember { mutableStateOf<String?>(null) }
        var mode by remember { mutableStateOf("") }
        var problem by remember { mutableStateOf(initialProblem) }
        var busy by remember { mutableStateOf(false) }
        var serial by remember { mutableIntStateOf(0) }
        val scope = rememberCoroutineScope()
        val from = prefs.translateFrom
        val to = prefs.translateTo
        val context = applicationContext
        fun run(action: String) {
            if (source.isBlank() || Sensitive.code(source) || source.length > maxText) {
                problem = "Enter ordinary text, not a password or verification code."; return
            }
            val original = source
            val ticket = ++serial
            busy = true
            result = null
            mode = action
            problem = null
            scope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        when (action) {
                            "Grammar" -> Grammar.fix(context, original)?.text ?: error("Grammar checking is unavailable.")
                            "Professional", "Casual", "Polite" -> Writing.tone(original, action)
                            "Shorten" -> Writing.shorten(original)
                            "Tidy spacing" -> Writing.tidy(original)
                            "Translate" -> try { Translator(context, prefs).translate(original, from, to, allowOnline = false) }
                                finally { OfflineTranslator.close(context) }
                            else -> original
                        }
                    }
                }
                if (ticket != serial || source != original) return@launch
                busy = false
                outcome.onSuccess { transformed ->
                    if (transformed.isBlank()) problem = "No result was returned. Your text was not changed."
                    else result = transformed
                }.onFailure { problem = if (action == "Translate") "Offline translation unavailable. Check your language models in 1-key settings." else "This action could not finish. Your text was not changed." }
            }
        }

        Column(Modifier.fillMaxSize().background(c(glass.solidBack)).statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 840.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Action("Close", main = false) { finish() }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Writing studio", color = c(glass.text), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        Text(if (process) "Selected text · On-device" else "On-device writing tools", color = c(glass.hint), fontSize = 13.sp)
                    }
                    Glyph(Icon.SPARK, c(glass.accent), 26)
                }
                Card {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Original", color = c(glass.hint), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        if (process) Text(source.ifBlank { "No text" }, color = c(glass.text), fontSize = 17.sp, lineHeight = 24.sp)
                        else PrivateInput(source) { value -> source = value; serial++; busy = false; result = null; problem = null }
                    }
                }
                Text("Choose an action", color = c(glass.text), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                val commands = listOf("Grammar", "Professional", "Casual", "Polite", "Shorten", "Tidy spacing")
                commands.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { command -> Action(command, Modifier.weight(1f), main = mode == command, enabled = !busy && source.isNotBlank()) { run(command) } }
                    }
                }
                Card {
                    Line(Icon.TRANSLATE, "Private translation", "${Tongues.name(from)} → ${Tongues.name(to)} · Downloaded models only") {
                        Action("Translate", main = mode == "Translate", enabled = !busy && source.isNotBlank() && from != to) { run("Translate") }
                    }
                }
                if (busy) Text("Working on-device…", color = c(glass.accent), fontSize = 14.sp)
                problem?.let { Text(it, color = c(glass.hint), fontSize = 14.sp) }
                result?.let { transformed ->
                    Card {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(if (transformed == source) "No changes needed" else "Review · $mode", color = c(glass.accent), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(transformed, color = c(glass.text), fontSize = 17.sp, lineHeight = 24.sp)
                            // Only apply an explicit, reviewed replacement through Android's selected-text result.
                            if (canReplace && transformed != source) Action("Replace selected text", Modifier.fillMaxWidth()) {
                                setResult(Activity.RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, transformed)); finish()
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Action("Copy result", Modifier.weight(1f), main = false) {
                                    val clip = ClipData.newPlainText("1-key writing result", transformed)
                                    clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                                    getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                                    android.widget.Toast.makeText(this@WritingActivity, "Copied", android.widget.Toast.LENGTH_SHORT).show()
                                }
                                Action("Share result", Modifier.weight(1f), main = false) {
                                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, transformed), "Share result"))
                                }
                            }
                        }
                    }
                }
                Text("Only text you choose to send here is processed. No writing history is saved.", color = c(glass.hint), fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    @Composable
    private fun PrivateInput(value: String, change: (String) -> Unit) {
        val theme = glass
        val callback by rememberUpdatedState(change)
        AndroidView(factory = { ctx ->
            EditText(ctx).apply {
                setTextColor(theme.text)
                setHintTextColor(theme.hint)
                textSize = 17f
                hint = "Type or paste text"
                gravity = android.view.Gravity.TOP
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
                filters = arrayOf(InputFilter.LengthFilter(maxText))
                isSaveEnabled = false
                minLines = 3
                maxLines = 8
                val ui = Ui(ctx, theme)
                background = ui.glass(14, theme.specialKey)
                setPadding(ui.px(12), ui.px(12), ui.px(12), ui.px(12))
                setText(value)
                doAfterTextChanged { callback(it?.toString().orEmpty()) }
            }
        }, modifier = Modifier.fillMaxWidth(), update = { view ->
            if (view.text.toString() != value) { view.setText(value); view.setSelection(value.length) }
        })
    }
}
