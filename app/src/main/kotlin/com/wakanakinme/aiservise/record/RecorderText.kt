package com.wakanakinme.aiservise.record

import com.wakanakinme.aiservise.data.Prefs
import java.util.Locale

/** Short descriptions of the current recorder settings. */
object RecorderText {
    @JvmStatic
    fun sizeLabel(p: Prefs): String = when (p.recSizeMode()) {
        RecorderMath.SIZE_NATIVE -> "Asli"
        RecorderMath.SIZE_CUSTOM -> "Kustom ${p.recCustomW()}×${p.recCustomH()}"
        else -> "${p.recSizeShort()}p"
    }

    @JvmStatic
    fun sourceLabel(s: Int): String = when (s) {
        RecorderMath.SRC_BOTH -> "Internal + mikrofon"
        RecorderMath.SRC_MIC -> "Mikrofon"
        else -> "Internal"
    }

    @JvmStatic
    fun mbps(kbps: Int): String =
        if (kbps % 1000 == 0) "${kbps / 1000} Mbps"
        else String.format(Locale.US, "%.1f Mbps", kbps / 1000.0)

    @JvmStatic
    fun line(p: Prefs): String =
        "${sizeLabel(p)} · ${p.recFps()} fps · ${RecorderMath.codecName(p.recCodec())} · ${mbps(p.recVideoKbps())}" +
            " · " + (if (p.recAudioOn()) "audio ${sourceLabel(p.recAudioSource()).lowercase(Locale.ROOT)}" else "tanpa audio") +
            (if (p.recSplitOn()) " · file baru tiap ${p.recSplitMb()} MB" else "")
}
