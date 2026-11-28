package com.noxvision.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import com.noxvision.app.ui.NightColors
import com.noxvision.app.ui.VideoStreamScreen

/**
 * Single activity. Camera connection, stream and recording live in LiveViewModel and survive
 * configuration changes; the Activity only hosts the Compose UI.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = NightColors.background,
                    surface = NightColors.surface,
                    primary = NightColors.primary,
                    onBackground = NightColors.onBackground,
                    onSurface = NightColors.onSurface
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = NightColors.background
                ) {
                    VideoStreamScreen()
                }
            }
        }
    }
}
