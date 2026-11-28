package com.noxvision.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.noxvision.app.NightMode
import com.noxvision.app.hunting.location.HuntingLocationManager

/**
 * Returns a handler for choosing the red-light mode. Choosing [NightMode.AUTO] asks for
 * (approximate) location if not yet allowed, then stores the position for the sun calculation.
 */
@Composable
fun rememberNightModeSelector(viewModel: LiveViewModel): (NightMode) -> Unit {
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) viewModel.updateSunLocation()
    }

    return { mode ->
        viewModel.setNightMode(mode)
        if (mode == NightMode.AUTO) {
            if (HuntingLocationManager(context).hasApproximateLocationPermission()) {
                // Refresh the stored position; cheap and keeps it current after travel.
                viewModel.updateSunLocation()
            } else {
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                )
            }
        }
    }
}
