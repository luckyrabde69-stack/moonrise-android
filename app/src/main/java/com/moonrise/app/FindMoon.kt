package com.moonrise.app

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

private val Cream = Color(0xFFF4EBD4)
private val Grey = Color(0xFF858585)

private fun nextMoonrise(from: Instant, lat: Double, lon: Double): Instant? =
    (1..48 * 60).asSequence()
        .map { from.plusSeconds(it * 60L) }
        .firstOrNull { moonPosition(it, lat, lon).altitude > -0.83 }

// The next moonrise from the same service as the Moon tab, so the two always agree.
private fun officialMoonrise(from: Instant, lat: Double, lon: Double): Instant? {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    return listOf(today, today.plusDays(1), today.plusDays(2))
        .asSequence()
        .mapNotNull { day ->
            try {
                val time = LocalTime.parse(fetchMoonTimes(day, lat, lon, 5000).moonrise)
                day.atTime(time).atZone(zone).toInstant()
            } catch (e: Exception) {
                null
            }
        }
        .firstOrNull { it.isAfter(from) }
}

@Composable
fun FindMoonScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE) }
    val lat = remember { prefs.getString("latitude", null)?.toDoubleOrNull() }
    val lon = remember { prefs.getString("longitude", null)?.toDoubleOrNull() }

    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }

    // Direction the back of the phone points: east, north, up.
    var pointing by remember { mutableStateOf<FloatArray?>(null) }
    var weak by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(Instant.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(10000)
        }
    }

    // Listen to the sensor only while this screen is visible.
    DisposableEffect(Unit) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val m = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(m, event.values)
                val old = pointing
                val new = floatArrayOf(-m[2], -m[5], -m[8])
                // Smooth out hand shake.
                pointing = if (old == null) new
                else FloatArray(3) { old[it] * 0.85f + new[it] * 0.15f }
            }

            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {
                weak = accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
            }
        }

        fun start() {
            if (sensor != null) {
                manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        val lifecycle = (context as ComponentActivity).lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) start()
            if (event == Lifecycle.Event.ON_PAUSE) manager.unregisterListener(listener)
        }
        // Adding the observer to a resumed screen sends ON_RESUME straight away.
        lifecycle.addObserver(observer)

        onDispose {
            lifecycle.removeObserver(observer)
            manager.unregisterListener(listener)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp).navigationBarsPadding().padding(bottom = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("FIND MOON", color = Cream, fontSize = 22.sp, letterSpacing = 4.sp)
        Spacer(Modifier.height(16.dp))

        if (lat == null || lon == null) {
            Text("Choose a location on the Moon tab first.", color = Grey, textAlign = TextAlign.Center)
            return@Column
        }

        val moon = remember(now) { moonPosition(now, lat, lon) }

        Text(
            "Moon now: ${compassName(moon.azimuth)} ${moon.azimuth.roundToInt()}°, " +
                "height ${moon.altitude.roundToInt()}°",
            color = Grey,
            fontSize = 14.sp
        )

        if (moon.altitude < -0.83) {
            // Use the calculated time until the official one arrives, or when offline.
            val estimate = remember(now) { nextMoonrise(now, lat, lon) }
            var official by remember { mutableStateOf<Instant?>(null) }
            LaunchedEffect(Unit) {
                official = withContext(Dispatchers.IO) { officialMoonrise(Instant.now(), lat, lon) }
            }
            val rise = official ?: estimate
            val riseText = rise?.atZone(ZoneId.systemDefault())
                ?.format(DateTimeFormatter.ofPattern(if (uses24Hour(context)) "HH:mm" else "h:mm a", Locale.ENGLISH))
            Spacer(Modifier.height(8.dp))
            Text(
                "Below the horizon." + (riseText?.let { " Rises at $it." } ?: ""),
                color = Cream,
                fontSize = 16.sp
            )
        }

        val view = pointing
        if (sensor == null || view == null) {
            Spacer(Modifier.height(24.dp))
            Text(
                if (sensor == null) "This phone has no sensor for this." else "Reading compass…",
                color = Grey
            )
            return@Column
        }

        // The compass reads magnetic north; correct it to true north.
        val declination = remember {
            GeomagneticField(
                lat.toFloat(), lon.toFloat(), 0f, System.currentTimeMillis()
            ).declination
        }
        val length = sqrt(view[0] * view[0] + view[1] * view[1] + view[2] * view[2])
        val heading = (Math.toDegrees(atan2(view[0], view[1]).toDouble()) + declination + 360) % 360
        val tilt = Math.toDegrees(asin((view[2] / length).toDouble()))

        val turn = ((moon.azimuth - heading + 540) % 360) - 180
        val lift = moon.altitude - tilt

        // True angle between where the phone points and the moon.
        val a = Math.toRadians(tilt)
        val b = Math.toRadians(moon.altitude)
        val apart = Math.toDegrees(
            acos((sin(a) * sin(b) + cos(a) * cos(b) * cos(Math.toRadians(turn))).coerceIn(-1.0, 1.0))
        )
        val found = apart < 8

        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val centre = Offset(size.width / 2, size.height / 2)
            val radius = size.minDimension * 0.42f

            drawCircle(Color(0xFF333333), radius, centre, style = Stroke(2.dp.toPx()))
            drawCircle(
                if (found) Cream else Grey,
                28.dp.toPx(),
                centre,
                style = Stroke(2.dp.toPx())
            )

            // The dot shows where the moon is; the outer ring is 60 degrees or more.
            var x = (turn * cos(b)).toFloat() / 60f
            var y = (-lift).toFloat() / 60f
            val far = hypot(x, y)
            if (far > 1f) {
                x /= far
                y /= far
            }
            drawCircle(Cream, 18.dp.toPx(), Offset(centre.x + x * radius, centre.y + y * radius))
        }

        Text(
            if (found) "You're pointing at the moon"
            else listOfNotNull(
                if (abs(turn) > 5) "Turn ${if (turn > 0) "right" else "left"} ${abs(turn).roundToInt()}°" else null,
                if (abs(lift) > 5) "Tilt ${if (lift > 0) "up" else "down"} ${abs(lift).roundToInt()}°" else null
            ).joinToString("  ·  "),
            color = Cream,
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            if (weak) "Compass is unsure: move the phone in a figure 8."
            else "Point the back of your phone at the sky.",
            color = Grey,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

private fun compassName(azimuth: Double): String =
    listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[((azimuth + 22.5) / 45).toInt() % 8]
