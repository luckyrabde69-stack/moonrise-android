package com.moonrise.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.work.*
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private const val ICON_WORK = "moon_icon"

fun iconFollowsMoon(context: Context): Boolean =
    context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
        .getBoolean("icon_follows", false)

// Turns on the launcher icon for today's phase (or the normal one) and turns off the rest.
fun updateMoonIcon(context: Context) {
    val wanted = if (iconFollowsMoon(context)) {
        "MoonIcon${(moonCycleFraction(LocalDate.now()) * 8).roundToInt() % 8}"
    } else {
        "MoonIconDefault"
    }

    val manager = context.packageManager
    val names = listOf("MoonIconDefault") + (0..7).map { "MoonIcon$it" }

    // The new icon goes on first, so there is never a moment with none.
    (listOf(wanted) + names.filter { it != wanted }).forEach { name ->
        val component = ComponentName(context.packageName, "com.moonrise.app.$name")
        val state = manager.getComponentEnabledSetting(component)
        val isOn = state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && name == "MoonIconDefault")

        if (isOn != (name == wanted)) {
            manager.setComponentEnabledSetting(
                component,
                if (name == wanted) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}

fun scheduleMoonIcon(context: Context) {
    val manager = WorkManager.getInstance(context)
    if (iconFollowsMoon(context)) {
        manager.enqueueUniquePeriodicWork(
            ICON_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<MoonIconWorker>(6, TimeUnit.HOURS).build()
        )
    } else {
        manager.cancelUniqueWork(ICON_WORK)
    }
}

class MoonIconWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        updateMoonIcon(applicationContext)
        return Result.success()
    }
}
