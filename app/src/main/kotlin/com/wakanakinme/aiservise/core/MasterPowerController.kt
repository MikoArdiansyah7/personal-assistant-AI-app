package com.wakanakinme.aiservise.core

import android.content.Context
import com.wakanakinme.aiservise.access.WakanaUiAutomation
import com.wakanakinme.aiservise.ai.GameScreenTranslator
import com.wakanakinme.aiservise.ai.WakanaVoiceService
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.AudioBoostEngine
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.launcher.IosWidgetUpdater
import com.wakanakinme.aiservise.launcher.LiquidOsSystemEngine
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.pro.FreeformControlBarOverlay
import com.wakanakinme.aiservise.pro.ProFeaturesEngine
import com.wakanakinme.aiservise.pro.WifiLowLatencyEngine
import com.wakanakinme.aiservise.record.RecorderService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Centralized clean shutdown controller for the Quick Settings master power-off switch.
 * Stops every background foreground service, floating overlay, sensor listener, audio DSP,
 * automation loop, and restores the stock Android status bar when privileged shell access exists.
 */
object MasterPowerController {
    data class ShutdownReport(
        val stoppedItems: List<String>,
        val stockBarRestored: Boolean,
        val summaryMessage: String,
    )

    /** Returns human-readable labels for all currently active background services and floating components. */
    fun activeComponentLabels(ctx: Context): List<String> {
        val appCtx = ctx.applicationContext
        val prefs = Prefs.get(appCtx)
        val items = ArrayList<String>()

        if (prefs.overlayEnabled()) items.add("Bola Melayang (AssistiveTouch)")
        if (prefs.islandEnabled()) items.add("Dynamic Island")
        if (prefs.liquidReplaceSystemBar() || prefs.liquidGlobalShadeEnabled()) {
            items.add("Bar Status & Tarik Tepi Atas LiquidOS")
        }
        if (prefs.hud1Enabled()) items.add("HUD Monitor Hardware")
        if (prefs.hud2Enabled()) items.add("HUD Grafik FPS & Jaringan")
        if (prefs.autoTapEnabled()) items.add("Auto Tap Melayang")
        if (prefs.gameTranslateOverlayEnabled() || GameScreenTranslator.current().panelVisible) {
            items.add("Terjemah Game Melayang")
        }
        if (FreeformControlBarOverlay.isShowing()) items.add("Bilah Jendela Mengambang")
        if (WakanaVoiceService.running || prefs.wakanaAiAssistantEnabled()) {
            items.add("Asisten Suara Wakana AI")
        }
        if (RecorderService.running) items.add("Perekam Layar")
        if (FirewallVpnService.running) items.add("Firewall Privasi (VPN)")
        if (prefs.nightShiftEnabled() || prefs.extraDimLevel() > 0 || prefs.keepAwakeEnabled()) {
            items.add("Lapisan Layar (Night Shift / Redup / Tetap Menyala)")
        }
        if (prefs.audioBoostEnabled() || AudioBoostEngine.isActive()) {
            items.add("Penguat Suara & Bass")
        }
        if (prefs.wifiLowLatencyEnabled() || WifiLowLatencyEngine.isHeld) {
            items.add("Wi-Fi Low-Latency")
        }
        if (prefs.shakeActionEnabled()) items.add("Sensor Goyangan Aksi")
        if (ProFeaturesEngine.isTimerRunning()) items.add("Timer Fokus")
        if (ProFeaturesEngine.ambientPlayingType != 0 || prefs.ambientSoundType() != 0) {
            items.add("Suara Latar Fokus")
        }
        if (ProFeaturesEngine.torchSosRunning || ProFeaturesEngine.torchOn) {
            items.add("Senter / SOS")
        }
        if (prefs.autoClearClipEnabled()) items.add("Auto-Hapus Papan Klip")

        if (items.isEmpty() && OverlayService.running) {
            items.add("Layanan Overlay Latar Belakang")
        }
        return items
    }

