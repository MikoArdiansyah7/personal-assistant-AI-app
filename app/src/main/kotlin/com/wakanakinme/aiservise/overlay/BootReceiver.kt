package com.wakanakinme.aiservise.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs

/** Brings the ball back after a reboot or an app update, only if the user had it switched on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val p = Prefs.get(context)
        if (((p.overlayEnabled() || p.islandEnabled() || p.hud1Enabled() || p.hud2Enabled() || p.autoTapEnabled() || p.liquidGlobalShadeEnabled()) && Perms.canDrawOverlays(context)) ||
            p.wifiLowLatencyEnabled()
        ) {
            if (p.restoreOnBoot()) OverlayService.start(context)
        }
        if (p.wakanaAiAssistantEnabled() && p.restoreOnBoot() &&
            com.wakanakinme.aiservise.ai.WakanaVoiceService.hasMicPermission(context)
        ) {
            com.wakanakinme.aiservise.ai.WakanaVoiceService.setEnabled(context, true)
        }
    }
}
