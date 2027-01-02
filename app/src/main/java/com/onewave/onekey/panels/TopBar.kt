package com.onewave.onekey.panels

import android.annotation.SuppressLint
import android.graphics.drawable.BitmapDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.onewave.onekey.data.Emoji
import com.onewave.onekey.data.EmojiStore
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.keyboard.IconDrawable

internal fun orderedTools(saved: String, row: String): List<Tool> {
    val defaults = when (row) {
            "quick" -> listOf(Tool.GRAMMAR, Tool.GIF, Tool.SEARCH, Tool.WRITE, Tool.MARKDOWN, Tool.TRANSLATE)
            "edit" -> listOf(Tool.UNDO, Tool.REDO, Tool.CLIPBOARD, Tool.EDIT, Tool.MARKDOWN, Tool.SETTINGS)
            "compact" -> listOf(Tool.CLIPBOARD, Tool.TRANSLATE, Tool.VOICE, Tool.SETTINGS)
            else -> listOf(Tool.CLIPBOARD, Tool.TRANSLATE, Tool.WRITE, Tool.VOICE, Tool.SETTINGS)
        }
    val names = saved.split(";").firstOrNull { it.startsWith("$row=") }?.substringAfter("=")?.split(",").orEmpty()
    return (names.mapNotNull { name -> defaults.find { it.name == name } } + defaults).distinct()
}

/** Everything the keyboard can do besides typing. */
enum class Tool(val label: String, val icon: Icon) {
    CLIPBOARD("Clipboard", Icon.CLIPBOARD),
    TRANSLATE("Translate", Icon.TRANSLATE),
    GRAMMAR("Fix grammar", Icon.GRAMMAR),
    VOICE("Voice typing", Icon.MIC),
    SEARCH("Search actions", Icon.ORBIT),
    MEANING("Meaning", Icon.BOOK),
    WRITE("Writing tools", Icon.SPARK),
    LANGUAGE("Languages", Icon.GLOBE),
    EMOJI("Emoji", Icon.EMOJI),
    GIF("GIF reactions", Icon.GIF),
    EDIT("Edit text", Icon.EDIT),
    MARKDOWN("Markdown", Icon.MARKDOWN),
    UNDO("Undo", Icon.UNDO),
    REDO("Redo", Icon.REDO),
    THEME("Themes", Icon.THEME),
    ONE_HAND("One-handed", Icon.ONE_HAND),
    FLOAT("Floating", Icon.FLOAT),
    RESIZE("Resize", Icon.RESIZE),
    INCOGNITO("Incognito", Icon.INCOGNITO),
    SCRIPT("Hindi script", Icon.SCRIPT),
    SHORTCUTS("Shortcuts", Icon.SHORTCUT),
    SETTINGS("Settings", Icon.SETTINGS),
}

/** The bar above the keys: words while typing, tools the rest of the time. */
@SuppressLint("ViewConstructor")
class TopBar(private val ui: Ui, private val emoji: EmojiStore, private val actions: Actions, private val prefs: com.onewave.onekey.settings.Prefs) : LinearLayout(ui.context) {
    interface Actions {
        fun onWord(word: String)
        fun onForget(word: String)
        fun onEmoji(emoji: String)
        fun onTool(tool: Tool)
        fun onToolsPanel(open: Boolean)
        fun onPaste(text: String)
    }

