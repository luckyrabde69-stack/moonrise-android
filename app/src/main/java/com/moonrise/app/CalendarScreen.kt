package com.moonrise.app

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val FullGold = Color(0xFFFFB84D)

@Composable
fun CalendarScreen() {
    val context = LocalContext.current
    val today = LocalDate.now()
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selected by remember { mutableStateOf(today) }

    fun showMonth(next: YearMonth) {
        buzz(context)
        month = next
        selected = if (next == YearMonth.from(today)) today else next.atDay(1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { showMonth(month.minusMonths(1)) }) {
                Text("‹", color = AppTheme.text, fontSize = 28.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", appLocale())),
                color = AppTheme.text,
                fontSize = 20.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showMonth(month.plusMonths(1)) }) {
                Text("›", color = AppTheme.text, fontSize = 28.sp)
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth()) {
            (if (Lang.hindi) listOf("सो", "मं", "बु", "गु", "शु", "श", "र")
            else listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")).forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(it, color = AppTheme.muted, fontSize = 11.sp)
                }
            }
        }

        // Empty cells before the 1st, so dates line up under their weekdays.
        val blanks = month.atDay(1).dayOfWeek.value - 1
        val cells: List<LocalDate?> =
            List(blanks) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }

        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            val picture = remember(day) {
                                moonBitmap(moonCycleFraction(day), 72).asImageBitmap()
                            }
                            val full = remember(day) { fullMoonTime(day) != null }

                            Column(
                                modifier = Modifier
                                    .padding(2.dp)
                                    .then(
                                        if (day == selected) Modifier.border(
                                            1.dp, AppTheme.text, RoundedCornerShape(10.dp)
                                        ) else Modifier
                                    )
                                    .clickable {
                                        buzz(context)
                                        selected = day
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Today: filled circle. Full moon: gold number and ring.
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .then(
                                            if (day == today) Modifier.background(AppTheme.text, CircleShape)
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${day.dayOfMonth}",
                                        color = when {
                                            day == today -> Color.Black
                                            full -> FullGold
                                            else -> AppTheme.muted
                                        },
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Image(
                                    picture,
                                    contentDescription = if (full) "Full moon" else null,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .then(
                                            if (full) Modifier.border(2.dp, FullGold, CircleShape)
                                            else Modifier
                                        )
                                        .padding(3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).border(2.dp, FullGold, CircleShape))
            Text("  " + tr("Full moon", "पूर्णिमा"), color = AppTheme.muted, fontSize = 11.sp)
            Spacer(Modifier.width(20.dp))
            Box(Modifier.size(10.dp).background(AppTheme.text, CircleShape))
            Text("  " + tr("Today", "आज"), color = AppTheme.muted, fontSize = 11.sp)
        }

        Spacer(Modifier.height(16.dp))
        DayDetails(selected)
        Spacer(Modifier.height(110.dp))
    }
}

@Composable
private fun DayDetails(date: LocalDate) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
    val lat = prefs.getString("latitude", null)?.toDoubleOrNull()
    val lon = prefs.getString("longitude", null)?.toDoubleOrNull()
    var times by remember(date) { mutableStateOf<MoonTimes?>(null) }

    LaunchedEffect(date) {
        if (lat != null && lon != null) {
            times = withContext(Dispatchers.IO) { fetchMoonTimes(date, lat, lon, 5000) }
        }
    }

    val phase = remember(date) { calculateMoonPhase(date) }
    val peak = remember(date) { fullMoonTime(date) }
    val use24 = uses24Hour(context)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppTheme.card,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(shortDate(date), color = AppTheme.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "${phaseName(phase.name)} · ${(phase.illumination * 100).roundToInt()}%",
                color = AppTheme.text,
                fontSize = 18.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (lat == null || lon == null) tr("Choose a location to see times.", "समय देखने के लिए स्थान चुनें।")
                else times?.let {
                    "↑ ${showTime(it.moonrise, use24)}    ↓ ${showTime(it.moonset, use24)}" +
                        if (it.offline) tr("  (offline)", "  (ऑफ़लाइन)") else ""
                } ?: tr("Loading times…", "समय आ रहा है…"),
                color = AppTheme.text,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr("Tithi: ", "तिथि: ") + remember(date, Lang.hindi) { tithiText(date, lat, lon) },
                color = AppTheme.muted,
                fontSize = 13.sp
            )
            val eclipse = remember(date) {
                if (lat == null || lon == null) null
                else nextEclipse(date, lat, lon)?.takeIf { eclipseNight(it) == date }
            }
            if (eclipse != null) {
                Spacer(Modifier.height(6.dp))
                Text(eclipseName(eclipse), color = FullGold, fontSize = 15.sp)
            }
            if (peak != null) {
                Spacer(Modifier.height(6.dp))
                val time = "%02d:%02d".format(Locale.US, peak.hour, peak.minute)
                Text(
                    tr("Full moon at ", "पूर्णिमा का समय ") + showTime(time, use24) +
                        if (isSupermoon(date)) tr("  · Supermoon", "  · सुपरमून") else "",
                    color = AppTheme.text,
                    fontSize = 15.sp
                )
            }
        }
    }
}
