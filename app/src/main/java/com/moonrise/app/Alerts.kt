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
    val text: String
)

private fun prefs(context: Context) =
    context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)

// At most one alert a day: the full moon, or else an evening moonrise.
private fun alertFor(context: Context, date: LocalDate): MoonAlert? {
    val saved = prefs(context)
    val lat = saved.getString("latitude", null)?.toDoubleOrNull() ?: return null
    val lon = saved.getString("longitude", null)?.toDoubleOrNull() ?: return null
    val use24 = uses24Hour(context)
    val rise = try {
        LocalTime.parse(localMoonTimes(date, lat, lon).moonrise)
    } catch (e: Exception) {
        null
    }

    val peak = fullMoonTime(date)
    if (peak != null) {
        if (!saved.getBoolean("alert_full", false)) return null
        val peakText = showTime(
            "%02d:%02d".format(java.util.Locale.US, peak.hour, peak.minute), use24
        )
        val riseText = rise?.let { " Moonrise at ${showTime(it.toString(), use24)}." } ?: ""
        return MoonAlert(
            date.atTime(10, 0),
            date.atTime(QUIET_FROM),
            "Full moon today",
            "Full moon at $peakText.$riseText"
        )
    }

    if (!saved.getBoolean("alert_evening", false) || rise == null) return null
    if (rise < LocalTime.of(17, 0) || rise >= QUIET_FROM) return null

    return MoonAlert(
        date.atTime(rise).minusMinutes(30),
        date.atTime(rise),
        "Moonrise this evening",
        "The moon rises at ${showTime(rise.toString(), use24)}."
    )
}

// Starts or stops the alert checks to match the switches in Settings.
fun updateAlerts(context: Context) {
    val manager = WorkManager.getInstance(context)
    val saved = prefs(context)

    if (!saved.getBoolean("alert_full", false) && !saved.getBoolean("alert_evening", false)) {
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
        val lat = prefs(context).getString("latitude", null)?.toDoubleOrNull()
        val lon = prefs(context).getString("longitude", null)?.toDoubleOrNull()
        if (lat != null && lon != null) {
            val rise = withContext(Dispatchers.IO) {
                fetchMoonTimes(today, lat, lon, 5000).moonrise
            }
            if (rise != "--:--") {
                val shown = showTime(rise, uses24Hour(context))
                text = if (alert.title == "Full moon today") {
                    text.replace(Regex("Moonrise at .*"), "Moonrise at $shown.")
                } else {
                    "The moon rises at $shown."
                }
            }
        }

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
