package com.onewave.onekey.panels

import android.annotation.SuppressLint
import android.graphics.drawable.BitmapDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.onewave.onekey.data.Clip
import com.onewave.onekey.data.ClipboardStore
import com.onewave.onekey.data.Emoji
import com.onewave.onekey.data.EmojiStore
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.keyboard.IconDrawable
import com.onewave.onekey.settings.Prefs

/** Rows that scroll out of sight fade away instead of being cut. */
private fun View.softEdges(ui: Ui) {
    isVerticalFadingEdgeEnabled = true
    setFadingEdgeLength(ui.px(18))
    overScrollMode = View.OVER_SCROLL_NEVER
}

/** A grid of every tool. Those that are switched on are filled with the accent colour. */
fun toolsPanel(ui: Ui, tools: List<Tool>, active: Set<Tool>, onTool: (Tool) -> Unit): View {
    val columns = (ui.context.resources.configuration.screenWidthDp / 92).coerceIn(3, 8)
    val grid = GridLayout(ui.context).apply {
        columnCount = columns
        setPadding(ui.px(2), ui.px(2), ui.px(2), ui.px(12))
    }
    for (tool in tools) {
        val on = tool in active
        val colour = if (on) ui.theme.onFill else ui.theme.text
        val tile = ui.column(
            ImageView(ui.context).apply { setImageDrawable(IconDrawable(tool.icon, ui.px(26), colour)) },
            ui.oneLine(ui.text(tool.label, 12, colour)).apply { gravity = Gravity.CENTER; setPadding(0, ui.px(6), 0, 0) },
        ).apply {
            gravity = Gravity.CENTER
            background = ui.glass(18, if (on) ui.theme.fill else ui.theme.key)
            contentDescription = if (on) "${tool.label}, on" else tool.label
            setOnClickListener { onTool(tool) }
        }
        grid.addView(tile, GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)).apply {
            width = 0
            height = ui.px(74)
            setMargins(ui.px(4), ui.px(4), ui.px(4), ui.px(4))
        })
    }
    return ScrollView(ui.context).apply { addView(grid); isVerticalScrollBarEnabled = false; softEdges(ui) }
}

class Holder(view: View) : RecyclerView.ViewHolder(view)

