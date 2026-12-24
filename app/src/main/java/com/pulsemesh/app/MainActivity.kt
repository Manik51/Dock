package com.pulsemesh.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.pulsemesh.app.service.BlipForegroundService
import com.pulsemesh.app.ui.PulseMeshApp
import com.pulsemesh.app.ui.theme.PulseMeshTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Create the shared mesh engines before the UI composes.
        BlipForegroundService.init(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#09090B")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#09090B"))
        )
        setContent {
            PulseMeshTheme {
                PulseMeshApp()
            }
        }
    }
}
