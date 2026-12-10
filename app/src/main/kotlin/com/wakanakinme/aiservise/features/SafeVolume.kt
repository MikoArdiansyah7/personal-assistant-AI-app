package com.wakanakinme.aiservise.features

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager

/** Lifts Android's "safe media volume" cap for wired headphones via Shizuku. */
object SafeVolume {
    const val UNLOCKED = 0
    const val NOT_ACTIVE = 1
    const val FAILED = 2
    const val UNSUPPORTED = 3
    const val NO_SHIZUKU = 4

    class Result(
        @JvmField val code: Int,
        @JvmField val detail: String
    )

    private const val TX_RINGER = "70"
    private const val TX_MUTE = "71"
    private const val TX_DISABLE_SAFE = "72"

    private const val PROBE =
        "echo \"P70=$(service call audio \"\$1\" i32 3 2>/dev/null | tr '\\n' ' ')\"\n" +
            "echo \"P71=$(service call audio \"\$2\" i32 3 2>/dev/null | tr '\\n' ' ')\"\n" +
            "echo \"STATE=$(dumpsys audio 2>/dev/null | grep -m1 mSafeMediaVolumeState)\""

    private const val CALL =
        "service call audio \"\$1\" s16 \"\$2\" >/dev/null 2>&1\n" +
            "echo \"STATE=$(dumpsys audio 2>/dev/null | grep -m1 mSafeMediaVolumeState)\""

    @JvmStatic
    fun headsetConnected(c: Context): Boolean {
        try {
            val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            for (d in am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                val t = d.type
                if (t == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    t == AudioDeviceInfo.TYPE_USB_HEADSET
                ) {
                    return true
                }
            }
        } catch (_: Throwable) {
        }
        return false
    }

    @JvmStatic
    fun unlock(c: Context): Result {
        if (Build.VERSION.SDK_INT != 30) {
            return Result(UNSUPPORTED, "kode metode hanya diverifikasi untuk Android 11")
        }
        if (ShizukuManager.state(c) != ShizukuManager.READY) {
            return Result(NO_SHIZUKU, "Shizuku belum siap")
        }
        val r1 = ShellCommandRunner.runShell(PROBE, 6000, TX_RINGER, TX_MUTE)
        if (!r1.ok()) {
            return Result(FAILED, "pemeriksaan gagal: ${r1.error ?: "waktu habis"}")
        }
        val p70 = SafeVolumeLogic.field(r1.out, "P70")
        val p71 = SafeVolumeLogic.field(r1.out, "P71")
        val state = SafeVolumeLogic.parseState(SafeVolumeLogic.field(r1.out, "STATE"))
        Dbg.d("safevol", "probe P70=$p70 P71=$p71 state=$state")
        if (!SafeVolumeLogic.aligned(p70, p71)) {
            return Result(UNSUPPORTED, "penomoran metode audio di perangkat ini tidak cocok")
        }
        if (state == null) {
            return Result(UNSUPPORTED, "status volume aman tidak terbaca")
        }
        if (SafeVolumeLogic.ACTIVE != state) {
            return Result(NOT_ACTIVE, "status $state")
        }
        val r2 = ShellCommandRunner.runShell(CALL, 6000, TX_DISABLE_SAFE, "com.android.shell")
        if (!r2.ok()) {
            return Result(FAILED, "perintah gagal: ${r2.error ?: "waktu habis"}")
        }
        val after = SafeVolumeLogic.parseState(SafeVolumeLogic.field(r2.out, "STATE"))
        Dbg.d("safevol", "after state=$after")
        if (after != null && SafeVolumeLogic.ACTIVE != after) {
            return Result(UNLOCKED, "status $after")
        }
        return Result(FAILED, "status tetap $after")
    }
}
