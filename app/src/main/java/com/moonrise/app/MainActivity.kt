package com.moonrise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Black = Color(0xFF000000)
private val CardColor = Color(0xFF111111)
private val MoonColor = Color(0xFFF4EBD4)
private val Muted = Color(0xFF858585)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MoonriseApp()
        }
    }
}

@Composable
fun MoonriseApp() {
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

                Text(
                    LocalDate.now().format(
                        DateTimeFormatter.ofPattern(
                            "EEEE, dd MMMM yyyy",
                            Locale.ENGLISH
                        )
                    ),
                    color = Muted,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier.size(235.dp)
                    ) {
                        val r = size.minDimension * 0.42f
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
                                radius = r * 1.7f
                            ),
                            radius = r * 1.7f,
                            center = center
                        )

                        // Moon surface
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFFBEF),
                                    Color(0xFFE4DDCC),
                                    Color(0xFFAAA493),
                                    Color(0xFF55534E)
                                ),
                                center = Offset(
                                    center.x - r * 0.35f,
                                    center.y - r * 0.35f
                                ),
                                radius = r * 1.5f
                            ),
                            radius = r,
                            center = center
                        )

                        // Lunar craters
                        val craters = listOf(
                            Triple(-0.35f, -0.35f, 0.12f),
                            Triple(0.20f, -0.48f, 0.09f),
                            Triple(0.45f, -0.15f, 0.14f),
                            Triple(-0.48f, 0.12f, 0.10f),
                            Triple(-0.12f, 0.28f, 0.17f),
                            Triple(0.32f, 0.38f, 0.11f),
                            Triple(0.05f, -0.05f, 0.08f),
                            Triple(-0.30f, 0.48f, 0.07f)
                        )

                        craters.forEach { crater ->
                            val x = center.x + r * crater.first
                            val y = center.y + r * crater.second
                            val craterRadius = r * crater.third

                            drawCircle(
                                color = Color(0xFF68665F)
                                    .copy(alpha = 0.13f),
                                radius = craterRadius,
                                center = Offset(x, y)
                            )

                            drawCircle(
                                color = Color.White
                                    .copy(alpha = 0.16f),
                                radius = craterRadius,
                                center = Offset(
                                    x - craterRadius * 0.12f,
                                    y - craterRadius * 0.12f
                                ),
                                style = Stroke(
                                    width = 1.2.dp.toPx()
                                )
                            )
                        }

                        // Moon edge
                        drawCircle(
                            color = Color.White.copy(alpha = 0.12f),
                            radius = r,
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }

                Text(
                    "MOON PHASE",
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 3.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    "Lunar Preview",
                    color = MoonColor,
                    fontSize = 30.sp
                )

                Text(
                    "Your celestial companion",
                    color = Muted,
                    fontSize = 13.sp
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
