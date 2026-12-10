package com.wakanakinme.aiservise.record

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Turns the raw sound sources (internal capture and/or microphone, both read WITHOUT blocking) into a steady stream
 * of fixed-size PCM chunks with continuous time stamps that follow the wall clock.
 */
class ChunkPacer(
    private val rate: Int,
    private val outCh: Int,
    private var internal: Source?,
    private val mic: Source?
) {
    fun interface Source {
        /** Non-blocking read of interleaved 16-bit samples. Returns SHORTS read (0 = nothing now) or a negative error. */
        fun read(dst: ShortArray, offShorts: Int, lenShorts: Int): Int
    }

    interface Sink {
        /** pcm = CHUNK_FRAMES * outChannels shorts, interleaved. The array is reused after this call returns. */
        fun onChunk(pcm: ShortArray, ptsUs: Long)
        fun onSourceLost(internal: Boolean)
    }

    private val usPerFrame = 1_000_000.0 / rate
    private val ri = ShortArray(RING_CHUNKS * CHUNK_FRAMES * 2)
    private val rm = ShortArray(RING_CHUNKS * CHUNK_FRAMES)
    private val out = ShortArray(CHUNK_FRAMES * outCh)
    private val tmp = ShortArray(CHUNK_FRAMES * 2)

    private var ni = 0
    private var nm = 0
    private var deadI = false
    private var deadM = false
    private var errI = 0
    private var errM = 0
    private var startUs = -1L
    private var anchorUs = 0L
    private var timelineFrames = 0L
    private var anchored = false

    // stats
    private var peakI = 0
    private var peakM = 0
    private var chunksCount = 0
    private var paddedCount = 0
    private var framesI = 0L
    private var framesM = 0L
    private var droppedCount = 0L

    /** Use a fresh internal-sound source after capture restart. Keeps buffered audio. */
    @Synchronized
    fun replaceInternal(fresh: Source?) {
        internal = fresh
        deadI = false
        errI = 0
    }

    fun peakInternal(): Int = peakI
    fun peakMic(): Int = peakM
    fun framesInternal(): Long = framesI
    fun framesMic(): Long = framesM
    fun chunks(): Int = chunksCount
    fun paddedChunks(): Int = paddedCount
    fun droppedFrames(): Long = droppedCount
    fun internalLost(): Boolean = deadI
    fun micLost(): Boolean = deadM

    private fun newestUs(backlog: Int): Long =
        anchorUs + ((timelineFrames + backlog) * usPerFrame).roundToLong()

    /** Call every few milliseconds with the monotonic time in microseconds. Emits every chunk that is due. */
    @Synchronized
    fun poll(nowUs: Long, sink: Sink) {
        if (startUs < 0) startUs = nowUs
        readSources(sink)
        var backlog = backlog()
        if (!anchored) {
            if (backlog > 0) {
                anchorUs = nowUs - (backlog * usPerFrame).roundToLong() - L0_US
                anchored = true
            } else if (nowUs - startUs >= FIRST_WAIT_US) {
                anchorUs = startUs
                anchored = true
            } else {
                return
            }
        }
        for (guard in 0 until 400) {
            backlog = backlog()
            val behind = nowUs - L0_US - newestUs(backlog)
            val aliveI = internal != null && !deadI
            val aliveM = mic != null && !deadM
            val ready = (aliveI || aliveM) &&
                (!aliveI || ni >= CHUNK_FRAMES) &&
                (!aliveM || nm >= CHUNK_FRAMES)
            if (behind < -AHEAD_US) {
                if (backlog >= CHUNK_FRAMES) {
                    discardOneChunk()
                    continue
                }
                break
            }
            if (behind > CATCHUP_US) {
                emit(sink, true)
            } else if (ready) {
                emit(sink, false)
            } else {
                break
            }
        }
    }

    private fun backlog(): Int {
        var b = 0
        if (internal != null && !deadI) b = max(b, ni)
        if (mic != null && !deadM) b = max(b, nm)
        return b
    }

    private fun readSources(sink: Sink) {
        val intSrc = internal
        if (intSrc != null && !deadI) {
            for (k in 0 until 8) {
                val freeShorts = ri.size - ni * 2
                if (freeShorts < 2) break
                val want = min(freeShorts, tmp.size) and 1.inv()
                val n = intSrc.read(tmp, 0, want)
                if (n < 0) {
                    if (++errI >= ERROR_LIMIT) {
                        deadI = true
                        sink.onSourceLost(true)
                    }
                    break
                }
                errI = 0
                if (n == 0) break
                val frames = n / 2
                for (i in 0 until frames * 2) {
                    val a = abs(tmp[i].toInt())
                    if (a > peakI) peakI = a
                }
                System.arraycopy(tmp, 0, ri, ni * 2, frames * 2)
                ni += frames
                framesI += frames
                if (n < want) break
            }
        }
        val micSrc = mic
        if (micSrc != null && !deadM) {
            for (k in 0 until 8) {
                val freeShorts = rm.size - nm
                if (freeShorts < 1) break
                val want = min(freeShorts, tmp.size)
                val n = micSrc.read(tmp, 0, want)
                if (n < 0) {
                    if (++errM >= ERROR_LIMIT) {
                        deadM = true
                        sink.onSourceLost(false)
                    }
                    break
                }
                errM = 0
                if (n == 0) break
                for (i in 0 until n) {
                    val a = abs(tmp[i].toInt())
                    if (a > peakM) peakM = a
                }
                System.arraycopy(tmp, 0, rm, nm, n)
                nm += n
                framesM += n
                if (n < want) break
            }
        }
    }

    private fun discardOneChunk() {
        if (internal != null && !deadI && ni > 0) consumeI(min(ni, CHUNK_FRAMES))
        if (mic != null && !deadM && nm > 0) consumeM(min(nm, CHUNK_FRAMES))
        droppedCount += CHUNK_FRAMES
    }

    private fun consumeI(frames: Int) {
        System.arraycopy(ri, frames * 2, ri, 0, (ni - frames) * 2)
        ni -= frames
    }

    private fun consumeM(frames: Int) {
        System.arraycopy(rm, frames, rm, 0, nm - frames)
        nm -= frames
    }

    private fun emit(sink: Sink, silenceFill: Boolean) {
        out.fill(0)
        var shortChunk = false
        if (internal != null && !deadI) {
            val take = min(ni, CHUNK_FRAMES)
            if (take < CHUNK_FRAMES) shortChunk = true
            if (outCh == 2) {
                System.arraycopy(ri, 0, out, 0, take * 2)
            } else {
                for (i in 0 until take) {
                    out[i] = ((ri[2 * i].toInt() + ri[2 * i + 1].toInt()) / 2).toShort()
                }
            }
            consumeI(take)
        }
        if (mic != null && !deadM) {
            val take = min(nm, CHUNK_FRAMES)
            if (take < CHUNK_FRAMES) shortChunk = true
            if (outCh == 2) {
                for (i in 0 until take) {
                    out[2 * i] = PcmMixer.sat(out[2 * i].toInt() + rm[i].toInt())
                    out[2 * i + 1] = PcmMixer.sat(out[2 * i + 1].toInt() + rm[i].toInt())
                }
            } else {
                for (i in 0 until take) {
                    out[i] = PcmMixer.sat(out[i].toInt() + rm[i].toInt())
                }
            }
            consumeM(take)
        }
        if (silenceFill || shortChunk) paddedCount++
        val pts = anchorUs + (timelineFrames * usPerFrame).roundToLong()
        timelineFrames += CHUNK_FRAMES
        chunksCount++
        sink.onChunk(out, pts)
    }

    companion object {
        const val CHUNK_FRAMES = 1024
        private const val L0_US = 15000L
        private const val CATCHUP_US = 45000L
        private const val AHEAD_US = 70000L
        private const val FIRST_WAIT_US = 250000L
        private const val ERROR_LIMIT = 40
        private const val RING_CHUNKS = 12
    }
}