fun clipboardPanel(ui: Ui, store: ClipboardStore, prefs: Prefs, onSearch: () -> Unit, onPaste: (String) -> Unit): View {
    val list = RecyclerView(ui.context)
    val empty = ui.text("", 15, ui.theme.hint).apply { gravity = Gravity.CENTER; setPadding(ui.px(32), 0, ui.px(32), 0) }
    var clips = store.all()
    lateinit var refresh: () -> Unit
    val adapter = object : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = clips.size
        override fun onCreateViewHolder(parent: ViewGroup, type: Int): Holder {
            val text = ui.text("", 14).apply { maxLines = 4; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(ui.px(14), ui.px(10), ui.px(4), ui.px(10)) }
            val card = ui.row(text.sized(0, WRAP, 1f), View(ui.context), View(ui.context)).apply { background = ui.glass(16); minimumHeight = ui.px(48) }
            card.layoutParams = RecyclerView.LayoutParams(MATCH, WRAP).apply { setMargins(ui.px(4), ui.px(4), ui.px(4), ui.px(4)) }
            return Holder(card)
        }
        override fun onBindViewHolder(holder: Holder, position: Int) {
            val clip: Clip = clips[position]
            val card = holder.itemView as LinearLayout
            (card.getChildAt(0) as TextView).text = clip.text
            card.setOnClickListener { onPaste(clip.text) }
            card.removeViews(1, 2)
            card.addView(ui.iconButton(Icon.PIN, if (clip.pinned) "Unpin" else "Pin", 18, if (clip.pinned) ui.theme.accent else ui.theme.hint) { store.togglePin(clip); refresh() }.sized(ui.px(38), ui.px(44)))
            card.addView(ui.iconButton(Icon.BIN, "Delete", 18, ui.theme.hint) { store.remove(clip); refresh() }.sized(ui.px(38), ui.px(44)))
        }
    }
    refresh = {
        clips = store.all()
        adapter.notifyDataSetChanged()
        empty.visibility = if (clips.isEmpty()) View.VISIBLE else View.GONE
        empty.text = if (prefs.clipboard) "Text you copy appears here. Pin anything you use often." else "The clipboard is off. You can switch it on in settings."
    }
    store.onChange = refresh
    list.adapter = adapter
    list.softEdges(ui)
    list.layoutManager = GridLayoutManager(ui.context, if (ui.context.resources.configuration.screenWidthDp >= 600) 2 else 1)
    val choices = com.onewave.onekey.data.ClipboardRetention.choices
    val keep = ui.chip(choices[prefs.clipboardHours] ?: "1 hour") {}
    val shelf = ui.row()
    val periods = android.widget.HorizontalScrollView(ui.context).apply {
        isHorizontalScrollBarEnabled = false
        addView(shelf, WRAP, MATCH)
        visibility = View.GONE
    }
    keep.setOnClickListener {
        shelf.removeAllViews()
        for ((hours, label) in choices) shelf.addView(ui.chip(label, hours == prefs.clipboardHours) {
            prefs.clipboardHours = hours
            keep.text = label
            periods.visibility = View.GONE
            refresh()
        }.sized(WRAP, ui.px(38), margin = ui.px(2)))
        periods.visibility = if (periods.visibility == View.GONE) View.VISIBLE else View.GONE
    }
    keep.contentDescription = "Change clipboard retention"
    val clear = ui.chip("Clear") {}
    var confirm = false
    clear.setOnClickListener {
        if (confirm) {
            store.clearUnpinned()
            refresh()
            confirm = false
            clear.text = "Clear"
        } else {
            confirm = true
            clear.text = "Confirm"
            clear.postDelayed({ confirm = false; clear.text = "Clear" }, 3500)
        }
    }
    val header = ui.row(
        keep.sized(WRAP, ui.px(38)),
        ui.oneLine(ui.text("On device", 12, ui.theme.hint)).apply { gravity = Gravity.CENTER }.sized(0, MATCH, 1f),
        ui.iconButton(Icon.SEARCH, "Search clipboard", 20, onClick = onSearch).sized(ui.px(44), ui.px(42)),
        clear.sized(WRAP, ui.px(36))
    )
    refresh()
    return ui.column(
        header.sized(MATCH, ui.px(42)),
        periods.sized(MATCH, ui.px(44)),
        FrameLayout(ui.context).apply { addView(list, MATCH, MATCH); addView(empty, MATCH, MATCH) }.sized(MATCH, 0, 1f),
    ).apply {
        setPadding(ui.px(2), 0, ui.px(2), ui.px(4))
        addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { store.onChange = refresh; refresh() }
            override fun onViewDetachedFromWindow(v: View) { if (store.onChange === refresh) store.onChange = null }
        })
    }
}

enum class Edit { LEFT, RIGHT, UP, DOWN, HOME, END, SELECT, SELECT_ALL, COPY, CUT, PASTE, UNDO, REDO, DELETE }

fun editPanel(ui: Ui, selecting: () -> Boolean, onEdit: (Edit) -> Unit): View {
    fun key(icon: Icon, label: String, edit: Edit, repeat: Boolean = false) =
        ui.iconButton(icon, label, 24, background = ui.glass(16)) { onEdit(edit) }.apply { if (repeat) repeatWhileHeld { onEdit(edit) } }
    val m = ui.px(3)
    fun line(vararg keys: View) = ui.row(*keys.map { it.sized(0, MATCH, 1f, m) }.toTypedArray()).sized(MATCH, 0, 1f)
    lateinit var select: TextView
    fun style() {
        select.background = ui.glass(16, if (selecting()) ui.theme.fill else ui.theme.key)
        select.setTextColor(if (selecting()) ui.theme.onFill else ui.theme.text)
    }
    select = ui.text("Select", 15, bold = true).apply { gravity = Gravity.CENTER; setOnClickListener { onEdit(Edit.SELECT); style() } }
    style()
    return ui.column(
        line(key(Icon.UNDO, "Undo", Edit.UNDO), key(Icon.UP, "Up", Edit.UP, true), key(Icon.REDO, "Redo", Edit.REDO), key(Icon.COPY, "Copy", Edit.COPY)),
        line(key(Icon.LEFT, "Left", Edit.LEFT, true), select, key(Icon.RIGHT, "Right", Edit.RIGHT, true), key(Icon.CUT, "Cut", Edit.CUT)),
        line(key(Icon.HOME, "Start of line", Edit.HOME), key(Icon.DOWN, "Down", Edit.DOWN, true), key(Icon.END, "End of line", Edit.END), key(Icon.PASTE, "Paste", Edit.PASTE)),
        line(ui.chip("Select all") { onEdit(Edit.SELECT_ALL) }, key(Icon.DELETE, "Delete", Edit.DELETE, true)),
    ).apply { setPadding(ui.px(3), ui.px(2), ui.px(3), ui.px(6)) }
}

