package com.moonrise.app

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private fun rad(degrees: Double) = degrees * PI / 180.0
private fun centuries(time: Instant) = (time.toEpochMilli() / 86400000.0 - 10957.5) / 36525.0

// Distance to the moon in kilometres (main terms only).
fun moonDistanceKm(time: Instant): Double {
    val t = centuries(time)
    val mp = rad(134.9633964 + 477198.8675055 * t)
    val d = rad(297.8501921 + 445267.1114034 * t)
    return 385000.56 - 20905.0 * cos(mp) - 3699.0 * cos(2 * d - mp) -
        2956.0 * cos(2 * d) - 570.0 * cos(2 * mp)
}

// A full moon that happens while the moon is unusually close.
fun isSupermoon(date: LocalDate): Boolean {
    val peak = fullMoonTime(date) ?: return false
    return moonDistanceKm(peak.atZone(ZoneId.systemDefault()).toInstant()) < 361500.0
}

fun nextSupermoon(from: LocalDate): LocalDate? =
    generateSequence(nextFullMoon(from)) { nextFullMoon(it.plusDays(1)) }
        .take(20)
        .firstOrNull { isSupermoon(it) }

data class Eclipse(val peak: Instant, val total: Boolean)

// Partial and total lunar eclipses, from NASA's table (Fred Espenak, GSFC), 2028 to mid 2030.
// There are none in 2027: only faint ones that are hard to notice.
private val eclipses = listOf(
    Eclipse(Instant.parse("2028-01-12T04:13:02Z"), false),
    Eclipse(Instant.parse("2028-07-06T18:19:46Z"), false),
    Eclipse(Instant.parse("2028-12-31T16:52:04Z"), true),
    Eclipse(Instant.parse("2029-06-26T03:22:11Z"), true),
    Eclipse(Instant.parse("2029-12-20T22:42:01Z"), true),
    Eclipse(Instant.parse("2030-06-15T18:33:23Z"), false)
)

// The evening to look out: an eclipse after midnight belongs to the evening before.
fun eclipseNight(eclipse: Eclipse): LocalDate =
    eclipse.peak.atZone(ZoneId.systemDefault()).minusHours(12).toLocalDate()

// The next eclipse that happens while the moon is above the horizon here.
fun nextEclipse(from: LocalDate, latitude: Double, longitude: Double): Eclipse? =
    eclipses.firstOrNull {
        !eclipseNight(it).isBefore(from) && moonPosition(it.peak, latitude, longitude).altitude > 0
    }

fun eclipseName(eclipse: Eclipse): String =
    if (eclipse.total) tr("Total lunar eclipse", "पूर्ण चंद्र ग्रहण")
    else tr("Partial lunar eclipse", "आंशिक चंद्र ग्रहण")

data class GoldenMoon(val from: LocalTime, val to: LocalTime, val azimuth: Double)

// Just after rising, the low moon looks golden. Only worth showing when the sky is dim.
fun goldenMoon(date: LocalDate, moonrise: String, latitude: Double, longitude: Double): GoldenMoon? {
    val rise = try {
        LocalTime.parse(moonrise)
    } catch (e: Exception) {
        return null
    }
    if (rise.hour in 7..16) return null

    val start = date.atTime(rise).atZone(ZoneId.systemDefault())
    var end = start
    var minutes = 0
    while (minutes < 120 && moonPosition(end.toInstant(), latitude, longitude).altitude < 8.0) {
        end = end.plusMinutes(1)
        minutes++
    }
    return GoldenMoon(rise, end.toLocalTime(), moonPosition(start.toInstant(), latitude, longitude).azimuth)
}

private fun sunLongitude(time: Instant): Double {
    val t = centuries(time)
    val m = rad(357.52911 + 35999.05029 * t)
    return 280.46646 + 36000.76983 * t + 1.914602 * sin(m) + 0.019993 * sin(2 * m) - 0.00569
}

private fun moonLongitude(time: Instant): Double {
    val t = centuries(time)
    val mp = rad(134.9633964 + 477198.8675055 * t)
    val d = rad(297.8501921 + 445267.1114034 * t)
    val m = rad(357.5291092 + 35999.0502909 * t)
    val f = rad(93.2720950 + 483202.0175233 * t)
    return 218.3164477 + 481267.88123421 * t +
        6.289 * sin(mp) + 1.274 * sin(2 * d - mp) + 0.658 * sin(2 * d) + 0.214 * sin(2 * mp) -
        0.186 * sin(m) - 0.114 * sin(2 * f) + 0.059 * sin(2 * d - 2 * mp) +
        0.057 * sin(2 * d - m - mp) + 0.053 * sin(2 * d + mp) + 0.046 * sin(2 * d - m) -
        0.041 * sin(m - mp) - 0.035 * sin(d) - 0.030 * sin(m + mp)
}

private fun sunAltitude(time: Instant, latitude: Double, longitude: Double): Double {
    val days = time.toEpochMilli() / 86400000.0 - 10957.5
    val lon = rad(sunLongitude(time))
    val tilt = rad(23.4393)
    val ra = atan2(sin(lon) * cos(tilt), cos(lon))
    val dec = asin(sin(tilt) * sin(lon))
    val hour = rad(280.46061837 + 360.98564736629 * days + longitude) - ra
    val phi = rad(latitude)
    return asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(hour)) * 180.0 / PI
}

// The tithi running at sunrise, as a panchang counts it: 0..29.
fun tithiNumber(date: LocalDate, latitude: Double?, longitude: Double?): Int {
    val zone = ZoneId.systemDefault()
    var time = date.atTime(6, 0).atZone(zone).toInstant()
    if (latitude != null && longitude != null) {
        var candidate = date.atTime(3, 0).atZone(zone).toInstant()
        for (i in 0 until 7 * 60) {
            if (sunAltitude(candidate, latitude, longitude) > -0.833) {
                if (i > 0) time = candidate
                break
            }
            candidate = candidate.plusSeconds(60)
        }
    }
    val apart = (((moonLongitude(time) - sunLongitude(time)) % 360) + 360) % 360
    return floor(apart / 12).toInt().coerceIn(0, 29)
}

fun tithiText(date: LocalDate, latitude: Double?, longitude: Double?): String {
    val n = tithiNumber(date, latitude, longitude)
    if (n == 14) return tr("Purnima", "पूर्णिमा")
    if (n == 29) return tr("Amavasya", "अमावस्या")
    val english = listOf(
        "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashthi", "Saptami",
        "Ashtami", "Navami", "Dashami", "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi"
    )
    val hindi = listOf(
        "प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पंचमी", "षष्ठी", "सप्तमी",
        "अष्टमी", "नवमी", "दशमी", "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी"
    )
    return tr(english[n % 15], hindi[n % 15])
}
