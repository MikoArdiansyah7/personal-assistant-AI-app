package com.wakanakinme.aiservise.firewall

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/** Transparent screen that asks Android's one-time "allow VPN connection" question, then starts the firewall. */
class VpnPermissionActivity : ComponentActivity() {
    private val vpnLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) go() else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = VpnService.prepare(this)
        if (i == null) {
            go()
            return
        }
        try {
            vpnLauncher.launch(i)
        } catch (_: Throwable) {
            finish()
        }
    }

    private fun go() {
        FirewallVpnService.start(this)
        finish()
    }
}

/** Multi-choice app data loader for firewall exceptions. */
data class FirewallAppItem(val pkg: String, val label: String)

object FirewallApps {
    fun loadLaunchable(context: Context): List<FirewallAppItem> {
        val items = ArrayList<FirewallAppItem>()
        try {
            val pm = context.packageManager
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val seen = HashSet<String>()
            for (ri in pm.queryIntentActivities(main, 0)) {
                val p = ri.activityInfo.packageName
                if (p == context.packageName || !seen.add(p)) continue
                items.add(FirewallAppItem(p, ri.loadLabel(pm).toString()))
            }
        } catch (_: Throwable) {
        }
        items.sortWith { a, b -> a.label.compareTo(b.label, ignoreCase = true) }
        items.add(0, FirewallAppItem("com.google.android.gms", "Google Play Services (notifikasi, lokasi, login)"))
        return items
    }
}