    private val toolbar = prefs.toolbar
    var folded = prefs.toolbarFolded
        private set
    private val dualRail = toolbar == "standard"
    private val menu = ui.iconButton(Icon.TOOLS, "Tools") { actions.onToolsPanel(!open) }
    private val language = ui.iconButton(Icon.GLOBE, "Switch language", 20) { actions.onTool(Tool.LANGUAGE) }
    private val writing = if (dualRail) ui.iconButton(Icon.VOICE_WAVE, "Dictation", 21, ui.theme.solidBack,
        ui.glass(24, ui.theme.text, edge = false)) { actions.onTool(Tool.VOICE) }
        else ui.iconButton(Icon.SPARK, "Writing tools", 21) { actions.onTool(Tool.WRITE) }
    /** Always available below the candidate strip in the standard layout. */
    val quickRail = LinearLayout(ui.context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(ui.px(6), ui.px(1), ui.px(6), ui.px(3))
        for (tool in orderedTools(prefs.toolOrder, "quick")) {
            addView(ui.iconButton(tool.icon, tool.label, 21, background = ui.glass(15, ui.theme.specialKey, edge = true)) {
                actions.onTool(tool)
            }.sized(0, MATCH, 1f, ui.px(2)))
        }
        addOnLayoutChangeListener { _, l, _, r, _, _, _, _, _ ->
            val room = r - l
            getChildAt(childCount - 1)?.visibility = if (room >= ui.px(365)) View.VISIBLE else View.GONE
            getChildAt(childCount - 2)?.visibility = if (room >= ui.px(285)) View.VISIBLE else View.GONE
        }
        visibility = if (dualRail && !folded) View.VISIBLE else View.GONE
    }
    private var panelShowing = false
    private var fieldShowing = false
    fun fieldShowing(show: Boolean) { fieldShowing = show; render() }
    fun panelShowing(show: Boolean) { panelShowing = show; render() }
    private val middle = FrameLayout(ui.context)
    private val words = LinearLayout(ui.context).apply { gravity = Gravity.CENTER_VERTICAL }
    private val quick = LinearLayout(ui.context).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = ui.glass(20, ui.theme.key, edge = false)
        setPadding(ui.px(3), ui.px(3), ui.px(3), ui.px(3))
    }
    private val buttons = LinkedHashMap<Tool, ImageView>()

    /** The tool whose panel is open. Its icon sits on a brighter pill. */
    var current: Tool? = null
        set(value) {
            field = value
            for ((tool, button) in buttons) {
                val on = tool == value
                button.background = ui.glass(18, if (on) ui.theme.fill else 0, edge = false)
                button.setImageDrawable(IconDrawable(tool.icon, ui.px(22), if (on) ui.theme.onFill else ui.theme.text))
                button.isSelected = on
            }
        }
    private val paste = pill()
    /** The useful part of what was offered, such as the number inside a message. */
    private val part = pill()
    private val review = ui.chip("Review", true) { actions.onTool(Tool.GRAMMAR) }.apply {
        visibility = View.GONE
        contentDescription = "Review grammar changes"
        background = ui.glass(24, ui.theme.fill, false)
    }
    private val offers = ui.row(review.sized(WRAP, MATCH, margin = ui.px(2)), paste.sized(WRAP, MATCH), part.sized(WRAP, MATCH).apply { (layoutParams as LayoutParams).marginStart = ui.px(6) })

    private fun pill() = ui.oneLine(ui.text("", 14)).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(ui.px(14), 0, ui.px(14), 0)
        background = ui.glass(16, ui.theme.specialKey, edge = true)
        compoundDrawablePadding = ui.px(8)
        setCompoundDrawablesWithIntrinsicBounds(IconDrawable(Icon.PASTE, ui.px(18), ui.theme.accent), null, null, null)
    }
    private val choices = LinearLayout(ui.context)
    private val many = android.widget.HorizontalScrollView(ui.context).apply {
        isHorizontalScrollBarEnabled = false
        visibility = View.GONE
    }
    /** Thin lines between words, shown only where there is a word on both sides. */
    private val lines = ArrayList<View>(2)
    // Made once and reused, so typing never creates a view.
    private val labels = List(3) {
        ui.oneLine(ui.text("", 16)).apply {
            typeface = android.graphics.Typeface.DEFAULT
            setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            includeFontPadding = true
            paint.isUnderlineText = false
            gravity = Gravity.CENTER
            background = ui.glass(12, 0, edge = false)
            setPadding(ui.px(4), 0, ui.px(4), 0)
            setOnClickListener { actions.onWord((it as TextView).text.toString()) }
            setOnLongClickListener { actions.onForget((it as TextView).text.toString()); true }
        }
    }
    private val faces = List(2) {
        ImageView(ui.context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(ui.px(8), ui.px(9), ui.px(8), ui.px(9))
            background = ui.glass(12, 0, edge = false)
            setOnClickListener { v -> (v.tag as? Emoji)?.let { actions.onEmoji(it.text) } }
        }
    }
    private var pinned = false
    private var expanded = false
    private var idle = true
    private var hidden = false
    private var content: View = words
    private val arrow = ui.iconButton(Icon.LEFT, "Expand toolbar", 18) {
        if (dualRail && !open) {
            folded = !folded
            prefs.toolbarFolded = folded
            render()
        } else if (open) actions.onToolsPanel(false) else {
            val showing = expanded || (idle && !hidden)
            hidden = showing
            pinned = !showing
            setExpanded(pinned)
            render()
        }
    }.apply { background = ui.glass(20, ui.theme.key, edge = false) }

    fun collapse() {
        hidden = false
        if (expanded && !pinned) setExpanded(false)
    }

    private fun setExpanded(show: Boolean) {
        if (expanded == show) return
        expanded = show
        render()
    }

    private var lastArrow: Boolean? = null
    // Keep candidates up to date behind the toolbar, including late dictionary results.
    private fun render() {
        val tools = if (dualRail) open else expanded || (idle && !hidden)
        if (dualRail && lastArrow != folded) {
            lastArrow = folded
            arrow.setImageDrawable(IconDrawable(if (folded) Icon.DOWN else Icon.UP, ui.px(17), ui.theme.text))
        } else if (!dualRail && lastArrow != tools) {
            arrow.setImageDrawable(IconDrawable(if (tools) Icon.RIGHT else Icon.LEFT, ui.px(18), ui.theme.text))
            lastArrow = tools
        }
        arrow.contentDescription = if (if (dualRail) !folded else tools) "Collapse toolbar" else "Expand toolbar"
        arrow.visibility = if (open || dualRail && (restricted || panelShowing || fieldShowing)) View.GONE else View.VISIBLE
        quickRail.visibility = if (dualRail && !folded && !open && !restricted && !panelShowing && !fieldShowing) View.VISIBLE else View.GONE
        language.visibility = if (open) View.GONE else View.VISIBLE
        writing.visibility = if (tools || open || restricted || panelShowing) View.GONE else View.VISIBLE
        quick.visibility = if (tools) View.VISIBLE else View.INVISIBLE
        words.visibility = if (!tools && content === words) View.VISIBLE else View.INVISIBLE
        offers.visibility = if (!tools && content === offers) View.VISIBLE else View.GONE
        many.visibility = if (!tools && content === many) View.VISIBLE else View.GONE
    }

    var restricted = false
        set(value) {
            field = value
            for ((tool, button) in buttons) {
                button.visibility = if (value && tool !in listOf(Tool.SETTINGS)) View.GONE else View.VISIBLE
            }
            render()
        }

    var open = false
        set(value) {
            field = value
            menu.setImageDrawable(IconDrawable(if (value) Icon.CLOSE else Icon.TOOLS, ui.px(22), ui.theme.text))
            menu.contentDescription = if (value) "Close tools" else "Tools"
            if (value) { content = words; labels.forEach { it.text = ""; it.isClickable = false; it.isLongClickable = false }; faces.forEach { it.visibility = View.GONE }; lines.forEach { it.visibility = View.INVISIBLE } }
            idle = true
            hidden = false
            pinned = false
            setExpanded(value)
            render()
            if (!value) current = null
        }

    init {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(ui.px(6), ui.px(2), ui.px(6), 0)
        addView(menu.sized(ui.px(38), ui.px(42)))
        addView(language.sized(ui.px(36), ui.px(42)))
        labels.forEachIndexed { i, label ->
            if (i > 0) words.addView(View(context).apply { setBackgroundColor(ui.theme.edge); lines += this }.sized(maxOf(1, ui.px(1)), ui.px(18)))
            words.addView(label.sized(0, MATCH, 1f))
        }
        faces.forEach { words.addView(it.sized(ui.px(42), MATCH)) }
        val shortcuts = orderedTools(prefs.toolOrder, toolbar)
        for (tool in shortcuts) {
            val button = ui.iconButton(tool.icon, tool.label) {
                collapse()
                actions.onTool(tool)
            }
            buttons[tool] = button
            quick.addView(button.sized(0, MATCH, 1f))
        }
        middle.addView(words, MATCH, MATCH)
        middle.addView(quick, FrameLayout.LayoutParams(MATCH, ui.px(40), Gravity.CENTER))
        middle.addView(offers, FrameLayout.LayoutParams(WRAP, ui.px(36), Gravity.CENTER))
        many.addView(choices, android.view.ViewGroup.LayoutParams(WRAP, MATCH))
        middle.addView(many, MATCH, MATCH)
        addView(middle.sized(0, MATCH, 1f))
        addView(writing.sized(ui.px(38), ui.px(38), margin = ui.px(2)))
        addView(arrow.sized(ui.px(38), ui.px(40)))
        showWords(emptyList(), emptyList())
    }

    /** Chinese and Japanese have many words for one sound, so this row scrolls. */
    fun showMany(found: List<String>, snippet: Boolean = false, onPick: (Int) -> Unit = { actions.onWord(found[it]) }) {
        if (open) return
        idle = false
        content = many
        render()
        many.scrollTo(0, 0)
        while (choices.childCount < found.size) choices.addView(ui.oneLine(ui.text("", 19)).apply {
            gravity = Gravity.CENTER
            minWidth = ui.px(46)
            background = ui.glass(12, 0, edge = false)
            setPadding(ui.px(11), 0, ui.px(11), 0)
        }, LayoutParams(WRAP, MATCH))
        for (i in 0 until choices.childCount) (choices.getChildAt(i) as TextView).apply {
            visibility = if (i < found.size) View.VISIBLE else View.GONE
            text = found.getOrElse(i) { "" }
            background = if (snippet) ui.glass(15, ui.theme.specialKey, edge = true) else ui.glass(12, 0, edge = false)
            textSize = if (snippet) 15f else 19f
            maxWidth = if (snippet) ui.px(215) else Int.MAX_VALUE
            setOnClickListener { if (i in found.indices) onPick(i) }
        }
    }

    fun showSnippets(found: List<Pair<String, String>>, onPick: (String) -> Unit) {
        showMany(found.map { (trigger, preview) -> "↳ $trigger  ·  $preview" }, snippet = true) { index ->
            onPick(found[index].first)
        }
    }

    fun showWords(found: List<String>, emojis: List<Emoji>) {
        if (open) return
        idle = found.isEmpty() && emojis.isEmpty()
        content = words
        render()
        labels.forEachIndexed { i, label ->
            val next = found.getOrElse(i) { "" }
            label.setTextColor(if (i == 1 && next.contains(39.toChar())) ui.theme.accent else ui.theme.text)
            if (label.text != next) label.text = next
            label.isLongClickable = next.isNotEmpty()
            label.isClickable = next.isNotEmpty()
            label.visibility = if (next.isEmpty()) View.GONE else View.VISIBLE
        }
        lines.forEachIndexed { i, line -> line.visibility = if (found.size > i + 1) View.VISIBLE else View.GONE }
        faces.forEachIndexed { i, face ->
            val e = emojis.getOrNull(i)
            face.visibility = if (e == null || found.size >= 3 || i > 0 && found.size > 1) View.GONE else View.VISIBLE
            if (face.tag != e) face.setImageDrawable(null)
            face.tag = e
            face.contentDescription = e?.text
            if (e != null && face.drawable == null) face.setImageDrawable(BitmapDrawable(resources, emoji.picture(e)))
        }
    }

    /** Offer a grammar fix for what was just written. */
    fun showFix(text: String, onFix: () -> Unit) = offer(Icon.GRAMMAR, text, "Fix to $text", onFix)

    /** Offer back words that were just swiped away. */
    fun showUndo(text: String, onUndo: () -> Unit) = offer(Icon.UNDO, text, "Bring back $text", onUndo)

    fun showCorrectionUndo(trigger: String, onUndo: () -> Unit) = offer(Icon.UNDO, "Undo · $trigger", "Undo replacement and restore $trigger", onUndo)

    /** Offer text copied a moment ago, and the number, link or address inside it on its own. */
    fun showPaste(text: String) = text.trim().replace('\n', ' ').take(60).let {
        offer(Icon.PASTE, it, "Paste $it") { actions.onPaste(text) }
        val useful = Useful.part(text) ?: return@let
        if (open) return@let
        part.text = useful
        part.contentDescription = "Paste only $useful"
        part.setOnClickListener { actions.onPaste(useful) }
        part.visibility = View.VISIBLE
        paste.maxWidth = ui.px(130)
        part.maxWidth = ui.px(170)
    }

    private fun offer(icon: Icon, text: String, spoken: String, onTap: () -> Unit) {
        if (open) return
        idle = false
        content = offers
        render()
        part.visibility = View.GONE
        review.visibility = if (icon == Icon.GRAMMAR) View.VISIBLE else View.GONE
        if (icon == Icon.GRAMMAR && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            review.alpha = 0f
            review.animate().alpha(1f).setDuration(130).start()
        }
        paste.maxWidth = Int.MAX_VALUE
        paste.setCompoundDrawablesWithIntrinsicBounds(IconDrawable(icon, ui.px(18), ui.theme.accent), null, null, null)
        paste.background = ui.glass(15, ui.theme.specialKey, edge = true)
        paste.text = text
        paste.contentDescription = spoken
        paste.setOnClickListener { onTap() }
    }
}
