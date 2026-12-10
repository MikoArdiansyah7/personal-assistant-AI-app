package com.wakanakinme.aiservise.record

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pure logic of the screen recorder: option lists, size planning, estimates, limits, file names. */
object RecorderMath {
    const val CODEC_H264 = 0
    const val CODEC_MPEG4 = 1
    const val CODEC_HEVC = 2

    const val SIZE_NATIVE = 0
    const val SIZE_PRESET = 1
    const val SIZE_CUSTOM = 2

    const val SRC_INTERNAL = 0
    const val SRC_BOTH = 1
    const val SRC_MIC = 2

    const val MIN_SPLIT_MB = 100
    const val MAX_SPLIT_MB = 4000
    const val MIB = 1048576L
    const val HARD_CAP_BYTES = MAX_SPLIT_MB * MIB
    const val MIN_DIM = 160
    const val MAX_DIM = 4320

    @JvmField
    val VIDEO_KBPS = intArrayOf(
        1000, 2000, 4000, 6000, 8000, 10000, 12000, 16000, 20000, 24000, 32000, 40000, 50000
    )

    @JvmField
    val FPS_OPTIONS = intArrayOf(15, 24, 30, 45, 60, 90, 120)

    @JvmField
    val AUDIO_KBPS = intArrayOf(64, 96, 128, 160, 192, 256, 320)

    @JvmField
    val SAMPLE_RATES = intArrayOf(16000, 22050, 32000, 44100, 48000)

    @JvmField
    val SHORT_SIDE_PRESETS = intArrayOf(1440, 1080, 900, 720, 540, 480, 360, 240)

    const val MB_OK = 0
    const val MB_EMPTY = 1
    const val MB_INVALID = 2
    const val MB_LOW = 3
    const val MB_HIGH = 4

    @JvmStatic
    fun clampSplitMb(mb: Int): Int = mb.coerceIn(MIN_SPLIT_MB, MAX_SPLIT_MB)

    @JvmStatic
    fun splitBytes(mb: Int): Long = clampSplitMb(mb) * MIB

    @JvmStatic
    fun splitStatus(text: String?): Int {
        if (text == null) return MB_EMPTY
        val t = text.trim()
        if (t.isEmpty()) return MB_EMPTY
        if (t.any { it < '0' || it > '9' }) return MB_INVALID
        if (t.length > 9) return MB_HIGH
        val v = t.toLong()
        if (v < MIN_SPLIT_MB) return MB_LOW
        if (v > MAX_SPLIT_MB) return MB_HIGH
        return MB_OK
    }

    @JvmStatic
    fun splitFromText(text: String?, fallback: Int): Int {
        val st = splitStatus(text)
        if (st == MB_EMPTY || st == MB_INVALID) return clampSplitMb(fallback)
        val t = text!!.trim()
        if (t.length > 9) return MAX_SPLIT_MB
        return clampSplitMb(t.toLong().toInt())
    }

    @JvmStatic
    fun mime(codec: Int): String = when (codec) {
        CODEC_HEVC -> "video/hevc"
        CODEC_MPEG4 -> "video/mp4v-es"
        else -> "video/avc"
    }

    @JvmStatic
    fun codecName(codec: Int): String = when (codec) {
        CODEC_HEVC -> "H.265 (HEVC)"
        CODEC_MPEG4 -> "MPEG_4_SP"
        else -> "H.264"
    }

    class Size(@JvmField val w: Int, @JvmField val h: Int) {
        override fun toString(): String = "$w×$h"
    }

    @JvmStatic
    fun alignDown(v: Int, a: Int, min: Int): Int {
        val al = max(1, a)
        var r = (v / al) * al
        if (r < min) r = ((min + al - 1) / al) * al
        return max(r, al)
    }

    @JvmStatic
    fun presetsFor(nativeShort: Int): IntArray =
        SHORT_SIDE_PRESETS.filter { it < nativeShort }.toIntArray()

