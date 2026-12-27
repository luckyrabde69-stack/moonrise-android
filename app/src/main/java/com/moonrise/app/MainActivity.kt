package com.moonrise.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Criteria
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

private val Black = Color(0xFF000000)
private val CardColor: Color get() = AppTheme.card
private val MoonColor: Color get() = AppTheme.text
private val Muted = Color(0xFF858585)


data class MoonPhase(
    val fraction: Double,
    val illumination: Double,
    val name: String
)

fun calculateMoonPhase(date: LocalDate): MoonPhase {
    val fraction = moonCycleFraction(date)
    val illumination = (1.0 - cos(2.0 * Math.PI * fraction)) / 2.0

    // "Full Moon" only on the day it actually happens, to match the countdown.
    val name = when {
        nextFullMoon(date) == date -> "Full Moon"
        fraction < 0.03 || fraction >= 0.97 -> "New Moon"
        fraction < 0.22 -> "Waxing Crescent"
        fraction < 0.28 -> "First Quarter"
        fraction < 0.5 -> "Waxing Gibbous"
        fraction < 0.72 -> "Waning Gibbous"
        fraction < 0.78 -> "Last Quarter"
        else -> "Waning Crescent"
    }

    return MoonPhase(fraction, illumination, name)
}

data class MoonTimes(
    val moonrise: String,
    val moonset: String,
    val offline: Boolean = false
)

// Online times first; if that fails, work them out on the phone.
fun fetchMoonTimes(
    date: LocalDate,
    latitude: Double,
    longitude: Double,
    timeoutMs: Int = 15000
): MoonTimes = try {
    fetchOnlineMoonTimes(date, latitude, longitude, timeoutMs)
} catch (e: Exception) {
    localMoonTimes(date, latitude, longitude)
}

private fun fetchOnlineMoonTimes(
    date: LocalDate,
    latitude: Double,
    longitude: Double,
    timeoutMs: Int = 15000
): MoonTimes {

    val dateText = date.toString()

    // Time zone of this phone on that date, in hours.
    val tz = ZoneId.systemDefault().rules
        .getOffset(date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant())
        .totalSeconds / 3600.0

    val urlString =
        "https://aa.usno.navy.mil/api/rstt/oneday" +
        "?date=$dateText" +
        "&coords=$latitude,$longitude" +
        "&tz=$tz"

    val connection = URL(urlString)
        .openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs

        val response = connection.inputStream
            .bufferedReader()
            .use { it.readText() }

        val root = JSONObject(response)

        if (root.has("error")) {
            throw Exception(root.getString("error"))
        }

        val data = root
            .getJSONObject("properties")
            .getJSONObject("data")

        val moonData = data.getJSONArray("moondata")

        var rise = "--:--"
        var set = "--:--"

        for (i in 0 until moonData.length()) {
            val item = moonData.getJSONObject(i)

            val phenomenon = item.getString("phen")
            val time = item.getString("time")

            if (time != "null") {
                when (phenomenon.lowercase()) {
                    "rise" -> rise = time
                    "set" -> set = time
                }
            }
        }

        return MoonTimes(rise, set)

    } finally {
        connection.disconnect()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AppTheme.load(this)
        updateAlerts(this)

        setContent {
            MoonriseRoot()
        }
    }
}

