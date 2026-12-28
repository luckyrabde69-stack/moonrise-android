package com.moonrise.app

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

@Composable
private fun InfoCard(title: String, value: String, note: String) {
    Spacer(Modifier.height(12.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppTheme.card,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(title, color = AppTheme.muted, fontSize = 10.sp, letterSpacing = spacing(2))
            Spacer(Modifier.height(6.dp))
            Text(value, color = AppTheme.text, fontSize = 18.sp)
            Text(note, color = AppTheme.muted, fontSize = 12.sp)
        }
    }
}

private fun clock(time: LocalTime, use24: Boolean) =
    showTime("%02d:%02d".format(Locale.US, time.hour, time.minute), use24)

// Golden moon, supermoon and eclipse cards. Each shows only when there is something to say.
@Composable
fun SkyCards(
    date: LocalDate,
    latitude: Double?,
    longitude: Double?,
    moonrise: String,
    use24: Boolean,
    fullMoon: LocalDate
) {
    if (remember(fullMoon) { isSupermoon(fullMoon) }) {
        InfoCard(
            tr("SUPERMOON", "सुपरमून"),
            shortDate(fullMoon),
            tr("The full moon is closer than usual and looks a little bigger.",
                "पूर्णिमा का चाँद पास होगा और थोड़ा बड़ा दिखेगा।")
        )
    }

    if (latitude == null || longitude == null) return

    val golden = remember(date, moonrise, latitude, longitude) {
        goldenMoon(date, moonrise, latitude, longitude)
    }
    if (golden != null) {
        InfoCard(
            tr("GOLDEN MOON", "सुनहरा चाँद"),
            "${clock(golden.from, use24)} – ${clock(golden.to, use24)}",
            tr("Look low towards ", "नीचे की ओर देखें: ") + compassName(golden.azimuth)
        )
    }

    val eclipse = remember(date, latitude, longitude) { nextEclipse(date, latitude, longitude) }
    if (eclipse != null) {
        val peak = eclipse.peak.atZone(ZoneId.systemDefault())
        InfoCard(
            tr("NEXT ECLIPSE HERE", "अगला ग्रहण"),
            eclipseName(eclipse),
            "${shortDate(peak.toLocalDate())} ${peak.year}, " +
                tr("deepest at ", "मध्य समय ") + clock(peak.toLocalTime(), use24)
        )
    }
}

data class Place(val name: String, val latitude: Double, val longitude: Double)

private fun loadPlaces(context: Context): List<Place> = try {
    val saved = context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
    val list = JSONArray(saved.getString("places", "[]"))
    (0 until list.length()).map {
        val item = list.getJSONObject(it)
        Place(item.getString("name"), item.getDouble("lat"), item.getDouble("lon"))
    }
} catch (e: Exception) {
    emptyList()
}

private fun storePlaces(context: Context, places: List<Place>) {
    val list = JSONArray()
    places.forEach {
        list.put(JSONObject().put("name", it.name).put("lat", it.latitude).put("lon", it.longitude))
    }
    context.getSharedPreferences("moonrise_data", Context.MODE_PRIVATE)
        .edit().putString("places", list.toString()).apply()
}

private fun same(place: Place, latitude: Double, longitude: Double) =
    abs(place.latitude - latitude) < 0.01 && abs(place.longitude - longitude) < 0.01

// Up to five places that can be picked again with one tap.
@Composable
fun SavedPlaces(latitude: Double?, longitude: Double?, label: String, pick: (Place) -> Unit) {
    val context = LocalContext.current
    var places by remember { mutableStateOf(loadPlaces(context)) }

    fun change(next: List<Place>) {
        buzz(context)
        places = next
        storePlaces(context, next)
    }

    places.forEach { place ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "★  " + placeName(place.name),
                color = AppTheme.text,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f).clickable {
                    buzz(context)
                    pick(place)
                }.padding(vertical = 10.dp)
            )
            TextButton(onClick = { change(places - place) }) {
                Text("✕", color = AppTheme.muted)
            }
        }
    }

    if (latitude != null && longitude != null && places.size < 5 &&
        places.none { same(it, latitude, longitude) }
    ) {
        TextButton(
            onClick = { change(places + Place(label, latitude, longitude)) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("☆  " + tr("Save this place", "यह स्थान सहेजें"), color = AppTheme.text, fontSize = 14.sp)
        }
    }
}
