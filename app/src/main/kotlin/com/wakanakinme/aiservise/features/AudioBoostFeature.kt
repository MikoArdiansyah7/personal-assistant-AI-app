package com.wakanakinme.aiservise.features

import android.content.Context
import android.os.SystemClock
import android.view.View
import android.widget.LinearLayout
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.IconView
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.MenuKit
import com.wakanakinme.aiservise.ui.overlay.PillSwitch
import com.wakanakinme.aiservise.ui.overlay.SliderView
import com.wakanakinme.aiservise.ui.overlay.Ui

/**
 * Lightweight Loudness Enhancer (+0..+12 dB) & Bass Boost controls inside the FPS overlay's Sound tab.
 */
class AudioBoostFeature : Feature() {
    override fun id(): String = "audio_boost"
    override fun title(): String = "Penguat Suara & Bass"
    override fun description(): String =
        "Menaikkan suara media yang pelan (+0 sampai +12 dB) dan memperkuat bass di headset atau speaker " +
            "memakai DSP audio bawaan Android tanpa proses latar belakang yang boros RAM."

    override fun menuPage(): Int = PAGE_SOUND
    override fun menuOrder(): Int = 22

    override fun status(c: Context): Status = Status.ok(AudioBoostEngine.statusSummary(c))

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val prefs = Prefs.get(c)
        val col = Kit.vbox(c)
        col.addView(Kit.hairline(c))

        val swRow = Kit.hbox(c).apply {
            setPadding(0, Ui.dp(c, 8f), 0, Ui.dp(c, 4f))
        }
        swRow.addView(
            IconView(c, Icons.WAVE, Ui.SILVER),
            LinearLayout.LayoutParams(Ui.dp(c, 16f), Ui.dp(c, 16f)),
        )
        val label = Ui.text(c, "Penguat Suara & Bass", 11.5f, Ui.WHITE, Ui.MEDIUM).apply {
            setPadding(Ui.dp(c, 8f), 0, Ui.dp(c, 8f), 0)
        }
        swRow.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        lateinit var gainRow: MenuKit.SliderRow
        lateinit var bassRow: MenuKit.SliderRow
        lateinit var sw: PillSwitch

        sw = PillSwitch(c, prefs.audioBoostEnabled()) { checked ->
            prefs.setAudioBoostEnabled(checked)
            if (checked) {
                if (prefs.audioBoostGain() == 0 && prefs.audioBassLevel() == 0) {
                    prefs.setAudioBoostGain(40)
                    prefs.setAudioBassLevel(35)
                    gainRow.slider.setValue(40)
                    gainRow.value.text = formatDb(40)
                    bassRow.slider.setValue(35)
                    bassRow.value.text = "35%"
                }
                val res = AudioBoostEngine.sync(c)
                if (!res.active) {
                    prefs.setAudioBoostEnabled(false)
                    sw.setChecked(false)
                    gainRow.slider.isEnabled = false
                    bassRow.slider.isEnabled = false
                    host.toast("Perangkat ini tidak mengizinkan efek audio global")
                    return@PillSwitch
                }
                gainRow.slider.isEnabled = true
                bassRow.slider.isEnabled = true
                host.toast("Penguat Suara & Bass aktif")
            } else {
                AudioBoostEngine.release()
                gainRow.slider.isEnabled = false
                bassRow.slider.isEnabled = false
            }
        }
        swRow.addView(sw)
        col.addView(swRow)

        var lastGainTick = 0L
        gainRow = MenuKit.slider(
            c,
            "Penguat",
            100,
            prefs.audioBoostGain(),
            object : SliderView.Listener {
                override fun onChanged(value: Int, fromUser: Boolean) {
                    gainRow.value.text = formatDb(value)
                    val now = SystemClock.uptimeMillis()
                    if (fromUser && now - lastGainTick > 60L) {
                        lastGainTick = now
                        prefs.setAudioBoostGain(value)
                        if (prefs.audioBoostEnabled()) AudioBoostEngine.sync(c)
                    }
                }

                override fun onStop(value: Int) {
                    prefs.setAudioBoostGain(value)
                    if (prefs.audioBoostEnabled()) AudioBoostEngine.sync(c)
                }
            },
        )
        gainRow.value.text = formatDb(prefs.audioBoostGain())
        gainRow.slider.isEnabled = prefs.audioBoostEnabled()
        col.addView(gainRow.view)

        var lastBassTick = 0L
        bassRow = MenuKit.slider(
            c,
            "Bass",
            100,
            prefs.audioBassLevel(),
            object : SliderView.Listener {
                override fun onChanged(value: Int, fromUser: Boolean) {
                    bassRow.value.text = "${value}%"
                    val now = SystemClock.uptimeMillis()
                    if (fromUser && now - lastBassTick > 60L) {
                        lastBassTick = now
                        prefs.setAudioBassLevel(value)
                        if (prefs.audioBoostEnabled()) AudioBoostEngine.sync(c)
                    }
                }

                override fun onStop(value: Int) {
                    prefs.setAudioBassLevel(value)
                    if (prefs.audioBoostEnabled()) AudioBoostEngine.sync(c)
                }
            },
        )
        bassRow.value.text = "${prefs.audioBassLevel()}%"
        bassRow.slider.isEnabled = prefs.audioBoostEnabled()
        col.addView(bassRow.view)

        return col
    }

    companion object {
        private fun formatDb(pct: Int): String = "+${(pct * 12) / 100}dB"
    }
}
