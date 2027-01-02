package com.onewave.onekey.ime

import android.content.Intent
import android.graphics.Color
import android.graphics.Region
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.widget.FrameLayout
import android.widget.Toast
import com.onewave.onekey.data.ClipboardStore
import com.onewave.onekey.data.EmojiStore
import com.onewave.onekey.data.Shortcuts
import com.onewave.onekey.data.SnippetRules
import com.onewave.onekey.engine.Change
import com.onewave.onekey.engine.Grammar
import com.onewave.onekey.engine.Hangul
import com.onewave.onekey.engine.Roman
import com.onewave.onekey.engine.NeedsDownload
import com.onewave.onekey.engine.NeedsRepair
import com.onewave.onekey.engine.OfflineTranslator
import com.onewave.onekey.engine.Readings
import com.onewave.onekey.engine.Telex
import com.onewave.onekey.keyboard.isWordPart
import com.onewave.onekey.engine.Speech
import com.onewave.onekey.engine.Tongue
import com.onewave.onekey.engine.Tongues
import com.onewave.onekey.engine.Translator
import com.onewave.onekey.engine.TypingEngine
import com.onewave.onekey.engine.Voice
import com.onewave.onekey.engine.VoiceModels
import com.onewave.onekey.net.NetError
import com.onewave.onekey.panels.TranslateBar
import com.onewave.onekey.panels.VoicePanel
import com.onewave.onekey.panels.languagePanel
import com.onewave.onekey.engine.hindiScript
import com.onewave.onekey.keyboard.Board
import com.onewave.onekey.keyboard.Feel
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.keyboard.KeyboardTheme
import com.onewave.onekey.keyboard.KeyboardView
import com.onewave.onekey.keyboard.KeyChoice
import com.onewave.onekey.keyboard.Kind
import com.onewave.onekey.keyboard.Language
import com.onewave.onekey.panels.Edit
import com.onewave.onekey.panels.EmojiPanel
import com.onewave.onekey.panels.GrammarPanel
import com.onewave.onekey.panels.InnerField
import com.onewave.onekey.panels.MATCH
import com.onewave.onekey.panels.Tool
import com.onewave.onekey.panels.TopBar
import com.onewave.onekey.panels.WRAP
import com.onewave.onekey.panels.clipboardPanel
import com.onewave.onekey.panels.editPanel
import com.onewave.onekey.panels.emojiResults
import com.onewave.onekey.panels.sized
import com.onewave.onekey.panels.toolsPanel
import com.onewave.onekey.settings.Prefs
import com.onewave.onekey.settings.SettingsActivity
import com.onewave.onekey.settings.currentTheme
import java.io.File
import com.onewave.onekey.net.GifSearch

class OneKeyService : InputMethodService(), KeyboardView.Listener, SafeKeys.Plain, TopBar.Actions {
    private val worker = steadyWorker("typing")
    private val predictions = LatestWork(worker)
    /** Slower jobs such as grammar and translation, so typing never waits for them. */
    private val helper = steadyWorker("helper")
    private val downloads = steadyWorker("downloads")
    private val main = Handler(Looper.getMainLooper())

    private var language = Language.all.first()
    @Volatile private var engine: TypingEngine? = null
    @Volatile private var loadedCode: String? = null

    private lateinit var prefs: Prefs
    private lateinit var feel: Feel
    private lateinit var clipboard: ClipboardStore
    private lateinit var shortcuts: Shortcuts
    private val emoji by lazy { EmojiStore(this) }

    private var deck: Deck? = null
    private val keys get() = deck?.keys

    /** A field inside the keyboard that takes the typing instead of the app. */
    private var inner: InnerField? = null
    private var reviewingSpeech = false
    private var draftEmoji: (() -> Unit)? = null
    private var cancelDraft: (() -> Unit)? = null
    private var onInnerEnter: (() -> Unit)? = null
    private val input: InputConnection? get() = inner?.connection ?: currentInputConnection
    private var selecting = false
    private var lastSpace = 0L

    /** The word being typed. It stays editable until Space or a tap elsewhere. */
    private val word = StringBuilder()
    private var previousWords = ""

    /** The last answer from the engine, used only if it is for the current word. */
    @Volatile private var prepared: PreparedCorrection? = null
    private var editorMode = FieldMode.from(0)
    private var selected = false
    private var session = 0
    @Volatile private var request = 0

    /** Lets Delete undo an automatic correction: what was typed, what replaced it. */
    private var undo: Pair<String, String>? = null

