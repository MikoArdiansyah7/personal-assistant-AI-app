package com.wakanakinme.aiservise.record

import kotlin.math.abs
import kotlin.math.roundToLong

/** Turns a running frame count into presentation times on the monotonic clock. */
class AudioClock(sampleRate: Int) {
    private val usPerFrame = 1_000_000.0 / sampleRate
    private var anchored = false
    private var baseUs = 0.0
    private var anchorFrame = 0L
    private var lastPts = Long.MIN_VALUE

    fun pts(
        frameIndex: Long,
        nowUs: Long,
        chunkFrames: Long,
        hasTs: Boolean,
        tsFramePos: Long,
        tsNanoUs: Long
    ): Long {
        val cand = if (hasTs) {
            tsNanoUs + (frameIndex - tsFramePos) * usPerFrame
        } else {
            nowUs - chunkFrames * usPerFrame
        }
        if (!anchored) {
            baseUs = cand
            anchorFrame = frameIndex
            anchored = true
        }
        var expected = baseUs + (frameIndex - anchorFrame) * usPerFrame
        val diff = cand - expected
        if (abs(diff) > REANCHOR_US) {
            baseUs = cand - (frameIndex - anchorFrame) * usPerFrame
            expected = cand
        } else {
            baseUs += diff * 0.02
            expected = baseUs + (frameIndex - anchorFrame) * usPerFrame
        }
        var r = expected.roundToLong()
        if (lastPts != Long.MIN_VALUE && r <= lastPts) r = lastPts + 1
        lastPts = r
        return r
    }

    companion object {
        private const val REANCHOR_US = 250_000L
    }
}
