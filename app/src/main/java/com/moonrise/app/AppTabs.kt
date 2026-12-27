package com.moonrise.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

@Composable
fun MoonriseRoot() {
    var tab by rememberSaveable { mutableStateOf(0) }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.weight(1f)) {
            if (tab == 0) MoonriseApp() else FindMoonScreen()
        }

        Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
            listOf("MOON", "FIND MOON").forEachIndexed { index, title ->
                TextButton(onClick = { tab = index }, modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        color = if (tab == index) Color(0xFFF4EBD4) else Color(0xFF858585),
                        fontSize = 12.sp,
                        letterSpacing = 2.sp
                    )
                }
            }
        }
    }
}
