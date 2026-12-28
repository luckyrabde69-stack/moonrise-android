package com.moonrise.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val guide = listOf(
    "Getting started" to
        "On the Moon tab, tap Use my current location, or search a city. " +
        "Swipe left or right to change tabs.",
    "Moon tab" to
        "Tap the date to see another day. Moonrise and moonset are shown for your place, " +
        "in 12 or 24 hour style. Without internet the times are estimates. " +
        "Tap Next supermoon and more for the supermoon, golden moon and next eclipse.",
    "Saved places" to
        "Tap Save this place to keep up to five places. Tap a name to use it, or ✕ to remove it.",
    "Find Moon" to
        "Point the back of your phone at the sky and follow the turn and tilt hints. " +
        "The phone vibrates when you are on target. Camera view is approximate: " +
        "if the square is off, tap the real moon. If the compass is unsure, " +
        "move the phone in a figure 8, away from metal and magnets.",
    "Calendar" to
        "A gold ring marks the full moon and a filled circle marks today. " +
        "Tap a day to see its times and tithi. Tithi is taken at sunrise.",
    "Widget" to
        "Long press your home screen, open Widgets and pick a MOONRISE size. " +
        "Larger sizes have Today, refresh and date arrows. " +
        "Set how dark it is under Settings.",
    "Alerts" to
        "Turn on the ones you want in Settings. At most one a day, " +
        "and never between 10 PM and 9 AM."
)

// Closed until tapped, so Settings stays short.
@Composable
fun UserGuide() {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth().clickable {
            buzz(context)
            open = !open
        }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("User guide", color = AppTheme.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(if (open) "⌄" else "›", color = AppTheme.text, fontSize = 22.sp)
    }

    if (open) {
        guide.forEach { (title, text) ->
            Spacer(Modifier.height(14.dp))
            Text(title, color = AppTheme.text, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(text, color = AppTheme.muted, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}
