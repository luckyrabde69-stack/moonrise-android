package com.moonrise.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE) }

    var fullAlert by remember { mutableStateOf(prefs.getBoolean("alert_full", false)) }
    var eveningAlert by remember { mutableStateOf(prefs.getBoolean("alert_evening", false)) }
    var followMoon by remember { mutableStateOf(iconFollowsMoon(context)) }
    var darkness by remember { mutableStateOf(prefs.getInt("widget_darkness", 15).toFloat()) }

    fun allowed() = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    var canNotify by remember { mutableStateOf(allowed()) }

    val askNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        canNotify = granted
        updateAlerts(context)
    }

    fun setAlert(key: String, on: Boolean) {
        buzz(context)
        prefs.edit().putBoolean(key, on).apply()
        updateAlerts(context)
        if (on && !allowed()) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("SETTINGS", color = AppTheme.text, fontSize = 22.sp, letterSpacing = 4.sp)

        Section("ALERTS") {
            Toggle("Full moon day", fullAlert) {
                fullAlert = it
                setAlert("alert_full", it)
            }
            Toggle("Evening moonrise (5 to 10 PM)", eveningAlert) {
                eveningAlert = it
                setAlert("alert_evening", it)
            }
            Hint(
                if (!canNotify && (fullAlert || eveningAlert))
                    "Notifications are blocked. Allow them in your phone's settings for MOONRISE."
                else "At most one a day, and never between 10 PM and 9 AM. Needs a saved location."
            )
        }

        Section("APP ICON") {
            Toggle("Icon shows the moon phase", followMoon) {
                followMoon = it
                buzz(context)
                prefs.edit().putBoolean("icon_follows", it).apply()
                updateMoonIcon(context)
                scheduleMoonIcon(context)
            }
            Hint("Your phone may remove the home screen shortcut when the icon changes. If it does, add it again from the app list, or turn this off.")
        }

        Section("WIDGET") {
            Text("Background darkness: ${darkness.roundToInt()}%", color = AppTheme.text, fontSize = 14.sp)
            Slider(
                value = darkness,
                onValueChange = { darkness = it },
                valueRange = 0f..100f,
                onValueChangeFinished = {
                    buzz(context)
                    prefs.edit().putInt("widget_darkness", darkness.roundToInt()).apply()
                    scope.launch { redrawAllWidgets(context) }
                },
                colors = sliderColors()
            )
            Hint("0% is fully see-through, 100% is solid black.")
        }

        Section("VIBRATION") {
            Vibration("Taps in the app", "haptic_app", 40, finder = false)
            Spacer(Modifier.height(12.dp))
            Vibration("Moon finder", "haptic_finder", 80, finder = true)
        }

        Section("THEME") {
            Text("Background", color = AppTheme.text, fontSize = 14.sp)
            Choices(listOf("DARK", "PITCH BLACK"), if (AppTheme.pitchBlack) 1 else 0) {
                AppTheme.pitchBlack = it == 1
                AppTheme.save(context)
            }
            Spacer(Modifier.height(12.dp))
            Text("Text colour", color = AppTheme.text, fontSize = 14.sp)
            Choices(AppTheme.textChoices.map { it.first }, AppTheme.textIndex) {
                AppTheme.textIndex = it
                AppTheme.save(context)
            }
        }

        Spacer(Modifier.height(110.dp))
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(24.dp))
    Text(title, color = AppTheme.muted, fontSize = 11.sp, letterSpacing = 3.sp)
    Spacer(Modifier.height(10.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppTheme.card,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, color = AppTheme.muted, fontSize = 12.sp)
}

@Composable
private fun Toggle(title: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = AppTheme.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = on,
            onCheckedChange = change,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = AppTheme.text
            )
        )
    }
}

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = AppTheme.text,
    activeTrackColor = AppTheme.text,
    inactiveTrackColor = Color(0xFF333333)
)

@Composable
private fun Vibration(title: String, key: String, start: Int, finder: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE) }
    var on by remember { mutableStateOf(prefs.getBoolean(key, true)) }
    var level by remember { mutableStateOf(prefs.getInt("${key}_level", start).toFloat()) }

    Toggle(title, on) {
        on = it
        prefs.edit().putBoolean(key, it).apply()
        buzz(context, finder)
    }
    Slider(
        value = level,
        onValueChange = { level = it },
        valueRange = 10f..100f,
        enabled = on,
        onValueChangeFinished = {
            prefs.edit().putInt("${key}_level", level.roundToInt()).apply()
            // Let the new strength be felt.
            buzz(context, finder)
        },
        colors = sliderColors()
    )
}

@Composable
private fun Choices(titles: List<String>, selected: Int, pick: (Int) -> Unit) {
    val context = LocalContext.current
    Spacer(Modifier.height(6.dp))
    titles.indices.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { index ->
                Button(
                    onClick = {
                        buzz(context)
                        pick(index)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (index == selected) AppTheme.text else Color(0xFF222222),
                        contentColor = if (index == selected) Color.Black else AppTheme.muted
                    )
                ) {
                    Text(titles[index], fontSize = 12.sp)
                }
            }
        }
    }
}
