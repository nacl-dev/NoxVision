package com.noxvision.app.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.noxvision.app.R
import com.noxvision.app.util.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

/**
 * Connects the app process to the camera hotspot (Android 10+) via [WifiNetworkSpecifier].
 *
 * At most one network request is registered at a time: every new attempt releases the previous
 * callback first, so repeated connects cannot leak callbacks (Android limits an app to ~100).
 * Connection results arrive on the ConnectivityManager thread and are handed over through a
 * [CompletableDeferred], so no shared mutable flag is polled across threads.
 */
class WiFiAutoConnect(
    private val context: Context,
    cameraSSID: String,
    cameraPassword: String
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    @Volatile
    private var cameraSSID: String = cameraSSID

    @Volatile
    private var cameraPassword: String = cameraPassword

    private val lock = Any()
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val _isConnected = MutableStateFlow(false)

    /** True while the camera network is available and bound to this process. */
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    /**
     * Update the credentials used for the next connection attempt. An existing connection is
     * kept, so editing the settings does not interrupt a running stream.
     */
    fun updateCredentials(ssid: String, password: String) {
        cameraSSID = ssid
        cameraPassword = password
    }

    suspend fun connectToCamera(): Boolean {
        val ssid = cameraSSID
        AppLogger.log("Connecting to $ssid...", AppLogger.LogType.INFO)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            AppLogger.log("Android 9: Please connect manually to $ssid", AppLogger.LogType.INFO)
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    context.getString(R.string.wifi_connect_manually, ssid),
                    Toast.LENGTH_LONG
                ).show()
            }
            return false
        }

        return connectModern(ssid, cameraPassword)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun connectModern(ssid: String, password: String): Boolean {
        // Drop any earlier request before registering a new one.
        releaseRequest()

        val result = CompletableDeferred<Boolean>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                connectivityManager.bindProcessToNetwork(network)
                _isConnected.value = true
                AppLogger.log("WiFi connected: $ssid", AppLogger.LogType.SUCCESS)
                result.complete(true)
            }

            override fun onUnavailable() {
                // Called when the user rejects the system dialog or the timeout expires.
                AppLogger.log("WiFi not available: $ssid", AppLogger.LogType.ERROR)
                result.complete(false)
            }

            override fun onLost(network: Network) {
                if (connectivityManager.boundNetworkForProcess == network) {
                    connectivityManager.bindProcessToNetwork(null)
                }
                _isConnected.value = false
                AppLogger.log("WiFi connection lost: $ssid", AppLogger.LogType.ERROR)
            }
        }

        return try {
            val specifier = WifiNetworkSpecifier.Builder()
                .setSsid(ssid)
                .apply {
                    // setWpa2Passphrase rejects empty strings; an empty password means an open hotspot.
                    if (password.isNotEmpty()) setWpa2Passphrase(password)
                }
                .build()

            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .setNetworkSpecifier(specifier)
                .build()

            synchronized(lock) { networkCallback = callback }
            connectivityManager.requestNetwork(request, callback, CONNECT_TIMEOUT_MS)
            AppLogger.log("Waiting for camera WiFi (up to ${CONNECT_TIMEOUT_MS / 1000}s)...", AppLogger.LogType.INFO)

            val connected = result.await()
            if (connected) {
                // Give the camera's DHCP/RTSP server a moment after association.
                delay(SETTLE_DELAY_MS.milliseconds)
            } else {
                releaseRequest(callback)
            }
            connected
        } catch (e: CancellationException) {
            releaseRequest(callback)
            throw e
        } catch (e: Exception) {
            AppLogger.log("WiFi Error: ${e.message}", AppLogger.LogType.ERROR)
            releaseRequest(callback)
            false
        }
    }

    fun disconnect() {
        releaseRequest()
        AppLogger.log("WiFi disconnected", AppLogger.LogType.INFO)
    }

    /**
     * Unregister the active network request. When [only] is given, the request is released only
     * if it is still the active one, so a stale attempt cannot cancel a newer connection.
     */
    private fun releaseRequest(only: ConnectivityManager.NetworkCallback? = null) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return

        val callback = synchronized(lock) {
            val current = networkCallback
            if (current == null || (only != null && current !== only)) return
            networkCallback = null
            current
        }

        try {
            connectivityManager.unregisterNetworkCallback(callback)
        } catch (_: IllegalArgumentException) {
            // Already released by the system (e.g. after onUnavailable).
        } catch (e: Exception) {
            AppLogger.log("Disconnect Error: ${e.message}", AppLogger.LogType.ERROR)
        }
        connectivityManager.bindProcessToNetwork(null)
        _isConnected.value = false
    }

    private companion object {
        /** Includes the time the user needs to confirm the system Wi-Fi dialog. */
        const val CONNECT_TIMEOUT_MS = 60_000
        const val SETTLE_DELAY_MS = 1_000
    }
}
