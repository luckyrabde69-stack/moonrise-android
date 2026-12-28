package com.moonrise.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// Exact time of full moon number n (Meeus, Astronomical Algorithms, chapter 49, main terms).
private fun fullMoonInstant(n: Int): Instant {
    val k = n + 0.5
    val t = k / 1236.85
    fun s(degrees: Double) = sin(degrees * PI / 180.0)

    val m = 2.5534 + 29.10535670 * k
    val mp = 201.5643 + 385.81693528 * k
    val f = 160.7108 + 390.67050284 * k
    val om = 124.7746 - 1.56375588 * k
    val e = 1 - 0.002516 * t

    val julian = 2451550.09766 + 29.530588861 * k + 0.00015437 * t * t -
        0.40614 * s(mp) + 0.17302 * e * s(m) + 0.01614 * s(2 * mp) +
        0.01043 * s(2 * f) + 0.00734 * e * s(mp - m) - 0.00515 * e * s(mp + m) +
        0.00209 * e * e * s(2 * m) - 0.00111 * s(mp - 2 * f) -
        0.00057 * s(mp + 2 * f) + 0.00056 * e * s(2 * mp + m) -
        0.00042 * s(3 * mp) + 0.00042 * e * s(m + 2 * f) +
        0.00038 * e * s(m - 2 * f) - 0.00024 * e * s(2 * mp - m) - 0.00017 * s(om)

    // Julian day to Unix time, allowing about 69 seconds for Earth's slowing rotation.
    return Instant.ofEpochSecond(((julian - 2440587.5) * 86400 - 69).toLong())
}

// Date of the first full moon on or after the given date, in the phone's time zone.
fun nextFullMoon(date: LocalDate): LocalDate {
    var n = floor((date.toEpochDay() - 10962) / 29.530588861).toInt() - 2
    while (true) {
        val day = fullMoonInstant(n).atZone(ZoneId.systemDefault()).toLocalDate()
        if (!day.isBefore(date)) return day
        n++
    }
}

fun shortDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEE, d MMM", appLocale()))

fun uses24Hour(context: Context): Boolean =
    context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
        .getBoolean("use_24h", true)

// Times are saved as "21:25"; this shows them in the chosen style.
fun showTime(time: String, use24: Boolean): String {
    if (use24) return time
    return try {
        LocalTime.parse(time).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
    } catch (e: Exception) {
        time
    }
}

fun updatedText(millis: Long, use24: Boolean): String =
    if (millis == 0L) tr("Not updated yet", "अभी अपडेट नहीं")
    else tr("Updated ", "अपडेट ") + Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(if (use24) "d MMM, HH:mm" else "d MMM, h:mm a", appLocale()))

// The same moon shape the app draws, as a picture the widget can show.
fun moonBitmap(fraction: Double, size: Int = 180): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val c = size / 2f
    val r = size * 0.47f

    paint.color = 0xFF26262A.toInt()
    canvas.drawCircle(c, c, r, paint)

    val side = if (fraction < 0.5) 1f else -1f
    val curve = cos(2.0 * PI * fraction).toFloat()
    val bulge = if (side * curve >= 0f) 1f else -1f
    val half = r * abs(curve)

    val lit = Path().apply {
        arcTo(RectF(c - r, c - r, c + r, c + r), -90f, 180f * side, true)
        arcTo(RectF(c - half, c - r, c + half, c + r), 90f, -180f * bulge, false)
        close()
    }

    paint.color = 0xFFF4EBD4.toInt()
    canvas.drawPath(lit, paint)
    return bitmap
}

// The exact local time of the full moon if it falls on this date, otherwise null.
fun fullMoonTime(date: LocalDate): java.time.LocalDateTime? {
    val n = floor((date.toEpochDay() - 10962) / 29.530588861).toInt()
    return (n - 2..n + 2)
        .map { fullMoonInstant(it).atZone(ZoneId.systemDefault()).toLocalDateTime() }
        .firstOrNull { it.toLocalDate() == date }
}
