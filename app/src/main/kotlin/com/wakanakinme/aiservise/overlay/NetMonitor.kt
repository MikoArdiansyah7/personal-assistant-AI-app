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
import com.wakanakinme.aiservise.pro.WifiLowLatencyEngine
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Download and upload speed, TCP ping, jitter (±ms), and signal strength monitor.
 * Runs only between start() and stop().
 */
class NetMonitor(
    context: Context,
    private val prefs: Prefs,
    private val listener: Listener
) {
    class Reading @JvmOverloads constructor(
        @JvmField val rxBps: Long,
        @JvmField val txBps: Long,
        @JvmField val pingMs: Int,
        @JvmField val note: String,
        @JvmField val jitterMs: Int = -1,
        @JvmField val rssiDbm: Int = -127,
        @JvmField val signalPct: Int = -1,
        @JvmField val linkMbps: Int = -1,
        @JvmField val band: String = "",
        @JvmField val lowLatencyHeld: Boolean = false,
    )

    fun interface Listener {
        fun onReading(r: Reading)
    }

    private val appCtx = context.applicationContext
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
    private var prevPing = -1
    @Volatile
    private var jitterF = -1f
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
        prevPing = -1
        jitterF = -1f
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
        val sig = WifiLowLatencyEngine.readSignalInfo(appCtx)
        val j = if (jitterF >= 0f) jitterF.roundToInt() else -1
        val r = Reading(
            rxBps = rxBps,
            txBps = txBps,
            pingMs = ping,
            note = note,
            jitterMs = j,
            rssiDbm = sig.rssiDbm,
            signalPct = sig.signalPct,
            linkMbps = sig.linkMbps,
            band = sig.band,
            lowLatencyHeld = sig.lockHeld,
        )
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
            val measured = NetMath.clampPing((System.nanoTime() - t0) / 1_000_000L)
            recordPingSample(measured)
            note = ""
        } catch (e: ConnectException) {
            val m = e.message
            if (m != null && m.lowercase(Locale.ROOT).contains("refused")) {
                val measured = NetMath.clampPing((System.nanoTime() - t0) / 1_000_000L)
                recordPingSample(measured)
                note = ""
            } else {
                ping = -1
                prevPing = -1
                jitterF = -1f
                note = if (FirewallVpnService.running) "firewall" else "offline"
            }
        } catch (_: Exception) {
            ping = -1
            prevPing = -1
            jitterF = -1f
            note = if (FirewallVpnService.running) "firewall" else "offline"
        } finally {
            try {
                s.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun recordPingSample(measured: Int) {
        if (prevPing >= 0) {
            val diff = abs(measured - prevPing).toFloat()
            jitterF = if (jitterF < 0f) diff else (jitterF * 0.75f + diff * 0.25f)
        }
        prevPing = measured
        ping = measured
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 2500
        private const val RESOLVE_KEEP_MS = 60000L
    }
}
