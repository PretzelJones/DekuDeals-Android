package com.pattywagon.dekudeals

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    private lateinit var app: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app = AppState(this)
        setContent {
            val dark = isSystemInDarkTheme()
            // Neutral grays like iOS's system colors (Material's defaults are tinted).
            val colors = if (dark) {
                darkColorScheme(primary = Theme.blue, background = Color.Black, surface = Color(0xFF1C1C1E),
                    surfaceContainerLow = Color.Black, surfaceContainerHighest = Color(0xFF2C2C2E), surfaceContainerHigh = Color(0xFF1C1C1E),
                    surfaceContainer = Color(0xFF1C1C1E), surfaceContainerLowest = Color.Black)
            } else {
                lightColorScheme(primary = Theme.blue, background = Color.White, surface = Color.White,
                    surfaceContainerLow = Color(0xFFF2F2F7), surfaceContainerHighest = Color.White, surfaceContainerHigh = Color(0xFFF2F2F7),
                    surfaceContainer = Color(0xFFF2F2F7), surfaceContainerLowest = Color.White)
            }
            MaterialTheme(colorScheme = colors) {
                // Text and icons outside a Material surface (the Browse menu, the page selector) would be black in dark mode too.
                CompositionLocalProvider(LocalContentColor provides colors.onBackground) { DekuApp(app) }
            }
        }
    }
}
