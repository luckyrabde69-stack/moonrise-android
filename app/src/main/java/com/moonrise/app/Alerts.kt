package com.moonrise.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

private const val CHANNEL = "moon_alerts"

// No alert is ever sent outside these hours.
private val QUIET_UNTIL: LocalTime = LocalTime.of(9, 0)
private val QUIET_FROM: LocalTime = LocalTime.of(22, 0)

private data class MoonAlert(
    val sendAt: LocalDateTime,
    val latest: LocalDateTime,
    val title: String,
    val text: String,
    // Text to add after the moonrise time is filled in, or null if the time is not used.
    val riseLead: String?
)

private fun prefs(context: Context) =
    context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)

private fun clock(time: LocalTime, use24: Boolean) =
    showTime("%02d:%02d".format(java.util.Locale.US, time.hour, time.minute), use24)

// At most one alert a day: an eclipse, else the full moon, else an evening moonrise.
private fun alertFor(context: Context, date: LocalDate): MoonAlert? {
    val saved = prefs(context)
    Lang.load(context)
    val lat = saved.getString("latitude", null)?.toDoubleOrNull() ?: return null
    val lon = saved.getString("longitude", null)?.toDoubleOrNull() ?: return null
    val use24 = uses24Hour(context)
    val sky = saved.getBoolean("alert_sky", false)

    if (sky) {
        val eclipse = nextEclipse(date, lat, lon)
        if (eclipse != null && eclipseNight(eclipse) == date) {
            val peak = eclipse.peak.atZone(ZoneId.systemDefault()).toLocalDateTime()
            // In the evening, or earlier if the eclipse comes before that.
            val evening = date.atTime(20, 0)
            val before = peak.minusHours(2)
            return MoonAlert(
                if (before < evening) before else evening,
                date.atTime(QUIET_FROM),
                eclipseName(eclipse),
                tr("Deepest at ", "मध्य समय ") + clock(peak.toLocalTime(), use24) + ".",
                null
            )
        }
    }

    val peak = fullMoonTime(date)
    if (peak != null) {
        val supermoon = sky && isSupermoon(date)
        if (!supermoon && !saved.getBoolean("alert_full", false)) return null
        return MoonAlert(
            date.atTime(10, 0),
            date.atTime(QUIET_FROM),
            if (supermoon) tr("Supermoon today", "आज सुपरमून है")
            else tr("Full moon today", "आज पूर्णिमा है"),
            tr("Full moon at ", "पूर्णिमा का समय ") + clock(peak.toLocalTime(), use24) + ".",
            tr(" Moonrise at ", " चंद्रोदय ")
        )
    }

    if (!saved.getBoolean("alert_evening", false)) return null
    val rise = try {
        LocalTime.parse(localMoonTimes(date, lat, lon).moonrise)
    } catch (e: Exception) {
        return null
    }
    if (rise < LocalTime.of(17, 0) || rise >= QUIET_FROM) return null

    return MoonAlert(
        date.atTime(rise).minusMinutes(30),
        date.atTime(rise),
        tr("Moonrise this evening", "आज शाम का चंद्रोदय"),
        "",
        tr("The moon rises at ", "चाँद निकलेगा: ")
    )
}

// Starts or stops the alert checks to match the switches in Settings.
fun updateAlerts(context: Context) {
    val manager = WorkManager.getInstance(context)
    val saved = prefs(context)

    if (listOf("alert_full", "alert_evening", "alert_sky").none { saved.getBoolean(it, false) }) {
        manager.cancelUniqueWork("moon_alert_plan")
        manager.cancelUniqueWork("moon_alert_send")
        return
    }

    manager.enqueueUniquePeriodicWork(
        "moon_alert_plan",
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<AlertPlanWorker>(3, TimeUnit.HOURS).build()
    )
    planAlert(context)
}

private fun planAlert(context: Context) {
    val now = LocalDateTime.now()
    val today = now.toLocalDate()
    if (prefs(context).getString("alert_sent_on", null) == today.toString()) return

    val alert = alertFor(context, today) ?: return
    if (now >= alert.latest) return

    val zone = ZoneId.systemDefault()
    val wait = Duration.between(now.atZone(zone), alert.sendAt.atZone(zone)).toMillis()

    WorkManager.getInstance(context).enqueueUniqueWork(
        "moon_alert_send",
        ExistingWorkPolicy.REPLACE,
        OneTimeWorkRequestBuilder<AlertSendWorker>()
            .setInitialDelay(wait.coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
    )
}

class AlertPlanWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        planAlert(applicationContext)
        return Result.success()
    }
}

class AlertSendWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val now = LocalDateTime.now()
        val today = now.toLocalDate()

        // Check again: the phone may have delayed this, or settings may have changed.
        val alert = alertFor(context, today) ?: return Result.success()
        if (now < alert.sendAt.minusMinutes(5) || now >= alert.latest) return Result.success()
        if (now.toLocalTime() < QUIET_UNTIL || now.toLocalTime() >= QUIET_FROM) return Result.success()
        if (prefs(context).getString("alert_sent_on", null) == today.toString()) return Result.success()

        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return Result.success()

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Moon alerts", NotificationManager.IMPORTANCE_DEFAULT)
        )

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        // Use the same moonrise time as the app; this falls back to the estimate offline.
        var text = alert.text
        val lead = alert.riseLead
        val lat = prefs(context).getString("latitude", null)?.toDoubleOrNull()
        val lon = prefs(context).getString("longitude", null)?.toDoubleOrNull()
        if (lead != null && lat != null && lon != null) {
            val rise = withContext(Dispatchers.IO) {
                fetchMoonTimes(today, lat, lon, 5000).moonrise
            }
            if (rise != "--:--") {
                text = (text + lead + showTime(rise, uses24Hour(context)) + ".").trim()
            }
        }
        if (text.isEmpty()) return Result.success()

        manager.notify(
            1,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(alert.title)
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )

        prefs(context).edit().putString("alert_sent_on", today.toString()).apply()
        return Result.success()
    }
}
