package id.sch.mts241alikhlash.istiqra.ui.components

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Composable
fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    var online by remember { mutableStateOf(manager.hasInternet()) }
    DisposableEffect(manager) {
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    online = manager.hasInternet()
                }

                override fun onLost(network: Network) {
                    online = manager.hasInternet()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    capabilities: NetworkCapabilities,
                ) {
                    online = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
            }
        manager.registerDefaultNetworkCallback(callback)
        onDispose { manager.unregisterNetworkCallback(callback) }
    }
    return online
}

enum class NetworkStatus { WIFI, CELLULAR, OTHER, OFFLINE }

fun networkStatusOf(
    hasInternet: Boolean,
    validated: Boolean,
    wifi: Boolean,
    cellular: Boolean,
): NetworkStatus =
    when {
        !hasInternet || !validated -> NetworkStatus.OFFLINE
        wifi -> NetworkStatus.WIFI
        cellular -> NetworkStatus.CELLULAR
        else -> NetworkStatus.OTHER
    }

private fun NetworkCapabilities?.toNetworkStatus(): NetworkStatus =
    networkStatusOf(
        hasInternet = this?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
        validated = this?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
        wifi = this?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
        cellular = this?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
    )

@Composable
fun rememberNetworkStatus(): NetworkStatus {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    var status by remember { mutableStateOf(manager.networkStatus()) }
    DisposableEffect(manager) {
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    status = manager.networkStatus()
                }

                override fun onLost(network: Network) {
                    status = manager.networkStatus()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    capabilities: NetworkCapabilities,
                ) {
                    status = capabilities.toNetworkStatus()
                }
            }
        manager.registerDefaultNetworkCallback(callback)
        onDispose { manager.unregisterNetworkCallback(callback) }
    }
    return status
}

fun Context.networkStatusNow(): NetworkStatus = (getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).networkStatus()

fun Context.isOnlineNow(): Boolean = (getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).hasInternet()

fun Context.batteryLevelNow(): Int? {
    val manager = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return null
    val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    return level.takeIf { it in 0..100 }
}

fun Context.isChargingNow(): Boolean? =
    registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { intent ->
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }

fun Context.isLockTaskActiveNow(): Boolean? = getSystemService(ActivityManager::class.java)?.let { it.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE }

fun Context.isBatteryUnrestrictedNow(): Boolean? = (getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isIgnoringBatteryOptimizations(packageName)

private fun ConnectivityManager.hasInternet(): Boolean = getNetworkCapabilities(activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

private fun ConnectivityManager.networkStatus(): NetworkStatus = getNetworkCapabilities(activeNetwork).toNetworkStatus()
