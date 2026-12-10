package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.net.TrafficStats
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import com.wakanakinme.aiservise.core.NetMath
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale

/**
 * Download and upload speed and TCP ping monitor. Runs only between start() and stop().
 */
class NetMonitor(
    @Suppress("UNUSED_PARAMETER") context: Context,
    private val prefs: Prefs,
    private val listener: Listener
) {
    class Reading(
        @JvmField val rxBps: Long,
        @JvmField val txBps: Long,
        @JvmField val pingMs: Int,
        @JvmField val note: String
    )

    fun interface Listener {
        fun onReading(r: Reading)
    }

    private val main = Handler(Looper.getMainLooper())
    private var thread: HandlerThread? = null
    private var bg: Handler? = null
    @Volatile
    private var running = false
    private var prevRx = -1L
    private var prevTx = -1L
    private var prevT = 0L
    @Volatile
    private var rxBps = -1L
    @Volatile
    private var txBps = -1L
    @Volatile
    private var ping = -1
    @Volatile
    private var note = ""
    private var cachedKey = ""
    private var cachedAddr: InetSocketAddress? = null
    private var cachedAt = 0L

    fun start() {
        if (running) return
        running = true
        prevRx = -1
        prevTx = -1
        val ht = HandlerThread("wk-net").apply { start() }
        thread = ht
        val h = Handler(ht.looper)
        bg = h
        h.post(speedTask)
        h.post(pingTask)
    }

    fun stop() {
        running = false
        bg?.removeCallbacksAndMessages(null)
        thread?.quitSafely()
        thread = null
        bg = null
    }

    private fun publish() {
        val r = Reading(rxBps, txBps, ping, note)
        main.post { if (running) listener.onReading(r) }
    }

    private val speedTask = object : Runnable {
        override fun run() {
            if (!running) return
            val now = SystemClock.elapsedRealtime()
            var rx = TrafficStats.getTotalRxBytes()
            var tx = TrafficStats.getTotalTxBytes()
            if (rx == TrafficStats.UNSUPPORTED.toLong()) rx = -1
            if (tx == TrafficStats.UNSUPPORTED.toLong()) tx = -1
            if (prevRx >= 0 || prevTx >= 0) {
                rxBps = NetMath.rate(prevRx, rx, now - prevT)
                txBps = NetMath.rate(prevTx, tx, now - prevT)
            }
            prevRx = rx
            prevTx = tx
            prevT = now
            publish()
            val h = bg
            if (running && h != null) h.postDelayed(this, 1000)
        }
    }

    private val pingTask = object : Runnable {
        override fun run() {
            if (!running) return
            measurePing()
            publish()
            val h = bg
            if (running && h != null) h.postDelayed(this, 1500)
        }
    }

    private fun target(): Array<String>? = when (prefs.netTarget()) {
        1 -> arrayOf("8.8.8.8", "443")
        2 -> NetMath.parseTarget(prefs.netHost())
        else -> arrayOf("1.1.1.1", "443")
    }

    private fun resolve(t: Array<String>): InetSocketAddress? {
        val key = "${t[0]}:${t[1]}"
        val now = SystemClock.elapsedRealtime()
        if (key == cachedKey && cachedAddr != null && now - cachedAt < RESOLVE_KEEP_MS) {
            return cachedAddr
        }
        return try {
            val a = InetSocketAddress(InetAddress.getByName(t[0]), t[1].toInt())
            cachedKey = key
            cachedAddr = a
            cachedAt = now
            a
        } catch (_: Exception) {
            cachedAddr = null
            null
        }
    }

    private fun measurePing() {
        val t = target()
        if (t == null) {
            ping = -1
            note = "target salah"
            return
        }
        val addr = resolve(t)
        if (addr == null) {
            ping = -1
            note = if (FirewallVpnService.running) "firewall" else "offline"
            return
        }
        val s = Socket()
        val t0 = System.nanoTime()
        try {
            s.connect(addr, CONNECT_TIMEOUT_MS)
            ping = NetMath.clampPing((System.nanoTime() - t0) / 1_000_000L)
            note = ""
        } catch (e: ConnectException) {
            val m = e.message
            if (m != null && m.lowercase(Locale.ROOT).contains("refused")) {
                ping = NetMath.clampPing((System.nanoTime() - t0) / 1_000_000L)
                note = ""
            } else {
                ping = -1
                note = if (FirewallVpnService.running) "firewall" else "offline"
            }
        } catch (_: Exception) {
            ping = -1
            note = if (FirewallVpnService.running) "firewall" else "offline"
        } finally {
            try {
                s.close()
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 2500
        private const val RESOLVE_KEEP_MS = 60000L
    }
}
