package com.moonrise.app

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.background
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.size
import androidx.glance.layout.width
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters

private val Muted = Color(0xFFC4C4C4)
private val CardColor = Color(0x1A000000) // slightly darker patch behind the times

// Changing this value tells Glance to redraw the widget.
private val RefreshTick = longPreferencesKey("refresh_tick")
private const val DAILY_WORK = "moonrise_daily_refresh"

private suspend fun redraw(context: Context, id: GlanceId) {
    Lang.load(context)
    updateAppWidgetState(context, id) { it[RefreshTick] = System.nanoTime() }
    MoonriseWidget().update(context, id)
}

suspend fun redrawAllWidgets(context: Context) {
    GlanceAppWidgetManager(context)
        .getGlanceIds(MoonriseWidget::class.java)
        .forEach { redraw(context, it) }
}

class MoonriseWidget : GlanceAppWidget() {

    // Redraw with the real size whenever the widget is resized.
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId
    ) {
        Lang.load(context)
        provideContent {
            // A new tick rebuilds the content, so it reads the saved data again.
            key(currentState(RefreshTick)) {
                WidgetContent(context)
            }
        }
    }
}

open class MoonriseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MoonriseWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DailyRefreshWorker>(1, TimeUnit.HOURS).build()
        )
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)

        // Keep refreshing while any size of the widget is still on the home screen.
        val manager = AppWidgetManager.getInstance(context)
        val anyLeft = listOf(
            MoonriseWidgetReceiver::class.java,
            MoonriseSmallReceiver::class.java,
            MoonriseSquareReceiver::class.java,
            MoonriseTallReceiver::class.java,
            MoonriseWideReceiver::class.java
        ).any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }

        if (!anyLeft) WorkManager.getInstance(context).cancelUniqueWork(DAILY_WORK)
    }
}

// One entry in the widget list for each starting size.
class MoonriseSmallReceiver : MoonriseWidgetReceiver()
class MoonriseSquareReceiver : MoonriseWidgetReceiver()
class MoonriseTallReceiver : MoonriseWidgetReceiver()
class MoonriseWideReceiver : MoonriseWidgetReceiver()

private fun savedDate(context: Context): LocalDate {
    val prefs = context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
    return try {
        LocalDate.parse(prefs.getString("selected_date", null))
    } catch (e: Exception) {
        LocalDate.now()
    }
}

// Saves and draws the given date. Returns false if the times could not be fetched.
private suspend fun showDate(context: Context, date: LocalDate): Boolean {
    val prefs = context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
    val phase = calculateMoonPhase(date)

    val editor = prefs.edit()
        .putString("selected_date", date.toString())
        .putString("moon_phase", phase.name)
        .putString("illumination", (phase.illumination * 100).roundToInt().toString())

    if (date != savedDate(context)) {
        editor.putString("moonrise", "--:--")
        editor.putString("moonset", "--:--")
    }

    editor.apply()
    redrawAllWidgets(context)

    fun markUpdated() {
        prefs.edit().putLong("updated_at", System.currentTimeMillis()).apply()
    }

    val lat = prefs.getString("latitude", null)?.toDoubleOrNull() ?: return true
    val lon = prefs.getString("longitude", null)?.toDoubleOrNull() ?: return true

    // Fetch inside this call so Android keeps the process alive until it finishes.
    // Short timeouts, because widget taps only get a few seconds.
    val times = try {
        withContext(Dispatchers.IO) { fetchMoonTimes(date, lat, lon, 4000) }
    } catch (e: Exception) {
        return false
    }

    // Ignore the result if another tap has moved to a different date.
    if (savedDate(context) == date) {
        prefs.edit()
            .putString("moonrise", times.moonrise)
            .putString("moonset", times.moonset)
            .apply()
        markUpdated()
        redrawAllWidgets(context)
    }
    return true
}

