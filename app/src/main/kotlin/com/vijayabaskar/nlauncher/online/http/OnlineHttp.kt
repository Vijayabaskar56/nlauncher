package com.vijayabaskar.nlauncher.online.http

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File

private const val DISK_CACHE_DIRECTORY = "online"
private const val DISK_CACHE_MAX_BYTES = 2L * 1024 * 1024
private const val UNKNOWN_VERSION = "dev"

/** Online when the active network says it reaches the internet. Needs `ACCESS_NETWORK_STATE`. */
class ConnectivityNetworkState(context: Context) : NetworkState {
    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override fun isOnline(): Boolean {
        val network = connectivity?.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

/**
 * The app's one [OnlineHttpClient]: the platform transport, the connectivity check, and a disk
 * cache under `cacheDir/online`. Build it once and share it between online sources.
 */
fun createOnlineHttpClient(context: Context): OnlineHttpClient {
    val appContext = context.applicationContext
    val versionName = try {
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
    } catch (_: Exception) {
        null
    }
    return OnlineHttpClient(
        transport = UrlConnectionTransport(),
        network = ConnectivityNetworkState(appContext),
        userAgent = userAgentFor(versionName ?: UNKNOWN_VERSION),
        diskCache = DiskCache(File(appContext.cacheDir, DISK_CACHE_DIRECTORY), DISK_CACHE_MAX_BYTES),
    )
}
