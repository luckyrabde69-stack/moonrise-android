package com.moonrise.app

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceComposable
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.text.FontWeight
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

private val Gold = Color(0xFFF4EBD4)
private val Muted = Color(0xFF858585)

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
    override val glanceAppWidget: GlanceAppWidget = MoonriseWidget()
}

private fun moonEmoji(phase: String): String {
    return when (phase) {
        "New Moon" -> "🌑"
        "Waxing Crescent" -> "🌒"
        "First Quarter" -> "🌓"
        "Waxing Gibbous" -> "🌔"
        "Full Moon" -> "🌕"
        "Waning Gibbous" -> "🌖"
        "Last Quarter" -> "🌗"
        "Waning Crescent" -> "🌘"
        else -> "🌙"
    }
}

private suspend fun updateMoonData(
    context: Context,
    glanceId: GlanceId,
    dateChange: Int
) {
    val prefs = context.getSharedPreferences(
        "moonrise_data",
        Context.MODE_PRIVATE
    )

    val currentDate = try {
        LocalDate.parse(
            prefs.getString(
                "selected_date",
                LocalDate.now().toString()
            )
        )
    } catch (e: Exception) {
        LocalDate.now()
    }

    val newDate = currentDate.plusDays(dateChange.toLong())
    val phase = calculateMoonPhase(newDate)

    val lat = prefs.getString("latitude", null)?.toDoubleOrNull()
    val lon = prefs.getString("longitude", null)?.toDoubleOrNull()

    // Update the date and phase immediately.
    val editor = prefs.edit()
        .putString("selected_date", newDate.toString())
        .putString("moon_phase", phase.name)
        .putString(
            "illumination",
            (phase.illumination * 100).toInt().toString()
        )

    if (dateChange != 0) {
        editor.putString("moonrise", "--:--")
        editor.putString("moonset", "--:--")
    }

    editor.apply()

    // Show the updated widget immediately.
    MoonriseWidget().update(context, glanceId)

    // Fetch moon timings separately in the background.
    if (lat != null && lon != null) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val times = fetchMoonTimes(newDate, lat, lon)

                prefs.edit()
                    .putString("moonrise", times.moonrise)
                    .putString("moonset", times.moonset)
                    .apply()

                MoonriseWidget().update(context, glanceId)

            } catch (e: Exception) {
                // Keep the widget responsive if the network fails.
            }
        }
    }
}

class PreviousDateAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateMoonData(context, glanceId, -1)
    }
}

class NextDateAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateMoonData(context, glanceId, 1)
    }
}

class RefreshMoonAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateMoonData(context, glanceId, 0)
    }
}

@Composable
@GlanceComposable
fun WidgetContent(context: Context) {

    val prefs = context.getSharedPreferences(
        "moonrise_data",
        Context.MODE_PRIVATE
    )

    val phase = prefs.getString("moon_phase", "New Moon") ?: "New Moon"
    val illumination = prefs.getString("illumination", "--") ?: "--"
    val rise = prefs.getString("moonrise", "--:--") ?: "--:--"
    val set = prefs.getString("moonset", "--:--") ?: "--:--"

    val location = prefs.getString(
        "location",
        "Select location"
    ) ?: "Select location"

    val date = prefs.getString(
        "selected_date",
        LocalDate.now().toString()
    ) ?: LocalDate.now().toString()

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        // HEADER
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MOONRISE",
                style = TextStyle(
                    color = ColorProvider(Gold),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            )

            Spacer(
                GlanceModifier.defaultWeight()
            )

            Text(
                text = "↻",
                modifier = GlanceModifier.clickable(
                    actionRunCallback<RefreshMoonAction>()
                ),
                style = TextStyle(
                    color = ColorProvider(Gold),
                    fontSize = 25.sp
                )
            )
        }

        Spacer(GlanceModifier.height(4.dp))

        // LOCATION SHORTCUT
        Text(
            text = "⌖  $location",
            modifier = GlanceModifier.clickable(
                actionStartActivity(
                    Intent(context, MainActivity::class.java)
                )
            ),
            style = TextStyle(
                color = ColorProvider(Muted),
                fontSize = 11.sp
            )
        )

        Spacer(GlanceModifier.height(10.dp))

        // MOON PHASE
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = moonEmoji(phase),
                style = TextStyle(fontSize = 42.sp)
            )

            Column(
                modifier = GlanceModifier.padding(start = 12.dp)
            ) {
                Text(
                    text = phase,
                    style = TextStyle(
                        color = ColorProvider(Gold),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    )
                )

                Text(
                    text = "$illumination% illuminated",
                    style = TextStyle(
                        color = ColorProvider(Muted),
                        fontSize = 11.sp
                    )
                )
            }
        }

        Spacer(GlanceModifier.height(12.dp))

        // MOONRISE AND MOONSET
        Row(
            modifier = GlanceModifier.fillMaxWidth()
        ) {
            Column(
                modifier = GlanceModifier.defaultWeight()
            ) {
                Text(
                    text = "MOONRISE",
                    style = TextStyle(
                        color = ColorProvider(Muted),
                        fontSize = 9.sp
                    )
                )

                Text(
                    text = rise,
                    style = TextStyle(
                        color = ColorProvider(Gold),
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
                        color = ColorProvider(Muted),
                        fontSize = 9.sp
                    )
                )

                Text(
                    text = set,
                    style = TextStyle(
                        color = ColorProvider(Gold),
                        fontSize = 19.sp
                    )
                )
            }
        }

        Spacer(GlanceModifier.height(12.dp))

        // DATE NAVIGATION
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "‹",
                modifier = GlanceModifier.clickable(
                    actionRunCallback<PreviousDateAction>()
                ),
                style = TextStyle(
                    color = ColorProvider(Gold),
                    fontSize = 27.sp
                )
            )

            Spacer(
                GlanceModifier.defaultWeight()
            )

            Text(
                text = date,
                style = TextStyle(
                    color = ColorProvider(Muted),
                    fontSize = 11.sp
                )
            )

            Spacer(
                GlanceModifier.defaultWeight()
            )

            Text(
                text = "›",
                modifier = GlanceModifier.clickable(
                    actionRunCallback<NextDateAction>()
                ),
                style = TextStyle(
                    color = ColorProvider(Gold),
                    fontSize = 27.sp
                )
            )
        }
    }
}