/** Repeat an action while a finger stays down, after a short wait. */
@SuppressLint("ClickableViewAccessibility")
fun View.repeatWhileHeld(action: () -> Unit) {
    var again: Runnable? = null
    setOnLongClickListener {
        again = object : Runnable { override fun run() { action(); postDelayed(this, 55) } }.also(::post)
        true
    }
    setOnTouchListener { _, e ->
        if (e.actionMasked == android.view.MotionEvent.ACTION_UP || e.actionMasked == android.view.MotionEvent.ACTION_CANCEL) again?.let(::removeCallbacks)
        false
    }
}

/** Every emoji by group, with recent ones first, skin tones on a long press, and search. */
class EmojiPanel(
    private val ui: Ui, private val store: EmojiStore, private val prefs: Prefs,
    private val onMedia: (Boolean) -> Unit, private val onEmoji: (String) -> Unit, onSearch: () -> Unit, onLetters: () -> Unit, onDelete: () -> Unit,
    private val rememberEmoji: Boolean = true,
) : FrameLayout(ui.context) {
    private val groups = linkedMapOf(
        "Recent" to Icon.CLOCK, "Smileys & Emotion" to Icon.EMOJI, "People & Body" to Icon.PERSON,
        "Animals & Nature" to Icon.LEAF, "Food & Drink" to Icon.FOOD, "Travel & Places" to Icon.CAR,
        "Activities" to Icon.BALL, "Objects" to Icon.BULB, "Symbols" to Icon.SYMBOL, "Flags" to Icon.FLAG,
    )
    private val rows = ArrayList<Any>()
    private val starts = LinkedHashMap<String, Int>()
    private val tabs = LinkedHashMap<String, ImageView>()
    private val cellHeight = EmojiGrid.cellDp(prefs.emojiDensity)
    private var columns = EmojiGrid.columns(ui.context.resources.configuration.screenWidthDp, prefs.emojiDensity)
    private val list = RecyclerView(ui.context)
    private val manager = GridLayoutManager(ui.context, columns)
    private var tones: View? = null
    /** How many columns each text face takes. Every row is filled to its end. */
    private var wide: List<Int>
    private val faceCounts = FACE_LIST.partition { it.length <= 4 }.let { it.first.size to it.second.size }

    init {
        fill()
        wide = EmojiGrid.faceSpans(columns, faceCounts.first, faceCounts.second)
        manager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) = when (rows[position]) {
                is String -> columns
                is Face -> wide[position - starts.getValue(FACES) - 1]
                else -> 1
            }
        }
        list.layoutManager = manager
        // Size against the actual pane, not the physical display: floating, one-handed,
        // landscape, split-screen and folded widths can all differ from screenWidthDp.
        list.addOnLayoutChangeListener { view, l, _, r, _, _, _, _, _ ->
            val next = EmojiGrid.columns(((r - l) / ui.density).toInt(), prefs.emojiDensity)
            if (r > l && next != columns) view.post {
                if (list.width <= 0) return@post
                val actual = EmojiGrid.columns((list.width / ui.density).toInt(), prefs.emojiDensity)
                if (actual != columns) {
                    columns = actual
                    wide = EmojiGrid.faceSpans(columns, faceCounts.first, faceCounts.second)
                    manager.spanCount = columns
                    manager.spanSizeLookup.invalidateSpanIndexCache()
                    list.adapter?.notifyDataSetChanged()
                }
            }
        }
        list.setHasFixedSize(true)
        list.itemAnimator = null
        list.setItemViewCacheSize(columns * 3)
        list.recycledViewPool.setMaxRecycledViews(1, columns * 10)
        list.adapter = Cells()
        list.isVerticalScrollBarEnabled = false
        list.softEdges(ui)
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(view: RecyclerView, dx: Int, dy: Int) = mark()
        })

        val strip = ui.row()
        val categories = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(strip)
        }
        val search = ui.row(
            ui.iconButton(Icon.SEARCH, "Search emoji", 19) { onSearch() }.sized(ui.px(32), MATCH),
            ui.oneLine(ui.text("Search emoji & symbols", 14)).sized(0, WRAP, 1f)
        ).apply {
            background = ui.glass(15, ui.theme.key, true)
            setOnClickListener { onSearch() }
        }
        for ((name, icon) in groups) {
            if (name !in starts) continue
            val tab = ui.iconButton(icon, name, 20, ui.theme.hint) { manager.scrollToPositionWithOffset(starts.getValue(name), 0); post(::mark) }
            tabs[name] = tab
            tab.isFocusable = true
            strip.addView(tab.sized(ui.px(44), ui.px(40)))
        }
        val delete = ui.iconButton(Icon.BIN, "Delete previous character", 22, background = ui.glass(15, ui.theme.specialKey, edge = true)) { onDelete() }.apply { repeatWhileHeld(onDelete) }
        addView(ui.column(
            ui.row(
                ui.iconButton(Icon.BACK, "Back to typing", 22, background = ui.glass(22, ui.theme.key, false)) { onLetters() }.sized(ui.px(40), ui.px(40)),
                search.sized(0, ui.px(40), 1f, ui.px(4)),
                ui.iconButton(Icon.GIF, "GIF reactions", 22, background = ui.glass(18, ui.theme.specialKey)) { onMedia(true) }.sized(ui.px(46), ui.px(44))
            ).sized(MATCH, ui.px(48)),
            list.sized(MATCH, 0, 1f),
            categories.sized(MATCH, ui.px(42)),
            ui.row(
                ui.chip("ABC", onClick = onLetters).apply { background = ui.glass(20, 0, false); setPadding(0,0,0,0) }.sized(0, ui.px(42), 1f),
                ui.iconButton(Icon.EMOJI, "Emoji", 23, background = ui.glass(24, ui.theme.key, false)) { manager.scrollToPositionWithOffset(0, 0) }.sized(0, ui.px(42), 1f),
                ui.chip("GIF") { onMedia(true) }.apply { setPadding(0,0,0,0); background = ui.glass(14, ui.theme.specialKey, false) }.sized(0, ui.px(40), 1f),
                ui.iconButton(Icon.STICKER, "Stickers") { onMedia(false) }.sized(0, ui.px(40), 1f),
                ui.chip(":-)") { manager.scrollToPositionWithOffset(starts.getValue(FACES), 0); post(::mark) }.apply { contentDescription = FACES; setPadding(0,0,0,0); background = ui.glass(14, ui.theme.specialKey, false) }.sized(0, ui.px(40), 1f),
                delete.sized(0, ui.px(40), 1f)),
        ).apply { setPadding(ui.px(6), ui.px(3), ui.px(6), ui.px(4)) }, MATCH, MATCH)
        mark()
    }

    private var startX = 0f
    private var startY = 0f
    private var swiping = false

    override fun onInterceptTouchEvent(event: android.view.MotionEvent): Boolean {
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                swiping = false
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                val dx = kotlin.math.abs(event.x - startX)
                if (startY >= ui.px(51) && startY < height - ui.px(93) && tones == null && dx > ui.px(18) && dx > 1.6f * kotlin.math.abs(event.y - startY)) {
                    swiping = true
                    return true
                }
            }
        }
        return super.onInterceptTouchEvent(event)
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if (!swiping) return super.onTouchEvent(event)
        if (event.actionMasked == android.view.MotionEvent.ACTION_UP) {
            val dx = event.x - startX
            if (kotlin.math.abs(dx) >= ui.px(32)) {
                val positions = starts.values.toList()
                val first = manager.findFirstVisibleItemPosition()
                val index = positions.indexOfLast { it <= first }.coerceAtLeast(0)
                val next = (index + if (dx < 0) 1 else -1).coerceIn(0, positions.lastIndex)
                list.stopScroll()
                manager.scrollToPositionWithOffset(positions[next], 0)
                post(::mark)
            }
            swiping = false
        }
        if (event.actionMasked == android.view.MotionEvent.ACTION_CANCEL) swiping = false
        return true
    }

    private fun fill() {
        val recent = (if (rememberEmoji && !prefs.incognito) prefs.recentEmoji else "").split(' ').filter(String::isNotEmpty).mapNotNull(store::find)
        for (name in groups.keys) {
            val found = if (name == "Recent") recent else store.all.filter { it.group == name }
            if (found.isEmpty()) continue
            starts[name] = rows.size
            rows.add(name)
            rows.addAll(found)
        }
        starts[FACES] = rows.size
        rows.add(FACES)
        FACE_LIST.mapTo(rows, ::Face)
    }

    private fun mark() {
        val first = manager.findFirstVisibleItemPosition().coerceAtLeast(0)
        val current = starts.entries.lastOrNull { it.value <= first }?.key
        for ((name, tab) in tabs) {
            if (tab.isSelected == (name == current) && tab.tag != null) continue
            tab.tag = true
            tab.isSelected = name == current
            if (tab.isSelected) tab.post { if (tab.isSelected) tab.requestRectangleOnScreen(android.graphics.Rect(0, 0, tab.width, tab.height), false) }
            tab.background = ui.glass(13, if (tab.isSelected) ui.theme.fill else 0, edge = tab.isSelected)
            tab.setImageDrawable(IconDrawable(groups.getValue(name), ui.px(20), if (tab.isSelected) ui.theme.onFill else ui.theme.text))
        }
    }

    private fun send(emoji: Emoji) {
        if (rememberEmoji) remember(prefs, emoji.text)
        onEmoji(emoji.text)
    }

    private fun showTones(emoji: Emoji) {
        removeView(tones)
        val strip = ui.row()
        for (tone in listOf(emoji) + emoji.tones) strip.addView(ImageView(context).apply {
            setPadding(ui.px(6), ui.px(6), ui.px(6), ui.px(6))
            setImageDrawable(BitmapDrawable(resources, store.picture(tone)))
            contentDescription = tone.text
            setOnClickListener {
                // Remember the tone, so the next tap uses it straight away.
                val saved = prefs.skinTones.split(' ').filter { it.isNotEmpty() && !it.startsWith("${emoji.text}=") }
                if (rememberEmoji && !prefs.incognito) prefs.skinTones = (saved + "${emoji.text}=${tone.text}").joinToString(" ")
                removeView(tones)
                tones = null
                send(tone)
                list.adapter?.notifyDataSetChanged()
            }
        }.sized(ui.px(48), ui.px(48)))
        val card = HorizontalScrollView(context).apply {
            addView(strip)
            background = ui.glass(18, ui.theme.solid)
            elevation = ui.density * 8
        }
        val shade = FrameLayout(context).apply {
            addView(card, LayoutParams(WRAP, WRAP, Gravity.CENTER))
            setOnClickListener { this@EmojiPanel.removeView(this@apply); tones = null }
        }
        tones = shade
        addView(shade, MATCH, MATCH)
    }

    private inner class Cells : RecyclerView.Adapter<Holder>() {
        private val chosen get() = (if (rememberEmoji && !prefs.incognito) prefs.skinTones else "").split(' ').filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
        private var toned = chosen

        override fun getItemCount() = rows.size
        override fun getItemViewType(position: Int) = when (rows[position]) { is String -> 0; is Emoji -> 1; else -> 2 }

        override fun onCreateViewHolder(parent: ViewGroup, type: Int) = Holder(
            if (type == 0) ui.text("", 13, ui.theme.hint, bold = true).apply {
                setPadding(ui.px(6), ui.px(8), 0, ui.px(4))
                layoutParams = RecyclerView.LayoutParams(MATCH, WRAP)
            } else if (type == 1) EmojiCell(ui).apply { layoutParams = RecyclerView.LayoutParams(MATCH, ui.px(cellHeight)) }
            else ui.oneLine(ui.text("", 15)).apply {
                gravity = Gravity.CENTER
                background = ui.glass(12)
                layoutParams = RecyclerView.LayoutParams(MATCH, ui.px(40)).apply { setMargins(ui.px(2), ui.px(2), ui.px(2), ui.px(2)) }
            },
        )

        override fun onBindViewHolder(holder: Holder, position: Int) {
            when (val row = rows[position]) {
                is String -> (holder.itemView as TextView).text = row
                is Face -> (holder.itemView as TextView).apply {
                    text = row.text
                    setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP); onEmoji(row.text) }
                }
                is Emoji -> (holder.itemView as EmojiCell).apply {
                    val shown = toned[row.text]?.let(store::find) ?: row
                    show(store.picture(shown), shown.text, row.tones.isNotEmpty())
                    setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP); send(shown) }
                    setOnLongClickListener { if (row.tones.isEmpty()) false else { showTones(row); true } }
                }
            }
        }

        init { registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() { override fun onChanged() { toned = chosen } }) }
    }

    /** A face made of ordinary characters, which every app can show. */
    private class Face(val text: String)

    companion object {
        private const val FACES = "Text faces"
        private val FACE_LIST = listOf(
            ":-)", ":-(", ";-)", ":-D", ":-P", ":-O", ":'(", ":-/", "<3", "^_^", "-_-", "o_O", ">_<", "T_T", "XD", ":3",
            "(^_^)", "(^o^)", "(>_<)", "(T_T)", "(-_-)", "(o_o)", "(^_~)", "(*^_^*)", "m(_ _)m", "(._.)",
            "\\(^o^)/", "¯\\_(ツ)_/¯", "(•‿•)", "(¬_¬)", "(ง'̀-'́)ง",
        )

        fun remember(prefs: Prefs, emoji: String) {
            if (prefs.incognito) return
            val list = prefs.recentEmoji.split(' ').filter { it.isNotEmpty() && it != emoji }
            prefs.recentEmoji = (listOf(emoji) + list).take(45).joinToString(" ")
        }
    }
}

