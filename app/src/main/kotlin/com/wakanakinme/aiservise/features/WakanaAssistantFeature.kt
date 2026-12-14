package com.wakanakinme.aiservise.features

import android.content.Context
import android.content.Intent
import com.wakanakinme.aiservise.ai.WakanaVoicePermissionActivity
import com.wakanakinme.aiservise.ai.WakanaVoiceService
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.MenuKit

/**
 * Overlay quick tile & FeaturesTab item for "Wakana Kinme — Mode Panggil Istri Tercinta".
 * Lives in Row 1 Col 3 (order = 13) of the FPS ball Aksi grid so users can toggle ON/OFF
 * directly from the FPS floating ball without adding extra weight when sleeping (OFF).
 */
class WakanaAssistantFeature : Feature() {
    override fun id(): String = "wakana_ai"
    override fun title(): String = "Asisten Istri AI: Wakana Kinme"
    override fun description(): String =
        "Panggil \"Wakana\" untuk perintah suara & obrolan istri tercinta (sapaan Anata), lengkap dengan suara Bahasa Indonesia + terjemahan di bawah layar. Bawaan mati (0% beban)."

    override fun menuPage(): Int = PAGE_ACTIONS
    override fun menuOrder(): Int = 13

    override fun status(c: Context): Status {
        val on = Prefs.get(c).wakanaAiAssistantEnabled()
        val hasMic = WakanaVoiceService.hasMicPermission(c)
        return when {
            !hasMic -> {
                val pi = Intent(c, WakanaVoicePermissionActivity::class.java)
                Status.needIntent(c, "Izin mikrofon diperlukan untuk panggilan suara", "Izinkan", pi)
            }
            on && WakanaVoiceService.running -> Status.ok("Aktif · Panggil \"Wakana\"")
            on -> Status.ok("Aktif (menyiapkan layanan suara)")
            else -> Status.ok("Tertidur (0% beban RAM/CPU/jaringan)")
        }
    }

    override fun menuTiles(host: MenuHost): List<MenuKit.Tile> {
        val ctx = host.context()
        val isOn = Prefs.get(ctx).wakanaAiAssistantEnabled() && WakanaVoiceService.running
        lateinit var tile: MenuKit.Tile
        tile = MenuKit.Tile(Icons.WAKANA_AI, if (isOn) "Wakana ON" else "Istri AI", 13, toggle = true) {
            val nowOn = Prefs.get(ctx).wakanaAiAssistantEnabled() && WakanaVoiceService.running
            val next = !nowOn
            WakanaVoiceService.setEnabled(ctx, next, listenNow = next)
            tile.setActive(next)
            host.toast(
                if (next) "Wakana bangun ~ panggil \"Wakana\" ya Anata" else "Wakana tertidur (0% beban)",
            )
            host.close()
        }
        tile.setActive(isOn)
        return listOf(tile)
    }
}
