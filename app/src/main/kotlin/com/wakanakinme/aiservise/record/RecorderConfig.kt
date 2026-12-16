package com.wakanakinme.aiservise.record

import android.os.Build
import com.wakanakinme.aiservise.data.Prefs

/** Frozen snapshot of recorder settings taken at start time. */
class RecorderConfig private constructor(p: Prefs) {
    @JvmField val sizeMode: Int = p.recSizeMode()
    @JvmField val sizeShort: Int = p.recSizeShort()
    @JvmField val customW: Int = p.recCustomW()
    @JvmField val customH: Int = p.recCustomH()
    @JvmField val codec: Int = p.recCodec()
    @JvmField val videoKbps: Int = RecorderMath.snapTo(RecorderMath.VIDEO_KBPS, p.recVideoKbps())
    @JvmField val fps: Int = RecorderMath.snapTo(RecorderMath.FPS_OPTIONS, p.recFps())
    @JvmField val cfrGlEnabled: Boolean = p.recCfrGlEnabled()
    @JvmField val audioOn: Boolean = p.recAudioOn()
    @JvmField val sampleRate: Int = RecorderMath.snapSampleRate(p.recSampleRate())
    @JvmField val channels: Int = if (p.recChannels() == 1) 1 else 2
    @JvmField val audioKbps: Int = RecorderMath.clampAudioKbps(
        sampleRate,
        channels,
        RecorderMath.snapTo(RecorderMath.AUDIO_KBPS, p.recAudioKbps())
    )
    @JvmField val audioSource: Int
    @JvmField val splitOn: Boolean = p.recSplitOn()
    @JvmField val splitMb: Int = RecorderMath.clampSplitMb(p.recSplitMb())
    @JvmField val folderUri: String = p.recFolderUri()

    init {
        val src = p.recAudioSource().coerceIn(0, 2)
        audioSource = if (Build.VERSION.SDK_INT < 29) RecorderMath.SRC_MIC else src
    }

    fun usesMic(): Boolean = audioOn && audioSource != RecorderMath.SRC_INTERNAL
    fun usesInternal(): Boolean = audioOn && audioSource != RecorderMath.SRC_MIC
    fun bytesPerSecond(): Long = RecorderMath.bytesPerSecond(videoKbps, audioOn, audioKbps)

    companion object {
        @JvmStatic
        fun fromPrefs(p: Prefs): RecorderConfig = RecorderConfig(p)
    }
}
