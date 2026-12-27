package com.moonrise.app

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private fun rad(degrees: Double) = degrees * PI / 180.0
private fun deg(radians: Double) = radians * 180.0 / PI
private fun daysSince2000(time: Instant) = time.toEpochMilli() / 86400000.0 - 10957.5

// How far through its cycle the moon is: 0 = new, 0.5 = full (Meeus, chapter 48).
fun moonCycleFraction(date: LocalDate): Double {
    val time = if (date == LocalDate.now()) Instant.now()
    else date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant()

    val t = daysSince2000(time) / 36525.0
    val d = 297.8501921 + 445267.1114034 * t
    val m = rad(357.5291092 + 35999.0502909 * t)
    val mp = rad(134.9633964 + 477198.8675055 * t)
    val dr = rad(d)

    val angle = d + 6.289 * sin(mp) - 2.100 * sin(m) + 1.274 * sin(2 * dr - mp) +
        0.658 * sin(2 * dr) + 0.214 * sin(2 * mp) + 0.110 * sin(dr)

    return (((angle % 360) + 360) % 360) / 360.0
}

// Degrees above the horizon, and compass bearing from true north.
data class MoonPosition(val altitude: Double, val azimuth: Double)

fun moonPosition(time: Instant, latitude: Double, longitude: Double): MoonPosition {
    val days = daysSince2000(time)
    val t = days / 36525.0

    val mp = rad(134.963 + 477198.867 * t)
    val d = rad(297.850 + 445267.112 * t)
    val m = rad(357.529 + 35999.050 * t)
    val f = rad(93.272 + 483202.018 * t)

    val lon = rad(
        218.316 + 481267.881 * t + 6.289 * sin(mp) + 1.274 * sin(2 * d - mp) +
            0.658 * sin(2 * d) + 0.214 * sin(2 * mp) - 0.186 * sin(m) - 0.114 * sin(2 * f)
    )
    val lat = rad(
        5.128 * sin(f) + 0.281 * sin(mp + f) + 0.278 * sin(mp - f) + 0.173 * sin(2 * d - f)
    )

    val tilt = rad(23.4393)
    val ra = atan2(sin(lon) * cos(tilt) - tan(lat) * sin(tilt), cos(lon))
    val dec = asin(sin(lat) * cos(tilt) + cos(lat) * sin(tilt) * sin(lon))
    val hour = rad(280.46061837 + 360.98564736629 * days + longitude) - ra
    val phi = rad(latitude)

    val alt = asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(hour))
    val az = atan2(
        -sin(hour) * cos(dec),
        cos(phi) * sin(dec) - sin(phi) * cos(dec) * cos(hour)
    )

    // The moon is close enough that it looks almost 1 degree lower from the ground.
    return MoonPosition(deg(alt) - 0.95 * cos(alt), (deg(az) + 360) % 360)
}

// Moonrise and moonset worked out on the phone, for when there is no internet.
fun localMoonTimes(date: LocalDate, latitude: Double, longitude: Double): MoonTimes {
    val zone = ZoneId.systemDefault()
    val end = date.plusDays(1).atStartOfDay(zone).toInstant()
    var time = date.atStartOfDay(zone).toInstant()
    var wasUp = moonPosition(time, latitude, longitude).altitude > -0.83
    var rise = "--:--"
    var set = "--:--"

    while (true) {
        time = time.plusSeconds(60)
        if (!time.isBefore(end)) break

        val up = moonPosition(time, latitude, longitude).altitude > -0.83
        if (up != wasUp) {
            val local = time.atZone(zone)
            val text = "%02d:%02d".format(java.util.Locale.US, local.hour, local.minute)
            if (up) rise = text else set = text
            wasUp = up
        }
    }

    return MoonTimes(rise, set, offline = true)
}
