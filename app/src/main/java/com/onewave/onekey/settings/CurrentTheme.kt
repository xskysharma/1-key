package com.onewave.onekey.settings

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import com.onewave.onekey.keyboard.KeyboardTheme

/** The theme the user picked, used by both the keyboard and the settings. */
fun currentTheme(context: Context, prefs: Prefs): KeyboardTheme {
    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val dark = when (prefs.brightness) { "dark" -> true; "light" -> false; else -> night }
    val base = if (prefs.wallpaperColours && Build.VERSION.SDK_INT >= 31) {
        KeyboardTheme.wallpaper(context.getColor(android.R.color.system_accent1_200), context.getColor(android.R.color.system_accent1_700), context.getColor(android.R.color.system_accent3_500), dark)
    } else if (prefs.accent == "Custom") KeyboardTheme.custom(prefs.hue, dark)
    else KeyboardTheme.find(prefs.accent, dark)
    val finish = if (prefs.keyMaterial == "satin") base.asSatin() else base
    return if (prefs.oledBlack) finish.onBlack() else finish
}
