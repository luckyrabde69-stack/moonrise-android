package com.moonrise.app

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

// A short vibration, following the on/off switch and strength chosen in Settings.
fun buzz(context: Context, finder: Boolean = false) {
    val prefs = context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
    val key = if (finder) "haptic_finder" else "haptic_app"
    if (!prefs.getBoolean(key, true)) return

    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    if (!vibrator.hasVibrator()) return

    val level = prefs.getInt("${key}_level", if (finder) 80 else 40)
    val strength = if (vibrator.hasAmplitudeControl()) (level * 255 / 100).coerceIn(1, 255)
    else VibrationEffect.DEFAULT_AMPLITUDE

    vibrator.vibrate(VibrationEffect.createOneShot(if (finder) 80L else 20L, strength))
}
