package com.noxvision.app.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.HttpURLConnection
import java.net.URL

/**
 * While streaming, the whole process is bound to the camera hotspot, which has no internet.
 * Requests that need the internet (weather) must therefore be sent through another network
 * explicitly, usually mobile data.
 */
object InternetAccess {

    /**
     * A validated internet network other than the one the process is bound to, or null when
     * the process is not bound (normal routing works) or no such network exists.
     */
    fun internetNetwork(context: Context): Network? {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return null
        val bound = cm.boundNetworkForProcess ?: return null
        @Suppress("DEPRECATION") // allNetworks is the simplest way to enumerate; no callback needed.
        return cm.allNetworks.firstOrNull { network ->
            network != bound && cm.getNetworkCapabilities(network)?.let { caps ->
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            } == true
        }
    }

    /** True if the process is bound to a network without internet and no alternative exists. */
    fun isCutOff(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val bound = cm.boundNetworkForProcess ?: return false
        val boundHasInternet = cm.getNetworkCapabilities(bound)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        return !boundHasInternet && internetNetwork(context) == null
    }

    /** Opens [url] on an internet-capable network, bypassing the camera binding if needed. */
    fun openConnection(context: Context, url: URL): HttpURLConnection =
        (internetNetwork(context)?.openConnection(url) ?: url.openConnection()) as HttpURLConnection
}
