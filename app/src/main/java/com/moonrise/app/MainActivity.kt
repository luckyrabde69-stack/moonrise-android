package com.moonrise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

private val Black = Color(0xFF000000)
private val CardColor = Color(0xFF111111)
private val MoonColor = Color(0xFFF4EBD4)
private val Muted = Color(0xFF858585)

private const val SYNODIC_MONTH = 29.530588853
private const val LUNAR_DAY_MS = 86400000.0

data class MoonPhase(
    val fraction: Double,
    val illumination: Double,
    val name: String
)

fun calculateMoonPhase(date: LocalDate): MoonPhase {

    val knownNewMoon = Instant.parse("2000-01-06T18:14:00Z")

    val selectedInstant = date
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()

    val days = (
        selectedInstant.toEpochMilli() -
        knownNewMoon.toEpochMilli()
    ) / LUNAR_DAY_MS

    val fraction = ((days % SYNODIC_MONTH) +
        SYNODIC_MONTH) % SYNODIC_MONTH / SYNODIC_MONTH

    val angle = 2.0 * Math.PI * fraction

    val illumination = (1.0 - cos(angle)) / 2.0

    val name = when {
        fraction < 0.03 || fraction >= 0.97 ->
            "New Moon"

        fraction < 0.22 ->
            "Waxing Crescent"

        fraction < 0.28 ->
            "First Quarter"

        fraction < 0.47 ->
            "Waxing Gibbous"

        fraction < 0.53 ->
            "Full Moon"

        fraction < 0.72 ->
            "Waning Gibbous"

        fraction < 0.78 ->
            "Last Quarter"

        else ->
            "Waning Crescent"
    }

    return MoonPhase(
        fraction = fraction,
        illumination = illumination,
        name = name
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MoonriseApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoonriseApp() {

    var selectedDate by remember {
        mutableStateOf(LocalDate.now())
    }

    var showDatePicker by remember {
        mutableStateOf(false)
    }

    val phase = remember(selectedDate) {
        calculateMoonPhase(selectedDate)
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

                Spacer(Modifier.height(12.dp))

                Text(
                    "TAP TO CHANGE DATE",
                    color = Muted,
                    fontSize = 9.sp,
                    letterSpacing = 1.5.sp
                )

                Spacer(Modifier.height(20.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MoonDrawing(
                        phase = phase.fraction,
                        illumination = phase.illumination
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
                        "MOONRISE",
                        Modifier.weight(1f)
                    )

                    TimingCard(
                        "MOONSET",
                        Modifier.weight(1f)
                    )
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
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "◎",
                            color = MoonColor,
                            fontSize = 25.sp
                        )

                        Spacer(Modifier.width(14.dp))

                        Column {
                            Text(
                                "Location not selected",
                                color = MoonColor,
                                fontSize = 15.sp
                            )

                            Spacer(Modifier.height(4.dp))

                            Text(
                                "GPS or choose a city",
                                color = Muted,
                                fontSize = 12.sp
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

                Spacer(Modifier.height(30.dp))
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
                        showDatePicker = false
                    }
                ) {
                    Text("CANCEL", color = Muted)
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        "Choose a date",
                        modifier = Modifier.padding(24.dp)
                    )
                }
            )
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

        // Soft lunar glow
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

        // Illuminated lunar surface
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFBEF),
                    Color(0xFFE4DDCC),
                    Color(0xFFAAA493),
                    Color(0xFF55534E)
                ),
                center = Offset(
                    center.x - radius * 0.35f,
                    center.y - radius * 0.35f
                ),
                radius = radius * 1.5f
            ),
            radius = radius,
            center = center
        )

        // Shadow changes with the lunar phase
        val shadowOffset = if (phase <= 0.5) {
            -2f * radius * illumination.toFloat()
        } else {
            2f * radius * (1f - illumination.toFloat())
        }

        drawCircle(
            color = Black,
            radius = radius,
            center = Offset(
                center.x + shadowOffset,
                center.y
            )
        )

        // Subtle lunar craters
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
                "--:--",
                color = MoonColor,
                fontSize = 27.sp
            )

            Spacer(Modifier.height(5.dp))

            Text(
                "Awaiting calculation",
                color = Muted,
                fontSize = 10.sp
            )
        }
    }
}
