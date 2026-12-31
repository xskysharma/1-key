package com.onewave.onekey.settings

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import com.onewave.onekey.keyboard.KeyboardTheme

/** The theme the user picked, used by both the keyboard and the settings. */
fun currentTheme(context: Context, prefs: Prefs): KeyboardTheme {
    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val dark = when (prefs.brightness) { "dark" -> true; "light" -> false; else -> night }
    if (prefs.wallpaperColours && Build.VERSION.SDK_INT >= 31) {
        return KeyboardTheme.wallpaper(context.getColor(android.R.color.system_accent1_200), context.getColor(android.R.color.system_accent1_700), context.getColor(android.R.color.system_accent3_500), dark)
    }
    if (prefs.accent == "Custom") return KeyboardTheme.custom(prefs.hue, dark)
    return KeyboardTheme.find(prefs.accent, dark)
}