/** One emoji, drawn straight to the canvas so long lists scroll without a stutter. */
@SuppressLint("ViewConstructor")
class EmojiCell(private val ui: Ui) : View(ui.context) {
    private var picture: android.graphics.Bitmap? = null
    private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    private val mark = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = ui.theme.hint }
    private val place = android.graphics.RectF()
    private var more = false
    private var text = ""

    init {
        val ripple = android.content.res.ColorStateList.valueOf(com.onewave.onekey.keyboard.Colours.withAlpha(ui.theme.accent, 65))
        background = android.graphics.drawable.RippleDrawable(ripple, null,
            android.graphics.drawable.GradientDrawable().apply { cornerRadius = ui.density * 12; setColor(-1) })
        isFocusable = true
    }

    fun show(bitmap: android.graphics.Bitmap?, name: String, hasTones: Boolean) {
        picture = bitmap
        text = name
        contentDescription = if (hasTones) "$name, hold for skin tones" else name
        more = hasTones
        invalidate()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        val half = minOf(width, height) * 0.425f
        place.set(width / 2f - half, height / 2f - half, width / 2f + half, height / 2f + half)
        val bitmap = picture
        if (bitmap != null) canvas.drawBitmap(bitmap, null, place, paint)
        else {
            paint.textSize = half * 1.6f
            paint.textAlign = android.graphics.Paint.Align.CENTER
            canvas.drawText(text, width / 2f, height / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
        }
        if (more) canvas.drawCircle(width - 5 * ui.density, height - 5 * ui.density, 1.5f * ui.density, mark)
    }
}

/** A sideways list of matching emoji, shown above the keys while searching. */
fun emojiResults(ui: Ui, store: EmojiStore, found: List<Emoji>, rows: Int = 2, onEmoji: (Emoji) -> Unit): View = RecyclerView(ui.context).apply {
    layoutManager = GridLayoutManager(context, rows, RecyclerView.HORIZONTAL, false)
    adapter = object : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = found.size
        override fun onCreateViewHolder(parent: ViewGroup, type: Int) = Holder(EmojiCell(ui).apply { layoutParams = RecyclerView.LayoutParams(ui.px(48), ui.px(48)) })
        override fun onBindViewHolder(holder: Holder, position: Int) = (holder.itemView as EmojiCell).run {
            show(store.picture(found[position]), found[position].text, false)
            setOnClickListener { onEmoji(found[position]) }
        }
    }
}
