package com.onewave.onekey.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Outline
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.onewave.onekey.data.EmojiStore
import com.onewave.onekey.keyboard.GlassBackground
import com.onewave.onekey.keyboard.Icon
import com.onewave.onekey.keyboard.KeyboardTheme
import com.onewave.onekey.keyboard.KeyboardView
import com.onewave.onekey.keyboard.PopupLayer
import com.onewave.onekey.panels.MATCH
import com.onewave.onekey.panels.TopBar
import com.onewave.onekey.panels.Ui
import com.onewave.onekey.panels.WRAP
import com.onewave.onekey.panels.sized
import com.onewave.onekey.settings.Prefs

/**
 * Arranges the parts of the keyboard: an optional field, the top bar, and
 * either the keys or a panel. It also handles one-handed and floating modes.
 */
@SuppressLint("ViewConstructor")
class Deck(
    context: Context, val theme: KeyboardTheme, private val prefs: Prefs, emoji: EmojiStore,
    keysListener: KeyboardView.Listener, barActions: TopBar.Actions, private val onModeChanged: () -> Unit,
) : FrameLayout(context) {
    val ui = Ui(context, theme)
    private val popup = PopupLayer(context).also { it.theme = theme; it.motion = prefs.animations }
    val keys = KeyboardView(context, popup, keysListener).also { it.theme = theme }
    val bar = TopBar(ui, emoji, barActions, prefs)
    private val updateSlot = FrameLayout(context).apply { visibility = View.GONE }
    private var shownUpdate: String? = null
    private val selectionSlot = FrameLayout(context)
    fun selection(view: View?) {
        selectionSlot.removeAllViews()
        if (view != null) selectionSlot.addView(view, MATCH, ui.px(46))
    }
    private val fieldSlot = FrameLayout(context)
    private val store = emoji
    private val onFace: (String) -> Unit = barActions::onEmoji
    /** Recent emoji above the keys, for people who switch it on. */
    private val faces = LinearLayout(context).apply { visibility = View.GONE; setPadding(ui.px(6), ui.px(2), ui.px(6), 0) }
    private val keysRow = LinearLayout(context)
    private val panelSlot = FrameLayout(context).apply { visibility = View.GONE }
    private val card = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    /**
     * Room for the system bars. A keyboard rebuilt while open starts with the room the old one
     * had: Android sizes the window straight away, and only reports the bars afterwards.
     */
    var bars = Rect()
        set(value) {
            if (field == value) return
            field = value
            pad()
            // This can arrive in the middle of a layout, where a request is lost.
            post { requestLayout() }
        }

    val floating get() = prefs.mode == "floating"
    val panelOpen get() = panelSlot.visibility == View.VISIBLE

    init {
        clipChildren = false
        card.background = GlassBackground(theme, context)
        card.addView(updateSlot.sized(MATCH, WRAP))
        card.addView(selectionSlot.sized(MATCH, WRAP))
        card.addView(fieldSlot.sized(MATCH, WRAP))
        card.addView(faces.sized(MATCH, ui.px(42)))
        card.addView(bar.sized(MATCH, ui.px(45)))
        card.addView(bar.quickRail.sized(MATCH, ui.px(44)))
        card.addView(Body().apply {
            addView(keysRow, MATCH, WRAP)
            addView(panelSlot, MATCH, MATCH)
        }.sized(MATCH, WRAP))
        addView(card)
        addView(popup, LayoutParams(MATCH, MATCH))
        arrange()
        setOnApplyWindowInsetsListener { _, insets ->
            val before = bars
            bars = if (Build.VERSION.SDK_INT >= 30) {
                insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).let { Rect(it.left, it.top, it.right, it.bottom) }
            } else {
                @Suppress("DEPRECATION")
                insets.run { Rect(systemWindowInsetLeft, systemWindowInsetTop, systemWindowInsetRight, systemWindowInsetBottom) }
            }
            if (bars != before) pad()
            insets
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        // The popup layer copies the size of everything else and never adds to it.
        if (floating && MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED) {
            val available = MeasureSpec.getSize(widthSpec)
            if (available > 0) card.layoutParams.width = minOf(available * 82 / 100, ui.px(420))
        }
        popup.visibility = View.GONE
        super.onMeasure(widthSpec, heightSpec)
        popup.visibility = View.VISIBLE
        popup.measure(MeasureSpec.makeMeasureSpec(measuredWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY))
    }

    private fun pad() = if (floating) card.setPadding(0, 0, 0, ui.px(4)) else card.setPadding(bars.left, 0, bars.right, bars.bottom)

    /** Lay out for full width, one hand or floating. */
    fun arrange() {
        keysRow.removeAllViews()
        val rail = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val left = prefs.mode == "left"
            addView(ui.iconButton(if (left) Icon.RIGHT else Icon.LEFT, "Move to the other side") { change(if (left) "right" else "left") }.sized(ui.px(44), ui.px(56)))
            addView(ui.iconButton(Icon.RESIZE, "Full width") { change("full") }.sized(ui.px(44), ui.px(56)))
        }
        val width = resources.displayMetrics.widthPixels
        when (prefs.mode) {
            "left" -> { keysRow.addView(keys.sized(0, WRAP, 83f)); keysRow.addView(rail.sized(0, MATCH, 17f)) }
            "right" -> { keysRow.addView(rail.sized(0, MATCH, 17f)); keysRow.addView(keys.sized(0, WRAP, 83f)) }
            else -> keysRow.addView(keys.sized(MATCH, WRAP))
        }
        if (floating) {
            minimumHeight = resources.displayMetrics.heightPixels * 86 / 100
            val wide = minOf(width * 82 / 100, ui.px(420))
            card.layoutParams = LayoutParams(wide, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = ui.px(56) }
            card.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, 22 * ui.density)
            }
            card.clipToOutline = true
            card.addView(handle(), 0)
        } else {
            minimumHeight = 0
            card.layoutParams = LayoutParams(MATCH, WRAP)
        }
        pad()
    }

    private fun change(mode: String) {
        prefs.mode = mode
        onModeChanged()
    }

    /** Drag this to move the floating keyboard. */
    @SuppressLint("ClickableViewAccessibility")
    private fun handle(): View {
        var from = 0f to 0f
        val grip = View(context).apply { background = ui.glass(3, theme.hint, edge = false) }
        return FrameLayout(context).apply {
            contentDescription = "Move keyboard"
            addView(grip, LayoutParams(ui.px(44), ui.px(5), Gravity.CENTER))
            addView(
                ui.iconButton(Icon.CLOSE, "Stop floating", 16) { change("full") },
                LayoutParams(ui.px(40), MATCH, Gravity.END),
            )
            setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> from = card.translationX - e.rawX to card.translationY - e.rawY
                    MotionEvent.ACTION_MOVE -> {
                        val side = (width() - card.width) / 2f
                        card.translationX = (from.first + e.rawX).coerceIn(-side, maxOf(-side, side))
                        card.translationY = (from.second + e.rawY).coerceIn(-card.top.toFloat(), maxOf(0f, (this@Deck.height - card.bottom).toFloat()))
                    }
                    MotionEvent.ACTION_UP -> this@Deck.requestLayout()
                }
                true
            }
            layoutParams = LinearLayout.LayoutParams(MATCH, ui.px(26))
        }
    }

    private fun width() = this.width

    /** The part of the screen the floating keyboard covers. */
    fun cardBounds() = Rect(card.left, card.top, card.right, card.bottom).apply { offset(card.translationX.toInt(), card.translationY.toInt()) }

    /** [tall] panels also take the place of the top bar. */
    fun showPanel(view: View, tall: Boolean = false) {
        popup.hide()
        keysRow.animate().cancel()
        panelSlot.animate().cancel()
        panelSlot.alpha = 1f
        panelSlot.translationY = 0f
        selection(null)
        bar.panelShowing(true)
        bar.visibility = if (tall) View.GONE else View.VISIBLE
        panelSlot.removeAllViews()
        panelSlot.addView(view, MATCH, MATCH)
        // Keep the keys measured, so the keyboard never changes height.
        keysRow.visibility = View.INVISIBLE
        panelSlot.visibility = View.VISIBLE
        appear(panelSlot)
    }

    fun showKeys() {
        bar.panelShowing(false)
        if (!panelOpen) return
        panelSlot.animate().cancel()
        popup.hide()
        bar.visibility = View.VISIBLE
        panelSlot.removeAllViews()
        panelSlot.visibility = View.GONE
        keysRow.visibility = View.VISIBLE
        appear(keysRow)
    }

    /** Fill the emoji row, or hide it where nobody wants emoji, such as in a password. */
    fun showFaces(show: Boolean) {
        faces.visibility = if (show) View.VISIBLE else View.GONE
        if (!show) return
        val usual = ((if (prefs.incognito) emptyList() else prefs.recentEmoji.split(' ')) + USUAL + listOf("\uD83D\uDE0E", "\uD83D\uDE01")).filter(String::isNotEmpty).distinct().mapNotNull(store::find).take(prefs.emojiCount.coerceIn(6, 10))
        if (faces.tag == prefs.emojiStyle && faces.childCount == usual.size && usual.indices.all { faces.getChildAt(it).contentDescription == usual[it].text }) return
        faces.tag = prefs.emojiStyle
        faces.removeAllViews()
        for (e in usual) faces.addView(android.widget.ImageView(context).apply {
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            setPadding(ui.px(4), ui.px(6), ui.px(4), ui.px(6))
            background = ui.glass(12, 0, edge = false)
            contentDescription = e.text
            setImageDrawable(android.graphics.drawable.BitmapDrawable(resources, store.picture(e)))
            setOnClickListener { onFace(e.text) }
        }.sized(0, MATCH, 1f))
    }

    fun hasUpdate(version: String) = shownUpdate == version

    fun showUpdate(version: String?, open: () -> Unit = {}, dismiss: () -> Unit = {}) {
        if (shownUpdate == version) return
        shownUpdate = version
        updateSlot.removeAllViews()
        updateSlot.visibility = if (version == null) View.GONE else View.VISIBLE
        if (version == null) return
        val message = ui.column(
            ui.text("1-key $version available", 14, theme.text, bold = true),
            ui.text("View release notes and install", 11, theme.hint)
        ).apply { setPadding(ui.px(8), ui.px(3), 0, ui.px(3)) }
        val row = ui.row(
            ui.iconButton(Icon.DOWNLOAD, "Software update", 21, theme.accent, background = null, onClick = open).sized(ui.px(40), ui.px(44)),
            message.sized(0, WRAP, 1f),
            ui.chip("View", true, open).sized(WRAP, ui.px(36), margin = ui.px(3)),
            ui.iconButton(Icon.CLOSE, "Remind me tomorrow", 17, onClick = dismiss).sized(ui.px(42), ui.px(44))
        ).apply { background = ui.glass(18, theme.specialKey, edge = true); setPadding(ui.px(3), 0, ui.px(3), 0) }
        updateSlot.addView(row, MATCH, WRAP)
        updateSlot.setPadding(ui.px(8), ui.px(4), ui.px(8), ui.px(2))
    }

    fun showField(view: View?, replaceCandidates: Boolean = false) {
        if (view != null) selection(null)
        bar.fieldShowing(view != null)
        if (!panelOpen) bar.visibility = if (view != null && replaceCandidates) View.GONE else View.VISIBLE
        fieldSlot.removeAllViews()
        view?.let { fieldSlot.addView(it, MATCH, WRAP) }
    }

    /** Panels always take exactly the height of the keys, so the keyboard never jumps. */
    private inner class Body : FrameLayout(context) {
        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            measureChildWithMargins(keysRow, widthSpec, 0, heightSpec, 0)
            val extra = if (panelOpen) {
                (if (bar.visibility == View.GONE) ui.px(45) else 0) + (if (prefs.toolbar == "standard" && !bar.folded) ui.px(44) else 0)
            } else 0
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), keysRow.measuredHeight + extra)
            panelSlot.measure(MeasureSpec.makeMeasureSpec(measuredWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY))
        }
    }

    private fun appear(view: View) {
        view.animate().cancel()
        view.alpha = 1f
        view.translationY = 0f
        if (!prefs.animations || !android.animation.ValueAnimator.areAnimatorsEnabled()) return
        view.alpha = 0f
        view.translationY = 10 * ui.density
        view.animate().alpha(1f).translationY(0f).setDuration(130).start()
    }

    private companion object {
        /** Shown until there are enough of your own. */
        val USUAL = listOf("😂", "❤️", "👍", "🙏", "😊", "😍", "😭", "🎉", "🔥")
    }
}
