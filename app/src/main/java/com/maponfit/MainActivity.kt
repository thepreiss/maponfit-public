package com.maponfit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.maponfit.ui.screens.SearchScreen
import com.maponfit.ui.theme.MapOnFitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MapOnFitTheme {
                SearchScreen()
            }
        }
    }
}