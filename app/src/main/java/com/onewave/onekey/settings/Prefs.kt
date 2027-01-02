package com.onewave.onekey.settings

import android.content.Context
import android.content.SharedPreferences
import android.os.UserManager
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** Every choice the user can make. Kept in the app's private storage. */
class Prefs(context: Context) {
    /** Before the first unlock after a restart, private storage is closed, so plain defaults are used. */
    val store: SharedPreferences =
        if (context.getSystemService(UserManager::class.java)?.isUserUnlocked == false) context.createDeviceProtectedStorageContext().getSharedPreferences("before-unlock", Context.MODE_PRIVATE)
        else context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private class Saved<T>(val read: (String) -> T, val write: (String, T) -> Unit) : ReadWriteProperty<Prefs, T> {
        override fun getValue(thisRef: Prefs, property: KProperty<*>) = read(property.name)
        override fun setValue(thisRef: Prefs, property: KProperty<*>, value: T) = write(property.name, value)
    }

    private fun flag(default: Boolean) = Saved({ store.getBoolean(it, default) }, { k, v -> store.edit().putBoolean(k, v).apply() })
    private fun number(default: Int) = Saved({ store.getInt(it, default) }, { k, v -> store.edit().putInt(k, v).apply() })
    private fun text(default: String) = Saved({ store.getString(it, default) ?: default }, { k, v -> store.edit().putString(k, v).apply() })

    // Look
    var accent by text("Royal")
    /** "system", "dark" or "light". */
    var brightness by text("system")
    /** Used when [accent] is "Custom", from 0 to 359. */
    var hue by number(265)
    var wallpaperColours by flag(false)
    var photo by flag(false)
    /** How much the photo is dimmed, in percent. Never low enough to hide a key. */
    var photoDim by number(10)
    /** The painted background in use, or empty for the user's own photo. */
    var scene by text("")
    var keyMaterial by text("satin")
    var oledBlack by flag(false)
    var keyBorders by flag(true)
    var animations by flag(true)

    // Layout
    var numberRow by flag(false)
    var emojiKey by flag(true)
    var commaKey by flag(true)
    var periodKey by flag(true)
    /** Marks in the corner of the letters, typed by holding or flicking. */
    var holdSymbols by flag(false)
    var flickSymbols by flag(false)
    /** Keyboard height in percent. */
    var height by number(100)
    var bundledFont by flag(false)
    var toolbar by text("standard")
    var toolOrder by text("")
    var stickPosition by text("centre")
    var toolbarFolded by flag(false)
    var letterSize by number(100)
    var emojiCount by number(10)
    /** "full", "left", "right" or "floating". */
    var mode by text("full")
    var splitOnWide by flag(true)
    var languages by text("en-hi,en")
    var language by text("en-hi")

    // Typing
    var suggestions by flag(true)
    var autocorrect by flag(true)
    var autocapital by flag(true)
    var doubleSpace by flag(true)
    var nextWords by flag(true)
    var hideOffensive by flag(true)
    var liveGrammar by flag(true)
    var autoSpace by flag(false)
    var backToLetters by flag(true)
    var contacts by flag(false)
    var adaptiveTouch by flag(false)
    var glide by flag(true)
    var glideTrail by flag(true)
    var glideDelete by flag(true)
    var glideCursor by flag(true)
    var stick by flag(true)
    var emojiSuggestions by flag(true)
    var snippetSuggestions by flag(true)
    var snippetAutoExpand by flag(true)
    var learn by flag(true)
    var incognito by flag(false)

    // Feel
    var preview by flag(true)
    var sound by flag(false)
    var volume by number(35)
    var vibration by number(65)
    var systemHaptics by flag(true)
    var crispClick by flag(false)
    var compatibleFields by flag(true)
    var romanTarget by text("")
    var speechCommands by flag(false)
    var holdDelay by number(300)

    // Clipboard
    var clipboard by flag(true)
    var clipboardHours by number(1)
    var onlineGifs by flag(true)
    var cautiousTyping by flag(true)
    var selectionTools by flag(true)
    var reviewVoice by flag(true)

    // Emoji
    var recentEmoji by text("")
    /** A row of the emoji you use, above the keys. */
    var emojiRow by flag(false)
    var skinTones by text("")
    var emojiStyle by text("artwork")
    var emojiDensity by text("balanced")

    // Translation
    var translateFrom by text("en-hi")
    var translateTo by text("en")
    var translateService by text("offline")
    var bingRegion by text("")

    // Voice
    var voiceLanguage by text("")
    var voiceVocabulary by text("")
    /** Leave out "um", "uh" and stutters. */
    var tidySpeech by flag(true)
    var automaticSpeechPunctuation by flag(true)

    /** The name of the dictionary that Meaning opens. */
    var dictionary by text("CAMBRIDGE")
    // Ask AI: "duck" or "lumo"
    var assistant by text("duck")

    // Updates
    var updateChecks by flag(true)
    var updateFound by text("")
    /** The version the user chose to install later. */
    var updateLater by text("")
    var updateMetadata by text("")
    var updateLaterUntil: Long
        get() = store.getLong("updateLaterUntil", 0)
        set(value) = store.edit().putLong("updateLaterUntil", value).apply()
    var lastUpdateAttempt: Long
        get() = store.getLong("lastUpdateAttempt", 0)
        set(value) = store.edit().putLong("lastUpdateAttempt", value).apply()
    var lastUpdateCheck: Long
        get() = store.getLong("lastUpdateCheck", 0)
        set(value) = store.edit().putLong("lastUpdateCheck", value).apply()

    var setUp by flag(false)

    fun languageList() = languages.split(',').filter(String::isNotBlank)
}
