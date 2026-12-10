package com.wakanakinme.aiservise.core

import kotlin.math.abs

/**
 * Battery power in watts with a sign: + = going into the battery (charging), - = coming out (in use).
 */
object PowerMath {
    const val UNKNOWN = 0
    const val NORMAL = 1
    const val INVERTED = 2

    const val STATUS_CHARGING = 2
    const val STATUS_DISCHARGING = 3
    const val STATUS_NOT_CHARGING = 4
    const val STATUS_FULL = 5

    class Result(
        @JvmField val watts: Double,
        @JvmField val amps: Double,
        @JvmField val convention: Int
    )

    @JvmStatic
    fun amps(raw: Long): Double {
        val a = abs(raw)
        return if (a < 20000) a / 1000.0 else a / 1_000_000.0
    }

    @JvmStatic
    fun compute(raw: Long, voltageMv: Int, status: Int, plugged: Boolean, convention: Int): Result {
        val a = amps(raw)
        val mag = a * (voltageMv / 1000.0)
        var conv = convention
        if (conv == UNKNOWN) {
            if (!plugged && status == STATUS_DISCHARGING && a > 0.05) {
                conv = if (raw > 0) INVERTED else NORMAL
            } else if (plugged && status == STATUS_CHARGING && a > 0.1) {
                conv = if (raw > 0) NORMAL else INVERTED
            }
        }
        val use = if (conv == UNKNOWN) NORMAL else conv
        val into = if (use == NORMAL) raw > 0 else raw < 0
        var sign = if (raw == 0L) 0.0 else if (into) 1.0 else -1.0
        if (!plugged && sign > 0) sign = -1.0
        return Result(sign * mag, a, conv)
    }
}