    @JvmStatic
    fun planSize(
        nativeW: Int,
        nativeH: Int,
        mode: Int,
        shortTarget: Int,
        customW: Int,
        customH: Int,
        alignW: Int,
        alignH: Int,
        minW: Int,
        maxW: Int,
        minH: Int,
        maxH: Int
    ): Size {
        val land = nativeW >= nativeH
        var w: Double
        var h: Double
        when (mode) {
            SIZE_CUSTOM -> {
                val lo = min(customW, customH).coerceIn(MIN_DIM, MAX_DIM)
                val hi = max(customW, customH).coerceIn(MIN_DIM, MAX_DIM)
                w = (if (land) hi else lo).toDouble()
                h = (if (land) lo else hi).toDouble()
            }
            SIZE_PRESET -> {
                val s = min(1.0, shortTarget / min(nativeW, nativeH).toDouble())
                w = nativeW * s
                h = nativeH * s
            }
            else -> {
                w = nativeW.toDouble()
                h = nativeH.toDouble()
            }
        }
        var fit = 1.0
        if (w > maxW) fit = min(fit, maxW / w)
        if (h > maxH) fit = min(fit, maxH / h)
        w *= fit
        h *= fit
        if (w < minW) {
            val s = minW / w
            w *= s
            h *= s
        }
        if (h < minH) {
            val s = minH / h
            w *= s
            h *= s
        }
        var iw = alignDown(w.roundToInt(), alignW, minW)
        var ih = alignDown(h.roundToInt(), alignH, minH)
        while (iw > maxW && iw - alignW >= minW) iw -= max(1, alignW)
        while (ih > maxH && ih - alignH >= minH) ih -= max(1, alignH)
        return Size(iw, ih)
    }

    @JvmStatic
    fun bytesPerSecond(videoKbps: Int, audioOn: Boolean, audioKbps: Int): Long =
        (videoKbps.toLong() + if (audioOn) audioKbps else 0) * 125L

    @JvmStatic
    fun mbPerMinute(bytesPerSec: Long): Double = bytesPerSec * 60.0 / MIB

    @JvmStatic
    fun gbPerHour(bytesPerSec: Long): Double = bytesPerSec * 3600.0 / (1024.0 * MIB)

    @JvmStatic
    fun secondsPerFile(limitBytes: Long, bytesPerSec: Long): Long =
        if (bytesPerSec > 0) limitBytes / bytesPerSec else 0L

    @JvmStatic
    fun formatDuration(sec: Long): String {
        if (sec < 90) return "$sec detik"
        val min = (sec / 60.0).roundToInt().toLong()
        if (min < 90) return "$min menit"
        val h = min / 60
        val m = min % 60
        return if (m == 0L) "$h jam" else "$h jam $m menit"
    }

    @JvmStatic
    fun formatSize(bytes: Long): String =
        if (bytes >= 1024L * MIB) {
            String.format(Locale.US, "%.2f GB", bytes / (1024.0 * MIB))
        } else {
            String.format(Locale.US, "%.0f MB", bytes / MIB.toDouble())
        }

    @JvmStatic
    fun bitsPerPixel(kbps: Int, w: Int, h: Int, fps: Int): Double =
        kbps * 1000.0 / (w.toDouble() * h * max(1, fps))

    @JvmStatic
    fun codecEfficiency(codec: Int): Double = when (codec) {
        CODEC_HEVC -> 1.4
        CODEC_MPEG4 -> 0.6
        else -> 1.0
    }

    @JvmStatic
    fun qualityTier(kbps: Int, w: Int, h: Int, fps: Int, codec: Int): Int {
        val q = bitsPerPixel(kbps, w, h, fps) * codecEfficiency(codec)
        if (q < 0.035) return 0
        if (q < 0.07) return 1
        if (q < 0.13) return 2
        return 3
    }

    @JvmStatic
    fun qualityLabel(tier: Int): String = when (tier) {
        0 -> "rendah (gambar bisa pecah saat banyak gerakan)"
        1 -> "cukup"
        2 -> "baik"
        else -> "tinggi"
    }

    @JvmStatic
    fun clampAudioKbps(sampleRate: Int, channels: Int, kbps: Int): Int {
        val ch = max(1, channels)
        val maxVal = min(320.0, floor(6.0 * sampleRate * ch / 1000.0)).toInt()
        val minVal = 8 * ch
        return kbps.coerceIn(minVal, maxVal)
    }

    @JvmStatic
    fun snapSampleRate(v: Int): Int {
        var best = SAMPLE_RATES[0]
        for (r in SAMPLE_RATES) if (abs(r - v) < abs(best - v)) best = r
        return best
    }

    @JvmStatic
    fun snapTo(options: IntArray, v: Int): Int {
        var best = options[0]
        for (o in options) if (abs(o - v) < abs(best - v)) best = o
        return best
    }

    @JvmStatic
    fun rotateMargin(bytesPerSec: Long): Long = bytesPerSec * 3 / 2 + 256 * 1024

    @JvmStatic
    fun fileName(startMs: Long, part: Int, split: Boolean): String {
        val base = "Rekam_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(startMs))}"
        return if (split) String.format(Locale.US, "%s_%02d.mp4", base, part) else "$base.mp4"
    }
}
