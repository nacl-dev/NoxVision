package com.noxvision.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.noxvision.app.ui.LiveViewModel
import com.noxvision.app.ui.VideoStreamScreen
import com.noxvision.app.ui.theme.NoxTheme

/**
 * Single activity. Camera connection, stream and recording live in LiveViewModel and survive
 * configuration changes; the Activity only hosts the Compose UI.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is always dark: light system-bar icons on a transparent bar, content drawn
        // behind the bars and kept clear of them with window insets.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        setContent {
            val viewModel: LiveViewModel = viewModel()
            val redLight by viewModel.redLightActive.collectAsState()

            NoxTheme(redLight = redLight) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = NoxTheme.colors.background
                ) {
                    VideoStreamScreen(viewModel)
                }
            }
        }
    }
}
