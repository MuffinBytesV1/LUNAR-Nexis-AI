package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.MiiAiApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        // Edge-to-edge dark ChatGPT-inspired system bars.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(0xFF0D0D0F.toInt()),
            navigationBarStyle = SystemBarStyle.dark(0xFF0D0D0F.toInt()),
        )

        setContent {
            MiiAiApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}
