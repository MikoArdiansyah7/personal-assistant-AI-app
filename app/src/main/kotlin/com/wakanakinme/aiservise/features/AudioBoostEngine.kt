package com.wakanakinme.aiservise.features

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.LoudnessEnhancer
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.data.Prefs

/**
 * Zero-overhead hardware/DSP audio enhancer powered by Android's built-in
 * LoudnessEnhancer and BassBoost on output mix session 0.
 * Allocates zero background threads or polling timers and releases native effects when off.
 */
object AudioBoostEngine {
    data class SyncResult(
        val active: Boolean,
        val loudnessOk: Boolean,
        val bassOk: Boolean,
    )

    private var loudness: LoudnessEnhancer? = null
    private var bassBoost: BassBoost? = null

    @Synchronized
    fun sync(c: Context): SyncResult {
        val prefs = Prefs.get(c)
        val enabled = prefs.audioBoostEnabled() && prefs.featureEnabled("audio_boost")
        val gainPct = prefs.audioBoostGain()
        val bassPct = prefs.audioBassLevel()

        if (!enabled || (gainPct <= 0 && bassPct <= 0)) {
            release()
            return SyncResult(active = false, loudnessOk = false, bassOk = false)
        }

        var loudOk = false
        if (gainPct > 0) {
            try {
                val le = loudness ?: LoudnessEnhancer(0).also { loudness = it }
                le.setTargetGain(gainPct * 12) // 0..1200 mB (+12 dB safe limit)
                le.enabled = true
                loudOk = le.enabled
            } catch (t: Throwable) {
                Dbg.d("audioboost", "LoudnessEnhancer gagal: $t")
                releaseLoudness()
            }
        } else {
            releaseLoudness()
        }

        var bassOk = false
        if (bassPct > 0) {
            try {
                val bb = bassBoost ?: BassBoost(0, 0).also { bassBoost = it }
                if (bb.strengthSupported) {
                    bb.setStrength((bassPct * 10).toShort())
                }
                bb.enabled = true
                bassOk = bb.enabled
            } catch (t: Throwable) {
                Dbg.d("audioboost", "BassBoost gagal: $t")
                releaseBass()
            }
        } else {
            releaseBass()
        }

        return SyncResult(
            active = loudOk || bassOk,
            loudnessOk = loudOk,
            bassOk = bassOk,
        )
    }

    @Synchronized
    fun release() {
        releaseLoudness()
        releaseBass()
    }

    @Synchronized
    fun isActive(): Boolean {
        val l = try { loudness?.enabled == true } catch (_: Throwable) { false }
        val b = try { bassBoost?.enabled == true } catch (_: Throwable) { false }
        return l || b
    }

    fun statusSummary(c: Context): String {
        val prefs = Prefs.get(c)
        if (!prefs.audioBoostEnabled()) return "Mati"
        val gainDb = (prefs.audioBoostGain() * 12) / 100
        val bassPct = prefs.audioBassLevel()
        return if (isActive()) {
            "Aktif · +${gainDb} dB · Bass $bassPct%"
        } else {
            "Siaga · +${gainDb} dB · Bass $bassPct%"
        }
    }

    private fun releaseLoudness() {
        try {
            loudness?.enabled = false
            loudness?.release()
        } catch (_: Throwable) {
        }
        loudness = null
    }

    private fun releaseBass() {
        try {
            bassBoost?.enabled = false
            bassBoost?.release()
        } catch (_: Throwable) {
        }
        bassBoost = null
    }
}