fun requestDeviceLocation(
    context: Context,
    onResult: (Location?) -> Unit
) {
    val manager = context.getSystemService(
        Context.LOCATION_SERVICE
    ) as LocationManager

    val criteria = Criteria().apply {
        accuracy = Criteria.ACCURACY_FINE
    }

    val provider = manager.getBestProvider(criteria, true)
        ?: if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            LocationManager.GPS_PROVIDER
        } else if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            LocationManager.NETWORK_PROVIDER
        } else {
            null
        }

    if (provider == null) {
        onResult(null)
        return
    }

    try {
        manager.requestSingleUpdate(
            provider,
            object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    onResult(location)
                }

                override fun onProviderEnabled(provider: String) {}

                override fun onProviderDisabled(provider: String) {
                    onResult(null)
                }

                @Deprecated("Deprecated in Android")
                override fun onStatusChanged(
                    provider: String?,
                    status: Int,
                    extras: Bundle?
                ) {}
            },
            Looper.getMainLooper()
        )
    } catch (e: SecurityException) {
        onResult(null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoonriseApp() {

    val context = LocalContext.current

    // Start from what was saved, so opening the app does not erase it.
    val saved = remember {
        context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
    }
    val savedLat = remember { saved.getString("latitude", null)?.toDoubleOrNull() }
    val savedLon = remember { saved.getString("longitude", null)?.toDoubleOrNull() }
    val savedToday = remember {
        saved.getString("selected_date", null) == LocalDate.now().toString()
    }

    var selectedDate by remember {
        mutableStateOf(LocalDate.now())
    }

    var showDatePicker by remember {
        mutableStateOf(false)
    }

    var cityQuery by remember {
        mutableStateOf("")
    }

    var locationLabel by remember {
        mutableStateOf(saved.getString("location", null) ?: "Location not selected")
    }

    var locationDetails by remember {
        mutableStateOf(
            if (savedLat != null && savedLon != null) {
                String.format(Locale.US, "%.4f, %.4f", savedLat, savedLon)
            } else {
                "GPS or choose a city"
            }
        )
    }

    var locationMessage by remember {
        mutableStateOf("")
    }

    var searching by remember {
        mutableStateOf(false)
    }

    var latitude by remember {
        mutableStateOf(savedLat)
    }

    var longitude by remember {
        mutableStateOf(savedLon)
    }

    var moonriseTime by remember {
        mutableStateOf((if (savedToday) saved.getString("moonrise", null) else null) ?: "--:--")
    }

    var moonsetTime by remember {
        mutableStateOf((if (savedToday) saved.getString("moonset", null) else null) ?: "--:--")
    }

    var timingMessage by remember {
        mutableStateOf("Awaiting calculation")
    }

    var use24 by remember {
        mutableStateOf(uses24Hour(context))
    }

    val scope = rememberCoroutineScope()

    var loadingTimings by remember {
        mutableStateOf(false)
    }

    val phase = remember(selectedDate) {
        calculateMoonPhase(selectedDate)
    }

    // MOONRISE AND MOONSET CALCULATION

    LaunchedEffect(selectedDate, latitude, longitude) {

        val lat = latitude
        val lon = longitude

        if (lat == null || lon == null) {
            moonriseTime = "--:--"
            moonsetTime = "--:--"
            timingMessage = "Select a location to calculate"
            return@LaunchedEffect
        }

        loadingTimings = true
        timingMessage = "Calculating lunar timings..."

        try {
            val result = withContext(Dispatchers.IO) {
                fetchMoonTimes(selectedDate, lat, lon)
            }

            moonriseTime = result.moonrise
            moonsetTime = result.moonset

            timingMessage =
                if (result.offline) "Offline estimate" else "Timings calculated successfully"

            context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
                .edit()
                .putLong("updated_at", System.currentTimeMillis())
                .apply()
            redrawAllWidgets(context)

        } catch (e: Exception) {
            moonriseTime = "--:--"
            moonsetTime = "--:--"
            timingMessage = "Unable to fetch timings. Check internet."

        } finally {
            loadingTimings = false
        }
    }

    // CITY NAME FOR GPS LOCATIONS

    LaunchedEffect(latitude, longitude, locationLabel) {
        val lat = latitude
        val lon = longitude

        if (lat != null && lon != null && locationLabel == "Current location") {
            val city = withContext(Dispatchers.IO) {
                try {
                    @Suppress("DEPRECATION")
                    val address = Geocoder(context, Locale.getDefault())
                        .getFromLocation(lat, lon, 1)
                        ?.firstOrNull()
                    address?.locality ?: address?.subAdminArea
                } catch (e: Exception) {
                    null
                }
            }

            if (city != null) locationLabel = city
        }
    }

    // WIDGET DATA SYNCHRONIZATION
    // This is a separate LaunchedEffect, NOT inside the previous one.

    
LaunchedEffect(
    phase,
    selectedDate,
    latitude,
    longitude,
    moonriseTime,
    moonsetTime,
    locationLabel
) {
    val prefs = context.getSharedPreferences(
        "moonrise_data",
        Context.MODE_PRIVATE
    )

    prefs.edit()
        .putString("moon_phase", phase.name)
        .putString(
            "illumination",
            (phase.illumination * 100).roundToInt().toString()
        )
        .putString("moonrise", moonriseTime)
        .putString("moonset", moonsetTime)
        .putString("location", locationLabel)
        .putString("selected_date", selectedDate.toString())
        .putString("latitude", latitude?.toString())
        .putString("longitude", longitude?.toString())
        .apply()

    redrawAllWidgets(context)
}


    fun updateLocation(
        lat: Double,
        lon: Double,
        label: String
    ) {
        latitude = lat
        longitude = lon
        locationLabel = label

        locationDetails = String.format(
            Locale.US,
            "%.4f, %.4f",
            lat,
            lon
        )

        locationMessage = "Location selected successfully"
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val granted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            if (granted) {
                locationMessage = "Getting your location..."

                requestDeviceLocation(context) { location ->
                    if (location != null) {
                        updateLocation(
                            location.latitude,
                            location.longitude,
                            "Current location"
                        )
                    } else {
                        locationMessage =
                            "Unable to get location. Check GPS settings."
                    }
                }
            } else {
                locationMessage = "Location permission denied"
            }
        }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = MoonColor,
            background = Black,
            surface = CardColor
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Black
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Black)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
            ) {

                Spacer(Modifier.height(28.dp))

                Text(
                    "MOONRISE",
                    color = MoonColor,
                    fontSize = 24.sp,
                    letterSpacing = 5.sp
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    "YOUR WINDOW TO THE MOON",
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(34.dp))

                Surface(
                    color = CardColor,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            buzz(context)
                            showDatePicker = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                "SELECTED DATE",
                                color = Muted,
                                fontSize = 9.sp,
                                letterSpacing = 2.sp
                            )

                            Spacer(Modifier.height(6.dp))

                            Text(
                                selectedDate.format(
                                    DateTimeFormatter.ofPattern(
                                        "EEEE, dd MMMM yyyy",
                                        Locale.ENGLISH
                                    )
                                ),
                                color = MoonColor,
                                fontSize = 14.sp
                            )
                        }

                        Text(
                            "▦",
                            color = MoonColor,
                            fontSize = 25.sp
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MoonDrawing(
                        phase.fraction,
                        phase.illumination
                    )
                }

                Text(
                    "MOON PHASE",
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 3.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    phase.name,
                    color = MoonColor,
                    fontSize = 28.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    "${(phase.illumination * 100).roundToInt()}% illuminated",
                    color = Muted,
                    fontSize = 14.sp
                )

                Spacer(Modifier.height(16.dp))

                val fullMoon = remember(selectedDate) { nextFullMoon(selectedDate) }
                val daysLeft = fullMoon.toEpochDay() - selectedDate.toEpochDay()

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = CardColor,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                "NEXT FULL MOON",
                                color = Muted,
                                fontSize = 10.sp,
                                letterSpacing = 2.sp
                            )

                            Spacer(Modifier.height(6.dp))

                            Text(shortDate(fullMoon), color = MoonColor, fontSize = 18.sp)
                        }

                        Text(
                            when (daysLeft) {
                                0L -> "On this day"
                                1L -> "1 day"
                                else -> "$daysLeft days"
                            },
                            color = MoonColor,
                            fontSize = 18.sp
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))

                Text(
                    "LUNAR TIMINGS",
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 3.sp
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {

                    TimingCard(
                        title = "MOONRISE",
                        time = showTime(moonriseTime, use24),
                        status = when {
                            loadingTimings -> "Calculating..."
                            timingMessage.startsWith("Timings calculated") -> "Local time"
                            else -> timingMessage
                        },
                        modifier = Modifier.weight(1f)
                    )

                    TimingCard(
                        title = "MOONSET",
                        time = showTime(moonsetTime, use24),
                        status = when {
                            loadingTimings -> "Calculating..."
                            timingMessage.startsWith("Timings calculated") -> "Local time"
                            else -> timingMessage
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(false to "12 HOUR", true to "24 HOUR").forEach { (value, title) ->
                        Button(
                            onClick = {
                                buzz(context)
                                use24 = value
                                context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
                                    .edit()
                                    .putBoolean("use_24h", value)
                                    .apply()
                                scope.launch { redrawAllWidgets(context) }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (use24 == value) MoonColor else CardColor,
                                contentColor = if (use24 == value) Black else Muted
                            )
                        ) {
                            Text(title, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(Modifier.height(28.dp))

                Text(
                    "LOCATION",
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 3.sp
                )

                Spacer(Modifier.height(14.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = CardColor,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Text(
                            locationLabel,
                            color = MoonColor,
                            fontSize = 16.sp
                        )

                        Spacer(Modifier.height(5.dp))

                        Text(
                            locationDetails,
                            color = Muted,
                            fontSize = 12.sp
                        )

                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = {
                                buzz(context)
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MoonColor,
                                contentColor = Black
                            )
                        ) {
                            Text("◎  USE CURRENT LOCATION")
                        }

                        Spacer(Modifier.height(18.dp))

                        HorizontalDivider(
                            color = Color(0xFF303030)
                        )

                        Spacer(Modifier.height(18.dp))

                        Text(
                            "OR SEARCH A CITY",
                            color = Muted,
                            fontSize = 10.sp,
                            letterSpacing = 2.sp
                        )

                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = cityQuery,
                            onValueChange = {
                                cityQuery = it
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text("Enter city name")
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MoonColor,
                                unfocusedTextColor = MoonColor,
                                focusedBorderColor = MoonColor,
                                unfocusedBorderColor = Color(0xFF444444),
                                cursorColor = MoonColor
                            )
                        )

                        Spacer(Modifier.height(10.dp))

                        Button(
                            onClick = {
                                buzz(context)
                                if (cityQuery.isBlank()) {
                                    locationMessage =
                                        "Please enter a city name"
                                } else {
                                    searching = true
                                    locationMessage = "Searching city..."

                                    Thread {
                                        try {
                                            val geocoder = Geocoder(
                                                context,
                                                Locale.getDefault()
                                            )

                                            @Suppress("DEPRECATION")
                                            val results =
                                                geocoder.getFromLocationName(
                                                    cityQuery.trim(),
                                                    1
                                                )

                                            val address =
                                                results?.firstOrNull()

                                            Handler(
                                                Looper.getMainLooper()
                                            ).post {
                                                searching = false

                                                if (address != null) {
                                                    val cityName =
                                                        address.locality
                                                            ?: address.subAdminArea
                                                            ?: address.featureName
                                                            ?: cityQuery.trim()

                                                    updateLocation(
                                                        address.latitude,
                                                        address.longitude,
                                                        cityName
                                                    )
                                                } else {
                                                    locationMessage =
                                                        "City not found. Try another name."
                                                }
                                            }
                                        } catch (e: Exception) {
                                            Handler(
                                                Looper.getMainLooper()
                                            ).post {
                                                searching = false
                                                locationMessage =
                                                    "Search failed. Check internet."
                                            }
                                        }
                                    }.start()
                                }
                            },
                            enabled = !searching,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF252525),
                                contentColor = MoonColor
                            )
                        ) {
                            Text(
                                if (searching) "SEARCHING..."
                                else "SEARCH CITY"
                            )
                        }
                    }
                }

                Spacer(Modifier.height(35.dp))

                Text(
                    "SEE THE MOON DIFFERENTLY.",
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(110.dp))
            }
        }
    }

    // Pop-up for location messages; it closes by itself.
    if (locationMessage.isNotEmpty()) {
        LaunchedEffect(locationMessage) {
            delay(3500)
            locationMessage = ""
        }

        Popup(alignment = Alignment.TopCenter) {
            Surface(
                color = MoonColor,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 8.dp,
                modifier = Modifier.statusBarsPadding().padding(20.dp)
            ) {
                Text(
                    locationMessage,
                    color = Black,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                )
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis =
                selectedDate.toEpochDay() * 86400000L
        )

        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        buzz(context)
                        datePickerState.selectedDateMillis?.let {
                            selectedDate = Instant
                                .ofEpochMilli(it)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }

                        showDatePicker = false
                    }
                ) {
                    Text("SELECT", color = MoonColor)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        buzz(context)
                        showDatePicker = false
                    }
                ) {
                    Text("CANCEL", color = Muted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun MoonDrawing(
    phase: Double,
    illumination: Double
) {
    Canvas(
        modifier = Modifier.size(235.dp)
    ) {
        val radius = size.minDimension * 0.42f

        val center = Offset(
            size.width / 2,
            size.height / 2
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x18F4EBD4),
                    Color(0x08000000),
                    Color.Transparent
                ),
                center = center,
                radius = radius * 1.7f
            ),
            radius = radius * 1.7f,
            center = center
        )

        // Dark side of the moon.
        drawCircle(
            color = Color(0xFF121212),
            radius = radius,
            center = center
        )

        // Lit part: the outer edge on the sunlit side, closed by an elliptical shadow line.
        // Waxing is lit on the right, waning on the left (as seen from India).
        val side = if (phase < 0.5) 1f else -1f
        val curve = cos(2.0 * Math.PI * phase).toFloat()
        val bulge = if (side * curve >= 0f) 1f else -1f
        val halfWidth = radius * abs(curve)

        val lit = Path().apply {
            arcTo(
                Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius),
                -90f,
                180f * side,
                true
            )
            arcTo(
                Rect(center.x - halfWidth, center.y - radius, center.x + halfWidth, center.y + radius),
                90f,
                -180f * bulge,
                false
            )
            close()
        }

        drawPath(
            path = lit,
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFBEF),
                    Color(0xFFE4DDCC),
                    Color(0xFFAAA493),
                    Color(0xFF55534E)
                ),
                center = Offset(
                    center.x + side * radius * 0.35f,
                    center.y - radius * 0.35f
                ),
                radius = radius * 1.5f
            )
        )

        val craters = listOf(
            Triple(-0.35f, -0.35f, 0.12f),
            Triple(0.20f, -0.48f, 0.09f),
            Triple(0.45f, -0.15f, 0.14f),
            Triple(-0.48f, 0.12f, 0.10f),
            Triple(-0.12f, 0.28f, 0.17f),
            Triple(0.32f, 0.38f, 0.11f),
            Triple(0.05f, -0.05f, 0.08f)
        )

        craters.forEach { crater ->
            val x = center.x + radius * crater.first
            val y = center.y + radius * crater.second
            val craterRadius = radius * crater.third

            drawCircle(
                color = Color(0xFF68665F).copy(alpha = 0.12f),
                radius = craterRadius,
                center = Offset(x, y)
            )
        }

        drawCircle(
            color = Color.White.copy(alpha = 0.12f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

@Composable
fun TimingCard(
    title: String,
    time: String,
    status: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CardColor,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                title,
                color = Muted,
                fontSize = 10.sp,
                letterSpacing = 1.sp
            )

            Spacer(Modifier.height(14.dp))

            Text(
                time,
                color = MoonColor,
                fontSize = 27.sp
            )

            Spacer(Modifier.height(5.dp))

            Text(
                status,
                color = Muted,
                fontSize = 10.sp
            )
        }
    }
}
