package com.wakanakinme.aiservise.app

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wakanakinme.aiservise.core.Changelog
import com.wakanakinme.aiservise.core.Diag
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.data.PrefsBackup
import com.wakanakinme.aiservise.features.AudioBoostEngine
import com.wakanakinme.aiservise.features.FeatureRegistry
import com.wakanakinme.aiservise.features.RefreshRateFeature
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.firewall.VpnPermissionActivity
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.fps.FrameMonitor
import com.wakanakinme.aiservise.launcher.IosLauncherManager
import com.wakanakinme.aiservise.launcher.IosWidgetUpdater
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.pro.ProFeaturesEngine
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.record.RecorderText
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

data class FeatureUiItem(
    val id: String,
    val title: String,
    val description: String,
    val enabled: Boolean,
    val ready: Boolean,
    val statusText: String,
    val fixLabel: String?,
    val fixRunnable: Runnable?,
)

data class TextDialogState(
    val title: String,
    val text: String,
    val monospace: Boolean,
    val copyable: Boolean,
)

data class MainUiState(
    val selectedTab: Int = 0,
    val versionName: String = "",
    val versionCode: Int = 0,
    val packageName: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val fpsState: FpsState = FpsRepository.get(),
    val fpsHistory: List<Float> = emptyList(),
    val refreshHz: Float = 60f,
    val shizukuState: Int = ShizukuManager.NOT_INSTALLED,
    val shizukuDescription: String = "",
    val rootEnabled: Boolean = true,
    val rootAvailable: Boolean = false,
    val suBinaryPresent: Boolean = false,
    val isRootActive: Boolean = false,
    val overlayEnabled: Boolean = false,
    val overlayRunning: Boolean = false,
    val overlayHidden: Boolean = false,
    val islandEnabled: Boolean = false,
    val islandAlign: Int = 0,
    val islandCutoutAlign: Int = 2,
    val notifAccess: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val canWriteSettings: Boolean = false,
    val dndAccess: Boolean = false,
    val ignoringBattery: Boolean = false,
    val restoreOnBoot: Boolean = true,
    val recorderSupported: Boolean = true,
    val recorderRunning: Boolean = false,
    val recorderFileCount: Int = 0,
    val recorderSummaryLine: String = "",
    val firewallRunning: Boolean = false,
    val firewallExceptions: Set<String> = emptySet(),
    val fpsIntervalMs: Int = 1000,
    val fullHeadsetVolume: Boolean = false,
    val features: List<FeatureUiItem> = emptyList(),
    val textDialog: TextDialogState? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val prefs = Prefs.get(app)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _toastFlow = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastFlow: SharedFlow<String> = _toastFlow.asSharedFlow()

    private var pendingOverlay = false
    private var pendingIsland = false
    private var monitoring = false

    private val fpsListener = FpsRepository.Listener { s ->
        _uiState.update {
            it.copy(
                fpsState = s,
                fpsHistory = FpsRepository.history().toList(),
                refreshHz = RefreshRateFeature.currentHz(app),
            )
        }
    }

    private val shizukuListener = ShizukuManager.Listener { refresh() }
    private val firewallListener = Runnable { refresh() }
    private val recorderListener = Runnable { refresh() }

    init {
        ShizukuManager.init()
        ShizukuManager.probeRootAsync(app)
        refresh()
        maybeShowIntro()
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab.coerceIn(0, 2)) }
        refresh()
    }

    fun onResume() {
        if (!monitoring) {
            monitoring = true
            FrameMonitor.acquire(app)
            FpsRepository.addListener(fpsListener)
            ShizukuManager.addListener(shizukuListener)
            FirewallVpnService.addListener(firewallListener)
            RecorderService.addListener(recorderListener)
        }
        ShizukuManager.probeRootAsync(app)
        if (pendingOverlay) {
            pendingOverlay = false
            if (Perms.canDrawOverlays(app)) {
                setOverlay(true)
            }
        }
        if (pendingIsland) {
            pendingIsland = false
            if (Perms.canDrawOverlays(app)) {
                setIslandEnabled(true)
            }
        }
        refresh()
    }

    fun onPause() {
        if (monitoring) {
            monitoring = false
            FpsRepository.removeListener(fpsListener)
            ShizukuManager.removeListener(shizukuListener)
            FirewallVpnService.removeListener(firewallListener)
            RecorderService.removeListener(recorderListener)
            FrameMonitor.release()
        }
    }

    override fun onCleared() {
        onPause()
        super.onCleared()
    }

    fun refresh() {
        val shizukuSt = ShizukuManager.state(app)
        val featureItems = FeatureRegistry.all().map { f ->
            val st = f.status(app)
            FeatureUiItem(
                id = f.id(),
                title = f.title(),
                description = f.description(),
                enabled = f.enabled(app),
                ready = st.ready,
                statusText = st.text,
                fixLabel = st.fixLabel,
                fixRunnable = st.fix,
            )
        }
        _uiState.update {
            it.copy(
                versionName = Diag.versionName(app),
                versionCode = Diag.versionCode(app),
                packageName = app.packageName,
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
                androidVersion = "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
                fpsState = FpsRepository.get(),
                fpsHistory = FpsRepository.history().toList(),
                refreshHz = RefreshRateFeature.currentHz(app),
                shizukuState = shizukuSt,
                shizukuDescription = ShizukuManager.describe(app, shizukuSt),
                rootEnabled = prefs.rootEnabled(),
                rootAvailable = ShizukuManager.isSuRootAvailable(),
                suBinaryPresent = ShizukuManager.hasSuBinary(),
                isRootActive = ShizukuManager.isRootActive(app),
                overlayEnabled = prefs.overlayEnabled(),
                overlayRunning = OverlayService.running,
                overlayHidden = OverlayService.isHidden(),
                islandEnabled = prefs.islandEnabled(),
                islandAlign = prefs.islandAlign(),
                islandCutoutAlign = prefs.islandCutoutAlign(),
                notifAccess = Perms.notificationListenerEnabled(app),
                canDrawOverlays = Perms.canDrawOverlays(app),
                accessibilityEnabled = Perms.accessibilityEnabled(app),
                canWriteSettings = Perms.canWriteSettings(app),
                dndAccess = Perms.dndAccess(app),
                ignoringBattery = Perms.ignoringBattery(app),
                restoreOnBoot = prefs.restoreOnBoot(),
                recorderSupported = RecorderService.supported(),
                recorderRunning = RecorderService.running,
                recorderFileCount = max(1, RecorderService.fileCount),
                recorderSummaryLine = RecorderText.line(prefs),
                firewallRunning = FirewallVpnService.running,
                firewallExceptions = prefs.fwExceptions(),
                fpsIntervalMs = prefs.intervalMs(),
                fullHeadsetVolume = prefs.fullHeadsetVolume(),
                features = featureItems,
            )
        }
        IosWidgetUpdater.refreshAll(app)
    }

    fun setOverlay(on: Boolean): Boolean {
        if (on) {
            if (!Perms.canDrawOverlays(app)) {
                pendingOverlay = true
                emitToast("Izinkan \"Tampil di atas aplikasi lain\" untuk Wakana Kinme. Setelah kembali, bola menyala sendiri.")
                Perms.launch(app, Perms.overlaySettings(app))
                refresh()
                return false
            }
            prefs.setOverlayEnabled(true)
            OverlayService.syncOrStop(app)
            if (!Perms.accessibilityEnabled(app)) {
                emitToast("Bola aktif. Untuk tombol Beranda/Kembali, aktifkan layanan aksesibilitas.")
            }
            refresh()
            mainHandler.postDelayed({ refresh() }, 400)
            return true
        }
        prefs.setOverlayEnabled(false)
        OverlayService.syncOrStop(app)
        refresh()
        mainHandler.postDelayed({ refresh() }, 300)
        return true
    }

    fun setIslandEnabled(on: Boolean): Boolean {
        if (on) {
            if (!Perms.canDrawOverlays(app)) {
                pendingIsland = true
                emitToast("Izinkan \"Tampil di atas aplikasi lain\" untuk menjalankan Dynamic Island.")
                Perms.launch(app, Perms.overlaySettings(app))
                refresh()
                return false
            }
            prefs.setIslandEnabled(true)
            OverlayService.syncOrStop(app)
            OverlayService.applyNow()
            if (!Perms.notificationListenerEnabled(app)) {
                emitToast("Dynamic Island aktif. Izinkan Akses Notifikasi agar lagu & pesan muncul live.")
            }
            refresh()
            mainHandler.postDelayed({ refresh() }, 400)
            return true
        }
        prefs.setIslandEnabled(false)
        OverlayService.syncOrStop(app)
        OverlayService.applyNow()
        refresh()
        mainHandler.postDelayed({ refresh() }, 300)
        return true
    }

    fun setRootEnabled(enabled: Boolean) {
        prefs.setRootEnabled(enabled)
        ShizukuManager.probeRootAsync(app, force = true)
        refresh()
        mainHandler.postDelayed({ refresh() }, 600)
    }

    fun recheckRoot() {
        ShizukuManager.probeRootAsync(app, force = true)
        emitToast("Memeriksa akses Root (su / ADB Root)…")
        mainHandler.postDelayed({
            refresh()
            val msg = if (ShizukuManager.isRootActive(app)) {
                "Root aktif (uid 0)"
            } else {
                "Root tidak terdeteksi atau ditolak manajer root"
            }
            emitToast(msg)
        }, 900)
    }

    fun toggleOverlayHidden() {
        OverlayService.setHiddenFromUi(!OverlayService.isHidden())
        refresh()
    }

    fun requestShizukuPermission() {
        if (!ShizukuManager.requestPermission()) {
            emitToast("Izin tidak bisa diminta lagi. Buka Shizuku, pilih Aplikasi yang diizinkan, lalu izinkan Wakana Kinme.")
        }
    }

    fun openShizukuManager() {
        if (!ShizukuManager.openManager(app)) {
            emitToast("Shizuku tidak ditemukan")
        }
    }

    fun showShizukuGuide() {
        _uiState.update {
            it.copy(
                textDialog = TextDialogState(
                    title = "Panduan Shizuku & Root",
                    text = SHIZUKU_GUIDE,
                    monospace = false,
                    copyable = false,
                ),
            )
        }
    }

    fun toggleRecorder() {
        RecorderService.toggle(app)
        mainHandler.postDelayed({ refresh() }, 900)
    }

    fun setRestoreOnBoot(enabled: Boolean) {
        prefs.setRestoreOnBoot(enabled)
        refresh()
    }

    fun openPermissionIntent(intent: Intent) {
        Perms.launch(app, intent)
    }

    fun openAppDetails() {
        Perms.launch(app, Perms.appDetails(app))
    }

    fun setFeatureEnabled(id: String, enabled: Boolean) {
        prefs.setFeatureEnabled(id, enabled)
        refresh()
    }

    fun setFpsIntervalMs(ms: Int) {
        prefs.setIntervalMs(ms)
        refresh()
    }

    fun setFullHeadsetVolume(enabled: Boolean) {
        prefs.setFullHeadsetVolume(enabled)
        refresh()
    }

    fun toggleFirewall() {
        if (FirewallVpnService.running) {
            FirewallVpnService.stop(app)
            emitToast("Firewall dimatikan")
        } else if (!Perms.accessibilityEnabled(app)) {
            emitToast("Firewall butuh layanan aksesibilitas Wakana Kinme aktif")
            Perms.launch(app, Perms.accessibilitySettings())
        } else {
            val prep = VpnService.prepare(app)
            if (prep != null) {
                val i = Intent(app, VpnPermissionActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(i)
            } else {
                FirewallVpnService.start(app)
                emitToast("Firewall aktif: semua sistem/Google/apk offline kecuali yg dibuka")
            }
        }
        mainHandler.postDelayed({ refresh() }, 900)
    }

    fun saveFirewallExceptions(packages: Set<String>) {
        prefs.setFwExceptions(packages)
        refresh()
    }

    fun runFix(item: FeatureUiItem) {
        item.fixRunnable?.run()
        mainHandler.postDelayed({ refresh() }, 500)
    }

    fun showChangelog() {
        _uiState.update {
            it.copy(
                textDialog = TextDialogState(
                    title = "Riwayat perubahan",
                    text = Changelog.full(app),
                    monospace = false,
                    copyable = false,
                ),
            )
        }
    }

    fun showDiagnostics() {
        _uiState.update {
            it.copy(
                textDialog = TextDialogState(
                    title = "Diagnostik",
                    text = Diag.report(app),
                    monospace = true,
                    copyable = true,
                ),
            )
        }
    }

    fun exportSettingsToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = try {
                val exported = PrefsBackup.exportJson(app)
                val out = try {
                    app.contentResolver.openOutputStream(uri, "wt")
                } catch (_: Throwable) {
                    app.contentResolver.openOutputStream(uri)
                }
                if (out == null) {
                    "Gagal membuka file tujuan"
                } else {
                    out.use { stream ->
                        stream.write(exported.json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    }
                    "Tersimpan ${exported.count} pengaturan ke file JSON"
                }
            } catch (_: Throwable) {
                "Gagal menyimpan file pengaturan JSON"
            }
            withContext(Dispatchers.Main) {
                emitToast(result)
            }
        }
    }

    fun importSettingsFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = try {
                val bytes = app.contentResolver.openInputStream(uri)?.use { stream ->
                    val maxBytes = 512 * 1024
                    val buf = ByteArray(maxBytes + 1)
                    var total = 0
                    while (total < buf.size) {
                        val read = stream.read(buf, total, buf.size - total)
                        if (read <= 0) break
                        total += read
                    }
                    if (total > maxBytes) {
                        return@use null
                    }
                    buf.copyOf(total)
                }
                if (bytes == null) {
                    PrefsBackup.ImportResult(
                        success = false,
                        restoredCount = 0,
                        sourceVersion = null,
                        message = "File terlalu besar atau tidak bisa dibaca",
                    )
                } else {
                    PrefsBackup.importJson(app, bytes.toString(Charsets.UTF_8))
                }
            } catch (_: Throwable) {
                PrefsBackup.ImportResult(
                    success = false,
                    restoredCount = 0,
                    sourceVersion = null,
                    message = "Gagal membaca file pengaturan JSON",
                )
            }

            withContext(Dispatchers.Main) {
                if (outcome.success) {
                    AudioBoostEngine.sync(app)
                    ProFeaturesEngine.syncShakeDetector(app)
                    IosLauncherManager.syncHomeAlias(app)
                    val wantOverlayOrIsland = prefs.overlayEnabled() || prefs.islandEnabled()
                    val canOverlay = Perms.canDrawOverlays(app)
                    if (canOverlay) {
                        OverlayService.syncOrStop(app)
                        OverlayService.applyNow()
                    } else {
                        OverlayService.syncOrStop(app)
                    }
                    refresh()
                    if (wantOverlayOrIsland && !canOverlay) {
                        emitToast("${outcome.message}. Izinkan 'Tampil di atas aplikasi lain' agar overlay aktif.")
                    } else {
                        emitToast(outcome.message)
                    }
                } else {
                    emitToast(outcome.message)
                }
            }
        }
    }

    fun resetAllSettings() {
        OverlayService.stop(app)
        prefs.resetAll()
        IosLauncherManager.syncHomeAlias(app)
        refresh()
        emitToast("Pengaturan dikembalikan ke awal")
    }

    fun dismissDialog() {
        _uiState.update { it.copy(textDialog = null) }
    }

    fun emitToast(msg: String) {
        _toastFlow.tryEmit(msg)
    }

    private fun maybeShowIntro() {
        val code = Diag.versionCode(app)
        val seen = prefs.lastSeenVersion()
        if (seen == code) return
        prefs.setLastSeenVersion(code)
        val state = if (seen == 0) {
            TextDialogState(
                title = "Selamat datang",
                text = WELCOME_TEXT,
                monospace = false,
                copyable = false,
            )
        } else {
            TextDialogState(
                title = "Yang baru di v${Diag.versionName(app)}",
                text = Changelog.latest(app),
                monospace = false,
                copyable = false,
            )
        }
        _uiState.update { it.copy(textDialog = state) }
    }

    companion object {
        private const val SHIZUKU_GUIDE =
            "Shizuku, ADB Root, atau su Root dipakai untuk membaca FPS, CPU, membersihkan RAM di Android 14+, dan melepas batas volume headset.\n\n" +
                "Opsi A — Shizuku / ADB Root:\n" +
                "1. Pasang aplikasi Shizuku atau Shizuku Next.\n" +
                "2. Jalankan lewat Debugging nirkabel atau ADB Root (`adb root`).\n" +
                "3. Ketuk Minta izin lalu pilih Izinkan.\n\n" +
                "Opsi B — Root (su / Magisk / KernelSU / APatch):\n" +
                "1. Pastikan opsi Root di Wakana Kinme aktif.\n" +
                "2. Berikan izin superuser saat prompt manajer root muncul, atau ketuk Cek Root.\n" +
                "3. FPS dan CPU otomatis berjalan langsung dengan uid 0 tanpa Shizuku."

        private const val WELCOME_TEXT =
            "Urutan awal supaya bola melayang & Dynamic Island berfungsi:\n\n" +
                "1. Nyalakan \"Bola melayang\" atau \"Dynamic Island\" di Beranda dan izinkan \"Tampil di atas aplikasi lain\".\n" +
                "2. Aktifkan layanan aksesibilitas Wakana Kinme untuk navigasi serta Firewall privasi.\n" +
                "3. Opsional: Akses Notifikasi agar Dynamic Island menampilkan kontrol musik & notifikasi masuk.\n" +
                "4. Opsional: Shizuku / ADB Root / su Root untuk membaca FPS, CPU, dan melepas batas volume.\n\n" +
                "Matikan optimasi baterai supaya overlay dan firewall tidak dimatikan sistem."
    }
}