private suspend fun updateMoonData(context: Context, dateChange: Int) {
    showDate(context, savedDate(context).plusDays(dateChange.toLong()))
}

class DailyRefreshWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
        val today = LocalDate.now()

        // Jump back to today only once per day, so browsing other dates still works.
        if (prefs.getString("auto_refreshed_on", null) == today.toString()) {
            // The rest of the day, keep today's illumination current. No internet needed.
            if (savedDate(context) == today) {
                val phase = calculateMoonPhase(today)
                prefs.edit()
                    .putString("moon_phase", phase.name)
                    .putString("illumination", (phase.illumination * 100).roundToInt().toString())
                    .apply()
                redrawAllWidgets(context)
            }
            return Result.success()
        }

        if (!showDate(context, today)) return Result.retry()

        prefs.edit().putString("auto_refreshed_on", today.toString()).apply()
        return Result.success()
    }
}

class TodayAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        showDate(context, LocalDate.now())
    }
}

class PreviousDateAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateMoonData(context, -1)
    }
}

class NextDateAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateMoonData(context, 1)
    }
}

class RefreshMoonAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateMoonData(context, 0)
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
    val use24 = uses24Hour(context)
    // The text colour chosen in Settings.
    val gold = AppTheme.textChoices
        .getOrElse(prefs.getInt("theme_text", 0)) { AppTheme.textChoices[0] }.second
    val rise = showTime(prefs.getString("moonrise", "--:--") ?: "--:--", use24)
    val set = showTime(prefs.getString("moonset", "--:--") ?: "--:--", use24)

    val location = prefs.getString(
        "location",
        "Select location"
    ) ?: "Select location"

    val date = prefs.getString(
        "selected_date",
        LocalDate.now().toString()
    ) ?: LocalDate.now().toString()

    val shownDate = try {
        LocalDate.parse(date)
    } catch (e: Exception) {
        LocalDate.now()
    }
    val fullMoon = nextFullMoon(shownDate)
    val daysLeft = ChronoUnit.DAYS.between(shownDate, fullMoon)
    val fullMoonText = when (daysLeft) {
        0L -> tr("Full Moon on this day", "आज पूर्णिमा")
        1L -> tr("Next Full Moon in 1 day", "पूर्णिमा 1 दिन में")
        else -> tr("Next Full Moon in $daysLeft days", "पूर्णिमा $daysLeft दिन में")
    }
    val updated = updatedText(prefs.getLong("updated_at", 0L), use24)

    // Show only what fits in the current size.
    val space = LocalSize.current
    val narrow = space.width < 230.dp
    val showLocation = space.height >= 145.dp
    val showHeader = space.height >= 180.dp
    val showDates = space.height >= 215.dp
    val showUpdated = space.height >= 235.dp
    val openApp = actionStartActivity(Intent(context, MainActivity::class.java))

    val darkness = prefs.getInt("widget_darkness", 15).coerceIn(0, 100)
    val night = Color(0f, 0f, 0f, darkness / 100f)

    if (space.height < 125.dp) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(night)
                .cornerRadius(24.dp)
                .padding(10.dp)
                .clickable(openApp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(moonBitmap(calculateMoonPhase(shownDate).fraction)),
                contentDescription = phase,
                modifier = GlanceModifier.size(40.dp)
            )
            Column(modifier = GlanceModifier.padding(start = 8.dp)) {
                Text(
                    text = phaseName(phase),
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(gold), fontSize = if (narrow) 11.sp else 14.sp)
                )
                if (narrow) {
                    Text(
                        text = "↑ $rise",
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(Muted), fontSize = 12.sp)
                    )
                    Text(
                        text = "↓ $set",
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(Muted), fontSize = 12.sp)
                    )
                } else {
                    Text(
                        text = "↑ $rise   ↓ $set",
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(Muted), fontSize = 12.sp)
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(night)
            .cornerRadius(24.dp)
            .padding(if (narrow) 10.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        if (showHeader) {
            // HEADER
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!narrow) {
                    Text(
                        text = "MOONRISE",
                        style = TextStyle(
                            color = ColorProvider(gold),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(
                    GlanceModifier.defaultWeight()
                )

                Text(
                    text = tr("Today", "आज"),
                    modifier = GlanceModifier
                        .padding(end = 14.dp)
                        .clickable(actionRunCallback<TodayAction>()),
                    style = TextStyle(
                        color = ColorProvider(gold),
                        fontSize = 13.sp
                    )
                )

                Text(
                    text = "↻",
                    modifier = GlanceModifier.clickable(
                        actionRunCallback<RefreshMoonAction>()
                    ),
                    style = TextStyle(
                        color = ColorProvider(gold),
                        fontSize = 25.sp
                    )
                )
            }

            Spacer(GlanceModifier.height(4.dp))
        }

        if (showLocation) {
            // LOCATION SHORTCUT
            Text(
                text = "⌖  ${placeName(location)}",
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

            Spacer(GlanceModifier.height(6.dp))
        }

        // MOON PHASE
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(moonBitmap(calculateMoonPhase(shownDate).fraction)),
                contentDescription = phase,
                modifier = GlanceModifier.size(if (narrow) 44.dp else 56.dp).clickable(openApp)
            )

            Column(
                modifier = GlanceModifier.padding(start = if (narrow) 6.dp else 12.dp)
            ) {
                Text(
                    text = phaseName(phase),
                    style = TextStyle(
                        color = ColorProvider(gold),
                        fontSize = if (narrow) 13.sp else 17.sp,
                        fontWeight = FontWeight.Medium
                    )
                )

                Text(
                    text = "$illumination% " + tr("illuminated", "प्रकाशित"),
                    style = TextStyle(
                        color = ColorProvider(Muted),
                        fontSize = 11.sp
                    )
                )

                Text(
                    text = if (narrow) tr("Full: ", "पूर्णिमा: ") + shortDate(fullMoon) else fullMoonText,
                    style = TextStyle(
                        color = ColorProvider(gold),
                        fontSize = 11.sp
                    )
                )
            }
        }

        Spacer(GlanceModifier.height(6.dp))

        // MOONRISE AND MOONSET
        Row(
            modifier = GlanceModifier.fillMaxWidth()
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(CardColor)
                    .cornerRadius(12.dp)
                    .padding(horizontal = if (narrow) 6.dp else 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = tr("MOONRISE", "चंद्रोदय"),
                    style = TextStyle(
                        color = ColorProvider(Muted),
                        fontSize = 9.sp
                    )
                )

                Text(
                    text = rise,
                    style = TextStyle(
                        color = ColorProvider(gold),
                        fontSize = if (narrow) 13.sp else 19.sp
                    )
                )
            }

            Spacer(GlanceModifier.width(8.dp))

            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(CardColor)
                    .cornerRadius(12.dp)
                    .padding(horizontal = if (narrow) 6.dp else 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = tr("MOONSET", "चंद्रास्त"),
                    style = TextStyle(
                        color = ColorProvider(Muted),
                        fontSize = 9.sp
                    )
                )

                Text(
                    text = set,
                    style = TextStyle(
                        color = ColorProvider(gold),
                        fontSize = if (narrow) 13.sp else 19.sp
                    )
                )
            }
        }

        Spacer(GlanceModifier.height(6.dp))

        if (showDates) {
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
                        color = ColorProvider(gold),
                        fontSize = 27.sp
                    )
                )

                Spacer(
                    GlanceModifier.defaultWeight()
                )

                Text(
                    text = shortDate(shownDate),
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
                        color = ColorProvider(gold),
                        fontSize = 27.sp
                    )
                )
            }
        }

        if (showUpdated) {
            Text(
                text = updated,
                style = TextStyle(
                    color = ColorProvider(Muted),
                    fontSize = 9.sp
                )
            )
        }
    }
}
