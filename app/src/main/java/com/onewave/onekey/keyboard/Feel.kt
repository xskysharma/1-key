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
    private val app = context.applicationContext
    private val audio = context.getSystemService(AudioManager::class.java)
    init { if (prefs.sound) KeySounds.prepare(app) }
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }
    private val fine = Build.VERSION.SDK_INT >= 30 && runCatching {
        vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
    }.getOrDefault(false)
    private val amplitude = vibrator.hasAmplitudeControl()
    private val hasMotor = vibrator.hasVibrator()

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
        scale <= 0f || !hasMotor -> null
        fine && Build.VERSION.SDK_INT >= 30 -> VibrationEffect.startComposition().addPrimitive(
            VibrationEffect.Composition.PRIMITIVE_CLICK, scale, 0
        ).compose()
        else -> VibrationEffect.createOneShot(
            pulseDuration(scale, strong, amplitude),
            if (amplitude) (scale * 255).toInt().coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE,
        )
    }

    fun preview() {
        prepare()
        light?.let { runCatching { vibrator.vibrate(it) } }
    }

    private val click = if (Build.VERSION.SDK_INT >= 29)
        VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK) else null
    private val touch = android.media.AudioAttributes.Builder()
        .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    @Suppress("DEPRECATION")
    fun previewClick(): Boolean {
        if (!hasMotor) return false
        val effect = click ?: return false
        return runCatching { vibrator.vibrate(effect, touch) }.isSuccess
    }

    fun press(kind: Kind, view: android.view.View? = null) {
        if (prefs.systemHaptics && view != null) {
            if (prefs.vibration > 0 && view.isHapticFeedbackEnabled) {
                fun enabled() = android.provider.Settings.System.getInt(
                    view.context.contentResolver, android.provider.Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
                if (prefs.crispClick && enabled() && previewClick()) { sound(kind); return }
                // Some OEMs report false for KEYBOARD_TAP; use the cached short pulse only if
                // system touch feedback is enabled, so the global preference is respected.
                val feedback = if (Build.VERSION.SDK_INT >= 30 && kind == Kind.ENTER)
                    android.view.HapticFeedbackConstants.CONFIRM else android.view.HapticFeedbackConstants.KEYBOARD_TAP
                val played = view.performHapticFeedback(feedback)
                if (!played && enabled()) preview()
            }
        } else if (!prefs.systemHaptics) {
            prepare()
            val pulse = if (kind == Kind.ENTER || kind == Kind.SPACE || kind == Kind.DELETE) firm else light
            pulse?.let { runCatching { vibrator.vibrate(it, touch) } }
        }
        sound(kind)
    }

    fun sound(kind: Kind) {
        if (!prefs.sound || prefs.volume <= 0 || audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val volume = prefs.volume.coerceIn(0, 100) / 100f
        // Several OEMs return silence from playSoundEffect. Use local, preloaded click
        // samples and only fall back to Android during the first asynchronous load.
        if (KeySounds.play(app, kind, volume)) return
        runCatching { audio.playSoundEffect(
            when (kind) {
                Kind.DELETE -> AudioManager.FX_KEYPRESS_DELETE
                Kind.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                Kind.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }, volume)
        }
    }

    fun hold(view: android.view.View? = null) {
        if (prefs.systemHaptics && view != null) {
            if (prefs.vibration > 0) view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            return
        }
        prepare()
        firm?.let { runCatching { vibrator.vibrate(it) } }
    }
}


/** Fixed-amplitude motors use duration to express the strength setting. */
internal fun pulseDuration(scale: Float, strong: Boolean, amplitude: Boolean): Long =
    (if (amplitude) 10L else 6L + (scale.coerceIn(0f, 1f) * 12).toLong()) + if (strong) 4L else 0L
