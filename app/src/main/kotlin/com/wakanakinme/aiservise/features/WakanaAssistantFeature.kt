package com.wakanakinme.aiservise.features

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.wakanakinme.aiservise.ai.WakanaVoicePermissionActivity
import com.wakanakinme.aiservise.ai.WakanaVoiceService
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.PillSwitch
import com.wakanakinme.aiservise.ui.overlay.Ui

/**
 * Overlay quick row (placed in Layar / Brightness tab, menuOrder = 25) & FeaturesTab item for
 * "Wakana Kinme — Mode Panggil Istri Tercinta" (pure text + translucent chat pop-up + direct mic).
 * Keeps PAGE_ACTIONS (Accessibility navigation buttons) clean and uncluttered.
 */
class WakanaAssistantFeature : Feature() {
    override fun id(): String = "wakana_ai"
    override fun title(): String = "Asisten Istri AI: Wakana Kinme"
    override fun description(): String =
        "Mode teks & pop-up chat transparan memanggil \"Anata\": obrolan suara berlanjut otomatis, panggil \"Wakana…\" tanpa klik ulang, serta otomasi YouTube & WhatsApp."

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 25

    override fun status(c: Context): Status {
        val on = Prefs.get(c).wakanaAiAssistantEnabled()
        val hasMic = WakanaVoiceService.hasMicPermission(c)
        return when {
            !hasMic -> {
                val pi = Intent(c, WakanaVoicePermissionActivity::class.java)
                Status.needIntent(c, "Izin mikrofon diperlukan untuk bicara langsung", "Izinkan", pi)
            }
            on && WakanaVoiceService.running -> Status.ok("Aktif (Mode Teks) · Pop-up siap")
            on -> Status.ok("Aktif (menyiapkan layanan)")
            else -> Status.ok("Tertidur (0% beban RAM/CPU/jaringan)")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val isOn = Prefs.get(c).wakanaAiAssistantEnabled() && WakanaVoiceService.running
        val row = Kit.hbox(c).apply {
            setPadding(0, Ui.dp(c, 8f), 0, Ui.dp(c, 2f))
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = Ui.text(c, "Istri AI Wakana", 11.5f, Ui.SILVER, Ui.MEDIUM)
        row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val chatBtn = Kit.button(c, "Chat", false) {
            host.close()
            WakanaVoiceService.openChatPopup(c)
        }.apply {
            textSize = 10.5f
            setPadding(Ui.dp(c, 10f), Ui.dp(c, 4f), Ui.dp(c, 10f), Ui.dp(c, 4f))
            isSingleLine = true
        }
        row.addView(
            chatBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(c, 8f)
            },
        )

        row.addView(
            PillSwitch(c, isOn) { checked ->
                WakanaVoiceService.setEnabled(c, checked, listenNow = false)
                host.toast(
                    if (checked) "Wakana aktif (mode teks)" else "Wakana tertidur (0% beban)",
                )
            },
        )
        return row
    }
}
