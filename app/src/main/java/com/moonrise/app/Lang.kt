package com.moonrise.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import java.util.Locale

// The app's language. Screens redraw by themselves when it changes.
object Lang {
    var hindi by mutableStateOf(false)

    fun load(context: Context) {
        hindi = context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
            .getBoolean("lang_hindi", false)
    }

    fun save(context: Context) {
        context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
            .edit().putBoolean("lang_hindi", hindi).apply()
    }
}

fun tr(english: String, hindi: String): String = if (Lang.hindi) hindi else english

fun appLocale(): Locale = if (Lang.hindi) Locale("hi", "IN") else Locale.ENGLISH

// Wide letter spacing breaks Hindi words apart.
fun spacing(value: Int): TextUnit = if (Lang.hindi) 0.sp else value.sp

fun phaseName(name: String): String = if (!Lang.hindi) name else when (name) {
    "Full Moon" -> "पूर्णिमा"
    "New Moon" -> "अमावस्या"
    "Waxing Crescent" -> "बढ़ता हंसिया चाँद"
    "First Quarter" -> "शुक्ल अर्धचंद्र"
    "Waxing Gibbous" -> "बढ़ता चाँद"
    "Waning Gibbous" -> "घटता चाँद"
    "Last Quarter" -> "कृष्ण अर्धचंद्र"
    "Waning Crescent" -> "घटता हंसिया चाँद"
    else -> name
}

fun placeName(label: String): String = when (label) {
    "Current location" -> tr(label, "वर्तमान स्थान")
    "Location not selected" -> tr(label, "स्थान नहीं चुना")
    "Select location" -> tr(label, "स्थान चुनें")
    else -> label
}

fun compassName(azimuth: Double): String {
    val index = ((azimuth + 22.5) / 45).toInt() % 8
    return if (Lang.hindi) {
        listOf("उत्तर", "उत्तर-पूर्व", "पूर्व", "दक्षिण-पूर्व", "दक्षिण", "दक्षिण-पश्चिम", "पश्चिम", "उत्तर-पश्चिम")[index]
    } else {
        listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[index]
    }
}
