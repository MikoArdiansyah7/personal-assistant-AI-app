package com.wakanakinme.aiservise.record

import kotlin.math.abs

/** Aligns audio timestamps onto the video timeline when needed. */
class AvSync {
    private var known = false
    private var shiftUs = 0L

    @Synchronized
    fun known(): Boolean = known

    @Synchronized
    fun shiftUs(): Long = shiftUs

    @Synchronized
    fun onFirstVideo(videoPtsUs: Long, nowUs: Long) {
        if (known) return
        shiftUs = if (abs(videoPtsUs - nowUs) < SAME_CLOCK_US) 0L else videoPtsUs - (nowUs - VIDEO_LATENCY_US)
        known = true
    }

    @Synchronized
    fun reset() {
        known = false
        shiftUs = 0L
    }

    companion object {
        private const val SAME_CLOCK_US = 3_000_000L
        private const val VIDEO_LATENCY_US = 100_000L
    }
}
