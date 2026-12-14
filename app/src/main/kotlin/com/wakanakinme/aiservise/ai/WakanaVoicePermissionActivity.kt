package com.wakanakinme.aiservise.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.wakanakinme.aiservise.data.Prefs

/**
 * Translucent runtime RECORD_AUDIO permission prompt launched when turning ON Wakana Kinme AI
 * assistant from the launcher widget or FPS floating overlay.
 */
class WakanaVoicePermissionActivity : ComponentActivity() {
    companion object {
        const val EXTRA_LISTEN_NOW = "listen_now"
    }

    private var listenNow = false

    private val micLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            Prefs.get(this).setWakanaAiAssistantEnabled(true)
            WakanaVoiceService.startInternal(this, listenNow = listenNow)
        } else {
            Prefs.get(this).setWakanaAiAssistantEnabled(false)
            WakanaAssistantState.update {
                it.copy(
                    enabled = false,
                    phase = WakanaPhase.ERROR,
                    errorText = "Izin mikrofon ditolak; Wakana tidak bisa mendengarkan suara.",
                )
            }
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        listenNow = intent?.getBooleanExtra(EXTRA_LISTEN_NOW, false) == true
        val already = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (already) {
            Prefs.get(this).setWakanaAiAssistantEnabled(true)
            WakanaVoiceService.startInternal(this, listenNow = listenNow)
            finish()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
