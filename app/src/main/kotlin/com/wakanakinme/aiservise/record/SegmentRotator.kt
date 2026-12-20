package com.wakanakinme.aiservise.record

import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executor
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import kotlin.math.max

/**
 * Routes encoded video and audio samples into files and starts a new file when the size limit is reached,
 * without stopping the recording.
 */
class SegmentRotator(
    private val sink: Sink,
    private val hooks: Hooks,
    private val clock: Clock,
    private val bg: Executor,
    private var hasAudio: Boolean,
    private val limit: Long,
    private val margin: Long,
    private val hardCap: Long,
    private val recycler: ((ByteArray) -> Unit)? = null,
) {
    interface Segment {
        @Throws(IOException::class)
        fun write(video: Boolean, data: ByteArray, size: Int, relPtsUs: Long, flags: Int)
        fun finish()
        fun discard()
    }

    fun interface Sink {
        @Throws(IOException::class)
        fun open(index: Int): Segment
    }

    interface Hooks {
        fun requestSyncFrame()
        fun onSegmentStarted(index: Int)
        fun onSizeCap()
        fun onWarning(msg: String)
        fun onFatal(reason: String)
    }

    fun interface Clock {
        fun nowMs(): Long
    }

    private class Sample(
        val video: Boolean,
        val data: ByteArray,
        val size: Int,
        val pts: Long,
        val flags: Int,
        val arrivalMs: Long
    )

    private var videoReady = false
    private var audioReady = false
    private var opened = false
    private var closed = false
    private var failed = false
    private var capReported = false
    private var videoEnded = false
    private var audioEnded = false
    private var syncRequested = false

    private val vq = ArrayDeque<Sample>()
    private val aq = ArrayDeque<Sample>()
    private var lastVideoPts = Long.MIN_VALUE
    private var lastAudioPts = Long.MIN_VALUE
    private var firstArrivalMs = -1L
    private var lastSyncMs = 0L
    private var current: Segment? = null
    private var nextTask: FutureTask<Segment>? = null
    private val finishing = ArrayList<FutureTask<Any?>>()
    private var index = 0
    private var baseUs = 0L
    private var bytes = 0L
    private var droppedAudioCount = 0L

    @Synchronized
    fun videoFormatReady() {
        videoReady = true
        pump()
    }

    @Synchronized
    fun audioFormatReady() {
        audioReady = true
        pump()
    }

    @Synchronized
    fun videoEnded() {
        videoEnded = true
        if (opened && !closed && !failed) drain(false)
    }

    @Synchronized
    fun audioEnded() {
        audioEnded = true
        if (opened && !closed && !failed) drain(false)
    }

    /** The audio side failed: carry on with video only. */
    @Synchronized
    fun dropAudio() {
        if (!hasAudio) return
        hasAudio = false
        clearQueue(aq)
        pump()
    }

    @Synchronized
    fun video(data: ByteArray, size: Int, pts: Long, flags: Int) {
        if (closed || failed) return
        val now = clock.nowMs()
        if (firstArrivalMs < 0) firstArrivalMs = now
        lastVideoPts = max(lastVideoPts, pts)
        vq.addLast(Sample(true, data, size, pts, flags, now))
        pump()
    }

    @Synchronized
    fun audio(data: ByteArray, size: Int, pts: Long, flags: Int) {
        if (closed || failed || !hasAudio) return
        lastAudioPts = max(lastAudioPts, pts)
        aq.addLast(Sample(false, data, size, pts, flags, clock.nowMs()))
        pump()
    }

    @Synchronized
    fun tick() {
        if (closed || failed) return
        val now = clock.nowMs()
        if (!opened && hasAudio && videoReady && !audioReady &&
            firstArrivalMs >= 0 && now - firstArrivalMs > FORMAT_WAIT_MS
        ) {
            hooks.onWarning("Audio tidak menghasilkan suara, rekaman dilanjutkan tanpa audio")
            hasAudio = false
            clearQueue(aq)
        }
        if (syncRequested && now - lastSyncMs >= RESYNC_MS) {
            lastSyncMs = now
            hooks.requestSyncFrame()
        }
        pump()
    }

    @Synchronized
    fun segmentIndex(): Int = index

    @Synchronized
    fun currentBytes(): Long = bytes

    @Synchronized
    fun droppedAudio(): Long = droppedAudioCount

    @Synchronized
    fun finish(timeoutMs: Long) {
        if (closed) return
        videoEnded = true
        audioEnded = true
        try {
            if (!opened && !failed && videoReady && vq.isNotEmpty()) {
                if (hasAudio && !audioReady) {
                    hasAudio = false
                    clearQueue(aq)
                }
                pump()
            }
            if (opened && !failed) drain(true)
        } finally {
            closed = true
            clearQueue(vq)
            clearQueue(aq)
        }
        discardNext()
        current?.let { s ->
            current = null
            if (bytes > 0) s.finish() else s.discard()
        }
        val deadline = clock.nowMs() + timeoutMs
        for (t in finishing) {
            try {
                t.get(max(1L, deadline - clock.nowMs()), TimeUnit.MILLISECONDS)
            } catch (_: Exception) {
            }
        }
        finishing.clear()
    }

    private fun pump() {
        if (closed || failed) return
        if (!opened) {
            if (!videoReady || (hasAudio && !audioReady) || vq.isEmpty()) return
            baseUs = vq.first().pts
            current = try {
                sink.open(0)
            } catch (e: IOException) {
                fatal("Tidak bisa membuat file rekaman: ${e.message}")
                return
            } catch (e: RuntimeException) {
                fatal("Tidak bisa membuat file rekaman: $e")
                return
            }
            opened = true
            bytes = 0
            hooks.onSegmentStarted(0)
        }
        drain(false)
    }

    private fun drain(flushAll: Boolean) {
        val now = clock.nowMs()
        while (!failed) {
            val v = vq.firstOrNull()
            val a = aq.firstOrNull()
            val pick: Sample
            if (v == null && a == null) return
            if (v != null && a != null) {
                pick = if (a.pts < v.pts) a else v
            } else if (v != null) {
                val ok = flushAll || !hasAudio || audioEnded || lastAudioPts >= v.pts || now - v.arrivalMs >= MAX_LAG_MS
                if (!ok) return
                pick = v
            } else {
                val audio = a ?: return
                val ok = flushAll || videoEnded || lastVideoPts >= audio.pts || now - audio.arrivalMs >= MAX_LAG_MS
                if (!ok) return
                pick = audio
            }
            if (pick.video) vq.removeFirst() else aq.removeFirst()
            val ok = process(pick)
            recycle(pick.data)
            if (!ok) return
        }
    }

    private fun clearQueue(q: ArrayDeque<Sample>) {
        while (q.isNotEmpty()) {
            recycle(q.removeFirst().data)
        }
    }

    private fun recycle(data: ByteArray) {
        recycler?.invoke(data)
    }

    private fun process(s: Sample): Boolean {
        if (s.video && (s.flags and FLAG_KEY) != 0 && limit > 0 && bytes + margin >= limit) {
            if (!rotate(s.pts)) return false
        }
        return write(s)
    }

    private fun write(s: Sample): Boolean {
        val seg = current ?: return false
        var rel = s.pts - baseUs
        if (rel < 0) {
            if (!s.video) {
                droppedAudioCount++
                return true
            }
            rel = 0
        }
        try {
            seg.write(s.video, s.data, s.size, rel, s.flags)
        } catch (e: IOException) {
            fatal("Gagal menulis rekaman: ${e.message}")
            return false
        } catch (e: RuntimeException) {
            fatal("Gagal menulis rekaman: $e")
            return false
        }
        bytes += s.size + SAMPLE_OVERHEAD
        if (limit > 0 && !syncRequested && bytes + margin >= limit) {
            syncRequested = true
            lastSyncMs = clock.nowMs()
            hooks.requestSyncFrame()
            prepareNext()
        }
        val capAt = if (limit == 0L) hardCap - margin else hardCap
        if (!capReported && bytes >= capAt) {
            capReported = true
            hooks.onSizeCap()
        }
        return true
    }

    private fun prepareNext() {
        if (nextTask != null) return
        val idx = index + 1
        val task = FutureTask(Callable { sink.open(idx) })
        nextTask = task
        bg.execute(task)
    }

    private fun rotate(boundaryUs: Long): Boolean {
        val next = try {
            if (nextTask == null) prepareNext()
            nextTask!!.get(10, TimeUnit.SECONDS)
        } catch (e: Exception) {
            val c = e.cause ?: e
            fatal("Tidak bisa membuat file berikutnya: ${c.message}")
            return false
        }
        val old = current
        current = next
        nextTask = null
        index++
        baseUs = boundaryUs
        bytes = 0
        syncRequested = false
        val t = FutureTask<Any?>(Callable {
            old?.finish()
            null
        })
        for (i in finishing.indices.reversed()) {
            if (finishing[i].isDone) finishing.removeAt(i)
        }
        finishing.add(t)
        bg.execute(t)
        hooks.onSegmentStarted(index)
        return true
    }

    private fun discardNext() {
        val task = nextTask ?: return
        try {
            task.get(5, TimeUnit.SECONDS)?.discard()
        } catch (_: Exception) {
        }
        nextTask = null
    }

    private fun fatal(reason: String) {
        if (failed) return
        failed = true
        hooks.onFatal(reason)
    }

    companion object {
        const val FLAG_KEY = 1
        const val SAMPLE_OVERHEAD = 24L
        const val MAX_LAG_MS = 1000L
        private const val FORMAT_WAIT_MS = 4000L
        private const val RESYNC_MS = 1500L
    }
}