    /** Disables every persistent flag managed by OverlayService (leaves VPN/Recorder/AI untouched). */
    fun disableOverlayModulePrefs(ctx: Context) {
        val prefs = Prefs.get(ctx.applicationContext)
        prefs.rawPrefs().edit()
            .putBoolean("overlay_enabled", false)
            .putBoolean("island_enabled", false)
            .putBoolean("liquid_global_shade_enabled", false)
            .putBoolean("liquid_replace_system_bar", false)
            .putBoolean("game_translate_overlay", false)
            .putBoolean("hud1_enabled", false)
            .putBoolean("hud2_enabled", false)
            .putBoolean("auto_tap_enabled", false)
            .putBoolean("wifi_low_latency_on", false)
            .putBoolean("pro_night_shift", false)
            .putInt("pro_extra_dim", 0)
            .putBoolean("pro_keep_awake", false)
            .putBoolean("pro_shake_action", false)
            .putBoolean("audio_boost_on", false)
            .apply()
    }

    /** Disables all background/overlay flags so neither services nor BootReceiver re-enable them. */
    fun disableAllOverlayAndBgPrefs(ctx: Context) {
        val appCtx = ctx.applicationContext
        disableOverlayModulePrefs(appCtx)
        Prefs.get(appCtx).rawPrefs().edit()
            .putBoolean("wakana_ai_assistant_on", false)
            .putInt("pro_ambient_type", 0)
            .putBoolean("pro_auto_clear_clip", false)
            .apply()
    }

    /**
     * Cleanly shuts down all Wakana background services, floating components, engines, sensors,
     * and restores the stock Android status bar if Shizuku/Root shell access is available.
     */
    suspend fun shutdownAll(ctx: Context): ShutdownReport {
        val appCtx = ctx.applicationContext
        val stopped = activeComponentLabels(appCtx)
        val hadReplacedBar = Prefs.get(appCtx).liquidReplaceSystemBar()

        // 1. Persist all flags OFF immediately so nothing restarts on boot or on next sync.
        disableAllOverlayAndBgPrefs(appCtx)

        // 2. Dismiss floating non-service overlays and cancel in-process loops/sensors/DSP.
        withContext(Dispatchers.Main.immediate) {
            FreeformControlBarOverlay.dismiss()
            GameScreenTranslator.hidePanel()
            WakanaUiAutomation.cancelPending()
            ProFeaturesEngine.shutdownAll(appCtx)
            AudioBoostEngine.release()
            WifiLowLatencyEngine.release()
        }

        // 3. Stop all active Android foreground/background services cleanly without spawning stopped ones.
        if (RecorderService.running) {
            RecorderService.stop(appCtx)
        }
        if (FirewallVpnService.running) {
            FirewallVpnService.stop(appCtx)
        }
        WakanaVoiceService.setEnabled(appCtx, false)
        OverlayService.stop(appCtx)

        // 4. Restore stock OS status bar (policy_control delete) if Shizuku/Root is available.
        val barMsg = LiquidOsSystemEngine.setReplaceSystemBarMode(appCtx, false)
        val stockBarRestored = hadReplacedBar && barMsg.contains("dikembalikan", ignoreCase = true)

        // 5. Refresh home screen widgets so they reflect the fully stopped state.
        withContext(Dispatchers.IO) {
            try {
                IosWidgetUpdater.refreshAll(appCtx)
            } catch (_: Throwable) {
            }
        }

        val msg = when {
            stopped.isEmpty() -> "Semua layanan & komponen melayang sudah mati"
            stockBarRestored -> "${stopped.size} layanan & overlay dimatikan · bar bawaan OS dikembalikan"
            else -> "${stopped.size} layanan & komponen melayang dimatikan sepenuhnya"
        }
        return ShutdownReport(
            stoppedItems = stopped,
            stockBarRestored = stockBarRestored,
            summaryMessage = msg,
        )
    }
}
