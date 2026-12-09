package com.bandingjalan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bandingjalan.app.ui.AppRoot
import com.bandingjalan.app.ui.theme.BandingJalanTheme

/**
 * Single-activity app (TechSpec §2): Compose screens -> ViewModels ->
 * Repositories -> Room (source of truth) + Retrofit (Open-Meteo/OSRM).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as BandingJalanApplication).container
        setContent {
            BandingJalanTheme {
                AppRoot(container = container)
            }
        }
    }
}
