package com.wakanakinme.aiservise.record

import kotlin.math.abs
import kotlin.math.max

/** Small PCM helpers for the audio thread: mix internal sound with the microphone, change channel count. */
object PcmMixer {
    @JvmStatic
    fun sat(v: Int): Short = v.coerceIn(-32768, 32767).toShort()

    /** out = a + b with saturation. All three use the same interleaved layout; n = number of shorts. */
    @JvmStatic
    fun mix(a: ShortArray, b: ShortArray, out: ShortArray, n: Int) {
        for (i in 0 until n) out[i] = sat(a[i].toInt() + b[i].toInt())
    }

    @JvmStatic
    fun stereoToMono(st: ShortArray, mono: ShortArray, frames: Int) {
        for (i in 0 until frames) mono[i] = ((st[2 * i].toInt() + st[2 * i + 1].toInt()) / 2).toShort()
    }

    @JvmStatic
    fun monoToStereo(mono: ShortArray, st: ShortArray, frames: Int) {
        for (i in 0 until frames) {
            st[2 * i] = mono[i]
            st[2 * i + 1] = mono[i]
        }
    }

    @JvmStatic
    fun toBytesLE(s: ShortArray, n: Int, out: ByteArray) {
        for (i in 0 until n) {
            val v = s[i].toInt()
            out[2 * i] = (v and 0xFF).toByte()
            out[2 * i + 1] = ((v ushr 8) and 0xFF).toByte()
        }
    }

    @JvmStatic
    fun peak(s: ShortArray, n: Int): Int {
        var p = 0
        for (i in 0 until n) p = max(p, abs(s[i].toInt()))
        return p
    }
}
