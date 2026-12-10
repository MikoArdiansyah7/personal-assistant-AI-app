package com.wakanakinme.aiservise.overlay

/**
 * Pure logic of the battery ring.
 * Colour = battery level. An alert (hot = red, charging = blue) plays 3 flashes: alert colour, battery colour,
 * alert, battery, alert, then the battery colour again for 5 seconds (cooldown). With two alerts they take turns.
 */
object BatteryRing {
    const val PINK = 0xFFFF5DA8.toInt()
    const val PURPLE = 0xFFB46CFF.toInt()
    const val GREEN = 0xFF3DDC6B.toInt()
    const val YELLOW = 0xFFFFD23F.toInt()
    const val RED = 0xFFFF3B3B.toInt()
    const val BLUE = 0xFF3D8BFF.toInt()

    const val FLASH_MS = 350L
    const val COOLDOWN_MS = 5000L
    const val SLOT_MS = 5 * FLASH_MS + COOLDOWN_MS

    /** 100-90 pink, 89-80 purple, 79-50 green, 49-25 yellow, 24-0 red. */
    @JvmStatic
    fun colorFor(pct: Int): Int = when {
        pct >= 90 -> PINK
        pct >= 80 -> PURPLE
        pct >= 50 -> GREEN
        pct >= 25 -> YELLOW
        else -> RED
    }

    /** Hot starts at the limit and ends only after the temperature is 0.5 C below it. */
    @JvmStatic
    fun hotNow(wasHot: Boolean, tempC: Float, limitC: Float): Boolean =
        if (wasHot) tempC > limitC - 0.5f else tempC >= limitC

    @JvmStatic
    fun colorAt(sinceMs: Long, alerts: IntArray?, batteryColor: Int): Int {
        if (alerts == null || alerts.isEmpty()) return batteryColor
        val total = SLOT_MS * alerts.size
        val t = (if (sinceMs < 0) 0L else sinceMs % total)
        val slot = (t / SLOT_MS).toInt()
        val p = t % SLOT_MS
        val flash = p < FLASH_MS ||
            (p in (2 * FLASH_MS) until (3 * FLASH_MS)) ||
            (p in (4 * FLASH_MS) until (5 * FLASH_MS))
        return if (flash) alerts[slot] else batteryColor
    }

    @JvmStatic
    fun delayToNext(sinceMs: Long, alertCount: Int): Long {
        val total = SLOT_MS * alertCount.coerceAtLeast(1)
        val p = (if (sinceMs < 0) 0L else sinceMs % total) % SLOT_MS
        val edges = longArrayOf(FLASH_MS, 2 * FLASH_MS, 3 * FLASH_MS, 4 * FLASH_MS, 5 * FLASH_MS, SLOT_MS)
        for (e in edges) if (e > p) return e - p
        return SLOT_MS - p
    }
}
