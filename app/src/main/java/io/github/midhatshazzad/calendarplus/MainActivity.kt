package io.github.midhatshazzad.calendarplus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dagger.hilt.android.AndroidEntryPoint
import io.github.midhatshazzad.calendarplus.navigation.CalendarPlusNav
import io.github.midhatshazzad.calendarplus.ui.theme.CalendarPlusTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CalendarPlusTheme {
                CalendarPlusNav()
            }
        }
    }
}
