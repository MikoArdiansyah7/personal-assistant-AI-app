package com.wakanakinme.aiservise.core

import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodecInfo
import android.media.projection.MediaProjection
import android.os.Build
import android.view.Display
import android.view.DisplayCutout
import android.view.WindowManager
import androidx.annotation.RequiresApi

/**
 * API-gated platform calls cleanly isolated behind Build.VERSION.SDK_INT checks.
 */
object ApiCompat {
    @JvmStatic
    @RequiresApi(Build.VERSION_CODES.P)
    fun cutoutShortEdges(lp: WindowManager.LayoutParams) {
        lp.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    @JvmStatic
    @RequiresApi(Build.VERSION_CODES.R)
    fun clearFitInsets(lp: WindowManager.LayoutParams) {
        lp.fitInsetsTypes = 0
    }

    @JvmStatic
    @RequiresApi(Build.VERSION_CODES.Q)
    @Suppress("DEPRECATION")
    fun displayCutoutCompat(display: Display): DisplayCutout? =
        display.cutout

    @JvmStatic
    @RequiresApi(Build.VERSION_CODES.R)
    fun maxWindowDisplayCutout(wm: WindowManager): DisplayCutout? =
        wm.maximumWindowMetrics.windowInsets.displayCutout

    @JvmStatic
    @RequiresApi(Build.VERSION_CODES.Q)
    fun startForeground(s: Service, id: Int, n: Notification, types: Int) {
        s.startForeground(id, n, types)
    }

    @JvmStatic
    @RequiresApi(Build.VERSION_CODES.Q)
    fun isHardware(ci: MediaCodecInfo): Boolean =
        ci.isHardwareAccelerated && !ci.isSoftwareOnly

    @JvmStatic
    @SuppressLint("MissingPermission")
    @RequiresApi(Build.VERSION_CODES.Q)
    fun internalCapture(projection: MediaProjection, rate: Int, bufferBytes: Int): AudioRecord? {
        val pc = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()
        val fmt = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(rate)
            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
            .build()
        val r = AudioRecord.Builder()
            .setAudioFormat(fmt)
            .setBufferSizeInBytes(bufferBytes)
            .setAudioPlaybackCaptureConfig(pc)
            .build()
        if (r.state != AudioRecord.STATE_INITIALIZED) {
            r.release()
            return null
        }
        return r
    }
}
