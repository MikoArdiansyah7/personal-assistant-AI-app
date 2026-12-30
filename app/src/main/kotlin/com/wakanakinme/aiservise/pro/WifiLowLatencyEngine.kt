package com.wakanakinme.aiservise.pro

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.data.Prefs
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.roundToInt

/**
 * Real Android Wi-Fi Low-Latency engine (WIFI_MODE_FULL_LOW_LATENCY on Android 10+,
 * WIFI_MODE_FULL_HIGH_PERF on Android 8–9) + zero-permission signal telemetry reader.
 * Completely released (zero battery/radio lock) when disabled.
 */
object WifiLowLatencyEngine {
    data class SignalSnapshot(
        val connected: Boolean = false,
        val isWifi: Boolean = false,
        val isCellular: Boolean = false,
        val rssiDbm: Int = INVALID_RSSI,
        val signalPct: Int = -1,
        val linkMbps: Int = -1,
        val band: String = "",
        val lowLatencySupported: Boolean = false,
        val lockHeld: Boolean = false,
    )

    private const val INVALID_RSSI = -127
    private var wifiLock: WifiManager.WifiLock? = null
    private val listeners = CopyOnWriteArrayList<Runnable>()
    @Volatile
    private var cachedLowLatencySupported: Boolean? = null

    @Volatile
    var isHeld: Boolean = false
        private set

    fun addListener(r: Runnable) {
        listeners.addIfAbsent(r)
    }

    fun removeListener(r: Runnable) {
        listeners.remove(r)
    }

    private fun notifyListeners() {
        for (r in listeners) {
            try {
                r.run()
            } catch (_: Throwable) {
            }
        }
    }

    @Synchronized
    fun sync(c: Context) {
        val want = Prefs.get(c).wifiLowLatencyEnabled()
        if (want) acquire(c) else release()
    }

    @Synchronized
    private fun acquire(c: Context) {
        if (wifiLock?.isHeld == true) {
            isHeld = true
            return
        }
        try {
            val wm = c.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            val lock = wm.createWifiLock(mode, "wakana:low_latency").apply {
                setReferenceCounted(false)
                acquire()
            }
            wifiLock = lock
            isHeld = lock.isHeld
            notifyListeners()
        } catch (t: Throwable) {
            Dbg.d("lowlat", "gagal mengaktifkan Wi-Fi Low-Latency: $t")
            isHeld = false
        }
    }

    @Synchronized
    fun release() {
        val lock = wifiLock
        wifiLock = null
        if (lock != null) {
            try {
                if (lock.isHeld) lock.release()
            } catch (_: Throwable) {
            }
        }
        if (isHeld) {
            isHeld = false
            notifyListeners()
        }
    }

    @Suppress("DEPRECATION")
    fun readSignalInfo(c: Context): SignalSnapshot {
        val appCtx = c.applicationContext
        val wm = appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val supported = cachedLowLatencySupported ?: if (Build.VERSION.SDK_INT >= 29 && wm != null) {
            val probed = try {
                val m = wm.javaClass.getMethod("isLowLatencyLockSupported")
                (m.invoke(wm) as? Boolean) ?: true
            } catch (_: Throwable) {
                true
            }
            cachedLowLatencySupported = probed
            probed
        } else {
            false
        }

        val activeNet = try {
            cm?.activeNetwork
        } catch (_: Throwable) {
            null
        }
        val caps = try {
            if (activeNet != null) cm?.getNetworkCapabilities(activeNet) else null
        } catch (_: Throwable) {
            null
        }
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        var wifiInfo: WifiInfo? = null
        if (isWifi) {
            if (Build.VERSION.SDK_INT >= 29) {
                wifiInfo = caps?.transportInfo as? WifiInfo
            }
            if (wifiInfo == null && wm != null) {
                wifiInfo = try {
                    wm.connectionInfo
                } catch (_: Throwable) {
                    null
                }
            }
        }

        if (isWifi && wifiInfo != null) {
            val rssi = wifiInfo.rssi.let { if (it in -126..-1) it else INVALID_RSSI }
            val pct = if (rssi != INVALID_RSSI) {
                if (Build.VERSION.SDK_INT >= 30 && wm != null) {
                    try {
                        val maxLevel = wm.maxSignalLevel.coerceAtLeast(1)
                        val lvl = wm.calculateSignalLevel(rssi).coerceIn(0, maxLevel)
                        ((lvl * 100f) / maxLevel).roundToInt()
                    } catch (_: Throwable) {
                        ((rssi + 100).coerceIn(0, 55) * 100f / 55f).roundToInt()
                    }
                } else {
                    ((rssi + 100).coerceIn(0, 55) * 100f / 55f).roundToInt()
                }
            } else {
                -1
            }
            val linkMbps = wifiInfo.linkSpeed.takeIf { it > 0 } ?: -1
            val freq = wifiInfo.frequency
            val band = when {
                freq in 2400..2500 -> "2.4G"
                freq in 4900..5924 -> "5G"
                freq in 5925..7125 -> "6G"
                else -> "WiFi"
            }
            return SignalSnapshot(
                connected = true,
                isWifi = true,
                isCellular = false,
                rssiDbm = rssi,
                signalPct = pct,
                linkMbps = linkMbps,
                band = band,
                lowLatencySupported = supported,
                lockHeld = isHeld,
            )
        }

        if (isCellular) {
            val downMbps = caps?.linkDownstreamBandwidthKbps?.let { if (it > 0) it / 1000 else -1 } ?: -1
            return SignalSnapshot(
                connected = hasInternet,
                isWifi = false,
                isCellular = true,
                rssiDbm = INVALID_RSSI,
                signalPct = -1,
                linkMbps = downMbps,
                band = "Seluler",
                lowLatencySupported = supported,
                lockHeld = isHeld,
            )
        }

        return SignalSnapshot(
            connected = hasInternet,
            isWifi = false,
            isCellular = false,
            rssiDbm = INVALID_RSSI,
            signalPct = -1,
            linkMbps = -1,
            band = if (hasInternet) "Net" else "Offline",
            lowLatencySupported = supported,
            lockHeld = isHeld,
        )
    }
}
