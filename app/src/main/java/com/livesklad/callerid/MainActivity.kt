package com.livesklad.callerid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.livesklad.callerid.presentation.CallerIdApp
import com.livesklad.callerid.presentation.theme.LiveSkladCallerIdTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LiveSkladCallerIdTheme {
                CallerIdApp()
            }
        }
    }
}
