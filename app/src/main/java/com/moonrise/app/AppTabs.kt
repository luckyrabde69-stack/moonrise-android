package com.moonrise.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

@Composable
fun MoonriseRoot() {
    val pager = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Swipe left or right to change tabs.
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            if (page == 0) MoonriseApp() else FindMoonScreen()
        }

        // The buttons float over the screen, so the app shows behind them.
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            listOf("MOON", "FIND MOON").forEachIndexed { index, title ->
                val selected = pager.currentPage == index
                Button(
                    onClick = { scope.launch { pager.animateScrollToPage(index) } },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) Color(0xE6F4EBD4) else Color(0xCC1C1C1C),
                        contentColor = if (selected) Color.Black else Color(0xFFBBBBBB)
                    )
                ) {
                    Text(title, fontSize = 12.sp, letterSpacing = 2.sp)
                }
            }
        }
    }
}
