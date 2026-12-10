package com.wakanakinme.aiservise.fps

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList

/** Holds the latest FPS state and a short history for the dashboard graph. Listeners run on the main thread. */
object FpsRepository {
    fun interface Listener {
        fun onFpsState(s: FpsState)
    }

    private val LISTENERS = CopyOnWriteArrayList<Listener>()
    private val MAIN = Handler(Looper.getMainLooper())
    private val HIST = FloatArray(48)
    private var histCount = 0

    @Volatile
    private var current = FpsState.of(FpsState.IDLE, 0f, "", "")

    @JvmStatic
    fun get(): FpsState = current

    @JvmStatic
    fun addListener(l: Listener) {
        LISTENERS.addIfAbsent(l)
    }

    @JvmStatic
    fun removeListener(l: Listener) {
        LISTENERS.remove(l)
    }

    @JvmStatic
    fun post(s: FpsState) {
        current = s
        synchronized(HIST) {
            if (s.ok()) {
                if (histCount == HIST.size) {
                    System.arraycopy(HIST, 1, HIST, 0, HIST.size - 1)
                    histCount--
                }
                HIST[histCount++] = s.fps
            } else if (s.kind != FpsState.WARMING) {
                histCount = 0
            }
        }
        MAIN.post {
            for (l in LISTENERS) l.onFpsState(s)
        }
    }

    @JvmStatic
    fun history(): FloatArray = synchronized(HIST) {
        HIST.copyOf(histCount)
    }
}
