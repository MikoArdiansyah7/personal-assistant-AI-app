package com.wakanakinme.aiservise.features

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.view.View
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.MenuKit
import com.wakanakinme.aiservise.ui.overlay.Segmented
import com.wakanakinme.aiservise.ui.overlay.Ui

/** Ring / Getar / Mute through the system ringer mode. */
class NotificationSoundFeature : Feature() {
    override fun id(): String = "notification_sound"
    override fun title(): String = "Suara notifikasi"
    override fun description(): String =
        "Ring (bersuara), Getar, atau Mute lewat mode dering sistem. Mute butuh akses Jangan Ganggu; tanpa itu perubahan ditolak dan dijelaskan, bukan dianggap berhasil."

    override fun menuPage(): Int = PAGE_SOUND
    override fun menuOrder(): Int = 20

    override fun status(c: Context): Status {
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val mode = if (am == null) "?" else nameOf(indexOf(am.ringerMode))
        return if (!Perms.dndAccess(c)) {
            Status.needIntent(c, "Mode $mode. Mute butuh akses Jangan Ganggu", "Izinkan", Perms.dndSettings())
        } else {
            Status.ok("Siap · mode $mode")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val box = Kit.vbox(c)
        if (am == null) return box
        val head = MenuKit.label(c, "Suara notifikasi", nameOf(indexOf(am.ringerMode)))
        head.view.setPadding(0, 0, 0, Ui.dp(c, 6f))
        box.addView(head.view)
        lateinit var seg: Segmented
        seg = Segmented(c, arrayOf("Ring", "Getar", "Mute"), indexOf(am.ringerMode)) { index ->
            val mode = when (index) {
                0 -> AudioManager.RINGER_MODE_NORMAL
                1 -> AudioManager.RINGER_MODE_VIBRATE
                else -> AudioManager.RINGER_MODE_SILENT
            }
            if (mode == AudioManager.RINGER_MODE_SILENT && Build.VERSION.SDK_INT >= 23 && !Perms.dndAccess(c)) {
                host.toast("Beri akses Jangan Ganggu agar Mute bisa dipakai")
                seg.select(indexOf(am.ringerMode), false)
                host.launch(Perms.dndSettings())
                return@Segmented
            }
            try {
                am.ringerMode = mode
            } catch (_: Throwable) {
                host.toast("Sistem menolak mengubah mode dering")
            }
            val now = indexOf(am.ringerMode)
            seg.select(now, false)
            head.right.text = nameOf(now)
            if (now != index) host.toast("Mode tidak berubah, sistem menolak")
        }
        box.addView(seg)
        return box
    }

    companion object {
        internal fun indexOf(ringerMode: Int): Int = when (ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> 0
            AudioManager.RINGER_MODE_VIBRATE -> 1
            else -> 2
        }

        internal fun nameOf(idx: Int): String = when (idx) {
            0 -> "Ring"
            1 -> "Getar"
            else -> "Mute"
        }
    }
}
