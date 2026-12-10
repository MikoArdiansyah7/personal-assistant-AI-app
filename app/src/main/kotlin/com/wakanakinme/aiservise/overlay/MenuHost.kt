package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.content.Intent

/** What a feature may ask of the floating menu. */
interface MenuHost {
    fun context(): Context
    fun close()
    fun closeThen(r: Runnable, delayMs: Long)
    fun launch(i: Intent)
    fun hideBubbleTemporarily()
    fun hideBubbleBriefly(ms: Long)
    fun toast(msg: String)
    fun refresh()
}
