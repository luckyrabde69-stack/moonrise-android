package com.moonrise.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

@Composable
fun MoonriseRoot() {
    val pager = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        // Swipe left or right to change tabs.
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            if (page == 0) MoonriseApp() else FindMoonScreen()
        }

        Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
            listOf("MOON", "FIND MOON").forEachIndexed { index, title ->
                TextButton(onClick = { scope.launch { pager.animateScrollToPage(index) } }, modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        color = if (pager.currentPage == index) Color(0xFFF4EBD4) else Color(0xFF858585),
                        fontSize = 12.sp,
                        letterSpacing = 2.sp
                    )
                }
            }
        }
    }
}
