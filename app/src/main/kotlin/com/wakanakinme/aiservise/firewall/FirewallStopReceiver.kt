package com.wakanakinme.aiservise.firewall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The "Matikan" button of the firewall notification. */
class FirewallStopReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent?) {
        FirewallVpnService.stop(c)
    }

    companion object {
        const val ACTION = "com.wakanakinme.aiservise.action.FIREWALL_STOP"
    }
}
