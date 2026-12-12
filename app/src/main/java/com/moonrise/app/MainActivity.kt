
package com.moonrise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Night = Color(0xFF080F20)
private val Panel = Color(0xFF17233A)
private val MoonColor = Color(0xFFF4EBD4)
private val Muted = Color(0xFF9CAAC2)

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
            background = Night,
            surface = Panel
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Night
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF172541),
                                Night,
                                Color(0xFF080C18)
                            )
                        )
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp)
            ) {
                Text(
                    "MOONRISE",
                    color = MoonColor,
                    fontSize = 23.sp,
                    letterSpacing = 5.sp
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    "YOUR WINDOW TO THE MOON",
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(38.dp))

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

                Spacer(Modifier.height(20.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier.size(230.dp)
                    ) {
                        val radius = size.minDimension * 0.42f

                        drawCircle(
                            color = Color(0xFF7389B5).copy(alpha = 0.08f),
                            radius = radius * 1.55f
                        )

                        drawCircle(
                            color = MoonColor,
                            radius = radius
                        )

                        drawCircle(
                            color = Color(0xFF172541),
                            radius = radius,
                            center = Offset(
                                size.width / 2 + radius * 0.55f,
                                size.height / 2
                            )
                        )
                    }
                }

                Text(
                    "MOON PHASE",
                    color = Muted,
                    fontSize = 11.sp,
                    letterSpacing = 3.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    "Lunar Preview",
                    color = MoonColor,
                    fontSize = 30.sp
                )

                Text(
                    "Astronomical phase calculations coming next",
                    color = Muted,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(30.dp))

                Text(
                    "LUNAR TIMINGS",
                    color = Muted,
                    fontSize = 11.sp,
                    letterSpacing = 3.sp
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TimingCard(
                        title = "MOONRISE",
                        modifier = Modifier.weight(1f)
                    )

                    TimingCard(
                        title = "MOONSET",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    "LOCATION",
                    color = Muted,
                    fontSize = 11.sp,
                    letterSpacing = 3.sp
                )

                Spacer(Modifier.height(12.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Panel,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("◎", color = MoonColor, fontSize = 22.sp)

                        Spacer(Modifier.width(12.dp))

                        Column {
                            Text(
                                "Location not selected",
                                color = MoonColor,
                                fontSize = 15.sp
                            )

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

                Spacer(Modifier.height(20.dp))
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
        color = Panel,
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

            Spacer(Modifier.height(12.dp))

            Text(
                "--:--",
                color = MoonColor,
                fontSize = 27.sp
            )

            Text(
                "Awaiting calculation",
                color = Muted,
                fontSize = 10.sp
            )
        }
    }
}
