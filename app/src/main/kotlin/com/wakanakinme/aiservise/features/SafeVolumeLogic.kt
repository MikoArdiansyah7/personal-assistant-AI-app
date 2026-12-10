package com.wakanakinme.aiservise.features

import java.util.regex.Pattern

/** Pure parsing for the headset safe-volume unlock. */
object SafeVolumeLogic {
    const val ACTIVE = "ACTIVE"
    const val INACTIVE = "INACTIVE"
    const val DISABLED = "DISABLED"
    const val NOT_CONFIGURED = "NOT_CONFIGURED"

    private val STATE = Pattern.compile("mSafeMediaVolumeState=SAFE_MEDIA_VOLUME_([A-Z_]+)")
    private val HEX = Pattern.compile("(?<![0-9A-Za-z])([0-9a-fA-F]{8})(?![0-9A-Za-z])")

    @JvmStatic
    fun parseState(text: String?): String? {
        if (text == null) return null
        val m = STATE.matcher(text)
        return if (m.find()) m.group(1) else null
    }

    @JvmStatic
    fun parcelInt(text: String?): Long {
        if (text == null) return -1L
        val idx = text.indexOf("Parcel(")
        if (idx < 0) return -1L
        val m = HEX.matcher(text.substring(idx + 7))
        var status: String? = null
        while (m.find()) {
            if (status == null) {
                status = m.group(1)
                continue
            }
            return if (status.toLong(16) != 0L) -1L else m.group(1)!!.toLong(16)
        }
        return -1L
    }

    @JvmStatic
    fun aligned(p70: String?, p71: String?): Boolean =
        parcelInt(p70) == 0L && parcelInt(p71) == 1L

    @JvmStatic
    fun field(out: String?, key: String): String? {
        if (out == null) return null
        val prefix = "$key="
        for (line in out.split('\n')) {
            if (line.startsWith(prefix)) return line.substring(prefix.length)
        }
        return null
    }
}
