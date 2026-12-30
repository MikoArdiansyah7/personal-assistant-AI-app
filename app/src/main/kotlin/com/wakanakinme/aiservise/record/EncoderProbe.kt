package com.wakanakinme.aiservise.record

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import com.wakanakinme.aiservise.core.ApiCompat
import java.util.Locale
import kotlin.math.max

/** Probes hardware/software encoder capabilities per codec. */
object EncoderProbe {
    class Info {
        @JvmField var supported = false
        @JvmField var hardware = false
        @JvmField var vbr = false
        @JvmField var name = ""
        @JvmField var availableEncoders = ""
        @JvmField var minW = 64
        @JvmField var maxW = 4096
        @JvmField var minH = 64
        @JvmField var maxH = 4096
        @JvmField var alignW = 2
        @JvmField var alignH = 2
        @JvmField var minBps = 64000
        @JvmField var maxBps = 100_000_000
        @JvmField var caps: MediaCodecInfo.VideoCapabilities? = null

        fun sizeAndRate(w: Int, h: Int, fps: Int): Boolean = try {
            caps?.areSizeAndRateSupported(w, h, fps.toDouble()) ?: false
        } catch (_: Throwable) {
            false
        }
    }

    private val CACHE = arrayOfNulls<Info>(3)

    private fun isHardware(ci: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= 29) return ApiCompat.isHardware(ci)
        val n = ci.name.lowercase(Locale.ROOT)
        return !(n.startsWith("omx.google.") || n.startsWith("c2.android.") ||
            n.contains(".sw.") || n.contains("software"))
    }

    @JvmStatic
    @Synchronized
    fun probe(codecInput: Int): Info {
        val codec = if (codecInput in 0..2) codecInput else 0
        CACHE[codec]?.let { return it }
        val out = Info()
        val mime = RecorderMath.mime(codec)
        try {
            var best: MediaCodecInfo? = null
            var bestScore = Long.MIN_VALUE
            val found = ArrayList<String>()
            for (ci in MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos) {
                if (!ci.isEncoder) continue
                if (!ci.supportedTypes.any { it.equals(mime, ignoreCase = true) }) continue
                val cc = ci.getCapabilitiesForType(mime)
                val vc = cc.videoCapabilities ?: continue
                val surface = cc.colorFormats.any {
                    it == MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                }
                if (!surface) continue
                val lower = ci.name.lowercase(Locale.ROOT)
                val hw = isHardware(ci)
                val isCodec2 = lower.startsWith("c2.")
                found.add("${ci.name}(${if (hw) "hw" else "sw"})")
                val lowPowerPenalty = if (lower.contains("low_power") || lower.contains(".lp.")) -1L else 0L
                val maxPixels = vc.supportedWidths.upper.toLong() * vc.supportedHeights.upper.toLong()
                // Prefer hardware encoders, avoid low-power variants, and prefer modern Codec2 (c2.*)
                // over legacy OMX.* (e.g. OMX.MTK.*) when both are hardware encoders.
                val score = (if (hw) 1_000_000_000_000L else 0L) +
                    lowPowerPenalty * 100_000_000_000L +
                    (if (hw && isCodec2) 50_000_000_000L else 0L) +
                    (maxPixels.coerceAtMost(49_999_999_999L))
                if (best == null || score > bestScore) {
                    best = ci
                    bestScore = score
                }
            }
            out.availableEncoders = found.joinToString(", ")
            if (best != null) {
                val cc = best.getCapabilitiesForType(mime)
                val vc = cc.videoCapabilities
                out.supported = true
                out.name = best.name
                out.hardware = isHardware(best)
                out.caps = vc
                val w = vc.supportedWidths
                val h = vc.supportedHeights
                val br = vc.bitrateRange
                out.minW = w.lower
                out.maxW = w.upper
                out.minH = h.lower
                out.maxH = h.upper
                out.alignW = max(1, vc.widthAlignment)
                out.alignH = max(1, vc.heightAlignment)
                out.minBps = br.lower
                out.maxBps = br.upper
                out.vbr = try {
                    cc.encoderCapabilities.isBitrateModeSupported(
                        MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR
                    )
                } catch (_: Throwable) {
                    false
                }
            }
        } catch (_: Throwable) {
            out.supported = false
        }
        CACHE[codec] = out
        return out
    }
}
