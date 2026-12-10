package com.wakanakinme.aiservise.features

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.LinearLayout
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.MenuKit
import com.wakanakinme.aiservise.ui.overlay.PillSwitch
import com.wakanakinme.aiservise.ui.overlay.SliderView
import com.wakanakinme.aiservise.ui.overlay.Ui
import kotlin.math.max
import kotlin.math.min

/** One slider per audio stream (media, ring, notification, alarm) with wired headset safe-volume handling. */
class VolumeFeature : Feature() {
    override fun id(): String = "volume"
    override fun title(): String = "Volume"
    override fun description(): String =
        "Slider terpisah untuk media, dering, notifikasi, dan alarm. Dering dan notifikasi tidak bisa 0 tanpa akses Jangan Ganggu. " +
            "Dengan headset kabel, Android membatasi volume media demi pendengaran; aplikasi bisa melepas batas itu setelah kamu setuju."

    override fun menuPage(): Int = PAGE_SOUND
    override fun menuOrder(): Int = 10

    override fun status(c: Context): Status {
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return Status.ok("Layanan audio tidak tersedia")
        return Status.ok(
            "Siap · media ${am.getStreamVolume(AudioManager.STREAM_MUSIC)}/${am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}"
        )
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val box = Kit.vbox(c)
        if (am == null) return box
        val rows = arrayOfNulls<MenuKit.SliderRow>(STREAMS.size)
        val flow = HeadsetFlow(host, am, box, rows)
        for (i in STREAMS.indices) {
            val stream = STREAMS[i]
            var last = 0L
            val r = MenuKit.slider(
                c,
                NAMES[i],
                max(1, am.getStreamMaxVolume(stream)),
                am.getStreamVolume(stream),
                object : SliderView.Listener {
                    override fun onChanged(value: Int, fromUser: Boolean) {
                        rows[i]?.value?.text = value.toString()
                        val now = SystemClock.uptimeMillis()
                        if (fromUser && now - last > 60) {
                            last = now
                            set(host, am, stream, value, false)
                        }
                    }

                    override fun onStop(value: Int) {
                        set(host, am, stream, value, true)
                        if (stream == AudioManager.STREAM_MUSIC && flow.handleCap(value)) return
                        flow.resync()
                    }
                }
            )
            r.value.text = am.getStreamVolume(stream).toString()
            rows[i] = r
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                if (i > 0) topMargin = Ui.dp(c, 2f)
            }
            box.addView(r.view, lp)
        }
        return box
    }

    private class HeadsetFlow(
        private val host: MenuHost,
        private val am: AudioManager,
        private val box: LinearLayout,
        private val rows: Array<MenuKit.SliderRow?>
    ) {
        private val c = host.context()
        private val main = Handler(Looper.getMainLooper())
        private var strip: View? = null
        private var busy = false

        fun resync() {
            for (k in STREAMS.indices) {
                val r = rows[k] ?: continue
                val v = am.getStreamVolume(STREAMS[k])
                r.slider.setValue(v)
                r.value.text = v.toString()
            }
        }

        private fun resyncLater(ms: Long) {
            main.postDelayed({ resync() }, ms)
        }

        fun handleCap(requested: Int): Boolean {
            if (busy) return true
            val actual = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (requested <= actual || !SafeVolume.headsetConnected(c)) return false
            if (Prefs.get(c).fullHeadsetVolume()) {
                unlockAndApply(requested)
                return true
            }
            showStrip(requested)
            return true
        }

        private fun removeStrip() {
            strip?.let {
                box.removeView(it)
                strip = null
            }
        }

        private fun showStrip(requested: Int) {
            removeStrip()
            val s = Kit.vbox(c).apply {
                background = Ui.box(c, 0x14FFFFFF, 12f, Ui.LINE, 1f)
                setPadding(Ui.dp(c, 12f), Ui.dp(c, 9f), Ui.dp(c, 12f), Ui.dp(c, 9f))
            }
            val t = Ui.text(
                c,
                "Headset terpasang. Sistem membatasi volume media untuk melindungi pendengaran. Naikkan di atas batas? Volume tinggi terlalu lama bisa merusak pendengaran.",
                11.5f,
                Ui.SILVER,
                Ui.REGULAR
            ).apply {
                setLineSpacing(Ui.dp(c, 2f).toFloat(), 1f)
            }
            s.addView(t)
            var always = false
            val sw = Kit.hbox(c).apply { setPadding(0, Ui.dp(c, 8f), 0, 0) }
            sw.addView(
                Ui.text(c, "Selalu izinkan, jangan tanya lagi", 11f, Ui.MIST, Ui.REGULAR),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            sw.addView(PillSwitch(c, false) { checked -> always = checked })
            s.addView(sw)

            val btns = Kit.hbox(c).apply { setPadding(0, Ui.dp(c, 8f), 0, 0) }
            val cancel = Kit.button(c, "Batal", false) {
                removeStrip()
                resync()
            }
            val ok = Kit.button(c, "Izinkan", true) {
                if (always) Prefs.get(c).setFullHeadsetVolume(true)
                unlockAndApply(requested)
            }
            for (b in arrayOf(cancel, ok)) {
                b.setPadding(Ui.dp(c, 8f), Ui.dp(c, 7f), Ui.dp(c, 8f), Ui.dp(c, 7f))
                b.textSize = 12f
            }
            btns.addView(
                cancel,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = Ui.dp(c, 8f)
                }
            )
            btns.addView(ok, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            s.addView(btns)

            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = Ui.dp(c, 6f)
                bottomMargin = Ui.dp(c, 4f)
            }
            box.addView(s, min(1, box.childCount), lp)
            strip = s
        }

        private fun unlockAndApply(requested: Int) {
            removeStrip()
            busy = true
            host.toast("Melepas batas volume headset…")
            Thread({
                val r = SafeVolume.unlock(c)
                main.post { finish(r, requested) }
            }, "wk-safevol").start()
        }

        private fun finish(r: SafeVolume.Result, requested: Int) {
            busy = false
            try {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, requested, 0)
            } catch (_: Throwable) {
            }
            val now = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            resync()
            Dbg.d("safevol", "hasil=${r.code} (${r.detail}) diminta=$requested sekarang=$now")
            if (now >= requested) {
                host.toast("Batas volume headset dilepas")
                return
            }
            if (r.code == SafeVolume.NOT_ACTIVE) {
                host.toast("Volume dibatasi dengan cara lain (${r.detail})")
                return
            }
            try {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, requested, AudioManager.FLAG_SHOW_UI)
            } catch (_: Throwable) {
            }
            host.toast("Ketuk OK pada peringatan sistem untuk menaikkan volume")
            resyncLater(1500)
            resyncLater(4000)
            resyncLater(9000)
        }
    }

    companion object {
        private val STREAMS = intArrayOf(
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_RING,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_ALARM
        )
        private val NAMES = arrayOf("Media", "Dering", "Notifikasi", "Alarm")

        private fun set(host: MenuHost, am: AudioManager, stream: Int, value: Int, finalCall: Boolean) {
            val c = host.context()
            val ringLike = stream == AudioManager.STREAM_RING || stream == AudioManager.STREAM_NOTIFICATION
            val min = if (ringLike && !Perms.dndAccess(c)) 1 else 0
            try {
                am.setStreamVolume(stream, max(min, value), 0)
                if (finalCall && value < min) {
                    host.toast("Minimal 1 tanpa akses Jangan Ganggu. Pakai Mute.")
                }
            } catch (_: SecurityException) {
                if (finalCall) host.toast("Sistem menolak: butuh akses Jangan Ganggu")
            } catch (_: Throwable) {
                if (finalCall) host.toast("Gagal mengubah volume")
            }
        }
    }
}
