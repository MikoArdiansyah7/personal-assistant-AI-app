package com.wakanakinme.aiservise.record

import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executor
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.math.max

/**
 * Routes encoded video and audio samples into files and starts a new file when the size limit is reached,
 * without stopping the recording.
 *
 * Uses a dedicated background writer thread (`wk-rec-mux`) so synchronous `MediaMuxer.writeSampleData()`
 * flash I/O and segment rotation never block `wk-rec-video` (`MediaCodec.dequeueOutputBuffer()`).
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
        val arrivalMs: Long,
    )

    private val lock = ReentrantLock()
    private val cond = lock.newCondition()

    // State guarded by lock
    private var videoReady = false
    private var audioReady = false
    private var opened = false
    private var closed = false
    @Volatile
    private var failed = false
    private var videoEnded = false
    private var audioEnded = false
    private var finishRequested = false
    private var finishDeadlineMs = 0L
    private var syncRequested = false
    private var lastSyncMs = 0L

    private val vq = ArrayDeque<Sample>()
    private val aq = ArrayDeque<Sample>()
    private var lastVideoPts = Long.MIN_VALUE
    private var lastAudioPts = Long.MIN_VALUE
    private var firstArrivalMs = -1L

    // State owned exclusively by wk-rec-mux thread (volatile for reporting reads)
    private var current: Segment? = null
    private var nextTask: FutureTask<Segment>? = null
    private val finishing = ArrayList<FutureTask<Any?>>()
    private var capReported = false
    private var baseUs = 0L

    @Volatile
    private var index = 0
    @Volatile
    private var bytes = 0L
    @Volatile
    private var droppedAudioCount = 0L
    @Volatile
    private var maxWriteMs = 0L
    @Volatile
    private var maxVideoQueueDepth = 0

    private val worker = Thread({ workerLoop() }, "wk-rec-mux").apply {
        isDaemon = true
        start()
    }

    fun videoFormatReady() {
        lock.lock()
        try {
            videoReady = true
            cond.signalAll()
        } finally {
            lock.unlock()
        }
    }

    fun audioFormatReady() {
        lock.lock()
        try {
            audioReady = true
            cond.signalAll()
        } finally {
            lock.unlock()
        }
    }

    fun videoEnded() {
        lock.lock()
        try {
            videoEnded = true
            cond.signalAll()
        } finally {
            lock.unlock()
        }
    }

    fun audioEnded() {
        lock.lock()
        try {
            audioEnded = true
            cond.signalAll()
        } finally {
            lock.unlock()
        }
    }

    /** The audio side failed: carry on with video only. */
    fun dropAudio() {
        lock.lock()
        try {
            if (!hasAudio) return
            hasAudio = false
            clearQueueLocked(aq)
            cond.signalAll()
        } finally {
            lock.unlock()
        }
    }

    fun video(data: ByteArray, size: Int, pts: Long, flags: Int) {
        var accepted = false
        lock.lock()
        try {
            if (closed || failed || finishRequested) return
            // Safety backpressure only during extreme storage stall (> ~7s buffered at 60 fps)
            while (vq.size >= MAX_VIDEO_QUEUE && !closed && !failed && !finishRequested) {
                try {
                    cond.await(20L, TimeUnit.MILLISECONDS)
                } catch (_: InterruptedException) {
                    break
                }
            }
            if (closed || failed || finishRequested) return
            val now = clock.nowMs()
            if (firstArrivalMs < 0) firstArrivalMs = now
            lastVideoPts = max(lastVideoPts, pts)
            vq.addLast(Sample(true, data, size, pts, flags, now))
            val depth = vq.size
            if (depth > maxVideoQueueDepth) maxVideoQueueDepth = depth
            accepted = true
            cond.signal()
        } finally {
            lock.unlock()
            if (!accepted) recycle(data)
        }
    }

    fun audio(data: ByteArray, size: Int, pts: Long, flags: Int) {
        var accepted = false
        lock.lock()
        try {
            if (closed || failed || finishRequested || !hasAudio) return
            while (aq.size >= MAX_AUDIO_QUEUE && !closed && !failed && !finishRequested && hasAudio) {
                try {
                    cond.await(20L, TimeUnit.MILLISECONDS)
                } catch (_: InterruptedException) {
                    break
                }
            }
            if (closed || failed || finishRequested || !hasAudio) return
            lastAudioPts = max(lastAudioPts, pts)
            aq.addLast(Sample(false, data, size, pts, flags, clock.nowMs()))
            accepted = true
            cond.signal()
        } finally {
            lock.unlock()
            if (!accepted) recycle(data)
        }
    }

    fun tick() {
        lock.lock()
        try {
            if (closed || failed) return
            cond.signal()
        } finally {
            lock.unlock()
        }
    }

    fun segmentIndex(): Int = index

    fun currentBytes(): Long = bytes

    fun droppedAudio(): Long = droppedAudioCount

    fun maxWriteMs(): Long = maxWriteMs

    fun maxVideoQueue(): Int = maxVideoQueueDepth

    fun finish(timeoutMs: Long) {
        val alreadyClosed: Boolean
        lock.lock()
        try {
            alreadyClosed = closed
            if (!alreadyClosed) {
                videoEnded = true
                audioEnded = true
                finishRequested = true
                finishDeadlineMs = clock.nowMs() + timeoutMs
                cond.signalAll()
            }
        } finally {
            lock.unlock()
        }
        if (alreadyClosed) return
        try {
            worker.join(timeoutMs + 2000L)
        } catch (_: InterruptedException) {
        }
        lock.lock()
        try {
            closed = true
            clearQueueLocked(vq)
            clearQueueLocked(aq)
            cond.signalAll()
        } finally {
            lock.unlock()
        }
    }

    private fun workerLoop() {
        try {
            while (!failed) {
                var actionOpen0 = false
                var openBaseUs = 0L
                var pick: Sample? = null
                var shouldExit = false
                var warnAudioTimeout = false
                var needSyncFrame = false

                lock.lock()
                try {
                    while (!failed) {
                        val now = clock.nowMs()
                        if (!opened && hasAudio && videoReady && !audioReady &&
                            firstArrivalMs >= 0 && now - firstArrivalMs > FORMAT_WAIT_MS
                        ) {
                            warnAudioTimeout = true
                            hasAudio = false
                            clearQueueLocked(aq)
                        }
                        if (syncRequested && now - lastSyncMs >= RESYNC_MS) {
                            lastSyncMs = now
                            needSyncFrame = true
                        }
                        if (warnAudioTimeout || needSyncFrame) break

                        if (!opened) {
                            if (finishRequested) {
                                if (videoReady && vq.isNotEmpty()) {
                                    if (hasAudio && !audioReady) {
                                        hasAudio = false
                                        clearQueueLocked(aq)
                                    }
                                    openBaseUs = vq.first().pts
                                    actionOpen0 = true
                                } else {
                                    shouldExit = true
                                }
                                break
                            }
                            if (videoReady && (!hasAudio || audioReady) && vq.isNotEmpty()) {
                                openBaseUs = vq.first().pts
                                actionOpen0 = true
                                break
                            }
                            cond.await(200L, TimeUnit.MILLISECONDS)
                            continue
                        }

                        val v = vq.firstOrNull()
                        val a = aq.firstOrNull()
                        val flushAll = finishRequested || (videoEnded && audioEnded)
                        if (v != null && a != null) {
                            pick = if (a.pts < v.pts) a else v
                        } else if (v != null) {
                            val ok = flushAll || !hasAudio || audioEnded || lastAudioPts >= v.pts || now - v.arrivalMs >= MAX_LAG_MS
                            if (ok) pick = v
                        } else if (a != null) {
                            val ok = flushAll || videoEnded || lastVideoPts >= a.pts || now - a.arrivalMs >= MAX_LAG_MS
                            if (ok) pick = a
                        }

                        if (pick != null) {
                            if (pick.video) {
                                vq.removeFirst()
                                if (vq.size == MAX_VIDEO_QUEUE - 1) cond.signalAll()
                            } else {
                                aq.removeFirst()
                                if (aq.size == MAX_AUDIO_QUEUE - 1) cond.signalAll()
                            }
                            break
                        }

                        if (finishRequested) {
                            shouldExit = true
                            break
                        }
                        cond.await(200L, TimeUnit.MILLISECONDS)
                    }
                } finally {
                    lock.unlock()
                }

                if (warnAudioTimeout) {
                    hooks.onWarning("Audio tidak menghasilkan suara, rekaman dilanjutkan tanpa audio")
                }
                if (needSyncFrame) {
                    hooks.requestSyncFrame()
                }
                if (actionOpen0) {
                    val seg = try {
                        sink.open(0)
                    } catch (e: IOException) {
                        fatal("Tidak bisa membuat file rekaman: ${e.message}")
                        break
                    } catch (e: RuntimeException) {
                        fatal("Tidak bisa membuat file rekaman: $e")
                        break
                    }
                    current = seg
                    baseUs = openBaseUs
                    bytes = 0L
                    lock.lock()
                    try {
                        opened = true
                    } finally {
                        lock.unlock()
                    }
                    hooks.onSegmentStarted(0)
                    continue
                }
                val sample = pick
                if (sample != null) {
                    val t0 = clock.nowMs()
                    val ok = process(sample)
                    val dt = clock.nowMs() - t0
                    if (dt > maxWriteMs) maxWriteMs = dt
                    recycle(sample.data)
                    if (!ok) break
                    continue
                }
                if (shouldExit) break
            }
        } catch (_: InterruptedException) {
        } finally {
            lock.lock()
            try {
                closed = true
                clearQueueLocked(vq)
                clearQueueLocked(aq)
                cond.signalAll()
            } finally {
                lock.unlock()
            }
            discardNext()
            current?.let { s ->
                current = null
                if (bytes > 0) s.finish() else s.discard()
            }
            val deadline = if (finishDeadlineMs > 0L) finishDeadlineMs else clock.nowMs() + 5000L
            for (t in finishing) {
                try {
                    t.get(max(1L, deadline - clock.nowMs()), TimeUnit.MILLISECONDS)
                } catch (_: Exception) {
                }
            }
            finishing.clear()
        }
    }

    private fun clearQueueLocked(q: ArrayDeque<Sample>) {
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
        val newBytes = bytes + s.size + SAMPLE_OVERHEAD
        bytes = newBytes
        if (limit > 0 && !syncRequested && newBytes + margin >= limit) {
            lock.lock()
            try {
                syncRequested = true
                lastSyncMs = clock.nowMs()
            } finally {
                lock.unlock()
            }
            hooks.requestSyncFrame()
            prepareNext()
        }
        val capAt = if (limit == 0L) hardCap - margin else hardCap
        if (!capReported && newBytes >= capAt) {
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
        bytes = 0L
        lock.lock()
        try {
            syncRequested = false
        } finally {
            lock.unlock()
        }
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
        lock.lock()
        try {
            cond.signalAll()
        } finally {
            lock.unlock()
        }
        hooks.onFatal(reason)
    }

    companion object {
        const val FLAG_KEY = 1
        const val SAMPLE_OVERHEAD = 24L
        const val MAX_LAG_MS = 1000L
        private const val FORMAT_WAIT_MS = 4000L
        private const val RESYNC_MS = 1500L
        private const val MAX_VIDEO_QUEUE = 450
        private const val MAX_AUDIO_QUEUE = 600
    }
}
