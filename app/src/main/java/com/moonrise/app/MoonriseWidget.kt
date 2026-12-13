package com.moonrise.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceComposable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.defaultWeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.text.FontWeight
import androidx.glance.unit.dp
import androidx.glance.unit.sp

private val Gold = Color(0xFFF4EBD4)
private val Muted = Color(0xFF858585)
private val Background = Color(0xFF000000)

class MoonriseWidget : GlanceAppWidget() {

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId
    ) {
        provideContent {
            WidgetContent(context)
        }
    }
}

class MoonriseWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget =
        MoonriseWidget()
}

@Composable
@GlanceComposable
fun WidgetContent(context: Context) {

    val prefs = context.getSharedPreferences(
        "moonrise_data",
        Context.MODE_PRIVATE
    )

    val phase = prefs.getString("moon_phase", "MOONRISE") ?: "MOONRISE"
    val illumination = prefs.getString("illumination", "--") ?: "--"
    val rise = prefs.getString("moonrise", "--:--") ?: "--:--"
    val set = prefs.getString("moonset", "--:--") ?: "--:--"
    val location = prefs.getString(
        "location",
        "Select location"
    ) ?: "Select location"

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Background)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = "MOONRISE",
            style = TextStyle(
                color = ColorProvider(Gold, Gold),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(GlanceModifier.height(4.dp))

        Text(
            text = location,
            style = TextStyle(
                color = ColorProvider(Muted, Muted),
                fontSize = 11.sp
            )
        )

        Spacer(GlanceModifier.height(12.dp))

        Text(
            text = "🌔",
            style = TextStyle(fontSize = 40.sp)
        )

        Text(
            text = phase,
            style = TextStyle(
                color = ColorProvider(Gold, Gold),
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
            )
        )

        Text(
            text = "$illumination% illuminated",
            style = TextStyle(
                color = ColorProvider(Muted, Muted),
                fontSize = 11.sp
            )
        )

        Spacer(GlanceModifier.height(16.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally
        ) {

            Column(
                modifier = GlanceModifier.defaultWeight()
            ) {
                Text(
                    text = "MOONRISE",
                    style = TextStyle(
                        color = ColorProvider(Muted, Muted),
                        fontSize = 9.sp
                    )
                )

                Text(
                    text = rise,
                    style = TextStyle(
                        color = ColorProvider(Gold, Gold),
                        fontSize = 19.sp
                    )
                )
            }

            Column(
                modifier = GlanceModifier.defaultWeight()
            ) {
                Text(
                    text = "MOONSET",
                    style = TextStyle(
                        color = ColorProvider(Muted, Muted),
                        fontSize = 9.sp
                    )
                )

                Text(
                    text = set,
                    style = TextStyle(
                        color = ColorProvider(Gold, Gold),
                        fontSize = 19.sp
                    )
                )
            }
        }
    }
}
