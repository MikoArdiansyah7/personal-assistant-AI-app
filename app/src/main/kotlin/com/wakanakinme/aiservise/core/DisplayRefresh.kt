package com.wakanakinme.aiservise.core

import android.app.Activity
import android.os.Build

/**
 * Requests the highest supported display refresh rate (90/120/144/240/244+ Hz)
 * matching the active window resolution so scrolling and spring animations run smoothly.
 */
fun Activity.applyPeakRefreshRate() {
    try {
        val activeDisplay = if (Build.VERSION.SDK_INT >= 30) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        } ?: return
        val currentMode = activeDisplay.mode ?: return
        val bestMode = activeDisplay.supportedModes
            .filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            .maxByOrNull { it.refreshRate }
            ?: activeDisplay.supportedModes.maxByOrNull { it.refreshRate }
            ?: return
        window.attributes = window.attributes.apply {
            preferredDisplayModeId = bestMode.modeId
            preferredRefreshRate = bestMode.refreshRate
        }
    } catch (_: Throwable) {
    }
}
