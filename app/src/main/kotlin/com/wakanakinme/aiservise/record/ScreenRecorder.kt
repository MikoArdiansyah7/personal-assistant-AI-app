package com.wakanakinme.aiservise.record

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.fps.ForegroundTracker
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TreeMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min

/**
 * The recording engine: MediaProjection -> VirtualDisplay -> video encoder (surface input), plus an audio thread
 * (internal sound and/or microphone -> AAC), both feeding the SegmentRotator which writes the MP4 files.
 */
internal class ScreenRecorder(
    context: Context,
    private val cfg: RecorderConfig,
    private val mpm: MediaProjectionManager,
    private val resultCode: Int,
    private val resultData: Intent,
    private val listener: Listener,
    private var preProjection: MediaProjection? = null,
    private val allowMic: Boolean = true,
    private var onCaptureReady: (() -> Unit)? = null,
) : SegmentRotator.Hooks, MediaSegmentSink.Notes {

    interface Listener {
        fun onSegment(index: Int, name: String)
        fun onWarning(msg: String)
        fun onStopped(reason: String?, error: Boolean, report: String)
        fun ensureForeground()
        fun isForegroundInAm(): Boolean
        fun foregroundSnapshot(): String
    }

    private class PendingAudioSample(
        val data: ByteArray,
        val size: Int,
        val ptsUs: Long
    )

    /** Lightweight bounded ByteArray pool to prevent per-frame GC pauses at 60-120 fps. */
    private class SamplePool(private val maxPooled: Int = 24) {
        private val buckets = ArrayDeque<ByteArray>()

        @Synchronized
        fun acquire(minSize: Int): ByteArray {
            for (i in buckets.indices) {
                val b = buckets[i]
                if (b.size >= minSize) {
                    buckets.removeAt(i)
                    return b
                }
            }
            val alloc = if (minSize <= 4096) 4096 else ((minSize + 4095) and 4095.inv())
            return ByteArray(alloc)
        }

        @Synchronized
        fun release(buf: ByteArray) {
            if (buf.size > 4 * 1024 * 1024 || buckets.size >= maxPooled) return
            buckets.addLast(buf)
        }

        @Synchronized
        fun clear() {
            buckets.clear()
        }
    }

    private class RecSource(private val rec: AudioRecord) : ChunkPacer.Source {
        override fun read(dst: ShortArray, offShorts: Int, lenShorts: Int): Int = try {
            rec.read(dst, offShorts, lenShorts, AudioRecord.READ_NON_BLOCKING)
        } catch (_: Throwable) {
            -1
        }
    }

    private val ctx = context.applicationContext
    @Volatile
    private var projection: MediaProjection? = null
    private val projLog = ArrayList<String>()
    @Volatile
    private var failReport = ""
    private val main = Handler(Looper.getMainLooper())
    private val stopping = AtomicBoolean(false)
    private val bg: ExecutorService = Executors.newCachedThreadPool()
    private val names = ConcurrentHashMap<Int, String>()
    private val clock = SegmentRotator.Clock { SystemClock.elapsedRealtime() }

    @Volatile private var vEnc: MediaCodec? = null
    @Volatile private var aEnc: MediaCodec? = null
    @Volatile private var inSurface: Surface? = null
    @Volatile private var captureSurface: Surface? = null
    @Volatile private var cfrPacer: CfrSurfacePacer? = null
    @Volatile
    private var vd: VirtualDisplay? = null
    @Volatile
    private var lastFrameMs = 0L
    @Volatile
    private var lastRecreateMs = 0L
    private val resuming = AtomicBoolean(false)
    private val orientationSwitching = AtomicBoolean(false)
    private var resumeCount = 0
    private var recreateCount = 0
    private var rotationCount = 0
    private var displayEvents = 0
    @Volatile private var dpi = 0
    @Volatile private var currentIsLandscape = false
    private var displayListener: DisplayManager.DisplayListener? = null

    @Volatile
    private var internalRec: AudioRecord? = null
    private var micRec: AudioRecord? = null
    @Volatile private var rot: SegmentRotator? = null
    @Volatile private var sink: MediaSegmentSink? = null
    @Volatile private var cachedAudioFormat: MediaFormat? = null
    @Volatile private var audioActive = false
    private var segIndexOffset = 0
    private val samplePool = SamplePool(64)
    private var vThread: Thread? = null
    private var aThread: Thread? = null
    private var monitor: HandlerThread? = null
    private var monH: Handler? = null

    @Volatile
    private var audioStop = false
    @Volatile
    private var audioEos = false
    @Volatile
    private var firstSegment = false
    @Volatile
    private var videoEosDeadline = Long.MAX_VALUE
    private var startedMs = 0L
    private var startedElapsed = 0L
    @Volatile
    private var summaryText = ""
    @Volatile private var outW = 0
    @Volatile private var outH = 0
    @Volatile private var outFps = 0
    @Volatile private var outCodec = 0
    private val avSync = AvSync()
    private val warnings = ArrayList<String>()
    @Volatile
    private var videoSamples = 0L
    @Volatile
    private var audioChunks = 0L
    @Volatile
    private var maxVideoGapMs = 0L
    @Volatile
    private var lastVideoSampleMs = 0L
    @Volatile
    private var activeVideoMs = 0L
    @Volatile
    private var activeVideoFrames = 0L
    @Volatile
    private var lastMuxWriteMs = 0L
    @Volatile
    private var lastMuxQueueDepth = 0
    @Volatile
    private var availableEncodersLine = ""
    @Volatile
    private var lastFreeCheckMs = 0L
    @Volatile
    private var pacerRef: ChunkPacer? = null
    private var encoderLine = ""
    private var audioNote = ""
    @Volatile
    private var internalWanted = false
    @Volatile
    private var micWanted = false
    private val pendingAudio = ArrayList<PendingAudioSample>()
    @Volatile
    private var hasPendingAudio = false

    fun failureReport(): String = failReport
    fun summary(): String = summaryText

    fun currentFileBytes(): Long = rot?.currentBytes() ?: 0L

    private fun projLog(s: String) {
        Dbg.d(TAG, "proyeksi: $s")
        synchronized(projLog) { projLog.add(s) }
    }

    private fun warn(msg: String) {
        synchronized(warnings) { warnings.add(msg) }
        listener.onWarning(msg)
    }

    @Suppress("DEPRECATION")
    fun start() {
        startedMs = System.currentTimeMillis()
        startedElapsed = SystemClock.elapsedRealtime()
        try {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val dm = DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(dm)

            val free = StorageTarget.freeBytes(ctx, cfg.folderUri)
            if (free >= 0 && free < 200L * RecorderMath.MIB) {
                throw IOException("Penyimpanan hampir penuh (sisa ${RecorderMath.formatSize(free)}). Kosongkan dulu.")
            }
            if (cfg.folderUri.isNotEmpty() && !StorageTarget.treeUsable(ctx, cfg.folderUri)) {
                warn("Izin folder pilihan hilang, rekaman disimpan di Movies/${StorageTarget.DEFAULT_DIR}")
            }

            startVideo(dm.widthPixels, dm.heightPixels)
            currentIsLandscape = outW > outH
            lastFreeCheckMs = startedElapsed

            var audio = false
            if (cfg.audioOn) {
                audio = try {
                    prepareAudioEncoder()
                } catch (t: Throwable) {
                    Dbg.d(TAG, "prepareAudio: $t")
                    warn("Audio tidak bisa disiapkan, merekam tanpa suara")
                    false
                }
            } else {
                audioNote = "audio dimatikan"
            }

            val limit = if (cfg.splitOn) RecorderMath.splitBytes(cfg.splitMb) else 0L
            val segSink = MediaSegmentSink(ctx, cfg.folderUri, cfg.splitOn, startedMs, this)
            sink = segSink
            rot = SegmentRotator(
                segSink,
                this,
                clock,
                bg,
                audio,
                limit,
                RecorderMath.rotateMargin(cfg.bytesPerSecond()),
                RecorderMath.HARD_CAP_BYTES,
                recycler = { buf -> samplePool.release(buf) },
            )

            val ht = HandlerThread("wk-rec-mon").apply { start() }
            monitor = ht
            monH = Handler(ht.looper).also { it.postDelayed(monitorTask, 3000) }

            vThread = Thread(videoLoop, "wk-rec-video").apply { start() }

            dpi = dm.densityDpi
            acquireProjectionAndDisplay(dpi)
            if (stopping.get()) {
                try {
                    vd?.release()
                } catch (_: Throwable) {
                }
            }
            watchDisplay()
            monH?.postDelayed(frameWatch, 3000)

            if (audio) {
                audio = createAudioSources()
                audioActive = audio
                if (audio) {
                    aThread = Thread(audioLoop, "wk-rec-audio").apply { start() }
                } else {
                    cachedAudioFormat = null
                    segSink.setAudioFormat(null)
                    rot?.dropAudio()
                    try {
                        aEnc?.release()
                    } catch (_: Throwable) {
                    }
                    aEnc = null
                }
            }

            updateSummaryText(audio)
            Dbg.d(
                TAG,
                "mulai: $summaryText" + if (cfg.splitOn) " · potong tiap ${cfg.splitMb} MB" else ""
            )
            onCaptureReady?.also { cb ->
                onCaptureReady = null
                try {
                    cb.invoke()
                } catch (_: Throwable) {
                }
            }
        } catch (t: Throwable) {
            onCaptureReady = null
            stopping.set(true)
            teardown(null, error = true, silent = true)
            failReport = buildReport("Gagal memulai: $t", true)
            if (t is Exception) throw t
            throw RuntimeException(t)
        }
    }

    private fun acquireProjectionAndDisplay(dpi: Int) {
        val attempts = if (Build.VERSION.SDK_INT >= 34) 1 else 3
        var last: SecurityException? = null
        val t0 = SystemClock.elapsedRealtime()
        var currentProj: MediaProjection? = preProjection.also { preProjection = null }
        var registeredProj: MediaProjection? = null

        for (i in 1..attempts) {
            if (stopping.get()) throw IOException("Dihentikan sebelum layar virtual dibuat")
            if (i > 1 || currentProj == null) {
                try {
                    Thread.sleep(if (i == 1) 150L else 220L)
                } catch (_: InterruptedException) {
                }
            }
            var p: MediaProjection? = null
            try {
                p = currentProj ?: mpm.getMediaProjection(resultCode, resultData)
                    ?: throw IOException("Izin perekaman layar tidak berlaku (hasil izin kosong)")
                currentProj = p
                projection = p
                if (registeredProj !== p) {
                    registeredProj = p
                    p.registerCallback(object : MediaProjection.Callback() {
                        override fun onStop() {
                            projLog("sistem menghentikan proyeksi (onStop); aplikasi di depan: ${fgApp()}; ${listener.foregroundSnapshot()}")
                            if (projection === p && !stopping.get()) {
                                resumeCapture("Android menghentikan proyeksi layar")
                            }
                        }
                    }, main)
                }
                val targetSurface = captureSurface ?: inSurface
                val v = p.createVirtualDisplay(
                    "WakanaRec",
                    outW,
                    outH,
                    dpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    targetSurface,
                    null,
                    null
                ) ?: throw IOException("Layar virtual gagal dibuat")
                vd = v
                lastFrameMs = SystemClock.elapsedRealtime()
                projLog("percobaan $i berhasil, ${SystemClock.elapsedRealtime() - t0} ms setelah persiapan selesai")
                return
            } catch (e: SecurityException) {
                last = e
                projLog("percobaan $i gagal: ${e.message} | ${listener.foregroundSnapshot()}")
                val isTokenDead = (e.message ?: "").contains("invalid media projection", ignoreCase = true)
                if (i == attempts || isTokenDead) {
                    projection = null
                    currentProj = null
                    registeredProj = null
                    try {
                        p?.stop()
                    } catch (_: Throwable) {
                    }
                } else {
                    listener.ensureForeground()
                }
            }
        }
        throw last!!
    }

    private fun audioLabel(): String {
        if (internalRec != null && micRec != null) return "audio internal + mik"
        return if (internalRec != null) "audio internal" else "audio mik"
    }

    private fun updateSummaryText(hasAudio: Boolean) {
        val modeTag = if (cfrPacer != null) " (CFR GL)" else " (Langsung)"
        summaryText = "$outW×$outH · $outFps fps$modeTag · ${RecorderMath.codecName(outCodec)} · " +
            "${cfg.videoKbps / 1000} Mbps" +
            if (hasAudio) " · ${audioLabel()}" else " · tanpa audio"
    }

    private fun startVideo(nativeW: Int, nativeH: Int, silentWarnings: Boolean = false) {
        val order = if (cfg.codec == RecorderMath.CODEC_H264) {
            intArrayOf(RecorderMath.CODEC_H264)
        } else {
            intArrayOf(cfg.codec, RecorderMath.CODEC_H264)
        }
        var lastErr = "tidak ada encoder yang cocok"
        for (codec in order) {
            val info = EncoderProbe.probe(codec)
            if (!info.supported) {
                lastErr = "${RecorderMath.codecName(codec)} tidak didukung HP ini"
                continue
            }
            if (availableEncodersLine.isEmpty()) {
                availableEncodersLine = info.availableEncoders
            }
            // Legacy OMX.* encoders (especially OMX.MTK.VIDEO.ENCODER.AVC) internally operate on 16x16
            // macroblocks and suffer stride/crop overhead on non-16-aligned sizes like 1230x540.
            // Modern Codec2 (c2.*) encoders keep their native 2/4 px alignment first for sharpness.
            val isLegacyOmx = info.name.startsWith("OMX.", ignoreCase = true)
            val alignCandidates = if (isLegacyOmx || max(info.alignW, info.alignH) >= 16) {
                intArrayOf(max(16, info.alignW), max(2, info.alignW)).distinct().toIntArray()
            } else {
                intArrayOf(max(2, info.alignW), 16)
            }
            for ((alignIdx, alignBase) in alignCandidates.withIndex()) {
                var fps = cfg.fps
                val aw = max(alignBase, info.alignW)
                val ah = max(alignBase, info.alignH)
                var sz = RecorderMath.planSize(
                    nativeW, nativeH, cfg.sizeMode, cfg.sizeShort, cfg.customW, cfg.customH,
                    aw, ah, info.minW, info.maxW, info.minH, info.maxH
                )
                val wanted = sz
                // Try the user's exact requested fps/size directly once when CTS sizeAndRate() is
                // overly conservative (common on tall 20:9 displays like 1080x2400 @ 60 fps).
                if (!info.sizeAndRate(sz.w, sz.h, fps) && alignIdx == 0) {
                    for (level in 2 downTo 0) {
                        val err = tryVideo(info, codec, sz, fps, level)
                        if (err == null) {
                            finishVideoStart(codec, sz, fps, wanted, silentWarnings)
                            return
                        }
                        lastErr = err
                    }
                }
                while (!info.sizeAndRate(sz.w, sz.h, fps) && fps > min(30, cfg.fps)) {
                    fps = lowerFps(fps)
                }
                var steps = 0
                while (!info.sizeAndRate(sz.w, sz.h, fps) && steps++ < 10) {
                    val shorter = (min(sz.w, sz.h) * 0.8).toInt()
                    if (shorter < 240) break
                    sz = RecorderMath.planSize(
                        nativeW, nativeH, RecorderMath.SIZE_PRESET, shorter, 0, 0,
                        aw, ah, info.minW, info.maxW, info.minH, info.maxH
                    )
                }
                while (!info.sizeAndRate(sz.w, sz.h, fps) && fps > 15) {
                    fps = lowerFps(fps)
                }
                val startLevel = if (alignIdx == 0) 2 else 1
                for (level in startLevel downTo 0) {
                    val err = tryVideo(info, codec, sz, fps, level)
                    if (err == null) {
                        finishVideoStart(codec, sz, fps, wanted, silentWarnings)
                        return
                    }
                    lastErr = err
                }
            }
        }
        throw IOException("Encoder video gagal dibuat: $lastErr")
    }

    private fun finishVideoStart(
        codec: Int,
        sz: RecorderMath.Size,
        fps: Int,
        wanted: RecorderMath.Size,
        silentWarnings: Boolean,
    ) {
        outW = sz.w
        outH = sz.h
        outFps = fps
        outCodec = codec
        val rawSurface = inSurface
        if (rawSurface != null) {
            if (cfg.cfrGlEnabled) {
                val pacer = CfrSurfacePacer(
                    encoderSurface = rawSurface,
                    width = sz.w,
                    height = sz.h,
                    targetFps = fps,
                    onFramePaced = { lastFrameMs = SystemClock.elapsedRealtime() },
                )
                if (pacer.start() && pacer.inputSurface != null) {
                    cfrPacer = pacer
                    captureSurface = pacer.inputSurface
                    encoderLine += " [CFR GL $fps fps]"
                    Dbg.d(TAG, "CFR GL aktif: $fps fps (${sz.w}x${sz.h})")
                } else {
                    cfrPacer = null
                    captureSurface = rawSurface
                    Dbg.d(TAG, "CFR fallback ke inputSurface langsung")
                }
            } else {
                cfrPacer = null
                captureSurface = rawSurface
                encoderLine += " [Langsung tanpa GL]"
                Dbg.d(TAG, "Mode langsung zero-copy aktif: $fps fps (${sz.w}x${sz.h})")
            }
        }
        if (!silentWarnings) {
            if (codec != cfg.codec) {
                warn("${RecorderMath.codecName(cfg.codec)} tidak bisa dipakai, memakai H.264")
            }
            if (fps != cfg.fps) {
                warn("Frame rate diturunkan ke $fps fps (batas encoder untuk ukuran ini)")
            }
            if (sz.w != wanted.w || sz.h != wanted.h) {
                warn("Ukuran video diperkecil ke $sz (batas encoder)")
            }
        }
    }

    private fun tryVideo(
        info: EncoderProbe.Info,
        codec: Int,
        sz: RecorderMath.Size,
        fps: Int,
        level: Int
    ): String? {
        var enc: MediaCodec? = null
        return try {
            val f = MediaFormat.createVideoFormat(RecorderMath.mime(codec), sz.w, sz.h)
            f.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            val bps = (cfg.videoKbps * 1000).coerceIn(info.minBps, info.maxBps)
            f.setInteger(MediaFormat.KEY_BIT_RATE, bps)
            f.setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            if (level >= 1) {
                // Do NOT set KEY_MAX_FPS_TO_ENCODER in Direct mode: GraphicBufferSource uses strict
                // minInterval gating that drops jittery 60 fps YouTube/Cloud Gaming frames and 3:2
                // pulldown frames on 90/120 Hz screens, dragging recordings down to 30-48 fps.
                if (!cfg.cfrGlEnabled) {
                    // Use 1s idle repeat instead of 100ms so static frames don't burn GPU/CPU.
                    f.setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 1_000_000L)
                }
                if (info.vbr) {
                    f.setInteger(
                        MediaFormat.KEY_BITRATE_MODE,
                        MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR
                    )
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    f.setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
                }
            }
            if (level >= 2 && fps > 60) {
                if (Build.VERSION.SDK_INT >= 23) {
                    // Only request realtime priority/operating rate for high-speed >60 fps capture.
                    // At <=60 fps, forcing KEY_PRIORITY=0 / higher operating rate can starve concurrent
                    // hardware video decoders (YouTube/Cloud Gaming) and trigger VPU thermal caps (~50 fps).
                    f.setInteger(MediaFormat.KEY_PRIORITY, 0)
                    f.setInteger(MediaFormat.KEY_OPERATING_RATE, fps)
                }
            }
            enc = MediaCodec.createByCodecName(info.name)
            enc.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val s = enc.createInputSurface()
            enc.start()
            vEnc = enc
            inSurface = s
            val modeLabel = if (cfg.cfrGlEnabled) "CFR GL" else "langsung"
            encoderLine = "${info.name}${if (info.hardware) " (hardware)" else " (software)"}, $sz, $fps fps ($modeLabel), ${RecorderMath.codecName(codec)}, ${bps / 1000} kbps, tingkat $level"
            Dbg.d(TAG, "encoder $encoderLine")
            null
        } catch (t: Throwable) {
            Dbg.d(TAG, "encoder ${info.name} level $level gagal: $t")
            try {
                enc?.release()
            } catch (_: Throwable) {
            }
            t.message ?: t.toString()
        }
    }

    private fun prepareAudioEncoder(): Boolean {
        if (ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            warn("Izin mikrofon belum diberikan, merekam tanpa suara")
            return false
        }
        val rate = cfg.sampleRate
        return try {
            val af = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, cfg.channels).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, cfg.audioKbps * 1000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, CHUNK * cfg.channels * 2 * 4)
            }
            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(af, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            aEnc = codec
            true
        } catch (t: Throwable) {
            Dbg.d(TAG, "encoder audio gagal: $t")
            try {
                aEnc?.release()
            } catch (_: Throwable) {
            }
            aEnc = null
            warn("Encoder audio gagal dibuat, merekam tanpa suara")
            false
        }
    }

    private fun createAudioSources(): Boolean {
        val rate = cfg.sampleRate
        var wantInternal = cfg.usesInternal()
        val wantMic = cfg.usesMic()
        if (wantInternal && Build.VERSION.SDK_INT < 29) {
            warn("Audio internal butuh Android 10 ke atas; di Android ini yang bisa direkam hanya mikrofon")
            wantInternal = false
        }
        internalWanted = wantInternal
        micWanted = wantMic
        if (wantInternal) internalRec = buildInternal(rate)
        if (wantMic) micRec = buildMic(rate)
        if (wantInternal && internalRec == null) {
            warn(
                "Audio internal tidak bisa dipakai di HP ini" +
                    if (micRec != null) ", hanya mikrofon yang direkam" else ", merekam tanpa suara"
            )
        }
        if (wantMic && micRec == null) {
            warn(
                "Mikrofon tidak bisa dipakai" +
                    if (internalRec != null) ", hanya audio internal yang direkam" else ", merekam tanpa suara"
            )
        }
        if (internalRec == null && micRec == null) {
            audioNote = "tanpa audio (sumber tidak bisa dibuat)"
            return false
        }
        return true
    }

    private fun buildInternal(rate: Int): AudioRecord? {
        val pj = projection ?: return null
        if (Build.VERSION.SDK_INT < 29) return null
        return try {
            val minBuf = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            ApiCompat.internalCapture(pj, rate, max(minBuf * 2, CHUNK * 4 * 8))
        } catch (t: Throwable) {
            Dbg.d(TAG, "audio internal gagal: $t")
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun buildMic(rate: Int): AudioRecord? = try {
        val minBuf = AudioRecord.getMinBufferSize(
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val r = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            max(minBuf * 2, CHUNK * 2 * 8)
        )
        if (r.state != AudioRecord.STATE_INITIALIZED) {
            r.release()
            null
        } else {
            r
        }
    } catch (t: Throwable) {
        Dbg.d(TAG, "mikrofon gagal: $t")
        null
    }

    private fun releaseRecorders() {
        val a = internalRec
        val m = micRec
        internalRec = null
        micRec = null
        if (a != null) {
            try { a.stop() } catch (_: Throwable) {}
            try { a.release() } catch (_: Throwable) {}
        }
        if (m != null) {
            try { m.stop() } catch (_: Throwable) {}
            try { m.release() } catch (_: Throwable) {}
        }
    }

    private val videoLoop = Runnable {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_MORE_FAVORABLE)
        } catch (_: Throwable) {
        }
        val bi = MediaCodec.BufferInfo()
        val enc = vEnc ?: return@Runnable
        val r = rot ?: return@Runnable
        val s = sink ?: return@Runnable
        var lastTickMs = SystemClock.elapsedRealtime()
        try {
            while (true) {
                val i = enc.dequeueOutputBuffer(bi, 25000)
                if (i == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastTickMs >= 400L) {
                        lastTickMs = now
                        r.tick()
                    }
                    if (now > videoEosDeadline) break
                    continue
                }
                if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    s.setVideoFormat(enc.outputFormat)
                    r.videoFormatReady()
                    continue
                }
                if (i < 0) continue
                val out = enc.getOutputBuffer(i)
                val eos = (bi.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                if ((bi.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bi.size > 0 && out != null) {
                    out.position(bi.offset)
                    out.limit(bi.offset + bi.size)
                    val pooled = samplePool.acquire(bi.size)
                    out.get(pooled, 0, bi.size)
                    videoSamples++
                    val sampleNow = SystemClock.elapsedRealtime()
                    val prevSample = lastVideoSampleMs
                    if (prevSample > 0L && !orientationSwitching.get()) {
                        val gap = sampleNow - prevSample
                        if (gap in 1L..999L) {
                            activeVideoMs += gap
                            activeVideoFrames++
                        }
                        if (sampleNow - startedElapsed > 2000L && gap > maxVideoGapMs) {
                            maxVideoGapMs = gap
                        }
                    }
                    lastVideoSampleMs = sampleNow
                    lastFrameMs = sampleNow
                    if (!avSync.known()) avSync.onFirstVideo(bi.presentationTimeUs, System.nanoTime() / 1000)
                    r.video(pooled, bi.size, bi.presentationTimeUs, bi.flags)
                }
                enc.releaseOutputBuffer(i, false)
                if (eos) break
            }
        } catch (t: Throwable) {
            if (!stopping.get() && !orientationSwitching.get()) {
                Dbg.d(TAG, "video loop: $t")
                stop("Encoder video berhenti: ${t.message}", true)
            }
        } finally {
            r.videoEnded()
        }
    }

    private val audioLoop = Runnable {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        } catch (_: Throwable) {
        }
        val ch = cfg.channels
        val rate = cfg.sampleRate
        val bytes = ByteArray(ChunkPacer.CHUNK_FRAMES * ch * 2)
        val bi = MediaCodec.BufferInfo()
        var lastPts = 0L
        val chunkUs = ChunkPacer.CHUNK_FRAMES * 1_000_000L / rate
        var lastTickMs = SystemClock.elapsedRealtime()
        val pacer = ChunkPacer(
            rate,
            ch,
            internalRec?.let { RecSource(it) },
            micRec?.let { RecSource(it) }
        )
        pacerRef = pacer
        val pacerSink = object : ChunkPacer.Sink {
            override fun onChunk(pcm: ShortArray, ptsUs: Long) {
                PcmMixer.toBytesLE(pcm, ChunkPacer.CHUNK_FRAMES * ch, bytes)
                lastPts = ptsUs
                audioChunks++
                feedAudio(bytes, ChunkPacer.CHUNK_FRAMES * ch * 2, ptsUs, 0, bi)
            }

            override fun onSourceLost(internal: Boolean) {
                warn("${if (internal) "Audio internal" else "Mikrofon"} berhenti memberi suara; bagian berikutnya direkam sunyi")
            }
        }
        try {
            internalRec?.startRecording()
            micRec?.startRecording()
            while (!audioStop) {
                pacer.poll(System.nanoTime() / 1000, pacerSink)
                drainAudio(bi)
                if (hasPendingAudio) flushPendingAudio()
                val now = SystemClock.elapsedRealtime()
                if (now - lastTickMs >= 500L) {
                    lastTickMs = now
                    rot?.tick()
                }
                try {
                    Thread.sleep(16)
                } catch (_: InterruptedException) {
                }
            }
            pacer.poll(System.nanoTime() / 1000, pacerSink)
            feedAudio(bytes, 0, lastPts + chunkUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM, bi)
            val deadline = SystemClock.elapsedRealtime() + 2000
            while (!audioEos && SystemClock.elapsedRealtime() < deadline) {
                drainAudio(bi)
                if (hasPendingAudio) flushPendingAudio()
                try {
                    Thread.sleep(8)
                } catch (_: InterruptedException) {
                }
            }
            drainAudio(bi)
            if (hasPendingAudio) flushPendingAudio()
        } catch (t: Throwable) {
            if (!stopping.get()) {
                Dbg.d(TAG, "audio loop: $t")
                warn("Audio berhenti (${t.message}), video dilanjutkan")
                audioActive = false
                cachedAudioFormat = null
                sink?.setAudioFormat(null)
                rot?.dropAudio()
            }
        } finally {
            rot?.audioEnded()
            releaseRecorders()
        }
    }

    private fun feedAudio(bytes: ByteArray, size: Int, pts: Long, flags: Int, bi: MediaCodec.BufferInfo) {
        val enc = aEnc ?: return
        for (tries in 0 until 3) {
            val idx = enc.dequeueInputBuffer(30000)
            if (idx >= 0) {
                val ib = enc.getInputBuffer(idx)
                if (ib != null) {
                    ib.clear()
                    if (size > 0) ib.put(bytes, 0, size)
                    enc.queueInputBuffer(idx, 0, size, pts, flags)
                }
                return
            }
            drainAudio(bi)
        }
        Dbg.d(TAG, "audio: satu potong dibuang karena encoder penuh")
    }

    private fun drainAudio(bi: MediaCodec.BufferInfo) {
        val enc = aEnc ?: return
        while (true) {
            val i = enc.dequeueOutputBuffer(bi, 0)
            if (i == MediaCodec.INFO_TRY_AGAIN_LATER) return
            if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val fmt = enc.outputFormat
                cachedAudioFormat = fmt
                sink?.setAudioFormat(fmt)
                rot?.audioFormatReady()
                continue
            }
            if (i < 0) continue
            val out = enc.getOutputBuffer(i)
            if ((bi.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bi.size > 0 && out != null) {
                out.position(bi.offset)
                out.limit(bi.offset + bi.size)
                val pooled = samplePool.acquire(bi.size)
                out.get(pooled, 0, bi.size)
                synchronized(pendingAudio) {
                    pendingAudio.add(PendingAudioSample(pooled, bi.size, bi.presentationTimeUs))
                    hasPendingAudio = true
                }
            }
            if ((bi.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) audioEos = true
            enc.releaseOutputBuffer(i, false)
        }
    }

    private fun flushPendingAudio() {
        if (orientationSwitching.get()) return
        val r = rot ?: return
        synchronized(pendingAudio) {
            if (pendingAudio.isEmpty()) {
                hasPendingAudio = false
                return
            }
            if (!avSync.known()) {
                while (pendingAudio.size > 250) {
                    samplePool.release(pendingAudio.removeAt(0).data)
                }
                hasPendingAudio = pendingAudio.isNotEmpty()
                return
            }
            val shift = avSync.shiftUs()
            for (a in pendingAudio) {
                r.audio(a.data, a.size, a.ptsUs + shift, 0)
            }
            pendingAudio.clear()
            hasPendingAudio = false
        }
    }

    private fun clearPendingAudio() {
        synchronized(pendingAudio) {
            for (a in pendingAudio) {
                samplePool.release(a.data)
            }
            pendingAudio.clear()
            hasPendingAudio = false
        }
    }

    private val monitorTask = object : Runnable {
        override fun run() {
            if (stopping.get()) return
            val now = SystemClock.elapsedRealtime()
            // Avoid hammering slow SAF/StatFs binder IPC every 5s during gameplay.
            if (now - lastFreeCheckMs >= 20_000L) {
                lastFreeCheckMs = now
                val free = StorageTarget.freeBytes(ctx, cfg.folderUri)
                if (free >= 0 && free < 120L * RecorderMath.MIB) {
                    stop("Penyimpanan hampir penuh. Rekaman dihentikan dan disimpan.", false)
                    return
                }
            }
            if (!firstSegment && !orientationSwitching.get() && now - startedElapsed > 10000) {
                stop("Encoder tidak menghasilkan gambar. Coba ganti pengodean video atau ukuran.", true)
                return
            }
            monH?.postDelayed(this, 4000)
        }
    }

    private val frameWatch = object : Runnable {
        override fun run() {
            if (stopping.get()) return
            val now = SystemClock.elapsedRealtime()
            val idleStallMs = if (firstSegment) 12000L else 5000L
            if (!orientationSwitching.get() &&
                now - lastFrameMs > idleStallMs &&
                now - lastRecreateMs > idleStallMs &&
                !resuming.get()
            ) {
                lastRecreateMs = now
                recreateDisplay()
            }
            if (!stopping.get()) monH?.postDelayed(this, 2500)
        }
    }

    private fun recreateDisplay() {
        if (recreateCount < 10) projLog("tidak ada gambar baru terlalu lama; aplikasi di depan: ${fgApp()}")
        val p = projection
        if (p == null || Build.VERSION.SDK_INT >= 34) return
        if (!resuming.compareAndSet(false, true)) return
        try {
            listener.ensureForeground()
            recreateCount++
            try {
                vd?.release()
            } catch (_: Throwable) {
            }
            vd = p.createVirtualDisplay(
                "WakanaRec",
                outW,
                outH,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                captureSurface ?: inSurface,
                null,
                null
            )
            if (recreateCount <= 10) projLog("layar virtual dibuat ulang ($recreateCount)")
        } catch (e: SecurityException) {
            projLog("membuat ulang layar virtual ditolak: ${e.message}")
            resuming.set(false)
            resumeCapture("proyeksi tidak valid")
            return
        } catch (t: Throwable) {
            projLog("membuat ulang layar virtual gagal: $t")
        }
        resuming.set(false)
    }

    private fun resumeCapture(why: String) {
        if (stopping.get()) return
        if (Build.VERSION.SDK_INT >= 34 || resumeCount >= MAX_RESUMES) {
            stop(
                why + if (Build.VERSION.SDK_INT >= 34) "" else " (sudah dilanjutkan $MAX_RESUMES kali)",
                false
            )
            return
        }
        if (!resuming.compareAndSet(false, true)) return
        Thread({
            try {
                resumeCount++
                projLog("melanjutkan ke-$resumeCount: $why")
                warn("Android menghentikan perekaman layar ($why). Dilanjutkan otomatis.")
                listener.ensureForeground()
                projLog("setelah ensureForeground: ${listener.foregroundSnapshot()}")
                val oldVd = vd
                vd = null
                try { oldVd?.release() } catch (_: Throwable) {}
                val oldP = projection
                projection = null
                try { oldP?.stop() } catch (_: Throwable) {}
                acquireProjectionAndDisplay(dpi)
                relinkInternalAudio()
            } catch (t: Throwable) {
                projLog("gagal melanjutkan: $t | ${listener.foregroundSnapshot()}")
                val msg = (t.message ?: t.toString())
                val fgsDropped = (msg.contains("foreground service", ignoreCase = true) ||
                    msg.contains("MEDIA_PROJECTION", ignoreCase = true)) && !listener.isForegroundInAm()
                val userMsg = if (fgsDropped) {
                    "Sistem HP (${Build.MANUFACTURER}) mencabut layanan latar depan perekam saat pindah dari aplikasi ($msg). Buka Pengaturan perekam → Atur izin latar belakang HP."
                } else {
                    "Android menghentikan izin rekam layar dan perekaman tidak bisa dilanjutkan ($msg)"
                }
                stop(userMsg, true)
            } finally {
                resuming.set(false)
            }
        }, "wk-rec-resume").start()
    }

    private fun relinkInternalAudio() {
        val pc = pacerRef ?: return
        if (!internalWanted) return
        val fresh = buildInternal(cfg.sampleRate)
        if (fresh == null) {
            warn("Audio internal tidak bisa disambung lagi; bagian berikutnya sunyi")
            return
        }
        try {
            fresh.startRecording()
        } catch (t: Throwable) {
            try { fresh.release() } catch (_: Throwable) {}
            warn("Audio internal tidak bisa disambung lagi: ${t.message}")
            return
        }
        val old = internalRec
        internalRec = fresh
        pc.replaceInternal(RecSource(fresh))
        if (old != null) {
            try { old.stop() } catch (_: Throwable) {}
            try { old.release() } catch (_: Throwable) {}
        }
        projLog("audio internal disambung ulang")
    }

    private val orientationCheckTask = Runnable {
        if (stopping.get() || orientationSwitching.get() || resuming.get()) return@Runnable
        val vDisplay = vd ?: return@Runnable
        if (projection == null) return@Runnable
        @Suppress("DEPRECATION")
        val dm = DisplayMetrics()
        try {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
        } catch (_: Throwable) {
            return@Runnable
        }
        val newW = dm.widthPixels
        val newH = dm.heightPixels
        val newDpi = dm.densityDpi
        if (newW <= 0 || newH <= 0) return@Runnable
        val newLand = newW > newH
        val curLand = outW > outH
        if (newLand == curLand && newLand == currentIsLandscape) return@Runnable
        if (newLand == curLand) {
            currentIsLandscape = newLand
            return@Runnable
        }
        switchOrientation(vDisplay, newW, newH, newDpi)
    }

    /**
     * Seamlessly switches portrait <-> landscape capture resolution so rotating mid-recording
     * produces crisp native-orientation video instead of a blurry letterboxed image.
     * Reuses the active MediaProjection & VirtualDisplay via resize() + setSurface() so it
     * works reliably on Android 8 through Android 16 (including API 34+ single-VD rules).
     */
    private fun switchOrientation(vDisplay: VirtualDisplay, newW: Int, newH: Int, newDpi: Int) {
        if (stopping.get() || !orientationSwitching.compareAndSet(false, true)) return
        val oldW = outW
        val oldH = outH
        try {
            projLog("rotasi orientasi: ${oldW}x${oldH} -> ${newW}x${newH}")
            // Detach VirtualDisplay momentarily without releasing it (keeps MediaProjection alive).
            try {
                vDisplay.surface = null
            } catch (_: Throwable) {
            }

            val oldPacer = cfrPacer
            cfrPacer = null
            try { oldPacer?.stop() } catch (_: Throwable) {}

            val oldEnc = vEnc
            val oldIn = inSurface
            val oldCap = captureSurface
            val oldRot = rot
            val oldVThread = vThread

            // Drain and finish the previous orientation segment cleanly.
            videoEosDeadline = SystemClock.elapsedRealtime() + 1800L
            try { oldEnc?.signalEndOfInputStream() } catch (_: Throwable) {}
            joinThread(oldVThread, 2200L)

            val prevSegIdx = oldRot?.segmentIndex() ?: 0
            oldRot?.let {
                if (it.maxWriteMs() > lastMuxWriteMs) lastMuxWriteMs = it.maxWriteMs()
                if (it.maxVideoQueue() > lastMuxQueueDepth) lastMuxQueueDepth = it.maxVideoQueue()
            }
            try {
                oldRot?.finish(8000L)
            } catch (t: Throwable) {
                Dbg.d(TAG, "rotasi finish lama: $t")
            }
            oldRot?.let {
                if (it.maxWriteMs() > lastMuxWriteMs) lastMuxWriteMs = it.maxWriteMs()
                if (it.maxVideoQueue() > lastMuxQueueDepth) lastMuxQueueDepth = it.maxVideoQueue()
            }
            lastVideoSampleMs = 0L
            segIndexOffset += prevSegIdx + 1

            try { oldEnc?.stop() } catch (_: Throwable) {}
            try { oldEnc?.release() } catch (_: Throwable) {}
            vEnc = null
            if (oldCap != null && oldCap !== oldIn) {
                try { oldCap.release() } catch (_: Throwable) {}
            }
            captureSurface = null
            try { oldIn?.release() } catch (_: Throwable) {}
            inSurface = null

            if (stopping.get()) return

            // Reset A/V sync timeline for the new video encoder instance.
            avSync.reset()
            clearPendingAudio()

            // Create fresh hardware encoder + surface sized for the new orientation.
            startVideo(newW, newH, silentWarnings = true)
            dpi = newDpi
            currentIsLandscape = outW > outH

            val keepAudio = audioActive && aEnc != null && cachedAudioFormat != null
            val limit = if (cfg.splitOn) RecorderMath.splitBytes(cfg.splitMb) else 0L
            val newSink = MediaSegmentSink(
                ctx = ctx,
                folderUri = cfg.folderUri,
                split = cfg.splitOn,
                sessionStartMs = startedMs,
                notes = this,
                indexOffset = segIndexOffset,
                forcePartSuffix = true,
            )
            if (keepAudio) {
                newSink.setAudioFormat(cachedAudioFormat)
            }
            val newRot = SegmentRotator(
                newSink,
                this,
                clock,
                bg,
                keepAudio,
                limit,
                RecorderMath.rotateMargin(cfg.bytesPerSecond()),
                RecorderMath.HARD_CAP_BYTES,
                recycler = { buf -> samplePool.release(buf) },
            )
            if (keepAudio) {
                newRot.audioFormatReady()
            }
            sink = newSink
            rot = newRot
            videoEosDeadline = Long.MAX_VALUE
            vThread = Thread(videoLoop, "wk-rec-video").apply { start() }

            val targetSurface = captureSurface ?: inSurface
            vDisplay.resize(outW, outH, newDpi)
            vDisplay.surface = targetSurface
            lastFrameMs = SystemClock.elapsedRealtime()
            rotationCount++
            updateSummaryText(keepAudio)
            requestSyncFrame()
            projLog("rotasi selesai -> ${outW}x${outH} (bagian #${segIndexOffset + 1})")
        } catch (t: Throwable) {
            Dbg.d(TAG, "rotasi orientasi gagal: $t")
            projLog("rotasi orientasi gagal: $t")
            if (!stopping.get()) {
                stop("Gagal menyesuaikan orientasi layar saat merekam: ${t.message}", true)
            }
        } finally {
            orientationSwitching.set(false)
        }
    }

    private fun watchDisplay() {
        try {
            val dmgr = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
            val dl = object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(id: Int) {}
                override fun onDisplayRemoved(id: Int) {}
                override fun onDisplayChanged(id: Int) {
                    if (id != Display.DEFAULT_DISPLAY || stopping.get()) return
                    monH?.let { h ->
                        h.removeCallbacks(orientationCheckTask)
                        h.postDelayed(orientationCheckTask, 350L)
                    }
                    if (displayEvents < 12) {
                        displayEvents++
                        try {
                            val d = dmgr.getDisplay(id)
                            projLog(
                                "layar berubah: rotasi ${d.rotation}, ${String.format(Locale.US, "%.0f", d.refreshRate)} Hz"
                            )
                        } catch (_: Throwable) {
                        }
                    }
                }
            }
            displayListener = dl
            dmgr.registerDisplayListener(dl, main)
        } catch (_: Throwable) {
        }
    }

    override fun requestSyncFrame() {
        try {
            val e = vEnc ?: return
            val b = Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) }
            e.setParameters(b)
        } catch (_: Throwable) {
        }
    }

    override fun onSegmentStarted(index: Int) {
        val globalIdx = segIndexOffset + index
        if (globalIdx == 0) firstSegment = true
        listener.onSegment(globalIdx, names[globalIdx] ?: "")
    }

    override fun onSizeCap() {
        stop(
            "Satu file sudah 4000 MB (batas file MP4). Nyalakan \"File baru otomatis\" agar rekaman lanjut ke file berikutnya.",
            false
        )
    }

    override fun onWarning(msg: String) {
        warn(msg)
    }

    override fun onFatal(reason: String) {
        stop(reason, true)
    }

    override fun onFileName(index: Int, name: String) {
        names[index] = name
    }

    fun stop(reason: String?, error: Boolean) {
        if (!stopping.compareAndSet(false, true)) return
        Thread({ teardown(reason, error, silent = false) }, "wk-rec-stop").start()
    }

    private fun joinThread(t: Thread?, ms: Long) {
        if (t == null) return
        try {
            t.join(ms)
        } catch (_: InterruptedException) {
        }
    }

    private fun teardown(reason: String?, error: Boolean, silent: Boolean) {
        Dbg.d(TAG, "berhenti: $reason")
        audioStop = true
        joinThread(aThread, 4000)
        try {
            displayListener?.let {
                (ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)?.unregisterDisplayListener(it)
            }
        } catch (_: Throwable) {
        }
        val v0 = vd
        vd = null
        try { v0?.release() } catch (_: Throwable) {}
        val pacer = cfrPacer
        cfrPacer = null
        try { pacer?.stop() } catch (_: Throwable) {}
        videoEosDeadline = SystemClock.elapsedRealtime() + 6000
        try { vEnc?.signalEndOfInputStream() } catch (_: Throwable) {}
        joinThread(vThread, 7000)
        try {
            rot?.finish(25000)
        } catch (t: Throwable) {
            Dbg.d(TAG, "finish: $t")
        }
        rot?.let {
            if (it.maxWriteMs() > lastMuxWriteMs) lastMuxWriteMs = it.maxWriteMs()
            if (it.maxVideoQueue() > lastMuxQueueDepth) lastMuxQueueDepth = it.maxVideoQueue()
        }
        try { vEnc?.stop() } catch (_: Throwable) {}
        try { vEnc?.release() } catch (_: Throwable) {}
        try { aEnc?.stop() } catch (_: Throwable) {}
        try { aEnc?.release() } catch (_: Throwable) {}
        val cs = captureSurface
        captureSurface = null
        if (cs != null && cs !== inSurface) {
            try { cs.release() } catch (_: Throwable) {}
        }
        try { inSurface?.release() } catch (_: Throwable) {}
        releaseRecorders()
        val prePj = preProjection
        preProjection = null
        try { prePj?.stop() } catch (_: Throwable) {}
        val pj = projection
        projection = null
        try { pj?.stop() } catch (_: Throwable) {}
        try { monitor?.quit() } catch (_: Throwable) {}
        clearPendingAudio()
        samplePool.clear()
        bg.shutdown()
        val rep = buildReport(reason, error)
        Dbg.d(TAG, rep.replace('\n', '|'))
        if (!silent) listener.onStopped(reason, error, rep)
    }

    private fun audioReportLine(): String {
        val pc = pacerRef ?: return audioNote.ifEmpty { "tanpa audio" }
        val sb = StringBuilder()
        if (internalWanted) {
            sb.append("internal: ")
            if (pc.framesInternal() == 0L) {
                sb.append("tidak ada data")
            } else {
                sb.append(
                    String.format(
                        Locale.US,
                        "%d frame, puncak %d%%",
                        pc.framesInternal(),
                        pc.peakInternal() * 100 / 32767
                    )
                )
            }
            if (pc.internalLost()) sb.append(" (berhenti di tengah)")
            if (pc.framesInternal() > 0 && pc.peakInternal() == 0) {
                sb.append(" SUNYI: aplikasi yang direkam mungkin melarang perekaman suaranya, atau memang tidak ada suara")
            }
        }
        if (micWanted) {
            if (sb.isNotEmpty()) sb.append("; ")
            sb.append("mikrofon: ")
            if (pc.framesMic() == 0L) {
                sb.append("tidak ada data")
            } else {
                sb.append(
                    String.format(
                        Locale.US,
                        "%d frame, puncak %d%%",
                        pc.framesMic(),
                        pc.peakMic() * 100 / 32767
                    )
                )
            }
            if (pc.micLost()) sb.append(" (berhenti di tengah)")
        }
        sb.append(
            String.format(
                Locale.US,
                "; %d potongan audio (%d diisi hening, %d frame dibuang)",
                pc.chunks(),
                pc.paddedChunks(),
                pc.droppedFrames()
            )
        )
        return sb.toString()
    }

    private fun buildReport(reason: String?, error: Boolean): String = buildString {
        val secs = max(0L, (SystemClock.elapsedRealtime() - startedElapsed) / 1000)
        append("Laporan rekaman ")
            .append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(startedMs)))
            .append('\n')
        append("HP: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            .append(", Android ").append(Build.VERSION.RELEASE)
            .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
        val sizeStr = when (cfg.sizeMode) {
            RecorderMath.SIZE_NATIVE -> "ukuran asli"
            RecorderMath.SIZE_CUSTOM -> "kustom ${cfg.customW}x${cfg.customH}"
            else -> "${cfg.sizeShort}p"
        }
        append("Pengaturan: ").append(sizeStr)
            .append(", ").append(cfg.fps).append(" fps, ")
            .append(RecorderMath.codecName(cfg.codec)).append(", ")
            .append(cfg.videoKbps).append(" kbps; audio ")
            .append(
                if (cfg.audioOn) {
                    "${RecorderText.sourceLabel(cfg.audioSource)} ${cfg.audioKbps} kbps ${cfg.sampleRate} Hz ${if (cfg.channels == 1) "mono" else "stereo"}"
                } else {
                    "mati"
                }
            )
            .append("; file baru otomatis ")
            .append(if (cfg.splitOn) "${cfg.splitMb} MB" else "mati")
            .append('\n')
        synchronized(projLog) {
            for (s in projLog) append("Proyeksi: ").append(s).append('\n')
        }
        append("Layanan: ").append(listener.foregroundSnapshot()).append('\n')
        append("Pemulihan: dilanjutkan ").append(resumeCount)
            .append(" kali, layar virtual dibuat ulang ").append(recreateCount)
            .append(" kali, adaptasi rotasi ").append(rotationCount).append(" kali\n")
        append("Encoder video: ").append(encoderLine.ifEmpty { "belum dibuat" }).append('\n')
        if (availableEncodersLine.isNotEmpty()) {
            append("Encoder tersedia: ").append(availableEncodersLine).append('\n')
        }
        append("Audio: ").append(audioReportLine()).append('\n')
        val avgFpsNote = if (secs > 0L && videoSamples > 0L) {
            val totalAvg = videoSamples.toDouble() / secs.toDouble()
            if (activeVideoMs >= 1000L && activeVideoFrames > 0L) {
                val activeAvg = activeVideoFrames.toDouble() / (activeVideoMs.toDouble() / 1000.0)
                String.format(Locale.US, " (~%.1f fps total, ~%.1f fps aktif)", totalAvg, activeAvg)
            } else {
                String.format(Locale.US, " (~%.1f fps rata-rata)", totalAvg)
            }
        } else {
            ""
        }
        append("Durasi sekitar ").append(secs).append(" detik; sampel video ")
            .append(videoSamples).append(avgFpsNote).append('\n')
        append("Jalur tulis (async mux): jeda frame maks ").append(maxVideoGapMs)
            .append(" ms, tulis mux maks ").append(lastMuxWriteMs)
            .append(" ms, antrean video maks ").append(lastMuxQueueDepth).append('\n')
        val prefs = Prefs.get(ctx)
        val activeFlags = buildList {
            if (prefs.overlayEnabled()) add("bola")
            if (prefs.islandEnabled()) add("island")
            if (prefs.hud1Enabled()) add("hud1")
            if (prefs.hud2Enabled()) add("hud2")
            if (prefs.hud3Enabled()) add("hud3")
            if (prefs.gameTranslateOverlayEnabled()) add("translate")
            if (prefs.autoTapEnabled()) add("autoTap")
            if (WakanaAccessibilityService.instance != null) add("a11y")
            if (ShizukuManager.hasShellAccess(ctx)) add("shell")
            if (cfg.cfrGlEnabled) add("cfrGL") else add("direct")
        }.joinToString(", ")
        append("Komponen aktif: ").append(activeFlags.ifEmpty { "-" }).append('\n')
        val sorted = TreeMap(names)
        append("File (").append(sorted.size).append("): ")
        var i = 0
        for (n in sorted.values) {
            if (i++ > 0) append(", ")
            append(n)
            if (i >= 6 && sorted.size > 6) {
                append(", ...")
                break
            }
        }
        append('\n')
        synchronized(warnings) {
            for (w in warnings) append("Peringatan: ").append(w).append('\n')
        }
        append(if (error) "Berhenti karena masalah: " else "Berhenti: ").append(reason ?: "-")
    }

    companion object {
        private const val TAG = "rec"
        private const val CHUNK = 1024
        private const val MAX_RESUMES = 3

        private fun fgApp(): String = try {
            ForegroundTracker.raw().ifEmpty { "?" }
        } catch (_: Throwable) {
            "?"
        }

        private fun lowerFps(fps: Int): Int {
            var best = fps
            for (f in RecorderMath.FPS_OPTIONS) if (f < fps) best = f
            return best
        }
    }
}