    private val password get() = inner == null && editorMode.password
    /** Where each letter of [word] was tapped, as x and y. It holds a NaN when that is not known. */
    private val taps = ArrayList<Float>()
    /** [word] came from a glide. */
    private var glided = false
    /** [word] sits inside a longer word, so it cannot be judged alone. */
    private var fragment = false
    /** The user took back a correction of this word, so it stays as it is. */
    private var keptWord = ""
    /** No suggestions, no correction and no learning. */
    private val private get() = inner == null && editorMode.noWords
    /** Words from here are never remembered. */
    private val address get() = inner == null && !password && editorMode.type == InputType.TYPE_CLASS_TEXT &&
        (currentInputEditorInfo?.inputType ?: 0) and InputType.TYPE_MASK_VARIATION == InputType.TYPE_TEXT_VARIATION_URI
    private val noLearning get() = private || editorMode.literal || prefs.romanTarget.isNotEmpty() ||
        (currentInputEditorInfo?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0 || inner != null || prefs.incognito || !prefs.learn ||
        (currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
    private var lastShift = 0L
    private val touchProfile = com.onewave.onekey.keyboard.TouchProfile()

    // Life cycle ------------------------------------------------------------

    override fun onCreate() {
        super.onCreate()
        running = this
        openStores()
        val first = language
        worker.execute { loadEngine(first); main.post { if (keys != null && word.isNotEmpty() && !glided) refresh() }; runCatching { emoji.load() }; main.post { showFaces() } }
    }

    /** True while the phone waits for its first unlock after a restart. */
    private var locked = false
    private var clipboardEditor = false
    private fun clipboardAllowed() = clipboardEditor && inner == null && currentInputConnection != null && !locked && !private && !literal && !editorMode.numeric && !prefs.incognito &&
        (currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0

    private fun openStores() {
        locked = getSystemService(android.os.UserManager::class.java)?.isUserUnlocked == false
        prefs = Prefs(this)
        feel = Feel(this, prefs)
        clipboard = ClipboardStore(this, prefs, ::clipboardAllowed).also { if (!locked) it.start() }
        shortcuts = Shortcuts(prefs)
        language = Language.find(prefs.language)
    }

    /** After the first unlock, bring back the user's own theme, languages and words. */
    private fun leaveLockedMode() {
        if (!locked || getSystemService(android.os.UserManager::class.java)?.isUserUnlocked != true) return
        openStores()
        val now = language
        worker.execute { loadEngine(now); main.post(::refresh) }
    }

    // The plain way to type, used only if something clever fails. See SafeKeys.
    override fun recover() {
        dropWord()
        undo = null
        inner = null
        reviewingSpeech = false
        draftEmoji = null
        cancelDraft = null
        onInnerEnter = null
        translating?.let(main::removeCallbacks)
        translating = null
        translation++
        deck?.showField(null)
        currentInputConnection?.finishComposingText()
        deck?.bar?.open = false
        deck?.showKeys()
    }
    override fun plainText(text: String) { currentInputConnection?.commitText(text, 1) }
    override fun plainKey(kind: Kind) {
        when (kind) {
            Kind.SPACE -> currentInputConnection?.commitText(" ", 1)
            Kind.DELETE -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            Kind.ENTER -> sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
            else -> keys?.board = if (kind == Kind.SYMBOLS) Board.symbols() else language.board(false)
        }
    }

    /** Turns typed sounds into words, for Chinese and Japanese. */
    @Volatile private var reader: Readings? = null
    private var offered: List<Readings.Candidate> = emptyList()
    /** A password or web address, which must be typed exactly. */
    private val literal get() = inner == null && editorMode.literal
    /** Fields such as passwords need English letters, whatever language is chosen. */
    private val typing get() = if (literal && !language.webReady) Language.find("en") else language
    private val reading get() = reader?.takeIf { !literal && loadedCode == language.code }

    private fun shown(): CharSequence = reading?.display(word.toString()) ?: word

    private fun applyLanguage(view: KeyboardView) = view.apply {
        val now = typing
        touchLayout = now.code + ":" + prefs.mode + ":" + resources.configuration.orientation + ":" + resources.configuration.screenWidthDp
        this.touchProfile = this@OneKeyService.touchProfile
        adaptiveTouch = prefs.adaptiveTouch && !noLearning && !locked
        accents = now.accents
        upper = now::upper
        accentsFirst = !now.code.startsWith("en")
        spaceLabel = if (!private && inner == null && now.code == "en-hi" && prefs.romanTarget.isNotEmpty()) romanName(prefs.romanTarget) else now.name
        if (now.code == "zh" || now.code == "ja") glideEnabled = false
    }

    private fun loadEngine(language: Language) {
        loadedCode = null
        if (language.code == "zh" || language.code == "ja") {
            val fresh = Readings(readAsset("dict/${language.code}-read.txt"), japanese = language.code == "ja")
            if (!locked) learned(language).takeIf(File::exists)?.let { runCatching { fresh.restore(it.readText()) } }
            reader = fresh
            loadedCode = language.code
            engine.also { engine = null }?.close()
            return
        }
        reader = null
        val extraWords = if (language.code == "en-hi" && prefs.romanTarget == "bn") Banglish.vocabulary() + "\n" else ""
        val words = extraWords + readAsset("dict/${language.dictionary}.txt")
        // Hinglish typing uses English phrases as well as its own.
        val shared = if (language.code == "en-hi") readAsset("phrases/en.txt") + "\n" else ""
        val phrases = shared + readAsset("phrases/${language.code}.txt")
        val fresh = TypingEngine(
            words, phrases,
            pairs = (if (language.code == "en-hi") readAsset("pairs/en.txt") + "\n" else "") + readAsset("pairs/${language.code}.txt"),
            letters = language.letters,
            // Hindi has many spellings in English letters. None of them should be "corrected".
            korean = language.code == "ko",
            careful = language.careful,
            sounds = if (language.code == "en-hi") readAsset("dict/roman-hi.txt").lineSequence().joinToString("\n") { it.substringBefore('\t') } else "",
        )
        learned(language).takeIf(File::exists)?.let { fresh.restoreLearning(it.readText()) }
        engine.also { engine = fresh }?.close()
        placed = null
        loadedCode = language.code
    }

    private fun readAsset(name: String): String =
        runCatching { assets.open(name).bufferedReader().use { it.readText() } }.getOrDefault("")

    private fun learned(language: Language) = File(filesDir, "learned-${language.code}.txt")

    private fun saveLearning() {
        // Before the first unlock nothing was loaded, so saving would wipe what was learned.
        if (locked) return
        val current = language
        worker.execute {
            val text = reader?.save() ?: engine?.saveLearning() ?: return@execute
            // Write beside the old file first so a crash cannot leave half a file.
            val part = File(filesDir, "learned.part")
            runCatching { part.writeText(text); part.renameTo(learned(current)) }
        }
    }

    override fun onCreateInputView(): View {
        val safe = SafeKeys(this, this)
        fun make(theme: KeyboardTheme) = Deck(this, theme, prefs, emoji, safe, this) { rebuild() }.also { fresh -> deck?.let { fresh.bars = it.bars }; deck = fresh }
        return try {
            make(chooseTheme())
        } catch (e: Exception) {
            // A damaged photo or theme must never leave the user without a keyboard.
            prefs.photo = false
            prefs.accent = "Royal"
            make(KeyboardTheme.RoyalDark)
        }
    }

    private fun chooseTheme(): KeyboardTheme = currentTheme(this, prefs).let { if (prefs.photo) it.overPicture() else it }

    /** What the keyboard looked like when it was built. A change means building it again. */
    private fun look() = listOf(prefs.scene, prefs.toolbar, prefs.toolOrder, prefs.emojiStyle) + listOf(chooseTheme(), prefs.mode, prefs.photo, prefs.photoDim, com.onewave.onekey.keyboard.Photo.file(this).lastModified(), resources.configuration.toString())
    private var builtLook: List<Any> = emptyList()

    private fun rebuild() {
        closeInner()
        setInputView(onCreateInputView())
        builtLook = look()
        currentInputEditorInfo?.let { onStartInputView(it, true) }
    }

    private fun styleWindow() {
        window?.window?.let { w ->
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            // Real glass where the phone supports it. The tint alone stays readable without it.
            if (Build.VERSION.SDK_INT >= 31) {
                w.setBackgroundBlurRadius(if (prefs.mode == "floating" || deck?.theme?.satin == true) 0 else (24 * resources.displayMetrics.density).toInt())
            }
            if (Build.VERSION.SDK_INT >= 29) w.isNavigationBarContrastEnforced = false
            // Android's own arrow and globe below the keys: dark on a light theme, white on a dark one.
            androidx.core.view.WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightNavigationBars = deck?.theme?.dark == false
        }
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val deck = deck ?: return
        if (!deck.floating) return
        // Float over the app without pushing it up, and take touches only on the keyboard.
        outInsets.contentTopInsets = deck.height
        outInsets.visibleTopInsets = deck.height
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(Region(deck.cardBounds()))
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInput(info: EditorInfo, restarting: Boolean) {
        clearDeletion()
        clipboardEditor = false
        session++
        translation++
        super.onStartInput(info, restarting)
    }

    override fun onFinishInput() {
        clearDeletion()
        stopKeyboardUpdates()
        clipboardEditor = false
        session++
        translation++
        super.onFinishInput()
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        clipboardEditor = false
        super.onStartInputView(info, restarting)
        try {
            begin(info)
            com.onewave.onekey.settings.AppUpdates.addListener(updateListener)
            main.removeCallbacks(updatePoll)
            main.postDelayed(updatePoll, 600L)
        } catch (e: Exception) { clipboardEditor = false; runCatching(::recover) }
    }

    private var facesWanted = false

    /** The list of emoji loads in the background, so this runs again when it is ready. */
    private fun showFaces() { deck?.showFaces(prefs.emojiRow && facesWanted && inner == null && voicePanel == null && !selected) }

    private fun fieldBoard() = if (inner == null && editorMode.numeric) Board.numbers(phone = editorMode.type == InputType.TYPE_CLASS_PHONE)
        else typing.board(password || prefs.numberRow, keyChoice())

    private val glides = GlideQueue()

    private fun resetEditing() {
        deck?.selection(null)
        predictions.clear()
        glides.cancel()
        session++
        main.removeCallbacks(check)
        undo = null
        skippedFix = ""
        keptWord = ""
        spaceNext = false
        lastSpace = 0L
        lastShift = 0L
        offered = emptyList()
        visibleSuggestions = emptyList()
        deck?.bar?.showWords(emptyList(), emptyList())
    }

    private fun begin(info: EditorInfo) {
        deck?.showUpdate(null)
        closeVoice()
        leaveLockedMode()
        if (look() != builtLook) {
            builtLook = look()
            setInputView(onCreateInputView())
        }
        styleWindow()
        closeInner(restore = false)
        loadNames()
        main.removeCallbacks(check)
        spaceNext = false
        deck?.showKeys()
        deck?.bar?.open = false
        selecting = false
        editorMode = FieldMode.from(info.inputType, listOfNotNull(info.hintText, info.label, info.fieldName).joinToString(" "), prefs.compatibleFields)
        clipboardEditor = true
        deck?.bar?.restricted = password || editorMode.numeric
        selected = info.initialSelStart >= 0 && info.initialSelStart != info.initialSelEnd
        val type = editorMode.type
        resetEditing()
        facesWanted = !password && type == InputType.TYPE_CLASS_TEXT
        showFaces()
        dropWord()
        undo = null
        previousWords = if (private) "" else readPreviousWords()
        keys?.apply {
            capsLock = false
            shifted = false
            lastShift = 0L
            board = fieldBoard()
            glideEnabled = (!private || address) && prefs.glide
            // A password must never flash up above the key.
            preview = prefs.preview && !password
            borders = prefs.keyBorders
            splitOnWide = prefs.splitOnWide
            holdDelay = prefs.holdDelay.toLong()
            showTrail = prefs.glideTrail
            swipeDelete = prefs.glideDelete && !private
            swipeCursor = prefs.glideCursor
            stickOn = prefs.stick
            stickPosition = prefs.stickPosition
            useBundledFont = prefs.bundledFont
            letterScale = prefs.letterSize / 100f
            animateKeys = prefs.animations
            flick = prefs.flickSymbols && !password
            scale = prefs.height / 100f
            capsLock = false
            applyLanguage(this)
            enterLabel = when (action(info)) {
                EditorInfo.IME_ACTION_GO -> "Go"
                EditorInfo.IME_ACTION_SEARCH -> "Search"
                EditorInfo.IME_ACTION_SEND -> "Send"
                EditorInfo.IME_ACTION_NEXT -> "Next"
                EditorInfo.IME_ACTION_DONE -> "Done"
                else -> ""
            }
        }
        updateShift()
        refresh()
        val copied = if (private || prefs.incognito) null else clipboard.justCopied()
        // Some apps start a field twice in a row, so the offer stays for a moment instead of vanishing.
        if (copied != null && !password && (copied.time != lastOffered || SystemClock.uptimeMillis() - offeredAt < 3000)) {
            if (copied.time != lastOffered) offeredAt = SystemClock.uptimeMillis()
            lastOffered = copied.time
            deck?.bar?.showPaste(copied.text)
            request++
        }
        updateSelectionTools()
        // The theme and every other choice may have changed in settings.
        prefs.languageList().let { if (language.code != prefs.language && prefs.language in it) setLanguage(prefs.language) }
    }

    private val updatePoll = Runnable { scheduleKeyboardUpdate() }
    private val updateNotice = Runnable { renderKeyboardUpdate() }
    private val updateListener: () -> Unit = { renderKeyboardUpdate() }

    private fun updateEligible() = clipboardEditor && isInputViewShown && !locked &&
        !editorMode.password && !editorMode.literal && !editorMode.numeric && !prefs.incognito && prefs.updateChecks &&
        (currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0

    private fun scheduleKeyboardUpdate() {
        main.removeCallbacks(updatePoll)
        if (!updateEligible()) return
        com.onewave.onekey.settings.AppUpdates.check(applicationContext, false, keyboard = true)
        renderKeyboardUpdate()
        main.postDelayed(updatePoll, 900_000L)
    }

    private fun renderKeyboardUpdate() {
        main.removeCallbacks(updateNotice)
        val d = deck ?: return
        val release = com.onewave.onekey.settings.AppUpdates.release
        if (!updateEligible() || release == null || UpdatePrompt.snoozed(release.version, prefs.updateLater,
                prefs.updateLaterUntil, System.currentTimeMillis())) {
            d.showUpdate(null)
            return
        }
        if (d.hasUpdate(release.version)) return
        if (inner != null || d.panelOpen || voicePanel != null || glides.pending || word.isNotEmpty()) {
            main.postDelayed(updateNotice, 1400L)
            return
        }
        d.showUpdate(release.version, {
            // The installer/download stays in Settings; no app is launched until the user taps.
            runCatching {
                startActivity(Intent(this, SettingsActivity::class.java).putExtra("page", "update")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                requestHideSelf(0)
            }.onFailure { toast("Open 1-key Settings to install the update") }
        }, {
            prefs.updateLater = release.version
            prefs.updateLaterUntil = System.currentTimeMillis() + 86_400_000L
            com.onewave.onekey.settings.AppUpdates.sheet = false
            d.showUpdate(null)
        })
    }

    private fun stopKeyboardUpdates() {
        main.removeCallbacks(updatePoll)
        main.removeCallbacks(updateNotice)
        com.onewave.onekey.settings.AppUpdates.removeListener(updateListener)
        deck?.showUpdate(null)
    }

    private var lastOffered = 0L
    private var offeredAt = 0L

    override fun onFinishInputView(finishingInput: Boolean) {
        clearDeletion()
        stopKeyboardUpdates()
        clipboardEditor = false
        session++
        super.onFinishInputView(finishingInput)
        closeVoice()
        closeInner(restore = false)
        resetEditing()
        dropWord()
        saveLearning()
    }

    override fun onUpdateSelection(
        oldStart: Int, oldEnd: Int, newStart: Int, newEnd: Int, composingStart: Int, composingEnd: Int,
    ) {
        super.onUpdateSelection(oldStart, oldEnd, newStart, newEnd, composingStart, composingEnd)
        if (inner != null) return
        val wasSelected = selected
        selected = newStart >= 0 && newEnd >= 0 && newStart != newEnd
        if (selected || wasSelected) updateSelectionTools()
        if (selected || newStart < oldStart || newStart > oldStart + 1) lastSpace = 0L
        // The user moved the cursor out of the word being typed.
        if (word.isNotEmpty() && (newStart != composingEnd || newEnd != composingEnd)) {
            currentInputConnection?.finishComposingText()
            dropWord()
            undo = null
            previousWords = if (private) "" else readPreviousWords()
            refresh()
        }
    }

    override fun onDestroy() {
        stopKeyboardUpdates()
        predictions.clear()
        closeVoice()
        glides.cancel()
        running = null
        clipboard.stop()
        // If the keyboard is still open, Android closes it here, which saves what was learned.
        // The workers must be running for that, so they stop afterwards.
        super.onDestroy()
        main.removeCallbacksAndMessages(null)
        worker.execute { engine?.close(); engine = null }
        worker.shutdown()
        helper.shutdown()
        downloads.shutdownNow()
        mediaSearchTask?.cancel(true)
        mediaWorker.shutdownNow()
    }

    // Typing ----------------------------------------------------------------

    private fun keyChoice() = KeyChoice(prefs.emojiKey, prefs.commaKey, prefs.periodKey, prefs.holdSymbols)
    /** A comma or full stop was typed, so the next letter starts after a space. */
    private var spaceNext = false

    override fun onText(text: String) {
        if (finishVoiceForReview()) return
        if (voicePanel != null) closeVoice()
        val x = keys?.tapX ?: Float.NaN
        val y = keys?.tapY ?: Float.NaN
        if (glides.pending) return glides.defer { typeText(text, x, y) }
        typeText(text, x, y)
    }

    private fun typeText(text: String, x: Float, y: Float) {
        clearDeletion()
        val ic = input ?: return
        undo = null
        val view = keys
        val out = if (view != null && (view.shifted || view.capsLock)) typing.upper(text) else text
        if (out.isEmpty()) return
        val partOfWord = out.all { it.isWordPart() || it == '\'' && word.isNotEmpty() }
        reading?.let { sounds ->
            val sound = out.length == 1 && (out[0] in 'a'..'z' || out[0] == '\'' && word.isNotEmpty() || out[0] == 'ー' || out[0] == '-' && word.isNotEmpty() && language.code == "ja")
            if (sound && word.length < 60) {
                word.append(out)
                ic.composePlain(sounds.display(word.toString()))
            } else {
                if (word.isNotEmpty()) commitWord(correct = true)
                ic.commitText(out, 1)
            }
            if (view?.capsLock == false) view.shifted = false
            return refresh()
        }
        val afterSpace = lastSpace != 0L && !selected
        lastSpace = 0
        if (partOfWord && !private) {
            // A tap after a glided word starts the next word, unless it is an apostrophe.
            if (glided && word.isNotEmpty() && out != "'") { commitWord(correct = false); ic.commitText(" ", 1); if (view != null && !view.capsLock) view.shifted = false }
            else if (!afterSpace && word.isEmpty()) resumeWord(ic)
        }
        if (spaceNext && !private && out[0].isWordPart() && ic.getTextBeforeCursor(1, 0)?.toString() in SPACE_AFTER) ic.commitText(" ", 1)
        spaceNext = !private && out in SPACE_AFTER && prefs.autoSpace && ic.getTextBeforeCursor(1, 0)?.lastOrNull()?.isWordPart() == true
        if (private || !partOfWord) {
            // Punctuation settles the word. Correcting here as well keeps "teh," tidy.
            if (word.isNotEmpty()) commitWord(correct = !private && out in ENDS_WORD)
            ic.commitText(out, 1)
            if (out in ENDS_SENTENCE) { previousWords = ""; checkSoon() }
            if (out == "'" && prefs.backToLetters && view != null && view.board.rows.none { r -> r.any { it.kind == Kind.SHIFT } }) onKey(Kind.LETTERS)
        } else {
            val joined = if (out.length != 1) null else when (language.code) {
                "vi" -> Telex.type(word.toString(), out[0])
                "ko" -> Hangul.type(word.toString(), out[0])
                else -> null
            }
            if (joined != null) { word.setLength(0); word.append(joined) } else word.append(out)
            // Keep known geometry even if a neighbouring character came from
            // a long press or restored text. Script transforms invalidate it.
            if (joined != null) {
                taps.clear()
                repeat(word.length * 2) { taps += Float.NaN }
            } else if (out.length == 1 && x.isFinite() && y.isFinite()) {
                taps += x; taps += y
            } else repeat(out.length * 2) { taps += Float.NaN }
            ic.composePlain(word)
        }
        if (view?.capsLock == false) {
            if (out in ENDS_SENTENCE) updateShift() else view.shifted = false
        }
        refresh()
    }

    /**
     * Typing right behind a word carries that word on. Otherwise its new ending would count as a
     * word of its own, and be corrected as one.
     */
    private fun resumeWord(ic: InputConnection) {
        if (selected && inner == null) { fragment = true; return }
        val before = ic.getTextBeforeCursor(32, 0)?.toString().orEmpty().takeLastWhile { it.isWordPart() || it == '\'' }.trimStart('\'')
        if (before.isEmpty()) return
        if (before.length > 24) { fragment = true; return }
        if (ic.getTextAfterCursor(1, 0)?.firstOrNull()?.isWordPart() == true) { fragment = true; return }
        // Mark the existing prefix in place. Never delete and reinsert text to resume it.
        val cursor = if (inner != null) inner!!.cursor else {
            val extracted = ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = 64 }, 0)
            if (extracted == null || extracted.selectionStart != extracted.selectionEnd) { fragment = true; return }
            extracted.startOffset + extracted.selectionEnd
        }
        if (cursor < before.length || !ic.setComposingRegion(cursor - before.length, cursor)) { fragment = true; return }
        word.append(before)
        repeat(before.length * 2) { taps += Float.NaN }
        previousWords = readPreviousWords().split(' ').filter(String::isNotEmpty).dropLast(1).joinToString(" ")
    }

    override fun onKey(kind: Kind) {
        clearDeletion()
        if (finishVoiceForReview()) return
        if (voicePanel != null) closeVoice()
        if (glides.pending) return glides.defer { onKey(kind) }
        val ic = input ?: return
        val view = keys ?: return
        spaceNext = false
        if (word.isNotEmpty() && reading != null && (kind == Kind.SPACE || kind == Kind.ENTER)) {
            // Space takes the first choice. Enter keeps the letters or kana as they are.
            commitWord(correct = kind == Kind.SPACE)
            return refresh()
        }
        when (kind) {
            Kind.SPACE -> {
                if (prefs.snippetAutoExpand && expandSnippet()) return
                val now = SystemClock.uptimeMillis()
                val ordinary = word.isNotEmpty() && (currentInputEditorInfo?.inputType ?: 0) and (InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_CAP_WORDS) == 0
                val quick = prefs.doubleSpace && !private && word.isEmpty() && lastSpace > 0 && now - lastSpace < 600
                val before = if (quick) ic.getTextBeforeCursor(2, 0)?.toString().orEmpty() else ""
                if (before.length == 2 && (before[0].isWordPart() || before[0].isDigit()) && before[1] == ' ') {
                    ic.deleteSurroundingText(1, 0)
                    ic.commitText(if (language.stop == "。") ". " else "${language.stop} ", 1)
                    previousWords = ""
                    lastSpace = 0
                } else {
                    val corrected = commitWord(correct = !private)
                    ic.commitText(" ", 1)
                    undo = corrected?.let { it.first to it.second + " " }
                    lastSpace = now
                }
                if (ordinary && !view.capsLock) view.shifted = false else updateShift()
                checkSoon()
            }
            Kind.DELETE -> delete()
            Kind.ENTER -> {
                commitWord(correct = false)
                onInnerEnter?.let { it(); return }
                val action = action(currentInputEditorInfo)
                if (action == EditorInfo.IME_ACTION_NONE || !ic.performEditorAction(action)) ic.commitText("\n", 1)
                previousWords = ""
                updateShift()
            }
            Kind.SHIFT -> {
                val now = SystemClock.uptimeMillis()
                if (view.capsLock) {
                    view.capsLock = false
                    view.shifted = false
                } else if (lastShift > 0 && now - lastShift < 350) {
                    view.shifted = true
                    view.capsLock = true
                } else {
                    view.shifted = !view.shifted
                }
                lastShift = now
            }
            Kind.NUMPAD -> view.board = Board.numbers(manual = true)
            Kind.SYMBOLS -> view.board = Board.symbols()
            Kind.MORE_SYMBOLS -> view.board = Board.moreSymbols()
            Kind.LETTERS -> view.board = typing.board(password || prefs.numberRow, keyChoice())
            Kind.EMOJI -> { if (reviewingSpeech) draftEmoji?.invoke() else openEmoji(); return }
            Kind.TEXT -> Unit
        }
        refresh()
    }

    private fun delete() {
        lastSpace = 0L
        val ic = input ?: return
        if (undoReplacement()) return
        if (word.isNotEmpty()) {
            val korean = language.code == "ko"
            // One press takes back a glided word, because it came in one go.
            if (glided) { ic.setComposingText("", 1); ic.finishComposingText(); dropWord(); updateShift(); return }
            val originalLength = word.length
            val transformed = reading?.shorter(word.toString()) ?: if (korean) Hangul.back(word.toString()) else null
            if (transformed != null) { word.setLength(0); word.append(transformed) }
            else word.setLength(word.offsetByCodePoints(word.length, -1))
            if (transformed == null && taps.size == originalLength * 2) {
                repeat((originalLength - word.length) * 2) { taps.removeAt(taps.lastIndex) }
            } else {
                taps.clear()
                repeat(word.length * 2) { taps += Float.NaN }
            }
            ic.composePlain(shown())
        } else if (!ic.getSelectedText(0).isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            // A key event lets the app delete a whole emoji or its own chips.
            inner?.deleteBack() ?: sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
        updateShift()
    }

    override fun onMoveCursor(steps: Int) {
        if (voicePanel != null) closeVoice()
        if (glides.pending) return glides.defer { onMoveCursor(steps) }
        if (word.isNotEmpty()) commitWord(correct = false)
        undo = null
        spaceNext = false
        inner?.let { it.moveCursor(steps); return }
        walk(if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT, kotlin.math.abs(steps))
    }

    private var stickRight = 0
    private var stickDown = 0

    override fun onStick(right: Int, down: Int) {
        if (voicePanel != null) closeVoice()
        if (glides.pending) return glides.defer { onStick(right, down) }
        if (right == 0 && down == 0) { stickRight = 0; stickDown = 0; return }
        if (word.isNotEmpty()) commitWord(correct = false)
        undo = null
        spaceNext = false
        inner?.let { if (right != 0) { it.moveCursor(right); stickRight += right }; return }
        if (right != 0) stickRight += walk(if (right < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT, kotlin.math.abs(right)) * right.coerceIn(-1, 1)
        if (down != 0) stickDown += walk(if (down < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN, kotlin.math.abs(down)) * down.coerceIn(-1, 1)
    }

    override fun onStickUndo() {
        val (right, down) = stickRight to stickDown
        onStick(0, 0)
        if (right != 0 || down != 0) onStick(-right, -down)
    }

    /**
     * Arrow keys at the very start or end of a text would jump to another field, so they stop there.
     * Returns how many steps were made.
     */
    private fun walk(key: Int, steps: Int): Int {
        val ic = currentInputConnection ?: return 0
        val back = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_UP
        repeat(steps.coerceAtMost(12)) { made ->
            val rest = if (back) ic.getTextBeforeCursor(1, 0) else ic.getTextAfterCursor(1, 0)
            if (rest != null && rest.isEmpty()) return made
            sendDownUpKeyEvents(key)
        }
        return steps.coerceAtMost(12)
    }

    override fun onGlide(path: FloatArray) {
        if (finishVoiceForReview()) return
        if (voicePanel != null) closeVoice()
        if (glides.pending) return glides.defer { onGlide(path) }
        val view = keys ?: return
        // A swipe during cold start or language loading waits behind the dictionary load.
        if (loadedCode != language.code) {
            val token = glides.start()
            worker.execute {
                main.post { glides.finish(token) { if (loadedCode == language.code) onGlide(path) } }
            }
            return
        }
        val current = engine ?: return
        placeKeys(view)
        // The word that is still open is settled by this glide, so it comes before it.
        val before = "$previousWords $word".trim()
        val script = if (!private && inner == null && language.code == "en-hi") prefs.romanTarget else ""
        val (shifted, caps) = view.shifted to view.capsLock
        // Stabilise the ends of a stroke only inside a letter's confident centre.
        val board = view.board
        com.onewave.onekey.keyboard.SwipeIntent.trimLift(path, board.keyWidth, board.rowHeight)
        if (path.size >= 4) for (i in intArrayOf(0, path.size - 2)) {
            val key = board.touchAt(path[i], path[i + 1]) ?: continue
            if (key.kind == Kind.TEXT && key.text.any { it.isWordPart() }) {
                com.onewave.onekey.keyboard.SwipeIntent.anchor(path, i, key.centreX, key.centreY, board.keyWidth, board.rowHeight)
            }
        }
        predictions.clear()
        val token = glides.start()
        request++
        deck?.bar?.showWords(emptyList(), emptyList())
        val editor = session
        val layout = language
        worker.execute {
            val found = runCatching {
                val ranked = if (current === engine) current.glide(before, path) else emptyList()
                val converted = ranked.firstOrNull()?.let { romanChoice(script, it.lowercase()) }
                if (converted == null) ranked else listOf(converted) + ranked
            }.getOrDefault(emptyList())
            main.post {
                glides.finish(token) {
                    if (editor == session && layout === language && current === engine) {
                        if (found.isNotEmpty()) insertGlide(found, shifted, caps) else {
                            refresh()
                            toast("Swipe not recognised. Try again or tap the letters.")
                        }
                    }
                }
            }
        }
    }

    /** The board the engine knows, so that it is only told about changes. */
    @Volatile private var placed: List<Any>? = null

    private fun placeKeys(view: KeyboardView) {
        val current = engine ?: return
        val board = view.board
        val first = board.rows.first().first()
        val now = listOf(board, board.keyWidth, board.rowHeight, first.left, first.top, view.width)
        if (now == placed) return
        // In Hindi and Bengali each key stands for two letters, and a tap or glide can mean either.
        if (board.keyWidth <= 0 || board.rowHeight <= 0) return
        val letters = board.rows.flatten().filter { it.kind == Kind.TEXT }.flatMap { key ->
            val alternatives = (if (language.cased) "" else language.upper(key.text)) +
                language.accents[key.text.singleOrNull()].orEmpty()
            (key.text + alternatives).filter { it.isWordPart() }.map { key to it.toString() }
        }.sortedBy { it.first.text != it.second }.distinctBy { it.second }
        if (letters.size < 10) return
        placed = now
        val names = letters.joinToString("") { it.second }
        val centres = FloatArray(letters.size * 2) { i -> letters[i / 2].first.let { if (i % 2 == 0) it.centreX else it.centreY } }
        val (width, height) = board.keyWidth to board.rowHeight
        worker.execute { if (engine === current) current.placeKeys(names, centres, width, height) }
    }

    private fun taps(typed: String) = if (taps.size == typed.length * 2 && taps.any(Float::isFinite)) taps.toFloatArray() else FloatArray(0)

    private fun insertGlide(found: List<String>, shifted: Boolean, caps: Boolean) {
        val ic = input ?: return
        prepared = null
        if (address) { ic.commitText(found.first(), 1); return }
        val prior = word.lastOrNull()
        commitWord(correct = false)
        val before = prior?.toString() ?: ic.getTextBeforeCursor(1, 0)
        if (!before.isNullOrEmpty() && !before[0].isWhitespace() && before[0] !in "([{\"'") ic.commitText(" ", 1)
        val expanded = if (inner == null && !private && !caps && !literal && prefs.romanTarget.isEmpty()) found.flatMap { raw ->
            val contraction = InstantEnglish.suggest(language.code, raw)?.takeIf { it.contains(39.toChar()) }
            if (contraction != null && prefs.autocorrect && !InstantEnglish.protect(language.code, raw))
                listOf(contraction, raw) else listOfNotNull(raw, contraction)
        }.distinct() else found
        val styled = expanded.map { if (caps && language.cased) language.upper(it) else if (shifted) language.title(it) else it }
        word.append(styled.first())
        ic.composePlain(word)
        glided = true
        prepared = null
        if (!caps) keys?.shifted = false
        showWords(styled.drop(1))
    }

    /** Finish the current word. Returns what was typed and its replacement, if corrected. */
    private fun commitWord(correct: Boolean): Pair<String, String>? {
        if (word.isEmpty()) return null
        val typed = word.toString()
        reading?.let { sounds ->
            input?.commitText(if (correct) sounds.convert(typed) else sounds.display(typed), 1)
            dropWord()
            return null
        }
        val eligible = (language.code != "en-hi" || prefs.romanTarget.isEmpty()) && inner == null && correct && !fragment && !glided && typed != keptWord
        val fix = when {
            !eligible -> null
            prefs.cautiousTyping && !InstantEnglish.safe(language.code, typed) -> null
            !prefs.autocorrect || InstantEnglish.protect(language.code, typed) -> null
            InstantEnglish.fix(language.code, typed) != null -> InstantEnglish.fix(language.code, typed)
            prefs.cautiousTyping -> null
            else -> prepared?.forWord(request, typed)?.let { matchCase(typed, it) }
        }?.takeIf { it != typed }
        keptWord = ""
        val final = fix ?: typed
        if (fix == null) input?.finishComposingText() else input?.commitText(final, 1)
        remember(final)
        dropWord()
        return fix?.let { typed to it }
    }

    // A styled composing buffer avoids the editor's default underline in standard Android fields.
    // The composing region stays live for correction, undo and script conversion.
    private fun InputConnection.composePlain(value: CharSequence) =
        setComposingText(android.text.SpannableString(value), 1)

    private val check = Runnable { checkSentence() }

    /** Look at the grammar once the user pauses. */
    private fun checkSoon() {
        main.removeCallbacks(check)
        // The checker knows English and Hinglish. Any other language would only be spoiled.
        if (prefs.liveGrammar && prefs.romanTarget.isEmpty() && !private && inner == null && language.code.startsWith("en")) main.postDelayed(check, 650)
    }

    private fun checkSentence() {
        if (private || glides.pending || inner != null || word.isNotEmpty() || undo != null || deck?.bar?.open != false) return
        val before = currentInputConnection?.getTextBeforeCursor(400, 0)?.toString() ?: return
        // Whole sentences only, starting after an earlier full stop when the text was cut.
        val from = if (before.length < 400) 0 else before.indexOfFirst { it in ".!?\n" } + 1
        val old = before.substring(from)
        if (Sensitive.code(old) || old.count(Char::isWhitespace) < 2) return
        val ticket = request
        val context = applicationContext
        worker(helper) {
            // Spaces at the end belong to the user, so they are kept exactly.
            val body = old.trimEnd()
            val fixed = runCatching { Grammar.fix(context, body)?.text }.getOrNull() ?: return@worker
            if (fixed == body || fixed == "$body.") return@worker
            val label = Change.between(body, fixed).filter { it.kind == Change.Kind.NEW && it.text.isNotBlank() }.joinToString(", ") { it.text.trim() }.ifEmpty { fixed.takeLast(40) }
            main.post {
                if (ticket != request || private || inner != null || voicePanel != null || old == skippedFix) return@post
                deck?.bar?.showFix(label.take(48)) {
                    if (ticket != request || private || inner != null || glides.pending) return@showFix
                    if (currentInputConnection?.getTextBeforeCursor(old.length, 0)?.toString() == old) {
                        skippedFix = old
                        openGrammar(Piece(old, false, -1))
                    } else refresh()
                }
            }
        }
    }

    /** A fix the user has seen, so it is not offered again straight after undoing it. */
    private var skippedFix = ""

    private fun remember(final: String) {
        if (private) return
        val previous = previousWords.substringAfterLast(' ')
        val current = engine
        if (!noLearning && !Sensitive.code(final) && !Sensitive.code(previous)) worker.execute { if (current === engine) current?.learn(previous, final) }
        previousWords = "$previous $final".trim()
    }

    private fun matchCase(typed: String, replacement: String) = when {
        !language.cased -> replacement
        typed.length > 1 && typed.all { !it.isLetter() || it.isUpperCase() } -> language.upper(replacement)
        typed.first().isUpperCase() -> language.title(replacement)
        else -> replacement
    }

    private fun dropWord() {
        word.setLength(0)
        prepared = null
        taps.clear()
        glided = false
        fragment = false
        request++
    }

    private fun readPreviousWords(): String {
        val before = input?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val sentence = before.takeLastWhile { it !in ".!?।۔\n" }
        return sentence.split(Regex("[^\\p{L}\\p{M}']+")).filter(String::isNotEmpty).takeLast(2).joinToString(" ")
    }

    private fun action(info: EditorInfo?): Int {
        val options = info?.imeOptions ?: return EditorInfo.IME_ACTION_NONE
        if (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return EditorInfo.IME_ACTION_NONE
        val action = options and EditorInfo.IME_MASK_ACTION
        return if (action == EditorInfo.IME_ACTION_UNSPECIFIED) EditorInfo.IME_ACTION_NONE else action
    }

    private fun updateShift() {
        val view = keys ?: return
        if (view.capsLock) return
        val type = if (inner != null) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES else currentInputEditorInfo?.inputType ?: 0
        view.shifted = typing.cased && prefs.autocapital && !private && word.isEmpty() && type != 0 &&
            (if (type and (InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_CAP_WORDS) != 0)
                (input?.getCursorCapsMode(type) ?: 0) != 0
            else sentenceStart(input?.getTextBeforeCursor(48, 0)))
    }

    // Snippets operate on the real text around the cursor (not just the composing word).
    private fun snippetToken(): String? {
        if (private || editorMode.literal || address || inner != null || selected || glided || fragment ||
            locked || prefs.incognito || prefs.romanTarget.isNotEmpty() || reading != null ||
            currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0 ||
            shortcuts.all().isEmpty()) return null
        val ic = input ?: return null
        if (!ic.getSelectedText(0).isNullOrEmpty()) return null
        val before = ic.getTextBeforeCursor(SnippetRules.MAX_TRIGGER + 2, 0)?.toString() ?: return null
        val after = ic.getTextAfterCursor(1, 0)?.toString() ?: return null
        return SnippetRules.token(before, after)?.takeUnless { it == keptWord }
    }

    private fun expandSnippet(choice: String? = null, expected: String? = null): Boolean {
        val token = snippetToken() ?: return false
        if (expected != null && expected != token) return false
        val selected = choice ?: SnippetRules.key(token)
        if (choice != null && SnippetRules.matches(shortcuts.all(), token).none { it.key == selected }) return false
        val body = SnippetRules.render(shortcuts.expand(selected) ?: return false)
        val ic = input ?: return false
        if (ic.getTextBeforeCursor(token.length, 0)?.toString() != token) return false
        // A Space expansion separates the next word, except where the saved ending is whitespace.
        val replacement = if (body.lastOrNull()?.isWhitespace() == true) body else "$body "
        ic.beginBatchEdit()
        try {
            ic.finishComposingText()
            dropWord()
            if (!ic.deleteSurroundingText(token.length, 0)) return false
            if (!ic.commitText(replacement, 1)) { ic.commitText(token, 1); return false }
        } finally { ic.endBatchEdit() }
        // Do not feed saved personal text to word learning or grammar analysis.
        undo = token to replacement
        lastSpace = 0L
        previousWords = ""
        updateShift()
        refresh()
        return true
    }

    private fun undoReplacement(): Boolean {
        val (typed, replaced) = undo ?: return false
        undo = null
        val ic = input ?: return false
        if (selected || private || !ic.getSelectedText(0).isNullOrEmpty() ||
            ic.getTextBeforeCursor(replaced.length, 0)?.toString() != replaced) return false
        ic.beginBatchEdit()
        try {
            if (!ic.deleteSurroundingText(replaced.length, 0)) return false
            if (!ic.commitText(typed, 1)) { ic.commitText(replaced, 1); return false }
        } finally { ic.endBatchEdit() }
        keptWord = typed
        previousWords = ""
        lastSpace = 0L
        return true
    }

    // Suggestions -----------------------------------------------------------

    private fun refresh() {
        val ticket = ++request
        if (word.isEmpty() && !private && inner == null && undo != null) {
            val restored = undo!!.first
            deck?.bar?.showCorrectionUndo(restored) {
                if (ticket == request && undoReplacement()) { updateShift(); refresh() }
            }
            return
        }
        if (prefs.snippetSuggestions && !private && inner == null && !prefs.incognito &&
            SnippetRules.mightMatch(shortcuts.all(), word.toString())) {
            val token = snippetToken()
            val matches = token?.let { SnippetRules.matches(shortcuts.all(), it) }.orEmpty()
            if (token != null && matches.isNotEmpty()) {
                deck?.bar?.showSnippets(matches.map { it.key to SnippetRules.preview(it.value) }) { trigger ->
                    if (ticket == request) expandSnippet(trigger, token)
                }
                return
            }
        }
        reading?.let { sounds ->
            val typed = word.toString()
            if (typed.isEmpty()) {
                if (private || inner != null) return showWords(emptyList())
                val hint = if (language.code == "zh") "Pinyin · nihao → 你好" else "Romaji · kana → かな"
                return deck?.bar?.showMany(listOf(hint), snippet = true) { openLanguages() } ?: Unit
            }
            predictions.submit {
                if (ticket != request) return@submit
                val found = sounds.candidates(typed)
                main.post { if (ticket == request) { offered = found; deck?.bar?.showMany(found.map { it.text }) } }
            }
            return
        }
        val current = engine
        if (private) return showWords(emptyList())
        val typed = word.toString()
        val before = previousWords
        val lang = language
        val suggest = prefs.suggestions && (typed.isNotEmpty() || prefs.nextWords)
        val target = if (inner == null && lang.code == "en-hi") prefs.romanTarget else ""
        val correct = inner == null && !InstantEnglish.protect(lang.code, typed) && target.isEmpty() && prefs.autocorrect && !fragment && !glided && typed != keptWord && correctionEligible(typed)
        val instantFix = if (inner == null && target.isEmpty() && !fragment && !glided)
            InstantEnglish.suggest(lang.code, typed) else null
        if (!suggest) showWords(emptyList())
        else if (instantFix != null) showWords(listOf(typed, instantFix).distinct())
        else {
            // Never leave a previous word's clickable choices visible while this request is pending.
            val matching = if (typed.isEmpty()) emptyList() else
                visibleSuggestions.filter { it.startsWith(typed, ignoreCase = true) && !it.equals(typed, true) }
            visibleSuggestions = (listOf(typed).filter(String::isNotEmpty) + matching).take(3)
            deck?.bar?.showWords(visibleSuggestions, emptyList())
        }
        if (current == null || loadedCode != lang.code || (!suggest && !correct)) return
        keys?.let(::placeKeys)
        val touches = taps(typed)
        val hide = prefs.hideOffensive
        val people = prefs.contacts && typed.length > 1 && !prefs.incognito
        predictions.submit {
            if (ticket != request) return@submit
            if (current !== engine) return@submit
            val lower = lang.lower(typed)
            // One native scan produces both answers. Never block the main thread
            // or allow stale input to become an automatic correction.
            val mayCorrect = correct && !prefs.cautiousTyping && instantFix == null && (!people || names.none { it.equals(typed, true) })
            val result = current.analyze(before, lower, touches, mayCorrect, if (suggest) 3 else 0)
            if (ticket != request) return@submit
            val fix = result.correction?.takeUnless { hide && it.lowercase() in hidden }
            if (fix != null) prepared = PreparedCorrection(ticket, typed, fix)
            if (!suggest || ticket != request) return@submit
            val usual = result.words.filterNot { hide && it.lowercase() in hidden }
            if (ticket != request) return@submit
            val named = if (people) names.firstOrNull { it.length > typed.length && it.startsWith(typed, ignoreCase = true) } else null
            val normal = if (named == null || usual.any { it.equals(named, true) }) usual else usual.take(2) + named
            val extra = when {
                target.isNotEmpty() -> romanChoice(target, lower)
                lang.code == "en-hi" -> ChatWords.predict(before, lower)
                else -> null
            }
            val latin = if (target == "bn") Banglish.predict(before, lower) else null
            val found = if (extra == null && latin == null) normal else
                (listOfNotNull(extra, latin) + normal).distinct().take(3)
            main.post {
                if (ticket != request) return@post
                val display = when {
                    typed.isNotEmpty() -> found.map { matchCase(typed, it) }
                    !lang.cased -> found
                    keys?.capsLock == true -> found.map { lang.upper(it) }
                    keys?.shifted == true -> found.map { lang.title(it) }
                    else -> found
                }
                val suggestions = if (instantFix != null) (listOf(typed, instantFix) + display).distinct().take(3) else display
                showWords(if (typed.isNotEmpty() && suggestions.isEmpty()) listOf(typed) else suggestions)
            }
        }
    }

    private val hidden by lazy { readAsset("dict/hidden.txt").lines().map(String::trim).filter(String::isNotEmpty).toSet() }
    /** First and last names from contacts. Kept in memory only. */
    @Volatile private var names: List<String> = emptyList()

    private fun loadNames() {
        if (prefs.incognito || !prefs.contacts || checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) { names = emptyList(); return }
        if (names.isNotEmpty()) return
        worker(helper) {
            val column = android.provider.ContactsContract.Contacts.DISPLAY_NAME_PRIMARY
            names = runCatching {
                contentResolver.query(android.provider.ContactsContract.Contacts.CONTENT_URI, arrayOf(column), null, null, null)?.use { rows ->
                    buildList { while (rows.moveToNext()) addAll(rows.getString(0).orEmpty().split(' ', '-', '.')) }
                }
            }.getOrNull().orEmpty().filter { it.length > 2 && it.all(Char::isLetter) }.distinct()
        }
    }

    private var visibleSuggestions = emptyList<String>()

    private fun showWords(words: List<String>) {
        visibleSuggestions = words
        val last = if (word.isNotEmpty()) word.toString() else previousWords.substringAfterLast(' ')
        val faces = if (private || !prefs.emojiSuggestions || last.isEmpty()) emptyList() else emoji.suggest(last)
        deck?.bar?.showWords(words, faces.take(2))
    }

    // Top bar and panels ------------------------------------------------------

    override fun onPress(kind: Kind, held: Boolean) {
        if (kind != Kind.SHIFT) lastShift = 0L
        deck?.bar?.collapse()
        if (held) feel.hold(keys) else feel.press(kind, keys)
    }

    override fun onHold(kind: Kind) {
        if (finishVoiceForReview()) return
        if (voicePanel != null) closeVoice()
        if (glides.pending) return glides.defer { onHold(kind) }
        if (kind == Kind.SPACE) { if (inner == null && !editorMode.numeric) openLanguages() } else {
            commitWord(correct = false)
            input?.commitText("\n", 1)
            previousWords = ""
            spaceNext = false
            updateShift()
            refresh()
        }
    }

    private fun romanName(code: String) = if (code == "bn") "Banglish" else "ABC → " + Language.find(code).english

    private fun openLanguages() {
        val deck = deck ?: return
        commitWord(correct = false)
        deck.bar.open = true
        val target = prefs.romanTarget
        val choices = (prefs.languageList() + listOf("en", "en-hi", "hi", "latin-hi", "bn", "latin-bn", "mr", "latin-mr") +
            IndicIndex.scripts.keys.map { "latin-$it" } + Language.all.map { it.code }).distinct()
        deck.showPanel(languagePanel(deck.ui, "Type in", choices, if (target.isEmpty()) language.code else "latin-$target",
            { if (it.startsWith("latin-")) romanName(it.drop(6)) else Language.find(it).name },
            { when (it) {
                "zh" -> "Pinyin · ni → 你"
                "ja" -> "Romaji · ka → か"
                "en-hi" -> "Hinglish"
                else -> if (it.startsWith("latin-")) "Transliterate" else Language.find(it).english
            } }) { choice ->
            if (choice.startsWith("latin-")) setLanguage("en-hi", choice.drop(6)) else setLanguage(choice)
            leavePanel()
        })
    }

    // Confined to the engine worker. Only one script dictionary is indexed at a time.
    private var reverseIndex: IndicIndex? = null
    private fun romanChoice(code: String, key: String): String? {
        if (code !in IndicIndex.scripts || key.length !in 1..36 || key.any { it !in 'a'..'z' }) return null
        if (code == "hi") return hindiScript(applicationContext).convert(key).takeIf { it != key }
        if (reverseIndex?.code != code) reverseIndex = IndicIndex(code, readAsset("dict/" + Language.find(code).dictionary + ".txt").lineSequence())
        return reverseIndex?.find(key)
    }

    private fun setLanguage(code: String, target: String = "") {
        glides.cancel()
        prefs.romanTarget = target
        keptWord = ""
        undo = null
        if (code !in prefs.languageList()) prefs.languages = (prefs.languageList() + code).joinToString(",")
        commitWord(correct = false)
        saveLearning()
        language = Language.find(code)
        offered = emptyList()
        prefs.language = language.code
        val next = language
        request++
        previousWords = ""
        worker.execute { loadEngine(next); main.post(::refresh) }
        keys?.apply {
            capsLock = false
            shifted = false
            lastShift = 0L
            board = fieldBoard()
            glideEnabled = (!private || address) && prefs.glide
            applyLanguage(this)
        }
        updateShift()
    }

    private data class Deleted(val connection: InputConnection, val text: String, val left: String, val right: String)
    private var deleted: Deleted? = null
    private val forgetDeletion = Runnable { deleted = null }
    private fun clearDeletion() {
        main.removeCallbacks(forgetDeletion)
        deleted = null
    }

    private fun restoreDeletion() {
        val item = deleted ?: return
        clearDeletion()
        val ic = input ?: return
        if (private || item.connection !== ic || word.isNotEmpty() || !ic.getSelectedText(0).isNullOrEmpty()) return
        if (ic.getTextBeforeCursor(32, 0)?.toString() != item.left ||
            ic.getTextAfterCursor(32, 0)?.toString() != item.right) return
        if (ic.commitText(item.text, 1)) {
            previousWords = readPreviousWords()
            updateShift()
            refresh()
        }
    }

    override fun onDeleteWord(count: Int) {
        if (finishVoiceForReview()) return
        if (voicePanel != null) closeVoice()
        if (glides.pending) return glides.defer { onDeleteWord(count) }
        if (count < 0) return restoreDeletion()
        clearDeletion()
        val ic = input ?: return
        if (private || count == 0) return
        val selection = ic.getSelectedText(0)?.toString().orEmpty()
        if (selection.length > 2048) return
        val before = ic.getTextBeforeCursor(2048, 0)?.toString() ?: return
        val text = selection.ifEmpty { com.onewave.onekey.keyboard.DeleteDrag.suffix(before, count) }
        if (text.isEmpty() || text.first().isLowSurrogate()) return
        val left = before.dropLast(if (selection.isEmpty()) text.length else 0).takeLast(32)
        val right = ic.getTextAfterCursor(32, 0)?.toString()
        undo = null
        lastSpace = 0L
        spaceNext = false
        ic.beginBatchEdit()
        val ok = try {
            ic.finishComposingText()
            dropWord()
            if (selection.isEmpty()) ic.deleteSurroundingText(text.length, 0) else ic.commitText("", 1)
        } finally { ic.endBatchEdit() }
        previousWords = readPreviousWords()
        updateShift()
        refresh()
        if (ok && right != null) {
            val item = Deleted(ic, text, left, right)
            deleted = item
            main.postDelayed(forgetDeletion, 8000)
            if (inner == null) deck?.bar?.showUndo(text.trim().take(40)) {
                if (deleted === item) restoreDeletion()
            }
        }
    }

    override fun onWord(word: String) { if (voicePanel != null) closeVoice(); choose(word) }

    override fun onForget(word: String) {
        val current = engine ?: return
        worker.execute { current.forget(word.lowercase()); main.post(::refresh) }
        toast("1-key will no longer remember \u201C$word\u201D")
    }

    override fun onEmoji(emoji: String) {
        if (voicePanel != null) closeVoice()
        if (glides.pending) return glides.defer { onEmoji(emoji) }
        // Typing "pizza" and tapping its emoji keeps the word and adds the emoji.
        if (word.isNotEmpty()) { commitWord(correct = false); input?.commitText(" ", 1) }
        input?.commitText(emoji, 1)
        // Text faces come this way too, and have no place among the recent emoji.
        if (!private && !prefs.incognito && this.emoji.find(emoji) != null) EmojiPanel.remember(prefs, emoji)
        refresh()
    }

    override fun onPaste(text: String) {
        if (voicePanel != null) closeVoice()
        if (glides.pending) return glides.defer { onPaste(text) }
        offeredAt = 0
        commitWord(correct = false)
        input?.commitText(text, 1)
        deck?.bar?.showWords(emptyList(), emptyList())
        refresh()
    }

    override fun onToolsPanel(open: Boolean) {
        if (reviewingSpeech) return toast("Insert or discard your draft first")
        val deck = deck ?: return
        closeVoice()
        closeInner()
        if (!open) return leavePanel()
        commitWord(correct = false)
        val on = buildSet {
            if (prefs.incognito) add(Tool.INCOGNITO)
            if (prefs.mode == "floating") add(Tool.FLOAT)
            if (prefs.mode == "left" || prefs.mode == "right") add(Tool.ONE_HAND)
        }
        deck.bar.open = true
        deck.bar.current = null
        deck.showPanel(toolsPanel(deck.ui, TOOLS.filter(::allowed), on, ::onTool))
    }

    private fun leavePanel() {
        closeVoice()
        deck?.bar?.open = false
        deck?.showKeys()
        selecting = false
        refresh()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && reviewingSpeech) {
            cancelDraft?.invoke()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BACK && (inner != null || deck?.panelOpen == true || voicePanel != null)) {
            closeInner()
            leavePanel()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun allowed(tool: Tool) = !(password || editorMode.numeric) || tool in listOf(Tool.LANGUAGE, Tool.SETTINGS, Tool.THEME, Tool.RESIZE)

    override fun onTool(tool: Tool) {
        if (reviewingSpeech) return toast("Insert or discard your draft first")
        if (glides.pending) return glides.defer { onTool(tool) }
        if (!allowed(tool)) return
        if (tool == Tool.CLIPBOARD && !clipboardAllowed()) return toast("Clipboard history is unavailable in private fields")
        val deck = deck ?: return
        commitWord(correct = false)
        closeVoice()
        closeInner()
        feel.press(Kind.TEXT, keys)
        when (tool) {
            Tool.CLIPBOARD -> { deck.bar.open = true; deck.bar.current = tool; deck.showPanel(clipboardPanel(deck.ui, clipboard, prefs, ::openClipboardSearch) { if (clipboardAllowed()) input?.commitText(it, 1) }) }
            Tool.UNDO, Tool.REDO -> {
                undo = null
                edit(if (tool == Tool.UNDO) Edit.UNDO else Edit.REDO)
                leavePanel()
            }
            Tool.MARKDOWN -> openMarkdown()
            Tool.EDIT -> { deck.bar.open = true; deck.bar.current = tool; deck.showPanel(editPanel(deck.ui, { selecting }, ::edit)) }
            Tool.EMOJI -> openEmoji()
            Tool.GIF -> openMedia(true)
            Tool.SEARCH -> openCommandSearch()
            Tool.ONE_HAND -> { prefs.mode = if (prefs.mode == "right" || prefs.mode == "left") "full" else "right"; rebuild() }
            Tool.FLOAT -> { prefs.mode = if (prefs.mode == "floating") "full" else "floating"; rebuild() }
            Tool.INCOGNITO -> {
                prefs.incognito = !prefs.incognito
                keys?.adaptiveTouch = prefs.adaptiveTouch && !noLearning && !locked
                toast(if (prefs.incognito) "Incognito is on. Nothing you type or copy is remembered." else "Incognito is off.")
                leavePanel()
                renderKeyboardUpdate()
                if (!prefs.incognito) scheduleKeyboardUpdate()
            }
            Tool.THEME, Tool.SETTINGS, Tool.SHORTCUTS -> openSettings(tool)
            Tool.RESIZE -> openResize()
            Tool.GRAMMAR -> if (language.code.startsWith("en")) openGrammar() else toast("Fix grammar works in English and Hinglish. Switch language to use it.")
            Tool.SCRIPT -> switchScript()
            Tool.TRANSLATE -> openTranslate()
            Tool.VOICE -> openVoice()
            Tool.LANGUAGE -> openLanguages()
            Tool.WRITE -> openWriting()
            Tool.MEANING -> openMeaning()
        }
    }

    /** Deliberate plain-text formatting works in Markdown-capable editors without pretending to control their UI. */
    private fun updateSelectionTools() {
        val d = deck ?: return
        showFaces()
        if (!selected || private || literal || locked || prefs.incognito || !prefs.selectionTools ||
            d.panelOpen || inner != null || voicePanel != null || d.bar.open) return d.selection(null)
        val owner = session
        val ui = d.ui
        val row = ui.row()
        for (style in listOf(Markdown.BOLD, Markdown.ITALIC, Markdown.STRIKE, Markdown.CODE, Markdown.QUOTE)) {
            row.addView(ui.chip(style.glyph) {
                if (owner == session && selected && inner == null && !prefs.incognito) openMarkdown(style)
            }.apply {
                contentDescription = style.label
                setPadding(0,0,0,0)
                textSize = 18f
                if (style == Markdown.BOLD) setTypeface(typeface, android.graphics.Typeface.BOLD)
                if (style == Markdown.ITALIC) setTypeface(typeface, android.graphics.Typeface.ITALIC)
                if (style == Markdown.STRIKE) paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
            }.sized(0, ui.px(40), 1f, ui.px(2)))
        }
        row.addView(ui.iconButton(Icon.DOWN, "Hide formatting") { d.selection(null) }.sized(ui.px(42), MATCH))
        d.selection(row)
    }

    private fun openMarkdown(quick: Markdown? = null) {
        if (private || literal || locked) return toast("Markdown is unavailable in private or literal fields")
        val deck = deck ?: return
        val owner = session
        val connection = currentInputConnection ?: return
        val ui = deck.ui
        val heading = ui.row(
            ui.text("Markdown", 18, ui.theme.text, bold = true).sized(0, WRAP, 1f),
            ui.iconButton(Icon.CLOSE, "Close Markdown") { leavePanel() }.sized(ui.px(44), ui.px(44))
        )
        val grid = ui.column()
        fun apply(format: Markdown) {
            if (owner != session || connection !== currentInputConnection || private || literal) return
            val chosen = runCatching { connection.getSelectedText(0)?.toString() }.getOrNull()
            if ((selected || quick != null) && chosen.isNullOrEmpty()) return toast("The app did not allow reading the selection")
            val source = chosen.orEmpty()
            if (source.length > 8000 || Sensitive.code(source)) return toast("Select a shorter, non-sensitive passage")
            val edit = format.format(source, currentInputEditorInfo?.packageName in setOf("com.whatsapp", "com.whatsapp.w4b"))
            connection.beginBatchEdit()
            try {
                // A second commit at cursor position 0 leaves the caret between the two markup parts.
                if (!connection.commitText(edit.before, 1)) return toast("This editor does not support text insertion")
                if (edit.after.isNotEmpty() && !connection.commitText(edit.after, 0)) toast("Editor rejected closing markup")
            } finally { connection.endBatchEdit() }
            previousWords = ""
            undo = null
            leavePanel()
        }
        if (quick != null) {
            apply(quick)
            return
        }
        for (row in Markdown.entries.chunked(3)) {
            val bar = ui.row()
            for (format in row) bar.addView(ui.column(
                ui.text(format.glyph, 20, ui.theme.accent, bold = true).apply { gravity = android.view.Gravity.CENTER },
                ui.text(format.label, 12).apply { gravity = android.view.Gravity.CENTER }
            ).apply {
                gravity = android.view.Gravity.CENTER
                background = ui.glass(15, ui.theme.key, edge = true)
                contentDescription = format.label
                setOnClickListener { apply(format) }
            }.sized(0, ui.px(57), 1f, ui.px(3)))
            grid.addView(bar.sized(MATCH, WRAP))
        }
        val scroller = android.widget.ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(grid) }
        deck.bar.open = true
        deck.bar.current = Tool.MARKDOWN
        deck.showPanel(ui.column(heading.sized(MATCH, WRAP),
            ui.text("Select text to format, or insert at the caret.", 13, ui.theme.hint).sized(MATCH, WRAP),
            scroller.sized(MATCH, 0, 1f)).apply { setPadding(ui.px(10), ui.px(3), ui.px(10), ui.px(6)) }, tall = true)
    }

    /** The selected text, or everything in the field. */
    private class Piece(val text: String, val selected: Boolean, val start: Int)

    private fun readPiece(): Piece? {
        val ic = currentInputConnection ?: return null
        if (private || editorMode.numeric || locked) return null
        fun usable(value: String) = value.isNotBlank() && value.length <= MAX_PIECE && !Sensitive.code(value)
        runCatching { ic.getSelectedText(0)?.toString() }.getOrNull()?.takeIf { it.isNotEmpty() }?.let {
            return if (usable(it)) Piece(it, true, 0) else null
        }
        // If the editor reports a selection but refuses access, never operate on a different range.
        if (selected) return null
        val all = runCatching { ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = MAX_PIECE }, 0) }.getOrNull()
        if (all != null && !all.text.isNullOrEmpty() && all.partialStartOffset < 0 && all.selectionStart == all.selectionEnd)
            return all.text.toString().takeIf(::usable)?.let { Piece(it, false, all.startOffset) }
        return runCatching { ic.getTextBeforeCursor(MAX_PIECE, 0)?.toString() }.getOrNull()?.takeIf(::usable)?.let { Piece(it, false, -1) }
    }

    /** Swap [old] for [new], but only if the field still holds what was read. */
    private fun replace(piece: Piece, old: String, new: String, translationEdit: Boolean = false): Boolean {
        val ic = currentInputConnection ?: return false
        if (private && !(translationEdit && translationAllowed())) return false
        if (piece.start < 0) {
            if (!ic.getSelectedText(0).isNullOrEmpty() || ic.getTextBeforeCursor(old.length, 0)?.toString() != old) return false
            ic.beginBatchEdit()
            try {
                if (!ic.deleteSurroundingText(old.length, 0)) return false
                if (ic.commitText(new, 1)) return true
                ic.commitText(old, 1)
                return false
            } finally { ic.endBatchEdit() }
        }
        if (piece.selected && old == piece.text) return ic.getSelectedText(0)?.toString() == old && ic.commitText(new, 1)
        if (piece.selected && ic.getSelectedText(0)?.isNotEmpty() == true) return false
        val now = ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = MAX_PIECE }, 0) ?: return false
        val text = now.text?.toString() ?: return false
        // After a fix the selection is gone, so look just before the cursor.
        val at = if (!piece.selected) {
            if (text != old || now.startOffset != piece.start) return false
            0
        } else (now.selectionEnd - old.length).takeIf { it >= 0 && text.startsWith(old, it) } ?: return false
        ic.beginBatchEdit()
        val done = ic.setSelection(now.startOffset + at, now.startOffset + at + old.length) && ic.commitText(new, 1)
        ic.endBatchEdit()
        return done
    }

    private fun openGrammar(previewPiece: Piece? = null) {
        val deck = deck ?: return
        val piece = if (private) null else previewPiece ?: readPiece()
        val owner = session
        var fixed = ""
        lateinit var panel: GrammarPanel
        fun failed() = panel.message("Nothing was changed", "The text has changed since it was checked. Please check it again.")
        panel = GrammarPanel(deck.ui, {
            if (owner == session && panel.isAttachedToWindow && piece != null && replace(piece, piece.text, fixed)) {
                previousWords = readPreviousWords()
                updateShift()
                panel.applied()
            } else failed()
        }, {
            if (owner == session && panel.isAttachedToWindow && piece != null && replace(piece, fixed, piece.text)) {
                previousWords = readPreviousWords()
                updateShift()
                leavePanel()
            } else failed()
        }, ::leavePanel)
        deck.bar.open = true
        deck.bar.current = Tool.GRAMMAR
        deck.showPanel(panel, tall = true)
        if (private) return panel.message("Not available here", "1-key never reads passwords or codes.")
        if (piece == null) return panel.message("Nothing to check yet", "Write something first. You can also select part of your text to check only that.")
        val context = applicationContext
        helper.execute {
            val result = runCatching { Grammar.fix(context, piece.text) }.getOrNull()
            val changes = result?.let { Change.between(piece.text, it.text) }
            main.post {
                if (owner != session || !panel.isAttachedToWindow || private) return@post
                when {
                    result == null || changes == null -> panel.message("Something went wrong", "The text could not be checked. Nothing was changed.")
                    result.text == piece.text -> panel.message("Looks good", "No mistakes found. Everything is checked on your phone.")
                    else -> { fixed = result.text; panel.show(changes, result.notes) }
                }
            }
        }
    }

    /** Turn Hinglish into Hindi script, or Hindi back into Hinglish. */
    private fun switchScript() {
        val piece = if (private) null else readPiece()
        leavePanel()
        if (piece == null || private) return toast("Write something in Hinglish first")
        val context = applicationContext
        val owner = session
        val connection = currentInputConnection ?: return
        helper.execute {
            val hindi = piece.text.any { it in '\u0900'..'\u097F' }
            val new = runCatching { if (hindi) Roman.write(piece.text) else hindiScript(context).convert(piece.text) }.getOrNull()
            main.post {
                if (owner != session || connection !== currentInputConnection || private || locked) return@post
                if (new == null || !replace(piece, piece.text, new)) toast("The text could not be changed")
            }
        }
    }

    private fun openSettings(tool: Tool) {
        val page = when (tool) { Tool.THEME -> "themes"; Tool.SHORTCUTS -> "shortcuts"; else -> "" }
        runCatching {
            startActivity(Intent(this, SettingsActivity::class.java).putExtra("page", page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            requestHideSelf(0)
        }
    }

    private fun openEmoji() {
        if (password || editorMode.numeric) return
        val deck = deck ?: return
        commitWord(correct = false)
        closeInner()
        if (emoji.all.isEmpty()) {
            // Only on the very first use, while the pictures are still being opened.
            val ticket = session
            val connection = currentInputConnection
            worker.execute { runCatching { emoji.load() }; main.post {
                if (ticket == session && connection === currentInputConnection && emoji.all.isNotEmpty()) openEmoji()
            } }
            return
        }
        deck.bar.open = false
        deck.showPanel(EmojiPanel(deck.ui, emoji, prefs, ::openMedia, { input?.commitText(it, 1) }, ::openEmojiSearch, ::leavePanel, { feel.press(Kind.DELETE); delete() }, rememberEmoji = !private && !prefs.incognito), tall = true)
    }

    /** Put a field inside the keyboard and send typing there until it is closed. */
    private fun openInner(placeholder: String, extra: View?, onChange: (String) -> Unit, onEnter: () -> Unit): InnerField? {
        val deck = deck ?: return null
        closeInner()
        deck.bar.open = false
        deck.showKeys()
        val ui = deck.ui
        val field = InnerField(ui, placeholder, onChange).also(::trackCaret)
        val line = ui.row(
            ui.iconButton(Icon.BACK, "Back") { closeInner(); refresh() }.sized(ui.px(44), ui.px(44)),
            field.sized(0, WRAP, 1f, ui.px(4)),
            ui.iconButton(Icon.CHECK, "Done", 22, ui.theme.accent) { commitWord(correct = false); onEnter() }.sized(ui.px(44), ui.px(44)),
        )
        attach(field, ui.column(line.sized(MATCH, WRAP)).apply { extra?.let { addView(it, 0) } }, onEnter)
        return field
    }

    private fun trackCaret(field: InnerField) {
        field.onCaretMoved = {
            if (inner === field) {
                dropWord()
                undo = null
                previousWords = readPreviousWords()
                updateShift()
                refresh()
            }
        }
    }

    private var outerEnter = ""

    private fun attach(field: InnerField, view: View, onEnter: () -> Unit) {
        deck?.showField(view, replaceCandidates = reviewingSpeech)
        outerEnter = keys?.enterLabel.orEmpty()
        inner = field
        showFaces()
        onInnerEnter = onEnter
        previousWords = ""
        resetEditing()
        keys?.apply { board = typing.board(prefs.numberRow, keyChoice()); glideEnabled = prefs.glide; applyLanguage(this); enterLabel = "Go" }
        updateShift()
        refresh()
    }

    private fun closeInner(restore: Boolean = true) {
        mediaSearchTask?.cancel(true)
        mediaSearchTask = null
        if (inner == null) return
        translation++
        dropWord()
        inner = null
        reviewingSpeech = false
        draftEmoji = null
        cancelDraft = null
        onInnerEnter = null
        translating?.let { translating = null; main.removeCallbacks(it); worker(helper) { OfflineTranslator.close(applicationContext) } }
        deck?.showField(null)
        resetEditing()
        if (!restore) return
        showFaces()
        previousWords = if (private) "" else readPreviousWords()
        keys?.apply {
            capsLock = false
            shifted = false
            lastShift = 0L
            board = fieldBoard()
            glideEnabled = (!private || address) && prefs.glide
            capsLock = false
            applyLanguage(this)
            enterLabel = outerEnter
        }
        updateShift()
    }

    // Translation -------------------------------------------------------------

    private val translator by lazy { Translator(applicationContext, prefs) }
    /** Runs the waiting translation. Set only while the translation bar is open. */
    private var translating: Runnable? = null
    @Volatile private var translation = 0

    private fun worker(on: java.util.concurrent.ExecutorService, job: () -> Unit) { runCatching { on.execute(job) } }

    /** NO_SUGGESTIONS is common in chat/web editors and is not a password.
     * Translation is an explicit tool, never allowed in password, address or numeric fields. */
    private fun translationAllowed() = clipboardEditor && !locked && editorMode.translationText && currentInputConnection != null

    private fun translationOnlineAllowed() = translationAllowed() && !prefs.incognito &&
        (currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0

    private fun translationProvider() = if (translationOnlineAllowed()) prefs.translateService else "offline"

    private fun translationCopy(value: String) {
        if (!translationOnlineAllowed() || Sensitive.code(value)) return toast("Copy is disabled in private mode")
        runCatching {
            val clip = android.content.ClipData.newPlainText("Translation", value)
            if (Build.VERSION.SDK_INT >= 33) clip.description.extras = android.os.PersistableBundle().apply {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
            getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(clip)
                ?: throw IllegalStateException()
        }.onSuccess { toast("Translation copied. Paste it in your app.") }.onFailure { toast("Could not copy the translation") }
    }

    private fun openTranslate() {
        val deck = deck ?: return
        if (!translationAllowed()) return toast("Translation is unavailable in this type of field")
        val outer = currentInputConnection ?: return
        val chosen = runCatching { outer.getSelectedText(0)?.toString() }.getOrNull()?.takeIf(String::isNotBlank)
        if (chosen != null) {
            if (chosen.length > MAX_PIECE || Sensitive.code(chosen)) return toast("Select ordinary text up to $MAX_PIECE characters")
            return openTranslationReview(Piece(chosen, true, 0))
        }
        if (selected) return toast("This app does not expose selected text. Deselect it to compose a translation.")
        val copied = if (translationOnlineAllowed() && !private) clipboard.justCopied()?.text else null
        closeInner()
        deck.bar.open = false
        deck.showKeys()
        lateinit var bar: TranslateBar
        lateinit var field: InnerField
        val preview = TranslationPreview()
        var owner = -1
        var busy: TranslationRequest? = null
        var modelDownload = false
        fun active() = owner == session && inner === field && translationAllowed() && translating != null && bar.isAttachedToWindow
        fun key() = TranslationRequest(field.value, prefs.translateFrom, prefs.translateTo, translationProvider())
        fun invalidate() {
            translation++
            busy = null
            preview.clear()
            bar.ready(false)
        }

        fun fail(problem: Throwable, retry: () -> Unit) {
            val ticket = translation
            val pairs = when (problem) { is NeedsDownload -> problem.pairs; is NeedsRepair -> problem.pairs; else -> null }
            if (pairs == null) {
                bar.say((problem as? NetError)?.message ?: "Translation failed. Your text is still here.", "Retry", retry)
                return
            }
            val repair = problem is NeedsRepair
            val detail = if (repair) "The offline model could not load. Repair its files and try again." else
                "One-time offline language download: ${((problem as NeedsDownload).bytes / 1_000_000).coerceAtLeast(1)} MB."
            bar.say(detail, if (repair) "Repair" else "Download") {
                if (!active() || ticket != translation || modelDownload) return@say
                modelDownload = true
                bar.say(if (repair) "Repairing model…" else "Downloading model…")
                worker(downloads) {
                    var shown = -1
                    fun progress(p: Int) { if (p != shown) { shown = p; main.post {
                        if (ticket == translation && active()) bar.say("Downloading… $p%")
                    } } }
                    val outcome = runCatching {
                        // The user explicitly requested reusable language files.
                        // Allow this download to finish if the draft changes.
                        val stopped = { Thread.currentThread().isInterrupted }
                        if (repair) translator.models.repair(pairs, stopped, ::progress)
                        else translator.models.download(pairs, stopped, ::progress)
                    }
                    main.post {
                        if (!active()) return@post
                        modelDownload = false
                        if (ticket != translation) { translating?.run(); return@post }
                        outcome.onSuccess { retry() }.onFailure { fail(it, retry) }
                    }
                }
            }
        }

        fun run(request: TranslationRequest, show: (String) -> Unit) {
            if (!active() || modelDownload || busy == request) return
            val ticket = ++translation
            if (request.text.isBlank()) { bar.say(null); return }
            if (request.text.length > MAX_PIECE) { bar.say("Translate up to $MAX_PIECE characters at a time."); return }
            if (Sensitive.code(request.text)) { bar.say("Translation paused for a possible private code."); return }
            busy = request
            bar.say("Translating…")
            worker(helper) {
                if (ticket != translation) return@worker
                val outcome = runCatching { translator.translate(request.text, request.from, request.to, allowOnline = request.service != "offline") }
                main.post {
                    if (ticket != translation || !active()) return@post
                    busy = null
                    outcome.onSuccess { value ->
                        if (value.isBlank()) bar.say("No translation was returned. Your text is unchanged.", "Retry") { run(request, show) }
                        else show(value)
                    }.onFailure { problem -> fail(problem) { if (active() && ticket == translation) run(request, show) } }
                }
            }
        }

        fun present(request: TranslationRequest, value: String) {
            if (request != key() || !preview.accept(request, value)) return
            bar.ready(true)
            bar.say(value, "Insert") {
                if (!active() || request != key()) return@say
                // See finish(): this same result is committed once, never used to compose
                // provisional text in the receiving app.
                onInnerEnter?.invoke()
            }
        }

        val job = Runnable {
            if (!active() || modelDownload) return@Runnable
            val request = key()
            if (request.text.isBlank()) bar.say(null)
            else if (request.service == "offline") run(request) { present(request, it) }
            else bar.say("Tap the check button to use the selected online translation service.")
        }
        field = InnerField(deck.ui, "Type here to translate") {
            invalidate()
            translating?.let { pending ->
                main.removeCallbacks(pending)
                main.postDelayed(pending, 350L)
            }
        }
        trackCaret(field)
        fun finish() {
            if (!active()) return
            commitWord(correct = false)
            main.removeCallbacks(job)
            val request = key()
            if (request.text.isBlank()) { bar.say("Type something to translate."); return }
            val value = preview.value(request)
            if (value == null) {
                run(request) { present(request, it) }
                return
            }
            // Resolve the active connection only at the explicit user action.
            // Android can replace the proxy without changing the current editor session.
            val target = currentInputConnection ?: return
            if (preview.insert(request) { target.commitText(it, 1) }) {
                invalidate()
                field.set("")
                main.removeCallbacks(job)
                bar.say("Translation inserted")
                refresh()
            } else {
                bar.ready(true)
                if (translationOnlineAllowed()) bar.say("This app did not accept the translation. Your draft is kept.", "Copy") { translationCopy(value) }
                else bar.say("This app did not accept the translation. Your draft is kept; tap check to retry.")
            }
        }
        fun changedLanguages() {
            invalidate()
            bar.languages(prefs.translateFrom, prefs.translateTo)
            main.removeCallbacks(job)
            job.run()
        }
        fun pick(from: Boolean) {
            commitWord(correct = false)
            main.removeCallbacks(job)
            deck.showPanel(languagePanel(deck.ui, if (from) "Translate from" else "Translate to", Tongues.all.map(Tongue::code), if (from) prefs.translateFrom else prefs.translateTo, Tongues::name, {
                val code = if (it == "en-hi") "hi" else it
                when {
                    translationProvider() != "offline" || code == "en" -> ""
                    !translator.models.offered(code) -> "Online only"
                    translator.models.installed(code) -> "Offline ready"
                    else -> "Download"
                }
            }) { code ->
                val other = if (from) prefs.translateTo else prefs.translateFrom
                if (code == other) { if (from) prefs.translateTo = prefs.translateFrom else prefs.translateFrom = prefs.translateTo }
                if (from) prefs.translateFrom = code else prefs.translateTo = code
                deck.showKeys()
                changedLanguages()
            })
        }
        bar = TranslateBar(deck.ui, field, ::pick, {
            commitWord(correct = false)
            val from = prefs.translateFrom
            prefs.translateFrom = prefs.translateTo
            prefs.translateTo = from
            changedLanguages()
        }, { commitWord(correct = false); closeInner(); deck.showKeys(); refresh() }, ::finish)
        bar.languages(prefs.translateFrom, prefs.translateTo)
        translating = job
        attach(field, bar) { finish() }
        owner = session
        if (copied != null && copied.isNotBlank() && !Sensitive.code(copied)) {
            bar.say("Translate recently copied text?", "Read") {
                field.set(copied.take(MAX_PIECE))
            }
        } else if (translationProvider() != "offline") bar.say("Text is sent only when you tap the check button.")
    }

    /** Exact selected-text replacement, with model download and a copy fallback. */
    private fun openTranslationReview(piece: Piece) {
        val deck = deck ?: return
        val owner = session
        val from = prefs.translateFrom
        val to = prefs.translateTo
        val provider = translationProvider()
        var translated = ""
        lateinit var panel: GrammarPanel
        fun visible() = owner == session && panel.isAttachedToWindow && translationAllowed() && translationProvider() == provider
        panel = GrammarPanel(deck.ui, {
            if (visible() && translated.isNotBlank() && runCatching { replace(piece, piece.text, translated, translationEdit = true) }.getOrDefault(false)) panel.applied()
            else if (visible() && translationOnlineAllowed()) panel.message("Translation not inserted", "The selection changed or this app rejected the write.", "Copy") { translationCopy(translated) }
            else if (visible()) panel.message("Translation not inserted", "Select the original text again and retry.")
        }, {
            if (visible() && runCatching { replace(piece, translated, piece.text, translationEdit = true) }.getOrDefault(false)) leavePanel()
            else if (visible()) panel.message("Text changed", "Undo was not applied.")
        }, ::leavePanel, mode = "Translation")
        deck.bar.open = true
        deck.bar.current = Tool.TRANSLATE
        deck.showPanel(panel, tall = true)
        var busy = false
        fun run() {
            if (!visible() || busy) return
            busy = true
            panel.message("Translating…", "Your original text is unchanged.")
            worker(helper) {
                val result = runCatching { translator.translate(piece.text, from, to, allowOnline = provider != "offline") }
                main.post {
                    if (!visible()) return@post
                    busy = false
                    result.onSuccess { value ->
                        translated = value
                        panel.show(Change.between(piece.text, value), listOf("${Tongues.name(from)} → ${Tongues.name(to)}"))
                    }.onFailure { problem ->
                        val pairs = when (problem) { is NeedsDownload -> problem.pairs; is NeedsRepair -> problem.pairs; else -> null }
                        if (pairs == null) panel.message("Translation unavailable", (problem as? NetError)?.message ?: "Nothing was changed.", "Retry", ::run)
                        else {
                            val repair = problem is NeedsRepair
                            panel.message(if (repair) "Repair offline model" else "Language download needed",
                                "Download verified model files to translate on your device.", if (repair) "Repair" else "Download") {
                                if (!visible() || busy) return@message
                                busy = true
                                panel.message("Downloading…", "Keep the keyboard open until the model is ready.")
                                worker(downloads) {
                                    val result = runCatching {
                                        if (repair) translator.models.repair(pairs, onProgress = {})
                                        else translator.models.download(pairs, onProgress = {})
                                    }
                                    main.post {
                                        if (!visible()) return@post
                                        busy = false
                                        result.onSuccess { run() }.onFailure {
                                            panel.message("Download failed", "Check your internet connection and free storage.", "Retry", ::run)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (provider == "offline") run()
        else panel.message("Translate selection?", "This uses your selected online translation service.", "Translate", ::run)
    }

    // Voice ---------------------------------------------------------------------

    private val voices by lazy { VoiceModels(applicationContext) }
    private var voiceGeneration = 0L
    private var voiceConnection: InputConnection? = null
    private var voicePanel: VoicePanel? = null

    private var reviewRecording = false
    private fun finishVoiceForReview(): Boolean {
        if (!reviewRecording || voicePanel == null || voiceConnection == null) return false
        if (Voice.listening) Voice.finish()
        return true
    }

    private fun closeVoice(clearPanel: Boolean = true) {
        Voice.finish()
        reviewRecording = false
        voiceGeneration++
        voiceConnection?.let { if (it === currentInputConnection) it.finishComposingText() }
        voiceConnection = null
        if (clearPanel && voicePanel != null) {
            voicePanel = null
            deck?.showField(null)
            showFaces()
        }
    }

    /** Keep speech in the IME until one explicit insert, without using the system clipboard. */
    private fun reviewSpeech(value: String, gap: String, prefix: String?, suffix: String?, ic: InputConnection) {
        val d = deck ?: return
        val ui = d.ui
        closeVoice()
        val field = InnerField(ui, "Edit transcript") {}
        field.maxLines = Int.MAX_VALUE
        field.gravity = android.view.Gravity.TOP
        field.set(value)
        trackCaret(field)
        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            addView(field, MATCH, WRAP)
        }
        val height = resources.configuration.screenHeightDp
        val compact = ui.px(if (height < 480) 48 else 78)
        val tall = ui.px((height * (if (height < 480) .23f else .32f)).toInt().coerceIn(62, 340))
        var expanded = false
        val arrow = ui.iconButton(Icon.UP, "Expand transcript") {}
        arrow.setOnClickListener {
            expanded = !expanded
            scroll.layoutParams.height = if (expanded) tall else compact
            scroll.requestLayout()
            arrow.contentDescription = if (expanded) "Collapse transcript" else "Expand transcript"
            arrow.animate().rotation(if (expanded) 180f else 0f).setDuration(150).start()
        }
        var inserting = false
        val insert = ui.iconButton(Icon.INSERT, "Insert edited text", 23, ui.theme.onFill, ui.glass(24, ui.theme.fill)) {
            if (inner !== field || inserting || locked || editorMode.noWords || ic !== currentInputConnection) return@iconButton
            commitWord(correct = false)
            val draft = field.value
            if (draft.isBlank()) return@iconButton
            if (!ic.getSelectedText(0).isNullOrEmpty() || prefix != ic.getTextBeforeCursor(64,0)?.toString() ||
                suffix != ic.getTextAfterCursor(32,0)?.toString()) return@iconButton toast("Cursor changed. Return to your original insertion point.")
            inserting = true
            if (ic.commitText(gap + draft, 1)) { closeInner(); leavePanel() }
            else { inserting = false; toast("This app declined insertion") }
        }
        reviewingSpeech = true
        val title = ui.oneLine(ui.text("Edit draft", 15, bold = true)).apply { gravity = android.view.Gravity.CENTER }
        var discardUntil = 0L
        cancelDraft = {
            val now = SystemClock.uptimeMillis()
            if (field.value.isBlank() || now < discardUntil) { closeInner(); leavePanel() }
            else {
                discardUntil = now + 3000
                title.text = "Discard? Tap again"
                title.postDelayed({ title.text = "Edit draft" }, 3000)
            }
        }
        val emojiRow = ui.row()
        val shelf = android.widget.HorizontalScrollView(this).apply {
            visibility = View.GONE
            addView(emojiRow, WRAP, MATCH)
        }
        draftEmoji = {
            if (emojiRow.childCount == 0) {
                for (symbol in listOf("😂","❤️","👍","🙏","😊","😭","🎉","🔥","😍","🥹","👌","✨","✅","🤗","🙌","😎","🤔","💯","🙂")) {
                    emojiRow.addView(ui.text(symbol,24).apply {
                        gravity = android.view.Gravity.CENTER
                        setOnClickListener { commitWord(false); field.connection.commitText(symbol,1); updateShift() }
                    }.sized(ui.px(44),MATCH))
                }
            }
            shelf.visibility = if (shelf.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        val tools = ui.row(
            ui.iconButton(Icon.BIN, "Discard draft") { cancelDraft?.invoke() }.sized(ui.px(44), MATCH),
            title.sized(0, MATCH, 1f),
            arrow.sized(ui.px(46), MATCH),
            insert.sized(ui.px(48), ui.px(40), margin = ui.px(3))
        )
        attach(field, ui.column(tools.sized(MATCH, ui.px(46)), scroll.sized(MATCH, compact), shelf.sized(MATCH, ui.px(44)))) {
            field.connection.commitText("\n", 1)
            updateShift()
        }
        keys?.enterLabel = ""
        field.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun openVoice() {
        val deck = deck ?: return
        if (private || editorMode.numeric || locked) return toast("Voice typing is not available in private fields")
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            runCatching { startActivity(Intent(this, PermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            return
        }
        lateinit var panel: VoicePanel
        val codes = (listOf("en", "en-hi", "hi", "bn") + prefs.languageList() + Tongues.all.map { it.code }).distinct().filter(voices::supports)
        if (codes.isEmpty()) return toast("No voice model is available for the selected languages")
        var code = prefs.voiceLanguage.takeIf(codes::contains) ?: codes.firstOrNull { it == language.code } ?: codes.first()
        val pairs = listOf("hi" to "en", "bn" to "en", "en" to "bn", "en" to "hi", prefs.translateFrom to prefs.translateTo, language.code to "en")
            .filter { (a,b) -> OfflineTranslator.available && a != b && a in codes && (a == "en" || translator.models.offered(a)) &&
                (b == "en" || translator.models.offered(b)) }.distinct()
        fun name(c: String) = if (c == "pair") "Translate…" else c.split('>').joinToString(" → ") { Tongues.name(it) }
        var target = ""
        var busy = false
        val models = translator.models
        fun missing() = if (target.isEmpty()) emptyList() else models.route(code, target).filterNot(models::has)
        fun label() = name(if (target.isEmpty()) code else "$code>$target")


        var discard: (() -> Unit)? = null
        fun begin() {
            if (voicePanel !== panel || private || locked || busy || voiceConnection != null) return
            if ((target.isNotEmpty() || prefs.reviewVoice) && selected) return panel.state("Move the cursor", "Clear the selection before translating.", false)
            val ic = currentInputConnection ?: return
            val speech = voices.speech(code)
            if (!Voice.available) return panel.state("Not available on this phone", "Voice typing needs a 64-bit processor.", false)
            val absent = missing()
            if (speech == null || absent.isNotEmpty()) {
                val size = ((if (speech == null) voices.size(code) else 0L) + models.size(absent)) / 1_000_000
                return panel.state("Tap to download " + label(), "$size MB, once. Your voice then never leaves this phone.", false)
            }
            val prefix = ic.getTextBeforeCursor(64, 0)?.toString()
            val gap = if (prefix.isNullOrEmpty() || prefix.last().isWhitespace()) "" else " "
            val generation = ++voiceGeneration
            voiceConnection = ic
            val started = session
            val spokenCode = code
            val destination = target
            val review = prefs.reviewVoice
            reviewRecording = review || destination.isNotEmpty()
            val selection = ic.getSelectedText(0)?.toString()
            val suffix = ic.getTextAfterCursor(32, 0)?.toString()
            val queue = TranslationQueue()
            var transcript = ""
            var latest = ""
            fun valid() = generation == voiceGeneration && started == session && panel.isAttachedToWindow &&
                ic === currentInputConnection && !private && !locked
            fun format(text: String, finished: Boolean): String {
                var value = if (prefs.tidySpeech) Speech.tidy(text) else text
                if (spokenCode == "en") value = Writing.speech(value, prefs.speechCommands,
                    prefs.automaticSpeechPunctuation, finished, sentenceStart(prefix))
                else if (spokenCode == "en-hi") value = Roman.write(value)
                return if (finished && !prefs.incognito) VoiceSpellings.apply(value, prefs.voiceVocabulary) else value
            }
            fun translateLive(item: TranslationQueue.Item) {
                val (source, final) = item
                worker(helper) {
                    val result = runCatching {
                        translator.translate(source, spokenCode, destination, allowOnline = false)
                    }.getOrNull()?.trim().orEmpty()
                    main.post {
                        if (!valid()) return@post
                        val next = queue.complete()
                        if (final) {
                            busy = false
                            voiceConnection = null
                            val unchanged = prefix == ic.getTextBeforeCursor(64, 0)?.toString() &&
                                suffix == ic.getTextAfterCursor(32, 0)?.toString() && selection == ic.getSelectedText(0)?.toString()
                            val message = when {
                                result.isBlank() -> "Translation failed. Check offline models."
                                !unchanged -> "Text changed. Translation cancelled."
                                else -> {
                                    reviewSpeech(result, gap, prefix, suffix, ic)
                                    return@post
                                }
                            }
                            panel.state(message, result, false)
                        } else {
                            if (result.isNotBlank() && !busy) panel.preview(result)
                            if (next != null) translateLive(next)
                        }
                    }
                }
            }
            discard = {
                if (valid() && latest.isNotEmpty()) {
                    val expected = gap + latest
                    if (ic.getTextBeforeCursor(expected.length, 0)?.toString() == expected) ic.setComposingText("", 1)
                }
            }
            if (destination.isNotEmpty()) panel.state(label(), "Listening · tap to review", true)
            else panel.state("Listening…", "Speak ${if (spokenCode == "en-hi") "Hindi or Hinglish" else name(spokenCode)}. Tap to stop.", true)
            val accepted = Voice.listen(speech, voices.silence, voices.spoken(spokenCode), object : Voice.Listener {
                override fun onWords(settled: String, open: String) {
                    val full = listOf(settled.trim(), open.trim()).filter(String::isNotEmpty).joinToString(" ")
                    main.post {
                        if (!valid()) return@post
                        transcript = full
                        if (destination.isNotEmpty()) {
                            queue.offer(full, false)?.let(::translateLive)
                            return@post
                        }
                        val value = format(full, false)
                        if (review) {
                            panel.preview(value)
                            return@post
                        }
                        if (value != latest) {
                            latest = value
                            ic.setComposingText(if (value.isEmpty()) "" else gap + value, 1)
                        }
                    }
                }
                override fun onLevel(level: Float) = panel.level(level)
                override fun onEnd(problem: String?) {
                    main.post {
                        if (!valid()) return@post
                        discard = null
                        if (destination.isNotEmpty()) {
                            if (problem != null || transcript.isBlank()) {
                                voiceGeneration++
                                voiceConnection = null
                                panel.state(problem ?: "No speech detected", "Tap to try again", false)
                            } else {
                                busy = true
                                panel.state("Translating…", label(), false)
                                queue.offer(transcript, true)?.let(::translateLive)
                            }
                            return@post
                        }
                        val final = format(transcript, problem == null)
                        if (review) {
                            voiceConnection = null
                            if (final.isNotBlank()) reviewSpeech(final, gap, prefix, suffix, ic)
                            else panel.state(problem ?: "No speech detected", "Tap to try again", false)
                            return@post
                        }
                        if (final != latest) ic.setComposingText(if (final.isEmpty()) "" else gap + final, 1)
                        ic.finishComposingText()
                        voiceConnection = null
                        panel.state(problem ?: "Tap to speak", if (problem == null) "Your voice stays on this phone." else "", false)
                    }
                }
            })
            if (!accepted) { voiceConnection = null; panel.state("Finishing the previous recording…", "Tap again in a moment.", false) }
        }

        fun tap() {
            if (Voice.listening) return Voice.finish()
            if (busy || voiceConnection != null) return
            val absent = missing()
            if (!Voice.available || (voices.speech(code) != null && absent.isEmpty())) return begin()
            busy = true
            val wanted = code
            val ticket = ++voiceGeneration
            panel.state("Downloading…", label(), false)
            worker(downloads) {
                fun progress(percent: Int) { main.post {
                    if (voicePanel === panel && ticket == voiceGeneration) panel.state("Downloading $percent%", label(), false)
                } }
                val outcome = runCatching {
                    if (voices.speech(wanted) == null) voices.download(wanted, onProgress = ::progress)
                    if (absent.isNotEmpty()) models.download(absent, onProgress = ::progress)
                }
                main.post {
                    if (voicePanel !== panel || ticket != voiceGeneration) return@post
                    busy = false
                    outcome.onSuccess { panel.state("Ready", label() + " · tap to speak", false) }
                        .onFailure { panel.state("Download failed", it.message.orEmpty(), false) }
                }
            }
        }
        panel = VoicePanel(deck.ui, ::tap, { feel.press(Kind.DELETE); delete() }, { currentInputConnection?.commitText(" ", 1) }, { onKey(Kind.ENTER) }, { discard?.invoke(); leavePanel() }, compact = true)
        fun chips() {
            val translations = pairs.map { (a,b) -> "$a>$b" }
            val choices = if (OfflineTranslator.available) listOf("pair") else emptyList()
            val options = choices + translations.take(1) + codes.take(4) + translations.drop(1) + codes.drop(4)
            panel.languages(options, if (target.isEmpty()) code else "$code>$target", ::name) { picked ->
                closeVoice(clearPanel = false)
                busy = false
                discard = null
                val ticket = voiceGeneration
                fun select(from: String, to: String) {
                    if (voicePanel !== panel || voiceGeneration != ticket) return
                    code = from
                    target = to
                    if (to.isEmpty()) prefs.voiceLanguage = code
                    deck.showKeys()
                    deck.showField(panel, replaceCandidates = true)
                    chips()
                    main.postDelayed({ if (ticket == voiceGeneration) begin() }, 250)
                }
                if (picked != "pair") select(picked.substringBefore('>'), picked.substringAfter('>', ""))
                else {
                    val languages = Tongues.all.map { it.code }.filter { it == "en" || models.offered(it) }
                    deck.showField(null)
                    deck.showPanel(languagePanel(deck.ui, "Speak in", codes.filter { it in languages }, code,
                        Tongues::name, { it.uppercase() }) { from ->
                        deck.showPanel(languagePanel(deck.ui, "Translate to", languages - from, target,
                            Tongues::name, { it.uppercase() }) { to -> select(from, to) }, tall = true)
                    }, tall = true)
                }
            }
        }
        chips()
        deck.bar.open = false
        deck.showKeys()
        voicePanel = panel
        showFaces()
        deck.showField(panel, replaceCandidates = true)
        begin()
    }

    /** Copy the text, then open the assistant the user picked. Neither offers other apps a way to ask directly. */
    private fun openWriting() {
        val deck = deck ?: return
        val ui = deck.ui
        val piece = readPiece() ?: return toast("Select some ordinary text in an editable field first")
        deck.bar.open = true
        fun action(label: String, run: () -> Unit) = ui.chip(label, onClick = run).sized(MATCH, ui.px(46), margin = ui.px(3))
        fun show(title: String, vararg items: View) {
            deck.showPanel(android.widget.ScrollView(this).apply {
                addView(ui.column(ui.text(title, 16, bold = true).apply { setPadding(16, 10, 16, 10) }, *items))
            })
        }
        fun preview(value: String, mode: String = "Writing") {
            if (piece.text == value || value.isBlank()) return toast("No changes needed")
            val owner = session
            lateinit var review: GrammarPanel
            review = GrammarPanel(ui, {
                if (owner == session && review.isAttachedToWindow && replace(piece, piece.text, value)) {
                    previousWords = readPreviousWords()
                    review.applied()
                } else review.message("Text changed", "Select the text again before applying.")
            }, {
                if (owner == session && review.isAttachedToWindow && replace(piece, value, piece.text)) {
                    previousWords = readPreviousWords()
                    leavePanel()
                } else review.message("Text changed", "Undo was not applied.")
            }, ::leavePanel, mode = mode)
            deck.showPanel(review, tall = true)
            review.show(Change.between(piece.text, value), emptyList())
        }
        val items = mutableListOf<View>()
        if (language.code.startsWith("en")) items.add(action("Check grammar") { openGrammar() })
        if (language.code.startsWith("en")) for (style in listOf("Professional", "Casual", "Polite")) {
            items.add(action(style) { preview(Writing.tone(piece.text, style), style) })
        }
        items.add(action("Clean up spacing") { preview(Writing.tidy(piece.text)) })
        items.add(action("Shorten English phrases") { preview(Writing.shorten(piece.text)) })
        items.add(action("Spoken punctuation") { preview(Writing.dictation(piece.text)) })
        items.add(action("Uppercase") { preview(piece.text.uppercase()) })
        items.add(action("Lowercase") { preview(piece.text.lowercase()) })
        if (!prefs.incognito) {
            val lumo = prefs.assistant == "lumo"
            val name = if (lumo) "Proton Lumo" else "Duck.ai"
            items.add(action("Open $name in browser") {
                // Never put editor contents in a URL, intent or the clipboard.
                leavePanel()
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(if (lumo) "https://lumo.proton.me/" else "https://duck.ai/")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { toast("No browser is installed") }
            })
        }
        show("Writing tools · On this device", *items.toTypedArray())
    }

    private fun sendReaction(face: String, animated: Boolean, alive: () -> Boolean, failed: () -> Unit) =
        sendMedia(if (animated) "image/gif" else "image/png", if (animated) "GIF reaction" else "Sticker", null, alive, failed) {
            com.onewave.onekey.panels.Reactions.create(applicationContext, face, animated)
        }

    /** Attach the actual media file, never replace it with an emoji. Text-only hosts can use Android Share. */
    private fun sendMedia(mime: String, label: String, source: Uri?, alive: () -> Boolean, failed: () -> Unit, build: () -> Uri) {
        val connection = currentInputConnection ?: return failed()
        val info = currentInputEditorInfo ?: return failed()
        val accepts = androidx.core.view.inputmethod.EditorInfoCompat.getContentMimeTypes(info)
            .any { android.content.ClipDescription.compareMimeTypes(mime, it) }
        worker(helper) {
            val uri = runCatching(build).getOrNull()
            main.post {
                if (!alive() || password || connection !== currentInputConnection) return@post
                if (uri == null) { failed(); toast("Could not prepare the attachment"); return@post }
                val inserted = accepts && runCatching {
                    val content = androidx.core.view.inputmethod.InputContentInfoCompat(uri,
                        android.content.ClipDescription(label, arrayOf(mime)), source)
                    androidx.core.view.inputmethod.InputConnectionCompat.commitContent(connection, info, content,
                        androidx.core.view.inputmethod.InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
                }.getOrDefault(false)
                if (inserted) { closeInner(); leavePanel(); return@post }
                // Only an explicit reaction tap reaches here. No automatic send or recipient selection.
                val share = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply {
                        clipData = android.content.ClipData.newUri(contentResolver, label, uri)
                        source?.let { putExtra(Intent.EXTRA_TEXT, it.toString()) }
                    }
                runCatching {
                    startActivity(Intent.createChooser(share, "Share $label").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    closeInner()
                    leavePanel()
                }.onFailure { failed(); toast("This app cannot insert the image. Try a messaging app that accepts attachments.") }
            }
        }
    }

    private val mediaWorker = steadyWorker("open-gifs")
    private var mediaSearchTask: java.util.concurrent.Future<*>? = null

    private fun openGifSearch() {
        val offline = !prefs.onlineGifs || locked || editorMode.noWords || editorMode.literal || prefs.incognito
        val d = deck ?: return
        val ui = d.ui
        val status = ui.text("", 12, ui.theme.hint)
        val results = ui.row()
        val strip = android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(results, WRAP, MATCH) }
        val extra = ui.column(status.sized(MATCH, WRAP), strip.sized(MATCH, ui.px(88)))
        var field: InnerField? = null
        var owner = -1
        var epoch = 0
        var sending = false
        fun active(ticket: Int) = owner == session && ticket == epoch && field === inner && extra.isAttachedToWindow &&
            !locked && prefs.onlineGifs && !editorMode.noWords && !editorMode.literal && !prefs.incognito
        fun local(query: String) {
            val ticket = epoch
            results.removeAllViews()
            val found = com.onewave.onekey.panels.Reactions.matches(query)
            for (face in found.take(6)) {
                results.addView(com.onewave.onekey.panels.ReactionPreview(ui, face, true) {
                    if (!sending && ticket == epoch) {
                        sending = true
                        sendReaction(face, true, { owner == session && field === inner && ticket == epoch && extra.isAttachedToWindow }, { sending = false })
                    }
                }.sized(ui.px(120), ui.px(80), margin = ui.px(3)))
            }
            strip.scrollTo(0, 0)
            status.text = when {
                offline && found.isEmpty() -> "No offline matches"
                offline -> "Offline GIFs"
                else -> "Tap ✓ to search GifSnap online"
            }
        }
        fun search() {
            val query = field?.value?.trim().orEmpty()
            if (offline || !prefs.onlineGifs || locked || editorMode.noWords || editorMode.literal || prefs.incognito || query.isEmpty()) { closeInner(); openMedia(true); return }
            if (query.isBlank() || query.length > 80 || Sensitive.code(query)) {
                status.text = "Enter a short, non-private GIF search term."
                return
            }
            mediaSearchTask?.cancel(true)
            val ticket = ++epoch
            local(query)
            status.text = "Searching GifSnap…"
            sending = false
            mediaSearchTask = mediaWorker.submit {
                val response = runCatching { GifSearch.search(query) }
                var loaded = 0
                val deadline = SystemClock.elapsedRealtime() + 18_000L
                for (hit in response.getOrDefault(emptyList())) {
                    if (Thread.currentThread().isInterrupted || loaded >= 8 || SystemClock.elapsedRealtime() >= deadline) break
                    val file = runCatching { GifSearch.fetch(applicationContext, hit) }.getOrNull() ?: continue
                    loaded++
                    main.post {
                        if (!active(ticket)) return@post
                        if (results.tag != ticket) { results.removeAllViews(); results.tag = ticket }
                        val tile = com.onewave.onekey.panels.ReactionPreview(ui, hit.title, true, file) {
                            if (!sending && active(ticket)) {
                                sending = true
                                val mime = if (file.extension == "webp") "image/webp" else "image/gif"
                                sendMedia(mime, hit.title, Uri.parse(hit.url), { active(ticket) }, { sending = false }) {
                                    com.onewave.onekey.net.OpenGifs.uri(applicationContext, file)
                                }
                            }
                        }
                        tile.contentDescription = hit.title + " · " + hit.source + " via GifSnap"
                        results.addView(tile.sized(ui.px(112), ui.px(82), margin = ui.px(3)))
                        status.text = "Powered by GifSnap · tap to attach"
                    }
                }
                if (loaded == 0) main.post {
                    if (!active(ticket)) return@post
                    status.text = when {
                        response.isFailure -> "GifSnap unavailable · retry or open GIPHY"
                        response.getOrNull().isNullOrEmpty() -> "No GifSnap matches"
                        else -> "No compatible animations"
                    }
                    results.addView(ui.chip("Open GIPHY ↗") {
                        if (active(ticket)) runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://giphy.com/search/" + Uri.encode(query)))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure { toast("No web browser available") }
                    }.sized(WRAP, ui.px(44)))
                }
            }
        }
        field = openInner("Search GIFs", extra, { query ->
            epoch++
            sending = false
            mediaSearchTask?.cancel(true)
            local(query)
        }, { search() })
        owner = session
        local("")
    }

    private fun openMediaSearch(animated: Boolean) {
        val deck = deck ?: return
        val ui = deck.ui
        val results = FrameLayout(this)
        var sending = false
        fun show(query: String) {
            val found = com.onewave.onekey.panels.Reactions.search(query)
            val strip = ui.row()
            found.forEach { face ->
                strip.addView(com.onewave.onekey.panels.ReactionPreview(ui, face, animated) {
                    if (!sending) {
                        sending = true
                        val ticket = session
                        sendReaction(face, animated, { ticket == session && results.isAttachedToWindow && inner != null }, { sending = false })
                    }
                }.sized(ui.px(76), ui.px(57), margin = ui.px(2)))
            }
            results.removeAllViews()
            if (found.isEmpty()) results.addView(ui.text("No matching offline reactions", 13, ui.theme.hint).apply {
                gravity = android.view.Gravity.CENTER
            }, MATCH, MATCH)
            else results.addView(android.widget.HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(strip, WRAP, MATCH)
            }, MATCH, MATCH)
        }
        results.layoutParams = android.widget.LinearLayout.LayoutParams(MATCH, ui.px(64))
        openInner(if (animated) "Search offline GIFs" else "Search stickers", results, ::show) {
            closeInner(); openMedia(animated)
        }
        show("")
    }

    private fun openMedia(animated: Boolean) {
        val deck = deck ?: return
        val ui = deck.ui
        val mime = if (animated) "image/gif" else "image/png"
        val info = currentInputEditorInfo
        val accepts = info?.let { androidx.core.view.inputmethod.EditorInfoCompat.getContentMimeTypes(it) }.orEmpty()
            .any { android.content.ClipDescription.compareMimeTypes(mime, it) }
        if (password || editorMode.numeric || locked) return
        closeInner()
        val group = ui.column().apply { setPadding(ui.px(8), ui.px(4), ui.px(8), ui.px(4)) }
        val title = if (animated) "GIF reactions" else "Stickers"
        group.addView(ui.row(
            ui.iconButton(Icon.BACK, "Back to typing") { leavePanel() }.sized(ui.px(44), ui.px(44)),
            ui.chip("Emoji") { openEmoji() }.sized(0, ui.px(42), 1f, ui.px(2)),
            ui.chip("GIF", animated) { if (!animated) openMedia(true) }.sized(0, ui.px(42), 1f, ui.px(2)),
            ui.chip("Stickers", !animated) { if (animated) openMedia(false) }.apply { setPadding(0, 0, 0, 0) }.sized(0, ui.px(42), 1.2f, ui.px(2))
        ).sized(MATCH, ui.px(48)))
        if (animated) {
            val catalog = com.onewave.onekey.panels.Reactions
            val grid = ui.column()
            val scroller = android.widget.ScrollView(this).apply { addView(grid, MATCH, WRAP) }
            val chips = ui.row()
            val started = session
            var sending = false
            fun filter(category: String) {
                grid.removeAllViews()
                scroller.scrollTo(0, 0)
                val matches = catalog.matches(if (category == "All") "" else category)
                val width = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
                val height = ui.px(((width - 28) / 3).coerceIn(84, 145))
                for (row in matches.chunked(2)) {
                    val line = ui.row()
                    for (title in row) line.addView(com.onewave.onekey.panels.ReactionPreview(ui, title, true) {
                        if (!sending) {
                            sending = true
                            sendReaction(title, true, { started == session && group.isAttachedToWindow && !locked }, { sending = false })
                        }
                    }.sized(0, height, 1f, ui.px(3)))
                    if (row.size == 1) line.addView(android.view.View(this).sized(0, height, 1f, ui.px(3)))
                    grid.addView(line)
                }
                chips.removeAllViews()
                for (item in listOf("All", "Hugs", "Hi", "OK", "Love", "Celebrate", "Funny", "Thanks"))
                    chips.addView(ui.chip(item, item == category) { filter(item) }.sized(WRAP, ui.px(36), margin = ui.px(2)))
            }
            val tabs = android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips, WRAP, MATCH) }
            group.addView(ui.row(
                ui.iconButton(Icon.SEARCH, "Search GIFs") { openGifSearch() }.sized(ui.px(44), ui.px(42)),
                tabs.sized(0, ui.px(42), 1f)
            ))
            group.addView(scroller.sized(MATCH, 0, 1f))
            filter("All")
            deck.bar.open = false
            deck.showPanel(group, tall = true)
            return
        }
        val detail = if (accepts) "Offline $title · Tap a reaction to send"
            else "This app accepts text only. Tap a reaction to share the image via Android."
        group.addView(ui.row(
            ui.text(detail, 12, ui.theme.hint).apply { setPadding(ui.px(6), ui.px(3), ui.px(6), ui.px(5)) }.sized(0, WRAP, 1f),
            ui.iconButton(Icon.SEARCH, "Search reactions") { openMediaSearch(animated) }.sized(ui.px(44), ui.px(40))
        ))
        val grid = ui.column()
        val started = session
        var sending = false
        for (row in com.onewave.onekey.panels.Reactions.faces.chunked(5)) {
            val line = ui.row()
            for (face in row) line.addView(com.onewave.onekey.panels.ReactionPreview(ui, face, animated) {
                if (!sending) {
                    sending = true
                    sendReaction(face, animated, { started == session && group.isAttachedToWindow }, { sending = false })
                }
            }.sized(0, ui.px(62), 1f, ui.px(2)))
            grid.addView(line)
        }
        group.addView(android.widget.ScrollView(this).apply {
            isFillViewport = false
            addView(grid, MATCH, WRAP)
        }.sized(MATCH, 0, 1f))
        deck.bar.open = false
        deck.showPanel(group, tall = true)
    }

    /** Look up the selected words, or the word at the cursor, in the dictionary the user picked. */
    private fun openMeaning() {
        if (password) return toast("Meanings are off in password boxes")
        val picked = currentInputConnection?.getSelectedText(0)?.toString()?.takeIf(String::isNotBlank)
        val near = word.toString().ifEmpty { currentInputConnection?.getTextBeforeCursor(60, 0)?.toString().orEmpty() }
        val wanted = (picked?.trim() ?: near.split(' ', '\n').lastOrNull { part -> part.any(Char::isLetter) }.orEmpty())
            .trim { !it.isLetter() }.take(60)
        if (wanted.isEmpty()) return toast("Type or select a word first")
        leavePanel()
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, com.onewave.onekey.net.Dictionaries.find(prefs.dictionary).page(wanted)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { toast("No browser is installed") }
    }

    /** Local command search. Nothing is sent to a website unless Web search is explicitly chosen. */
    private fun openCommandSearch() {
        if (private || locked) return toast("Action search is unavailable in private fields")
        val deck = deck ?: return
        val ui = deck.ui
        val results = ui.column()
        val actions = listOf(
            "Grammar · Quick Fix" to Tool.GRAMMAR, "Writing · Rewrite and polish" to Tool.WRITE,
            "Translate" to Tool.TRANSLATE, "Clipboard history" to Tool.CLIPBOARD, "Dictation" to Tool.VOICE,
            "GIF reactions" to Tool.GIF, "Emoji and symbols" to Tool.EMOJI,
            "Markdown · Bold, lists, tables and links" to Tool.MARKDOWN,
            "Create snippet · Quicklinks" to Tool.SHORTCUTS, "Keyboard colours" to Tool.THEME
        )
        val scroller = android.widget.ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(results, MATCH, WRAP)
            layoutParams = android.widget.LinearLayout.LayoutParams(MATCH, ui.px(106))
        }
        fun show(query: String) {
            val q = query.trim()
            results.removeAllViews()
            for ((label, tool) in actions.filter { q.isBlank() || it.first.contains(q, true) }) {
                results.addView(ui.chip(label) { closeInner(); onTool(tool) }.sized(MATCH, ui.px(42), margin = ui.px(2)))
            }
            for ((short, full) in SnippetRules.find(if (prefs.incognito || editorMode.literal || currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) emptyMap() else shortcuts.all(), q).take(12)) {
                val label = if (full.startsWith("https://") || full.startsWith("http://")) "Quicklink · $short" else "$short · ${SnippetRules.preview(full)}"
                results.addView(ui.chip(label) { closeInner(); currentInputConnection?.commitText(full, 1); leavePanel() }.sized(MATCH, ui.px(42), margin = ui.px(2)))
            }
            results.addView(ui.chip("Web search") { closeInner(); openSearch() }.sized(MATCH, ui.px(42), margin = ui.px(2)))
        }
        openInner("Search 1-key actions", scroller, ::show) { closeInner(); leavePanel() }
        show("")
    }

    private fun openSearch() {
        openInner("Search with DuckDuckGo", null, {}) {
            val words = inner?.value?.trim().orEmpty()
            if (words.isNotEmpty()) {
                val link = Uri.parse("https://duckduckgo.com/").buildUpon().appendQueryParameter("q", words).build()
                closeInner()
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, link).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { toast("No browser is installed") }
            }
        }
    }

    private fun openClipboardSearch() {
        if (!clipboardAllowed()) return
        val saved = clipboard.all()
        var owner = -1
        val connection = currentInputConnection ?: return
        val ui = deck?.ui ?: return
        val results = ui.column()
        val scroll = android.widget.ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(results) }
        fun show(query: String) {
            results.removeAllViews()
            val found = saved.filter { it.text.contains(query.trim(), ignoreCase = true) }.take(20)
            if (found.isEmpty()) results.addView(ui.text("No matching copies", 14, ui.theme.hint).sized(MATCH, ui.px(40)))
            for (clip in found) results.addView(ui.chip((if (clip.pinned) "Pinned · " else "") + clip.text.replace('\n', ' ').take(90)) {
                if (owner == session && connection === currentInputConnection && inner != null) {
                    closeInner()
                    if (clipboardAllowed() && clipboard.all().any { it.text == clip.text }) {
                        connection.commitText(clip.text, 1)
                        leavePanel()
                    }
                }
            }.sized(MATCH, ui.px(42), margin = ui.px(2)))
        }
        if (openInner("Search saved copies", scroll, ::show) { closeInner(); onTool(Tool.CLIPBOARD) } == null) return
        owner = session
        show("")
    }

    private fun openEmojiSearch() {
        val canRemember = !private && !prefs.incognito
        val deck = deck ?: return
        val results = FrameLayout(this)
        val rows = when {
            resources.configuration.screenHeightDp < 500 -> 1
            resources.configuration.screenHeightDp < 720 -> 2
            else -> 3
        }
        var generation = 0
        fun render(found: List<com.onewave.onekey.data.Emoji>, revision: Int, owner: Int) {
            if (revision != generation || owner != session || inner == null) return
            results.removeAllViews()
            if (found.isEmpty()) results.addView(deck.ui.text("No matching emoji", 13, deck.ui.theme.hint).apply {
                gravity = android.view.Gravity.CENTER
            }, MATCH, MATCH)
            else results.addView(emojiResults(deck.ui, emoji, found, rows) { e ->
                if (owner != session || revision != generation || inner == null) return@emojiResults
                if (canRemember && !prefs.incognito) EmojiPanel.remember(prefs, e.text)
                closeInner()
                currentInputConnection?.commitText(e.text, 1)
                leavePanel()
            }, MATCH, MATCH)
        }
        var pendingSearch: Runnable? = null
        fun show(query: String) {
            val owner = session
            val revision = ++generation
            pendingSearch?.let { main.removeCallbacks(it) }
            if (query.isBlank()) {
                val found =
                ((if (canRemember) prefs.recentEmoji else "").split(' ').mapNotNull(emoji::find) + emoji.all.take(24)).distinct()
                render(found, revision, owner)
                return
            }
            pendingSearch = Runnable {
                if (owner != session || revision != generation) return@Runnable
                worker(helper) {
                    val found = emoji.search(query)
                    main.post { render(found, revision, owner) }
                }
            }.also { main.postDelayed(it, 45L) }
        }
        results.layoutParams = android.widget.LinearLayout.LayoutParams(MATCH, deck.ui.px(rows * 48 + 2))
        openInner("Search emoji & symbols", results, ::show) { closeInner(); openEmoji() }
        show("")
    }

    private fun openResize() {
        val deck = deck ?: return
        deck.bar.open = false
        deck.showKeys()
        val ui = deck.ui
        val label = ui.text("Height ${prefs.height}%", 14).apply { gravity = android.view.Gravity.CENTER }
        val slider = android.widget.SeekBar(this).apply {
            max = 60
            progress = prefs.height - 80
            progressTintList = android.content.res.ColorStateList.valueOf(ui.theme.accent)
            thumbTintList = progressTintList
            contentDescription = "Keyboard height"
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: android.widget.SeekBar, value: Int, user: Boolean) {
                    prefs.height = 80 + value
                    label.text = "Height ${prefs.height}%"
                    keys?.scale = prefs.height / 100f
                }
                override fun onStartTrackingTouch(bar: android.widget.SeekBar) = Unit
                override fun onStopTrackingTouch(bar: android.widget.SeekBar) = Unit
            })
        }
        deck.showField(ui.row(
            label.sized(ui.px(104), ui.px(48)), slider.sized(0, WRAP, 1f),
            ui.chip("Reset") { slider.progress = 20 }.sized(WRAP, ui.px(36)),
            ui.iconButton(Icon.CHECK, "Done", 22, ui.theme.accent) { deck.showField(null) }.sized(ui.px(48), ui.px(44)),
        ))
    }

    private fun edit(edit: Edit) {
        feel.press(Kind.TEXT, keys)
        val ic = input ?: return
        val shift = if (selecting) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0
        val control = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        when (edit) {
            Edit.LEFT -> key(KeyEvent.KEYCODE_DPAD_LEFT, shift)
            Edit.RIGHT -> key(KeyEvent.KEYCODE_DPAD_RIGHT, shift)
            Edit.UP -> key(KeyEvent.KEYCODE_DPAD_UP, shift)
            Edit.DOWN -> key(KeyEvent.KEYCODE_DPAD_DOWN, shift)
            Edit.HOME -> key(KeyEvent.KEYCODE_MOVE_HOME, shift)
            Edit.END -> key(KeyEvent.KEYCODE_MOVE_END, shift)
            Edit.SELECT -> selecting = !selecting
            Edit.SELECT_ALL -> ic.performContextMenuAction(android.R.id.selectAll)
            Edit.COPY -> ic.performContextMenuAction(android.R.id.copy)
            Edit.CUT -> ic.performContextMenuAction(android.R.id.cut)
            Edit.PASTE -> ic.performContextMenuAction(android.R.id.paste)
            Edit.UNDO -> key(KeyEvent.KEYCODE_Z, control)
            Edit.REDO -> key(KeyEvent.KEYCODE_Z, control or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON)
            Edit.DELETE -> delete()
        }
    }

    private fun key(code: Int, meta: Int) {
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            currentInputConnection?.sendKeyEvent(KeyEvent(now, now, action, code, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE))
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private fun choose(chosen: String) {
        val ic = input ?: return
        if (private || chosen.isEmpty()) return
        reading?.let { sounds ->
            val pick = offered.firstOrNull { it.text == chosen } ?: return
            val typed = word.toString()
            if (!noLearning) worker.execute { sounds.choose(typed, pick) }
            ic.commitText(pick.text, 1)
            val rest = typed.drop(pick.used)
            dropWord()
            word.append(rest)
            if (rest.isNotEmpty()) ic.composePlain(shown())
            return refresh()
        }
        ic.commitText("$chosen ", 1)
        remember(chosen)
        dropWord()
        undo = null
        updateShift()
        refresh()
    }

    companion object {
        /** Settings run in the same app, so they can reach the keyboard directly. */
        private var running: OneKeyService? = null

        fun resetTouchCalibration() { running?.touchProfile?.clear() }

        fun clearClipboard(context: android.content.Context) {
            val service = running
            if (service != null && !service.locked) service.clipboard.clearAll()
            else if (context.getSystemService(android.os.UserManager::class.java)?.isUserUnlocked != false)
                ClipboardStore(context.applicationContext, Prefs(context.applicationContext)).clearAll()
        }

        fun forgetAll(context: android.content.Context) {
            context.filesDir.listFiles { f -> f.name.startsWith("learned") }?.forEach(File::delete)
            running?.let { s -> s.worker.execute { s.engine?.clearLearning(); s.reader?.clear() } }
        }

        private const val MAX_PIECE = 6000
        private val TOOLS = Tool.entries.toList()
        private val SPACE_AFTER = setOf(".", ",", "!", "?", ";", ":", "।", "۔", "،", "؟", "؛")
        private val ENDS_WORD = setOf(".", ",", "!", "?", ":", ";", ")", "।", "۔", "،", "؟", "؛")
        private val ENDS_SENTENCE = setOf(".", "!", "?", "।", "॥", "۔", "؟", "…", "。", "！", "？")
    }
}
