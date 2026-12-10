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
    private val notes: Notes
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
        val name = RecorderMath.fileName(sessionStartMs, index + 1, split)
        val doc = StorageTarget.create(ctx, folderUri, name)
        if (doc.fellBack && !warnedFallback) {
            warnedFallback = true
            notes.onWarning("Folder pilihan tidak bisa dipakai, rekaman disimpan di Movies/${StorageTarget.DEFAULT_DIR}")
        }
        var m: MediaMuxer? = null
        return try {
            m = MediaMuxer(doc.pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val vt = m.addTrack(vf)
            val af = audioFormat
            val at = if (af != null) m.addTrack(af) else -1
            m.start()
            notes.onFileName(index, name)
            Seg(m, vt, at, doc)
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

    private inner class Seg(
        private val muxer: MediaMuxer,
        private val vt: Int,
        private val at: Int,
        private val doc: StorageTarget.Doc
    ) : SegmentRotator.Segment {
        private val bi = MediaCodec.BufferInfo()
        private var wrote = false
        private var ended = false

        @Throws(IOException::class)
        override fun write(video: Boolean, data: ByteArray, size: Int, relPtsUs: Long, flags: Int) {
            if (!video && at < 0) return
            bi.set(0, size, relPtsUs, flags and MediaCodec.BUFFER_FLAG_KEY_FRAME)
            try {
                muxer.writeSampleData(if (video) vt else at, ByteBuffer.wrap(data, 0, size), bi)
                wrote = true
            } catch (e: IllegalStateException) {
                throw IOException(e.message)
            } catch (e: IllegalArgumentException) {
                throw IOException(e.message)
            }
        }

        override fun finish() {
            if (ended) return
            ended = true
            try {
                muxer.stop()
            } catch (t: Throwable) {
                Dbg.d("rec", "muxer.stop: $t")
            }
            try {
                muxer.release()
            } catch (_: Throwable) {
            }
            StorageTarget.close(doc)
            if (wrote) StorageTarget.publish(ctx, doc) else StorageTarget.delete(ctx, doc)
        }

        override fun discard() {
            if (ended) return
            ended = true
            try {
                muxer.release()
            } catch (_: Throwable) {
            }
            StorageTarget.close(doc)
            StorageTarget.delete(ctx, doc)
        }
    }
}
