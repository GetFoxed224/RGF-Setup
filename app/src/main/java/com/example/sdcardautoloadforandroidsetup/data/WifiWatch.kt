package com.example.sdcardautoloadforandroidsetup.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build

/**
 * During a run: asks Android to keep the Wi-Fi steady, and logs each change of band (no name or address). Android lets
 * no app pin a band, and turns Wireless debugging off when the access point changes; the run's helper goes on without it.
 */
class WifiWatch(private val context: Context, private val log: (String) -> Unit) {
    private var lock: WifiManager.WifiLock? = null
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var band = ""
    private var tipped = false

    fun start() {
        try {
            // Android 14 and newer only honour the low-delay kind, and only while Golden Card is in front.
            @Suppress("DEPRECATION")
            val mode = if (Build.VERSION.SDK_INT >= 34) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF
            lock = context.applicationContext.getSystemService(WifiManager::class.java)?.createWifiLock(mode, "GoldenCard:setup")
                ?.apply { setReferenceCounted(false); acquire() }
        } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT < 29) return
        try {
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    val mhz = (caps.transportInfo as? WifiInfo)?.frequency ?: return
                    val now = when (mhz) { in 2400..2500 -> "2.4 GHz"; in 4900..5900 -> "5 GHz"; in 5925..7125 -> "6 GHz"; else -> return }
                    if (now == band) return
                    log(if (band.isEmpty()) "Wi-Fi: on $now, signal ${caps.signalStrength} dBm"
                        else "Wi-Fi: moved from $band to $now (Android may turn Wireless debugging off; the run goes on)")
                    if (band.isNotEmpty() && !tipped) {
                        tipped = true
                        // Konkr and Portal (test 61): each Wireless debugging drop came just after a band move. Android lets no app pin
                        // the band, so the user is told how to avoid it.
                        log("Tip: Wi-Fi switched band. For setup, connect this handheld to one band only (for example your 5 GHz network's own name), so Wireless debugging stays on")
                    }
                    band = now
                }
                override fun onLost(network: Network) { log("Wi-Fi: lost") }
            }
            context.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(cb)
            callback = cb
        } catch (_: Exception) {}
    }

    fun stop() {
        try { lock?.takeIf { it.isHeld }?.release() } catch (_: Exception) {}
        try { callback?.let { context.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(it) } } catch (_: Exception) {}
        lock = null; callback = null
    }
}
