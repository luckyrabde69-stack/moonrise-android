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
    var skyAlert by remember { mutableStateOf(prefs.getBoolean("alert_sky", false)) }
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
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(20.dp)
    ) {
        Text(tr("SETTINGS", "सेटिंग"), color = AppTheme.text, fontSize = 22.sp, letterSpacing = spacing(4))

        Section(tr("ALERTS", "सूचनाएँ")) {
            Toggle(tr("Full moon day", "पूर्णिमा का दिन"), fullAlert) {
                fullAlert = it
                setAlert("alert_full", it)
            }
            Toggle(tr("Evening moonrise (5 to 10 PM)", "शाम का चंद्रोदय (5 से 10 बजे)"), eveningAlert) {
                eveningAlert = it
                setAlert("alert_evening", it)
            }
            Toggle(tr("Eclipses and supermoons", "ग्रहण और सुपरमून"), skyAlert) {
                skyAlert = it
                setAlert("alert_sky", it)
            }
            Hint(
                if (!canNotify && (fullAlert || eveningAlert || skyAlert))
                    tr("Notifications are blocked. Allow them in your phone's settings for MOONRISE.",
                        "सूचनाएँ बंद हैं। फ़ोन की सेटिंग में MOONRISE के लिए चालू करें।")
                else tr("At most one a day, and never between 10 PM and 9 AM. Needs a saved location.",
                    "दिन में ज़्यादा से ज़्यादा एक, रात 10 से सुबह 9 के बीच कभी नहीं। स्थान ज़रूरी है।")
            )
        }

        Section(tr("APP ICON", "ऐप आइकन")) {
            Toggle(tr("Icon shows the moon phase", "आइकन पर चंद्र कला"), followMoon) {
                followMoon = it
                buzz(context)
                prefs.edit().putBoolean("icon_follows", it).apply()
                updateMoonIcon(context)
                scheduleMoonIcon(context)
            }
            Hint(tr("Your phone may remove the home screen shortcut when the icon changes. If it does, add it again from the app list, or turn this off.",
                "आइकन बदलने पर फ़ोन होम स्क्रीन से शॉर्टकट हटा सकता है। ऐसा हो तो ऐप सूची से फिर जोड़ें, या इसे बंद करें।"))
        }

        Section(tr("WIDGET", "विजेट")) {
            Text(tr("Background darkness: ", "पृष्ठभूमि गहराई: ") + "${darkness.roundToInt()}%", color = AppTheme.text, fontSize = 14.sp)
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
            Hint(tr("0% is fully see-through, 100% is solid black.", "0% पूरा पारदर्शी, 100% पूरा काला।"))
        }

        Section(tr("VIBRATION", "कंपन")) {
            Vibration(tr("Taps in the app", "ऐप में टैप"), "haptic_app", 40, finder = false)
            Spacer(Modifier.height(12.dp))
            Vibration(tr("Moon finder", "चाँद खोजक"), "haptic_finder", 80, finder = true)
        }

        Section(tr("THEME", "थीम")) {
            Text(tr("Background", "पृष्ठभूमि"), color = AppTheme.text, fontSize = 14.sp)
            Choices(listOf(tr("NATURAL", "सामान्य"), tr("DARK", "गहरा")), if (AppTheme.pitchBlack) 1 else 0) {
                AppTheme.pitchBlack = it == 1
                AppTheme.save(context)
            }
            Spacer(Modifier.height(12.dp))
            Text(tr("Text colour", "अक्षर का रंग"), color = AppTheme.text, fontSize = 14.sp)
            Choices(AppTheme.textChoices.map { it.first }, AppTheme.textIndex) {
                AppTheme.textIndex = it
                AppTheme.save(context)
                scope.launch { redrawAllWidgets(context) }
            }
        }

        Section("HELP") {
            UserGuide()
        }

        Section("PRIVACY AND CREDITS") {
            Hint(
                "No account, ads or tracking. Your location and settings are kept on your phone " +
                    "(Android backup may copy them to your Google account). To get moon times, " +
                    "your coordinates are sent to the US Naval Observatory. City search and city " +
                    "names use your phone's location service. The camera picture is only shown " +
                    "on screen, never saved or sent."
            )
            Spacer(Modifier.height(10.dp))
            Hint("Eclipse Predictions by Fred Espenak, NASA's GSFC.")
        }

        Spacer(Modifier.height(110.dp))
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(24.dp))
    Text(title, color = AppTheme.muted, fontSize = 11.sp, letterSpacing = spacing(3))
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
