package com.moonrise.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceAppWidget
import androidx.glance.GlanceAppWidgetReceiver
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.text.FontWeight
import androidx.glance.unit.ColorProvider
import androidx.glance.unit.dp
import androidx.glance.unit.sp
import androidx.glance.color.Color
import android.content.Intent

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
fun WidgetContent(context: Context) {

    val prefs = context.getSharedPreferences(
        "moonrise_data",
        Context.MODE_PRIVATE
    )

    val phase = prefs.getString(
        "moon_phase",
        "MOONRISE"
    ) ?: "MOONRISE"

    val illumination = prefs.getString(
        "illumination",
        "--"
    ) ?: "--"

    val rise = prefs.getString(
        "moonrise",
        "--:--"
    ) ?: "--:--"

    val set = prefs.getString(
        "moonset",
        "--:--"
    ) ?: "--:--"

    val location = prefs.getString(
        "location",
        "Select location"
    ) ?: "Select location"

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = "MOONRISE",
            style = TextStyle(
                color = ColorProvider(Color(0xFFF4EBD4)),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(GlanceModifier.height(4.dp))

        Text(
            text = location,
            style = TextStyle(
                color = ColorProvider(Color(0xFF858585)),
                fontSize = 11.sp
            )
        )

        Spacer(GlanceModifier.height(14.dp))

        Text(
            text = "🌔",
            style = TextStyle(fontSize = 42.sp)
        )

        Text(
            text = phase,
            style = TextStyle(
                color = ColorProvider(Color(0xFFF4EBD4)),
                fontSize = 17.sp
            )
        )

        Text(
            text = "$illumination% illuminated",
            style = TextStyle(
                color = ColorProvider(Color(0xFF858585)),
                fontSize = 11.sp
            )
        )

        Spacer(GlanceModifier.height(16.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.SpaceBetween
        ) {
            Column {
                Text(
                    "MOONRISE",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF858585)),
                        fontSize = 9.sp
                    )
                )
                Text(
                    rise,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF4EBD4)),
                        fontSize = 19.sp
                    )
                )
            }

            Column {
                Text(
                    "MOONSET",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF858585)),
                        fontSize = 9.sp
                    )
                )
                Text(
                    set,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF4EBD4)),
                        fontSize = 19.sp
                    )
                )
            }
        }
    }
}
