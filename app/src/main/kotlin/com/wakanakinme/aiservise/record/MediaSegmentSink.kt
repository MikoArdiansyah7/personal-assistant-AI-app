package com.wakanakinme.aiservise.record

import android.content.Context
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import com.wakanakinme.aiservise.core.Dbg
import java.io.IOException
import java.nio.ByteBuffer

/** Creates the real MP4 files (one MediaMuxer per file) for the SegmentRotator. */
internal class MediaSegmentSink(
    private val ctx: Context,
    private val folderUri: String,
    private val split: Boolean,
    private val sessionStartMs: Long,
    private val notes: Notes,
    private val indexOffset: Int = 0,
    private val forcePartSuffix: Boolean = false,
) : SegmentRotator.Sink {

    interface Notes {
        fun onWarning(msg: String)
        fun onFileName(index: Int, name: String)
    }

    @Volatile
    private var videoFormat: MediaFormat? = null
    @Volatile
    private var audioFormat: MediaFormat? = null
    private var warnedFallback = false

    fun setVideoFormat(f: MediaFormat?) {
        videoFormat = f
    }

    fun setAudioFormat(f: MediaFormat?) {
        audioFormat = f
    }

    @Throws(IOException::class)
    override fun open(index: Int): SegmentRotator.Segment {
        val vf = videoFormat ?: throw IOException("format video belum ada")
        val globalIdx = indexOffset + index
        val usePart = split || forcePartSuffix || globalIdx > 0
        val name = RecorderMath.fileName(sessionStartMs, globalIdx + 1, usePart)
        val af = audioFormat
        val (doc, m, vt, at) = createMuxer(name, vf, af)
        notes.onFileName(globalIdx, name)
        return Seg(name, vf, doc, m, vt, at)
    }

    @Throws(IOException::class)
    private fun createMuxer(
        name: String,
        vf: MediaFormat,
        af: MediaFormat?,
    ): MuxerHolder {
        val doc = StorageTarget.create(ctx, folderUri, name)
        if (doc.fellBack && !warnedFallback) {
            warnedFallback = true
            notes.onWarning("Folder pilihan tidak bisa dipakai, rekaman disimpan di Movies/${StorageTarget.DEFAULT_DIR}")
        }
        var m: MediaMuxer? = null
        return try {
            m = MediaMuxer(doc.pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val vt = m.addTrack(vf)
            val at = if (af != null) m.addTrack(af) else -1
            MuxerHolder(doc, m, vt, at)
        } catch (e: Exception) {
            try {
                m?.release()
            } catch (_: Exception) {
            }
            StorageTarget.close(doc)
            StorageTarget.delete(ctx, doc)
            throw IOException("Muxer gagal dibuat: ${e.message}")
        }
    }

    private data class MuxerHolder(
        val doc: StorageTarget.Doc,
        val muxer: MediaMuxer,
        val vt: Int,
        val at: Int,
    )

    private class BufferedSample(
        val video: Boolean,
        val data: ByteArray,
        val size: Int,
        val ptsUs: Long,
        val flags: Int,
    )

    private inner class Seg(
        private val name: String,
        private val vf: MediaFormat,
        private var doc: StorageTarget.Doc,
        private var muxer: MediaMuxer,
        private var vt: Int,
        private var at: Int,
    ) : SegmentRotator.Segment {
        private val bi = MediaCodec.BufferInfo()
        private val pending = ArrayList<BufferedSample>()
        private var pendingVideoCount = 0
        private var pendingHasAudio = false

        private var started = false
        private var wroteVideo = false
        private var wroteAudio = false
        private var lastVideoPtsUs = -1L
        private var lastAudioPtsUs = -1L
        private var ended = false

        @Synchronized
        @Throws(IOException::class)
        override fun write(video: Boolean, data: ByteArray, size: Int, relPtsUs: Long, flags: Int) {
            if (ended || size <= 0) return
            if (!video && at < 0) return

            if (started) {
                writeSampleNow(video, data, size, relPtsUs, flags)
                return
            }

            if (at < 0) {
                if (!video) return
                startCurrentMuxer()
                writeSampleNow(true, data, size, relPtsUs, flags)
                return
            }

            pending.add(BufferedSample(video, data.copyOf(size), size, relPtsUs, flags))
            if (video) pendingVideoCount++ else pendingHasAudio = true

            if (pendingVideoCount > 0 && pendingHasAudio) {
                startCurrentMuxer()
                flushPendingLocked()
            } else if (pendingVideoCount >= MAX_PENDING_VIDEO_WITHOUT_AUDIO) {
                switchToVideoOnlyMuxerLocked()
                startCurrentMuxer()
                flushPendingLocked()
            }
        }

        private fun startCurrentMuxer() {
            if (started) return
            try {
                muxer.start()
                started = true
            } catch (e: Exception) {
                throw IOException("Muxer gagal dimulai: ${e.message}")
            }
        }

        private fun flushPendingLocked() {
            for (s in pending) {
                if (!s.video && at < 0) continue
                writeSampleNow(s.video, s.data, s.size, s.ptsUs, s.flags)
            }
            pending.clear()
            pendingVideoCount = 0
            pendingHasAudio = false
        }

        private fun switchToVideoOnlyMuxerLocked() {
            // Release unstarted dual-track muxer (never called start(), so release() won't invoke stop()).
            try {
                muxer.release()
            } catch (_: Throwable) {
            }
            StorageTarget.close(doc)
            StorageTarget.delete(ctx, doc)
            val holder = createMuxer(name, vf, null)
            doc = holder.doc
            muxer = holder.muxer
            vt = holder.vt
            at = -1
        }

        private fun writeSampleNow(
            video: Boolean,
            data: ByteArray,
            size: Int,
            relPtsUs: Long,
            flags: Int,
        ) {
            val basePts = relPtsUs.coerceAtLeast(0L)
            val safePts = if (video) {
                val p = if (lastVideoPtsUs >= 0L && basePts <= lastVideoPtsUs) lastVideoPtsUs + 1L else basePts
                lastVideoPtsUs = p
                p
            } else {
                val p = if (lastAudioPtsUs >= 0L && basePts <= lastAudioPtsUs) lastAudioPtsUs + 1L else basePts
                lastAudioPtsUs = p
                p
            }
            bi.set(0, size, safePts, flags and MediaCodec.BUFFER_FLAG_KEY_FRAME)
            try {
                muxer.writeSampleData(if (video) vt else at, ByteBuffer.wrap(data, 0, size), bi)
                if (video) wroteVideo = true else wroteAudio = true
            } catch (e: IllegalStateException) {
                throw IOException(e.message)
            } catch (e: IllegalArgumentException) {
                throw IOException(e.message)
            }
        }

        @Synchronized
        override fun finish() {
            if (ended) return
            ended = true

            if (!started) {
                if (pendingVideoCount > 0) {
                    try {
                        switchToVideoOnlyMuxerLocked()
                        startCurrentMuxer()
                        flushPendingLocked()
                    } catch (t: Throwable) {
                        Dbg.d("rec", "video-only fallback: $t")
                        pending.clear()
                    }
                } else {
                    pending.clear()
                }
            } else {
                pending.clear()
            }

            val allTracksWritten = started && wroteVideo && (at < 0 || wroteAudio)
            var stoppedCleanly = false
            if (allTracksWritten) {
                try {
                    muxer.stop()
                    stoppedCleanly = true
                } catch (t: Throwable) {
                    Dbg.d("rec", "muxer.stop: $t")
                }
            } else if (started) {
                Dbg.d("rec", "muxer skip stop: wroteVideo=$wroteVideo wroteAudio=$wroteAudio at=$at")
            }

            // Only call release() when unstarted or after stop() succeeded; if stop() failed, release()
            // could trigger MPEG4Writer::Track::stop() a second time on some Android versions.
            try {
                if (!started || stoppedCleanly) {
                    muxer.release()
                }
            } catch (_: Throwable) {
            }
            StorageTarget.close(doc)
            if (allTracksWritten && stoppedCleanly) {
                StorageTarget.publish(ctx, doc)
            } else {
                StorageTarget.delete(ctx, doc)
            }
        }

        @Synchronized
        override fun discard() {
            if (ended) return
            ended = true
            pending.clear()
            pendingVideoCount = 0
            pendingHasAudio = false
            val allTracksWritten = started && wroteVideo && (at < 0 || wroteAudio)
            var stoppedCleanly = false
            if (allTracksWritten) {
                try {
                    muxer.stop()
                    stoppedCleanly = true
                } catch (_: Throwable) {
                }
            }
            try {
                if (!started || stoppedCleanly) {
                    muxer.release()
                }
            } catch (_: Throwable) {
            }
            StorageTarget.close(doc)
            StorageTarget.delete(ctx, doc)
        }
    }

    companion object {
        private const val MAX_PENDING_VIDEO_WITHOUT_AUDIO = 90
    }
}
