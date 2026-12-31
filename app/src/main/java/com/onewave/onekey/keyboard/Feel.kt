package com.onewave.onekey.keyboard

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.onewave.onekey.settings.Prefs

/** Key sound and vibration, tuned by the user's own strength settings. */
class Feel(context: Context, private val prefs: Prefs) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }
    private val fine = Build.VERSION.SDK_INT >= 30 && vibrator.areAllPrimitivesSupported(
        VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_CLICK,
    )

    // Built once for each strength. Making an effect on every key press would add delay.
    private var strength = -1
    private var light: VibrationEffect? = null
    private var firm: VibrationEffect? = null

    private fun prepare() {
        val now = prefs.vibration.coerceIn(0, 100)
        if (now == strength) return
        strength = now
        light = effect(now / 100f, false)
        firm = effect(minOf(1f, now / 100f * 1.4f), true)
    }

    private fun effect(scale: Float, strong: Boolean): VibrationEffect? = when {
        scale <= 0f -> null
        fine && Build.VERSION.SDK_INT >= 30 -> VibrationEffect.startComposition().addPrimitive(
            if (strong || scale > 0.5f) VibrationEffect.Composition.PRIMITIVE_CLICK else VibrationEffect.Composition.PRIMITIVE_TICK,
            scale,
        ).compose()
        else -> VibrationEffect.createOneShot(if (strong) 18 else 10, (scale * 255).toInt().coerceIn(1, 255))
    }

    fun press(kind: Kind) {
        prepare()
        light?.let { runCatching { vibrator.vibrate(it) } }
        if (prefs.sound) audio.playSoundEffect(
            when (kind) {
                Kind.DELETE -> AudioManager.FX_KEYPRESS_DELETE
                Kind.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                Kind.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                else -> AudioManager.FX_KEYPRESS_STANDARD
            },
            prefs.volume / 100f,
        )
    }

    fun hold() {
        prepare()
        firm?.let { runCatching { vibrator.vibrate(it) } }
    }
}
