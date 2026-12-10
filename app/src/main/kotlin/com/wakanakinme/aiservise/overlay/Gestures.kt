package com.wakanakinme.aiservise.overlay

import com.wakanakinme.aiservise.access.WakanaAccessibilityService

/** Actions that can be bound to ball gestures (double tap, long press). 0 means nothing. */
object Gestures {
    @JvmField
    val IDS = intArrayOf(
        0,
        WakanaAccessibilityService.BACK,
        WakanaAccessibilityService.HOME,
        WakanaAccessibilityService.RECENTS,
        WakanaAccessibilityService.NOTIFICATIONS,
        WakanaAccessibilityService.QUICK_SETTINGS,
        WakanaAccessibilityService.POWER_DIALOG,
        WakanaAccessibilityService.LOCK_SCREEN,
        WakanaAccessibilityService.SCREENSHOT
    )

    @JvmField
    val NAMES = arrayOf(
        "Tidak ada",
        "Kembali",
        "Beranda",
        "Terbaru",
        "Notifikasi",
        "Panel cepat",
        "Menu daya",
        "Kunci layar",
        "Tangkapan layar"
    )

    @JvmStatic
    fun indexOf(id: Int): Int {
        for (i in IDS.indices) if (IDS[i] == id) return i
        return 0
    }

    @JvmStatic
    fun nameOf(id: Int): String = NAMES[indexOf(id)]
}
