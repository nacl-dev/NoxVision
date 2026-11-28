package com.noxvision.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import com.noxvision.app.network.WiFiAutoConnect
import com.noxvision.app.ui.NightColors
import com.noxvision.app.ui.VideoStreamScreen

class MainActivity : AppCompatActivity() {

    internal var wifiAutoConnect: WiFiAutoConnect? = null

    internal fun updateWifiAutoConnect() {
        val ssid = CameraSettings.getWifiSsid(this)
        val password = CameraSettings.getWifiPassword(this)
        // Reuse the existing instance: replacing it would orphan its registered network callback.
        wifiAutoConnect?.updateCredentials(ssid, password)
            ?: run { wifiAutoConnect = WiFiAutoConnect(this, ssid, password) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        updateWifiAutoConnect()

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

    override fun onDestroy() {
        // The stream is torn down with the composition; release the camera network request too,
        // otherwise its callback (and this Activity) stays registered with ConnectivityManager.
        wifiAutoConnect?.disconnect()
        wifiAutoConnect = null
        super.onDestroy()
    }
}
