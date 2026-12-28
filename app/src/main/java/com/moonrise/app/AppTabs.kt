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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp

@Composable
fun MoonriseRoot() {
    val context = LocalContext.current
    val pager = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Swipe left or right to change tabs.
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            when (page) {
                0 -> MoonriseApp()
                1 -> FindMoonScreen()
                2 -> CalendarScreen()
                else -> SettingsScreen()
            }
        }

        // Scrolled text fades away under the status bar and behind the buttons.
        Box(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x80000000), Color(0x40000000), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .height(28.dp)
        )
        Box(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0x40000000), Color(0x80000000))
                    )
                )
                .navigationBarsPadding()
                .height(88.dp)
        )

        // The buttons float over the screen, so the app shows behind them.
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(tr("MOON", "चाँद"), tr("FIND", "खोजें"), tr("CALENDAR", "कैलेंडर"), tr("SETTINGS", "सेटिंग")).forEachIndexed { index, title ->
                val selected = pager.currentPage == index
                Button(
                    onClick = {
                        buzz(context)
                        scope.launch { pager.animateScrollToPage(index) }
                    },
                    modifier = Modifier.weight(if (index > 1) 1.3f else 1f),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) AppTheme.text.copy(alpha = 0.92f)
                        else Color(0xDD1C1C1C),
                        contentColor = if (selected) Color.Black else Color(0xFFBBBBBB)
                    )
                ) {
                    Text(title, fontSize = 10.sp, letterSpacing = spacing(1), maxLines = 1)
                }
            }
        }
    }
}
