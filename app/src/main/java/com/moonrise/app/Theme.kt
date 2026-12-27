package com.moonrise.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

// The app's colours. Screens redraw by themselves when these change.
object AppTheme {
    val textChoices = listOf(
        "NATURAL" to Color(0xFFF4EBD4),
        "WHITE" to Color(0xFFFFFFFF),
        "SILVER" to Color(0xFFD4D4D4),
        "GREY" to Color(0xFFA8A8A8)
    )

    var textIndex by mutableStateOf(0)
    var pitchBlack by mutableStateOf(false)

    val text: Color get() = textChoices.getOrElse(textIndex) { textChoices[0] }.second
    val card: Color get() = if (pitchBlack) Color(0xFF050505) else Color(0xFF111111)
    val muted = Color(0xFF858585)

    private fun prefs(context: Context) =
        context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)

    fun load(context: Context) {
        textIndex = prefs(context).getInt("theme_text", 0)
        pitchBlack = prefs(context).getBoolean("theme_pitch", false)
    }

    fun save(context: Context) {
        prefs(context).edit()
            .putInt("theme_text", textIndex)
            .putBoolean("theme_pitch", pitchBlack)
            .apply()
    }
}
