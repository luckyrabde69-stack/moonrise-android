package com.moonrise.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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

private val Cream: Color get() = AppTheme.text
private val Grey = Color(0xFF858585)

// Compass error in degrees, set by tapping the real moon. Kept only while the app runs,
// because the error changes with the phone's surroundings.
private var compassError by mutableStateOf(0.0)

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
    // Full phone orientation, used to place the marker on the camera picture.
    var rotation by remember { mutableStateOf<FloatArray?>(null) }
    var camera by remember { mutableStateOf(false) }
    var locked by remember { mutableStateOf(false) }

    val askCamera = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> camera = granted }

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
                val last = rotation
                rotation = if (last == null) m
                else FloatArray(9) { last[it] * 0.85f + m[it] * 0.15f }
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
        Text(tr("FIND MOON", "चाँद खोजें"), color = Cream, fontSize = 22.sp, letterSpacing = spacing(4))
        Spacer(Modifier.height(16.dp))

        if (lat == null || lon == null) {
            Text(tr("Choose a location on the Moon tab first.", "पहले चाँद टैब पर स्थान चुनें।"), color = Grey, textAlign = TextAlign.Center)
            return@Column
        }

        val moon = remember(now) { moonPosition(now, lat, lon) }

        Text(
            tr("Moon now: ", "चाँद अभी: ") + "${compassName(moon.azimuth)} ${moon.azimuth.roundToInt()}°, " +
                tr("height ", "ऊँचाई ") + "${moon.altitude.roundToInt()}°",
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
                tr("Below the horizon.", "क्षितिज के नीचे।") +
                    (riseText?.let { tr(" Rises at $it.", " उदय $it") } ?: ""),
                color = Cream,
                fontSize = 16.sp
            )
        }

        val view = pointing
        if (sensor == null || view == null) {
            Spacer(Modifier.height(24.dp))
            Text(
                if (sensor == null) tr("This phone has no sensor for this.", "इस फ़ोन में ज़रूरी सेंसर नहीं है।")
                else tr("Reading compass…", "कम्पास पढ़ रहे हैं…"),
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
        val heading = (Math.toDegrees(atan2(view[0], view[1]).toDouble()) + declination - compassError + 720) % 360
        val tilt = Math.toDegrees(asin((view[2] / length).toDouble()))

        val turn = ((moon.azimuth - heading + 540) % 360) - 180
        val lift = moon.altitude - tilt

        // True angle between where the phone points and the moon.
        val a = Math.toRadians(tilt)
        val b = Math.toRadians(moon.altitude)
        val apart = Math.toDegrees(
            acos((sin(a) * sin(b) + cos(a) * cos(b) * cos(Math.toRadians(turn))).coerceIn(-1.0, 1.0))
        )
        // Vibrate once on target; move well away before it can vibrate again.
        val onTarget = apart < 8 || (locked && apart < 12)
        LaunchedEffect(onTarget) {
            if (onTarget && !locked) buzz(context, finder = true)
            locked = onTarget
        }
        val found = onTarget

        val matrix = rotation
        if (camera && matrix != null) {
            CameraMarker(
                matrix,
                moon.azimuth - declination,
                moon.altitude,
                found,
                Modifier.fillMaxWidth().weight(1f)
            )
        } else {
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
        }

        TextButton(
            onClick = {
                buzz(context)
                if (camera) camera = false
                else if (context.checkSelfPermission(Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                ) camera = true
                else askCamera.launch(Manifest.permission.CAMERA)
            }
        ) {
            Text(if (camera) tr("USE DIAL VIEW", "डायल देखें") else tr("USE CAMERA VIEW", "कैमरा देखें"), color = Cream, fontSize = 12.sp)
        }

        Text(
            if (found) tr("You're pointing at the moon", "आप चाँद की ओर हैं")
            else listOfNotNull(
                if (abs(turn) > 5) (if (turn > 0) tr("Turn right ", "दाएँ घूमें ") else tr("Turn left ", "बाएँ घूमें ")) + "${abs(turn).roundToInt()}°" else null,
                if (abs(lift) > 5) (if (lift > 0) tr("Tilt up ", "ऊपर झुकाएँ ") else tr("Tilt down ", "नीचे झुकाएँ ")) + "${abs(lift).roundToInt()}°" else null
            ).joinToString("  ·  "),
            color = Cream,
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            if (weak) tr("Compass is unsure: move the phone in a figure 8.", "कम्पास पक्का नहीं: फ़ोन को 8 के आकार में घुमाएँ।")
            else if (camera) tr(
                "Camera view is approximate. If the square is off, tap the real moon.",
                "कैमरा सिर्फ़ अनुमान दिखाता है। चौकोर हटा हो तो असली चाँद पर टैप करें।"
            )
            else tr("Point the back of your phone at the sky.", "फ़ोन का पिछला हिस्सा आसमान की ओर करें।"),
            color = Grey,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

// Camera picture with a ring where the moon should be. The position is approximate.
@Composable
private fun CameraMarker(
    r: FloatArray,
    magneticAzimuth: Double,
    altitude: Double,
    found: Boolean,
    modifier: Modifier
) {
    val context = LocalContext.current
    val preview = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(Unit) {
        val future = ProcessCameraProvider.getInstance(context)
        var closed = false
        var provider: ProcessCameraProvider? = null

        future.addListener({
            if (!closed) {
                try {
                    val ready = future.get()
                    val picture = Preview.Builder().build()
                    picture.setSurfaceProvider(preview.surfaceProvider)
                    ready.unbindAll()
                    ready.bindToLifecycle(
                        context as ComponentActivity,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        picture
                    )
                    provider = ready
                } catch (e: Exception) {
                    // No usable camera: the screen stays black and the dial still works.
                }
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            closed = true
            provider?.unbindAll()
        }
    }

    val latestRotation by rememberUpdatedState(r)
    val latestAzimuth by rememberUpdatedState(magneticAzimuth)

    Box(modifier.clipToBounds()) {
        AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())

        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectTapGestures { tap ->
                    val m = latestRotation
                    val focal = focalLength(size.width.toFloat(), size.height.toFloat())
                    // The direction of the tapped point, first in the phone's axes.
                    val x = (tap.x - size.width / 2f) / focal
                    val y = (size.height / 2f - tap.y) / focal
                    val east = m[0] * x + m[1] * y - m[2]
                    val north = m[3] * x + m[4] * y - m[5]
                    val seen = Math.toDegrees(atan2(east, north).toDouble())
                    val error = ((seen - latestAzimuth + 540) % 360) - 180
                    // A very large difference means the tap was not on the moon.
                    if (abs(error) < 45) {
                        compassError = error
                        buzz(context)
                    }
                }
            }
        ) {
            val az = Math.toRadians(magneticAzimuth + compassError)
            val alt = Math.toRadians(altitude)
            val east = (cos(alt) * sin(az)).toFloat()
            val north = (cos(alt) * cos(az)).toFloat()
            val up = sin(alt).toFloat()

            // Turn the moon's direction into the phone's own axes.
            val x = r[0] * east + r[3] * north + r[6] * up
            val y = r[1] * east + r[4] * north + r[7] * up
            val depth = -(r[2] * east + r[5] * north + r[8] * up)

            if (depth > 0.2f) {
                val focal = focalLength(size.width, size.height)
                val spot = Offset(
                    size.width / 2 + focal * x / depth,
                    size.height / 2 - focal * y / depth
                )
                val colour = if (found) Cream else Color.White
                val half = 70.dp.toPx()
                drawRoundRect(
                    colour,
                    topLeft = Offset(spot.x - half, spot.y - half),
                    size = Size(half * 2, half * 2),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(2.dp.toPx(), 9.dp.toPx())
                        )
                    )
                )
                val faded = colour.copy(alpha = 0.45f)
                drawCircle(faded, 28.dp.toPx(), spot, style = Stroke(1.5.dp.toPx()))
                drawCircle(faded, 10.dp.toPx(), spot, style = Stroke(1.5.dp.toPx()))
            }
        }
    }
}

// About 68 degrees of view along the long side of a phone camera.
private fun focalLength(width: Float, height: Float): Float =
    max(height, width * 4f / 3f) / 2f / tan(Math.toRadians(34.0)).toFloat()
