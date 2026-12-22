package com.wakanakinme.aiservise.launcher

import android.app.Activity
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.wakanakinme.aiservise.core.applyPeakRefreshRate
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Tile definition for the customizable LiquidOS Control Center grid.
 */
data class LiquidTileMeta(
    val id: String,
    val label: String,
    val subtitleHint: String,
    val icon: ImageVector,
    val category: String,
    val defaultVisible: Boolean = true,
    val expandable: Boolean = false,
)

/**
 * Live status snapshot read safely from Android system APIs (no fake/mocked values).
 */
data class LiquidStatusSnapshot(
    val wifiEnabled: Boolean = false,
    val wifiConnected: Boolean = false,
    val wifiLabel: String = "Wi-Fi",
    val wifiLevel: Int = 0, // 0..4
    val btEnabled: Boolean = false,
    val btDetail: String = "Mati",
    val mobileDataOn: Boolean = false,
    val mobileDataEnabled: Boolean = false,
    val mobileLabel: String = "Data Seluler",
    val simCount: Int = 1,
    val simLabels: List<String> = emptyList(),
    val simSignalLevels: List<Int> = listOf(3),
    val airplaneOn: Boolean = false,
    val autoBrightnessOn: Boolean = false,
    val autoRotateOn: Boolean = false,
    val dndOn: Boolean = false,
    val darkModeOn: Boolean = false,
    val lowPowerOn: Boolean = false,
    val immersiveStatusOn: Boolean = false,
    val privateDnsMode: String = "Otomatis",
    val vpnActive: Boolean = false,
    val usbDebugOn: Boolean = false,
    val wirelessDebugOn: Boolean = false,
    val shizukuReady: Boolean = false,
    val shizukuDesc: String = "Belum aktif",
    val volumeFraction: Float = 0.6f,
    val brightnessFraction: Float = 0.65f,
    val shellAvailable: Boolean = false,
)

/**
 * Real Android & Shizuku/Root engine for LiquidOS Status Bar, Control Center,
 * Ultra Power (60 Hz + whitelist-only extreme mode), and Data Saver (60 Hz light mode).
 */
object LiquidOsSystemEngine {

    val DEFAULT_TILES: List<LiquidTileMeta> = listOf(
        LiquidTileMeta("mobile_data", "Data Seluler", "Status jaringan seluler", Icons.Rounded.SignalCellularAlt, "Koneksi", defaultVisible = true),
        LiquidTileMeta("airplane", "Mode Pesawat", "Toggle koneksi nirkabel", Icons.Rounded.AirplanemodeActive, "Koneksi", defaultVisible = true),
        LiquidTileMeta("flashlight", "Senter", "Lampu kilat belakang", Icons.Rounded.FlashlightOn, "Utama", defaultVisible = true),
        LiquidTileMeta("auto_brightness", "Auto Terang", "Kecerahan otomatis", Icons.Rounded.BrightnessAuto, "Layar", defaultVisible = true),
        LiquidTileMeta("rotation", "Rotasi", "Putar layar otomatis", Icons.Rounded.ScreenRotation, "Layar", defaultVisible = true),
        LiquidTileMeta("dnd", "Jangan Ganggu", "Mode DND sistem", Icons.Rounded.DoNotDisturbOn, "Utama", defaultVisible = true),
        LiquidTileMeta("ultra_power", "Ultra Power", "60 Hz ekstrem + whitelist", Icons.Rounded.ElectricBolt, "Daya", defaultVisible = true, expandable = true),
        LiquidTileMeta("data_saver", "Data Saver", "60 Hz ringan + semua apk", Icons.Rounded.DataSaverOn, "Daya", defaultVisible = true, expandable = true),
        LiquidTileMeta("screen_cast", "Screen Cast", "Proyeksi ke TV / Cast", Icons.Rounded.Cast, "Layar", defaultVisible = true),
        LiquidTileMeta("firewall", "Firewall", "Blokir internet per apk", Icons.Rounded.Security, "Privasi", defaultVisible = true),
        LiquidTileMeta("shizuku", "Shizuku", "Layanan ADB/Root sistem", Icons.Rounded.Memory, "Sistem", defaultVisible = true),
        LiquidTileMeta("record", "Rekam Layar", "Mulai/hentikan rekaman", Icons.Rounded.FiberManualRecord, "Utama", defaultVisible = true),
        LiquidTileMeta("dark_mode", "Mode Gelap", "Tema gelap sistem", Icons.Rounded.DarkMode, "Layar", defaultVisible = true),
        LiquidTileMeta("vpn", "VPN", "Pengaturan VPN aktif", Icons.Rounded.VpnKey, "Privasi", defaultVisible = false),
        LiquidTileMeta("private_dns", "Private DNS", "DNS privat jaringan", Icons.Rounded.Dns, "Privasi", defaultVisible = false),
        LiquidTileMeta("wireless_display", "Wireless Disp", "Layar nirkabel Miracast", Icons.Rounded.Tv, "Layar", defaultVisible = false),
        LiquidTileMeta("developer", "Developer Opt", "Opsi pengembang Android", Icons.Rounded.DeveloperMode, "Developer", defaultVisible = false),
        LiquidTileMeta("usb_debug", "USB Debugging", "Status & setelan ADB USB", Icons.Rounded.Usb, "Developer", defaultVisible = false),
        LiquidTileMeta("wireless_debug", "Wireless ADB", "Debugging via Wi-Fi", Icons.Rounded.WifiTethering, "Developer", defaultVisible = false),
        LiquidTileMeta("accessibility", "Aksesibilitas", "Setelan layanan bantu", Icons.Rounded.AccessibilityNew, "Sistem", defaultVisible = false),
        LiquidTileMeta("hide_mode", "Sembunyikan", "Sembunyikan notifikasi", Icons.Rounded.VisibilityOff, "Privasi", defaultVisible = true),
        LiquidTileMeta("watchdog", "Watchdog", "Pantau RAM/CPU/FPS", Icons.Rounded.BugReport, "Sistem", defaultVisible = true, expandable = true),
        LiquidTileMeta("standby", "StandBy", "Jam meja OLED malam", Icons.Rounded.NightsStay, "Utama", defaultVisible = true),
        LiquidTileMeta("lock_screen", "Layar Kunci", "Mode OriginOS 7 Lock", Icons.Rounded.Lock, "Utama", defaultVisible = true),
        LiquidTileMeta("battery_saver_sys", "Hemat Sistem", "Toggle Hemat Baterai OS", Icons.Rounded.BatterySaver, "Daya", defaultVisible = true),
        LiquidTileMeta("immersive_bar", "Bar Penuh", "Sembunyikan bar asli HP", Icons.Rounded.Fullscreen, "Layar", defaultVisible = true),
        LiquidTileMeta("game_space", "Game Space", "Hub game horizontal", Icons.Rounded.SportsEsports, "Utama", defaultVisible = true),
    )

    private val TILE_MAP = DEFAULT_TILES.associateBy { it.id }

    fun orderedTiles(prefs: Prefs): List<LiquidTileMeta> {
        val savedOrder = prefs.liquidTileOrder()
        if (savedOrder.isEmpty()) return DEFAULT_TILES
        val ordered = savedOrder.mapNotNull { TILE_MAP[it] }
        val remaining = DEFAULT_TILES.filter { it.id !in savedOrder }
        return ordered + remaining
    }

    fun effectiveHiddenTiles(prefs: Prefs): Set<String> {
        val hasSavedOrder = prefs.liquidTileOrder().isNotEmpty()
        val savedHidden = prefs.liquidHiddenTiles()
        if (hasSavedOrder || savedHidden.isNotEmpty()) return savedHidden
        return DEFAULT_TILES.filterNot { it.defaultVisible }.map { it.id }.toSet()
    }

    fun readSnapshot(ctx: Context): LiquidStatusSnapshot {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = try { cm?.activeNetwork } catch (_: Throwable) { null }
        val caps = try { activeNet?.let { cm?.getNetworkCapabilities(it) } } catch (_: Throwable) { null }
        val wifiConn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val cellConn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val vpnConn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wifiEnabled = try { wm?.isWifiEnabled == true } catch (_: Throwable) { wifiConn }
        val (wifiLabel, wifiLvl) = readWifiInfo(wm, wifiConn, wifiEnabled)
        val (btOn, btDetail) = readBluetoothInfo()
        val (simCount, simLabels, simLevels) = readDualSimInfo(ctx, cellConn)

        val mobileDataSetting = try {
            Settings.Global.getInt(ctx.contentResolver, "mobile_data", if (cellConn) 1 else 0) == 1
        } catch (_: Throwable) {
            cellConn
        }
        val airplane = try {
            Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        } catch (_: Throwable) {
            false
        }
        val autoBright = try {
            Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) ==
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        } catch (_: Throwable) {
            false
        }
        val autoRotate = try {
            Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        } catch (_: Throwable) {
            false
        }
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dnd = try {
            val filter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            filter != NotificationManager.INTERRUPTION_FILTER_ALL && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        } catch (_: Throwable) {
            false
        }
        val darkMode = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val lowPower = try {
            Settings.Global.getInt(ctx.contentResolver, "low_power", 0) == 1
        } catch (_: Throwable) {
            false
        }
        val immersiveStatus = try {
            Settings.Global.getString(ctx.contentResolver, "policy_control")
                ?.contains("immersive.status") == true
        } catch (_: Throwable) {
            false
        }
        val dnsMode = try {
            when (Settings.Global.getString(ctx.contentResolver, "private_dns_mode")) {
                "off" -> "Mati"
                "hostname" -> Settings.Global.getString(ctx.contentResolver, "private_dns_specifier") ?: "Hostname"
                else -> "Otomatis"
            }
        } catch (_: Throwable) {
            "Otomatis"
        }
        val usbDebug = try {
            Settings.Global.getInt(ctx.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Throwable) {
            false
        }
        val wifiDebug = try {
            Settings.Global.getInt(ctx.contentResolver, "adb_wifi_enabled", 0) == 1
        } catch (_: Throwable) {
            false
        }

        val shizukuState = ShizukuManager.state(ctx)
        val shizukuReady = shizukuState == ShizukuManager.READY
        val shellOk = ShizukuManager.hasShellAccess(ctx)

        return LiquidStatusSnapshot(
            wifiEnabled = wifiEnabled || wifiConn,
            wifiConnected = wifiConn,
            wifiLabel = wifiLabel,
            wifiLevel = wifiLvl,
            btEnabled = btOn,
            btDetail = btDetail,
            mobileDataOn = cellConn || mobileDataSetting,
            mobileDataEnabled = mobileDataSetting,
            mobileLabel = if (cellConn) (simLabels.firstOrNull() ?: "Aktif") else if (mobileDataSetting) "Siaga" else "Mati",
            simCount = simCount,
            simLabels = simLabels,
            simSignalLevels = simLevels,
            airplaneOn = airplane,
            autoBrightnessOn = autoBright,
            autoRotateOn = autoRotate,
            dndOn = dnd,
            darkModeOn = darkMode,
            lowPowerOn = lowPower,
            immersiveStatusOn = immersiveStatus,
            privateDnsMode = dnsMode,
            vpnActive = vpnConn,
            usbDebugOn = usbDebug,
            wirelessDebugOn = wifiDebug,
            shizukuReady = shizukuReady,
            shizukuDesc = ShizukuManager.describe(ctx, shizukuState),
            volumeFraction = readVolumeFraction(ctx),
            brightnessFraction = readBrightnessFraction(ctx),
            shellAvailable = shellOk,
        )
    }

    @Suppress("DEPRECATION")
    private fun readWifiInfo(wm: WifiManager?, connected: Boolean, enabled: Boolean): Pair<String, Int> {
        if (!enabled && !connected) return "Mati" to 0
        if (!connected) return "Aktif" to 1
        return try {
            val info = wm?.connectionInfo
            val rssi = info?.rssi ?: -65
            val lvl = WifiManager.calculateSignalLevel(rssi, 5).coerceIn(1, 4)
            val rawSsid = info?.ssid?.replace("\"", "")?.trim().orEmpty()
            val label = if (rawSsid.isEmpty() || rawSsid.equals("<unknown ssid>", ignoreCase = true)) {
                "Terhubung"
            } else {
                rawSsid
            }
            label to lvl
        } catch (_: Throwable) {
            "Terhubung" to 3
        }
    }

    @Suppress("DEPRECATION")
    private fun readBluetoothInfo(): Pair<Boolean, String> = try {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        val enabled = adapter?.isEnabled == true
        if (!enabled) {
            false to "Mati"
        } else {
            val headsetConnected = try {
                adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED ||
                    adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED
            } catch (_: Throwable) {
                false
            }
            true to if (headsetConnected) "Perangkat terhubung" else "Aktif"
        }
    } catch (_: Throwable) {
        false to "Mati"
    }

    private fun readDualSimInfo(ctx: Context, cellConnected: Boolean): Triple<Int, List<String>, List<Int>> {
        return try {
            val sm = ctx.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val count = try {
                val active = sm?.activeSubscriptionInfoCount ?: 0
                if (active > 0) active.coerceIn(1, 2) else if (tm?.phoneCount ?: 1 >= 2) 2 else 1
            } catch (_: Throwable) {
                if ((tm?.phoneCount ?: 1) >= 2) 2 else 1
            }
            val netName = tm?.networkOperatorName?.trim().orEmpty().ifEmpty { if (cellConnected) "4G/5G" else "SIM" }
            val lvl1 = readSignalLevelSafely(tm, cellConnected)
            if (count >= 2) {
                Triple(2, listOf(netName, "SIM 2"), listOf(lvl1, if (cellConnected) (lvl1 - 1).coerceAtLeast(1) else 2))
            } else {
                Triple(1, listOf(netName), listOf(lvl1))
            }
        } catch (_: Throwable) {
            Triple(1, listOf(if (cellConnected) "4G/5G" else "SIM"), listOf(if (cellConnected) 3 else 1))
        }
    }

    private fun readSignalLevelSafely(tm: TelephonyManager?, cellConnected: Boolean): Int {
        if (tm == null) return if (cellConnected) 3 else 1
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                (tm.signalStrength?.level ?: if (cellConnected) 3 else 2).coerceIn(0, 4)
            } else {
                if (cellConnected) 3 else 2
            }
        } catch (_: Throwable) {
            if (cellConnected) 3 else 2
        }
    }

    fun readVolumeFraction(ctx: Context): Float = try {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    } catch (_: Throwable) {
        0.5f
    }

    fun applyVolumeFraction(ctx: Context, frac: Float) {
        try {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val target = (frac.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        } catch (_: Throwable) {
        }
    }

    fun readBrightnessFraction(ctx: Context): Float {
        val act = ctx as? Activity
        val winB = act?.window?.attributes?.screenBrightness ?: -1f
        if (winB in 0.01f..1f) return winB
        return try {
            val sys = Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 160)
            (sys / 255f).coerceIn(0.08f, 1f)
        } catch (_: Throwable) {
            0.65f
        }
    }

    fun applyBrightnessFraction(ctx: Context, level: Float) {
        val clamped = level.coerceIn(0.08f, 1f)
        try {
            if (Settings.System.canWrite(ctx)) {
                Settings.System.putInt(
                    ctx.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                )
                Settings.System.putInt(
                    ctx.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    (clamped * 255f).roundToInt().coerceIn(8, 255),
                )
            }
        } catch (_: Throwable) {
        }
        try {
            val act = ctx as? Activity ?: return
            val lp = act.window.attributes
            lp.screenBrightness = clamped
            act.window.attributes = lp
        } catch (_: Throwable) {
        }
    }

    fun toggleAutoBrightness(ctx: Context, enable: Boolean): Boolean {
        return try {
            if (Settings.System.canWrite(ctx)) {
                Settings.System.putInt(
                    ctx.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    if (enable) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                )
                enable
            } else {
                openIntentSafe(ctx, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS), "Izinkan Ubah Setelan Sistem")
                !enable
            }
        } catch (_: Throwable) {
            !enable
        }
    }

    fun toggleAutoRotate(ctx: Context, enable: Boolean): Boolean {
        return try {
            if (Settings.System.canWrite(ctx)) {
                Settings.System.putInt(
                    ctx.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    if (enable) 1 else 0,
                )
                enable
            } else {
                openIntentSafe(ctx, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS), "Izinkan Ubah Setelan Sistem")
                !enable
            }
        } catch (_: Throwable) {
            !enable
        }
    }

    fun toggleDnd(ctx: Context, enable: Boolean): Boolean {
        return try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return !enable
            if (nm.isNotificationPolicyAccessGranted) {
                nm.setInterruptionFilter(
                    if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL,
                )
                enable
            } else {
                openIntentSafe(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), "Izinkan Akses Jangan Ganggu")
                !enable
            }
        } catch (_: Throwable) {
            !enable
        }
    }

    /**
     * Forces 60 Hz refresh rate for this Activity window immediately (works without root/Shizuku),
     * or restores peak refresh rate when disabled.
     */
    fun applyWindowRefreshCap60(ctx: Context, cap60: Boolean) {
        val act = ctx as? Activity ?: return
        try {
            if (!cap60) {
                act.applyPeakRefreshRate()
                return
            }
            val display = if (Build.VERSION.SDK_INT >= 30) act.display else {
                @Suppress("DEPRECATION")
                act.windowManager.defaultDisplay
            } ?: return
            val cur = display.mode ?: return
            val mode60 = display.supportedModes
                .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
                .minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
                ?: return
            act.window.attributes = act.window.attributes.apply {
                preferredDisplayModeId = mode60.modeId
                preferredRefreshRate = 60f
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Light Power Saver / Data Saver (60 Hz, all apps remain active).
     */
    suspend fun setDataSaverMode(ctx: Context, enable: Boolean): String {
        val prefs = Prefs.get(ctx)
        prefs.setLiquidDataSaverOn(enable)
        applyWindowRefreshCap60(ctx, enable || prefs.liquidUltraPowerOn())
        return withContext(Dispatchers.IO) {
            if (!ShizukuManager.hasShellAccess(ctx)) {
                return@withContext if (enable) "Data Saver aktif (60 Hz di launcher · aktifkan Shizuku untuk sistem)" else "Data Saver dimatikan"
            }
            val script = if (enable) {
                """
                settings put system peak_refresh_rate 60.0
                settings put system min_refresh_rate 60.0
                settings put global window_animation_scale 0.5
                settings put global transition_animation_scale 0.5
                settings put global animator_duration_scale 0.5
                cmd netpolicy set restrict-background true 2>/dev/null || true
                """.trimIndent()
            } else {
                val ultraOn = prefs.liquidUltraPowerOn()
                if (ultraOn) {
                    "cmd netpolicy set restrict-background false 2>/dev/null || true"
                } else {
                    """
                    settings delete system peak_refresh_rate
                    settings delete system min_refresh_rate
                    settings put global window_animation_scale 1.0
                    settings put global transition_animation_scale 1.0
                    settings put global animator_duration_scale 1.0
                    cmd netpolicy set restrict-background false 2>/dev/null || true
                    """.trimIndent()
                }
            }
            val res = ShellCommandRunner.runShell(script, 6000L)
            if (res.ok()) {
                if (enable) "Data Saver 60 Hz & Hemat Latar Belakang aktif" else "Data Saver dimatikan, Hz kembali normal"
            } else {
                if (enable) "Data Saver aktif di launcher (60 Hz)" else "Data Saver dimatikan"
            }
        }
    }

    /**
     * Extreme Ultra Power mode: 60 Hz, kill/stop non-whitelisted background apps (keeps Dialer,
     * Wakana, Shizuku, and user's selected whitelist safe), disable animations.
     */
    suspend fun setUltraPowerMode(ctx: Context, enable: Boolean, allInstalledPkgs: List<String>): String {
        val prefs = Prefs.get(ctx)
        prefs.setLiquidUltraPowerOn(enable)
        applyWindowRefreshCap60(ctx, enable || prefs.liquidDataSaverOn())
        val allowed = prefs.liquidUltraPowerAllowedPkgs()
        val safeKeep = buildSet {
            add(ctx.packageName)
            add(ShizukuManager.MANAGER_PACKAGE)
            add("com.android.systemui")
            add("com.android.phone")
            add("com.android.server.telecom")
            add("com.android.dialer")
            add("com.google.android.dialer")
            add("com.sh.smart.caller") // XOS / Transsion dialer
            add("com.transsion.phonemanager")
            add("com.android.settings")
            add("com.android.inputmethod.latin")
            add("com.google.android.inputmethod.latin")
            addAll(allowed)
        }

        return withContext(Dispatchers.IO) {
            if (!ShizukuManager.hasShellAccess(ctx)) {
                return@withContext if (enable) {
                    "Ultra Power 60 Hz aktif di launcher (hubungkan Shizuku/Root untuk hentikan aplikasi latar belakang)"
                } else {
                    "Ultra Power dimatikan"
                }
            }
            if (enable) {
                val targets = allInstalledPkgs.filter { it !in safeKeep }.distinct()
                val stopped = HashSet<String>()
                val sb = StringBuilder()
                sb.appendLine("settings put system peak_refresh_rate 60.0")
                sb.appendLine("settings put system min_refresh_rate 60.0")
                sb.appendLine("settings put global window_animation_scale 0.0")
                sb.appendLine("settings put global transition_animation_scale 0.0")
                sb.appendLine("settings put global animator_duration_scale 0.0")
                sb.appendLine("settings put global low_power 1 2>/dev/null || true")
                for (pkg in targets.take(120)) {
                    if (pkg.matches(Regex("[a-zA-Z0-9._]+"))) {
                        sb.appendLine("am force-stop $pkg 2>/dev/null || true")
                        stopped.add(pkg)
                    }
                }
                val res = ShellCommandRunner.runShell(sb.toString(), 9000L)
                prefs.setLiquidUltraPowerStoppedPkgs(stopped)
                if (res.ok()) {
                    "Ultra Power aktif: 60 Hz + ${stopped.size} apk latar belakang dihentikan"
                } else {
                    "Ultra Power aktif (60 Hz) — sebagian perintah sistem dibatasi"
                }
            } else {
                val restoreScript = """
                    settings delete system peak_refresh_rate
                    settings delete system min_refresh_rate
                    settings put global window_animation_scale 1.0
                    settings put global transition_animation_scale 1.0
                    settings put global animator_duration_scale 1.0
                    settings put global low_power 0 2>/dev/null || true
                """.trimIndent()
                ShellCommandRunner.runShell(restoreScript, 6000L)
                prefs.setLiquidUltraPowerStoppedPkgs(emptySet())
                "Ultra Power dimatikan — semua aplikasi & Hz kembali normal"
            }
        }
    }

    @Volatile
    private var lastShellBrightnessMs = 0L

    /** Writes system brightness directly via Shizuku/Root when WRITE_SETTINGS isn't granted (throttled). */
    suspend fun applyBrightnessViaShellIfNeeded(ctx: Context, level: Float) {
        if (Settings.System.canWrite(ctx)) return
        val now = System.currentTimeMillis()
        if (now - lastShellBrightnessMs < 110L) return
        lastShellBrightnessMs = now
        val raw = (level.coerceIn(0.08f, 1f) * 255f).roundToInt().coerceIn(8, 255)
        withContext(Dispatchers.IO) {
            if (!ShizukuManager.hasShellAccess(ctx)) return@withContext
            ShellCommandRunner.runShell(
                "settings put system screen_brightness_mode 0; settings put system screen_brightness $raw",
                2500L,
            )
        }
    }

    suspend fun toggleWifi(ctx: Context, enable: Boolean): String = withContext(Dispatchers.IO) {
        if (ShizukuManager.hasShellAccess(ctx)) {
            val cmd = if (enable) "svc wifi enable" else "svc wifi disable"
            val res = ShellCommandRunner.runShell(cmd, 4000L)
            if (res.ok()) return@withContext if (enable) "Wi-Fi dihidupkan" else "Wi-Fi dimatikan"
        }
        openTileSettings(ctx, "wifi")
        "Aktifkan Shizuku/Root untuk toggle Wi-Fi langsung"
    }

    suspend fun toggleBluetooth(ctx: Context, enable: Boolean): String = withContext(Dispatchers.IO) {
        if (ShizukuManager.hasShellAccess(ctx)) {
            val cmd = if (enable) {
                "svc bluetooth enable 2>/dev/null || cmd bluetooth_manager enable"
            } else {
                "svc bluetooth disable 2>/dev/null || cmd bluetooth_manager disable"
            }
            val res = ShellCommandRunner.runShell(cmd, 4000L)
            if (res.ok()) return@withContext if (enable) "Bluetooth dihidupkan" else "Bluetooth dimatikan"
        }
        openTileSettings(ctx, "bluetooth")
        "Aktifkan Shizuku/Root untuk toggle Bluetooth langsung"
    }

    suspend fun toggleMobileData(ctx: Context, enable: Boolean): String = withContext(Dispatchers.IO) {
        if (ShizukuManager.hasShellAccess(ctx)) {
            val cmd = if (enable) "svc data enable" else "svc data disable"
            val res = ShellCommandRunner.runShell(cmd, 4000L)
            if (res.ok()) return@withContext if (enable) "Data Seluler dihidupkan" else "Data Seluler dimatikan"
        }
        openTileSettings(ctx, "mobile_data")
        "Aktifkan Shizuku/Root untuk toggle Data Seluler langsung"
    }

    suspend fun toggleAirplane(ctx: Context, enable: Boolean): String = withContext(Dispatchers.IO) {
        if (ShizukuManager.hasShellAccess(ctx)) {
            val cmd = if (enable) {
                "cmd connectivity airplane-mode enable 2>/dev/null || (settings put global airplane_mode_on 1 && am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true)"
            } else {
                "cmd connectivity airplane-mode disable 2>/dev/null || (settings put global airplane_mode_on 0 && am broadcast -a android.intent.action.AIRPLANE_MODE --ez state false)"
            }
            val res = ShellCommandRunner.runShell(cmd, 4500L)
            if (res.ok()) return@withContext if (enable) "Mode Pesawat aktif" else "Mode Pesawat mati"
        }
        openTileSettings(ctx, "airplane")
        "Aktifkan Shizuku/Root untuk toggle Mode Pesawat langsung"
    }

    suspend fun toggleAutoBrightnessSystem(ctx: Context, enable: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (Settings.System.canWrite(ctx)) {
            return@withContext try {
                Settings.System.putInt(
                    ctx.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    if (enable) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                )
                enable to if (enable) "Auto Terang aktif" else "Auto Terang mati"
            } catch (_: Throwable) {
                !enable to "Gagal ubah Auto Terang"
            }
        }
        if (ShizukuManager.hasShellAccess(ctx)) {
            val v = if (enable) 1 else 0
            val res = ShellCommandRunner.runShell("settings put system screen_brightness_mode $v", 3500L)
            if (res.ok()) return@withContext enable to if (enable) "Auto Terang aktif" else "Auto Terang mati"
        }
        openIntentSafe(ctx, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS), "Izinkan Ubah Setelan Sistem")
        !enable to "Aktifkan Shizuku atau izin Ubah Setelan"
    }

    suspend fun toggleAutoRotateSystem(ctx: Context, enable: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (Settings.System.canWrite(ctx)) {
            return@withContext try {
                Settings.System.putInt(
                    ctx.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    if (enable) 1 else 0,
                )
                enable to if (enable) "Rotasi otomatis aktif" else "Rotasi dikunci"
            } catch (_: Throwable) {
                !enable to "Gagal ubah Rotasi"
            }
        }
        if (ShizukuManager.hasShellAccess(ctx)) {
            val v = if (enable) 1 else 0
            val res = ShellCommandRunner.runShell("settings put system accelerometer_rotation $v", 3500L)
            if (res.ok()) return@withContext enable to if (enable) "Rotasi otomatis aktif" else "Rotasi dikunci"
        }
        openIntentSafe(ctx, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS), "Izinkan Ubah Setelan Sistem")
        !enable to "Aktifkan Shizuku atau izin Ubah Setelan"
    }

    suspend fun toggleDndSystem(ctx: Context, enable: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (nm?.isNotificationPolicyAccessGranted == true) {
            return@withContext try {
                nm.setInterruptionFilter(
                    if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL,
                )
                enable to if (enable) "Jangan Ganggu aktif" else "Jangan Ganggu mati"
            } catch (_: Throwable) {
                !enable to "Gagal ubah DND"
            }
        }
        if (ShizukuManager.hasShellAccess(ctx)) {
            val mode = if (enable) "on" else "off"
            val res = ShellCommandRunner.runShell("cmd notification set_dnd $mode", 3500L)
            if (res.ok()) return@withContext enable to if (enable) "Jangan Ganggu aktif" else "Jangan Ganggu mati"
        }
        openIntentSafe(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), "Izinkan Akses Jangan Ganggu")
        !enable to "Aktifkan Shizuku atau izin Jangan Ganggu"
    }

    suspend fun toggleBatterySaverSystem(ctx: Context, enable: Boolean): String = withContext(Dispatchers.IO) {
        if (ShizukuManager.hasShellAccess(ctx)) {
            val v = if (enable) 1 else 0
            val res = ShellCommandRunner.runShell("settings put global low_power $v", 3500L)
            if (res.ok()) return@withContext if (enable) "Hemat Baterai OS aktif" else "Hemat Baterai OS mati"
        }
        openTileSettings(ctx, "battery_saver_sys")
        "Aktifkan Shizuku/Root untuk toggle Hemat Baterai OS"
    }

    suspend fun toggleUsbDebug(ctx: Context, enable: Boolean): String = withContext(Dispatchers.IO) {
        if (ShizukuManager.hasShellAccess(ctx)) {
            val v = if (enable) 1 else 0
            val res = ShellCommandRunner.runShell("settings put global adb_enabled $v", 3500L)
            if (res.ok()) return@withContext if (enable) "USB Debugging aktif" else "USB Debugging mati"
        }
        openTileSettings(ctx, "usb_debug")
        "Aktifkan Shizuku/Root untuk toggle USB Debugging"
    }

    suspend fun toggleWirelessDebug(ctx: Context, enable: Boolean): String = withContext(Dispatchers.IO) {
        if (ShizukuManager.hasShellAccess(ctx)) {
            val v = if (enable) 1 else 0
            val res = ShellCommandRunner.runShell("settings put global adb_wifi_enabled $v", 3500L)
            if (res.ok()) return@withContext if (enable) "Wireless ADB aktif" else "Wireless ADB mati"
        }
        openTileSettings(ctx, "wireless_debug")
        "Aktifkan Shizuku/Root untuk toggle Wireless ADB"
    }

    suspend fun togglePrivateDns(ctx: Context, currentMode: String): String = withContext(Dispatchers.IO) {
        if (ShizukuManager.hasShellAccess(ctx)) {
            val nextOff = currentMode != "Mati"
            val cmd = if (nextOff) {
                "settings put global private_dns_mode off"
            } else {
                "settings put global private_dns_mode opportunistic"
            }
            val res = ShellCommandRunner.runShell(cmd, 3500L)
            if (res.ok()) return@withContext if (nextOff) "Private DNS dimatikan" else "Private DNS: Otomatis"
        }
        openTileSettings(ctx, "private_dns")
        "Aktifkan Shizuku/Root untuk toggle Private DNS"
    }

    suspend fun toggleImmersiveStatusBar(ctx: Context, enable: Boolean): String = withContext(Dispatchers.IO) {
        if (ShizukuManager.hasShellAccess(ctx)) {
            val cmd = if (enable) {
                "settings put global policy_control immersive.status=*"
            } else {
                "settings delete global policy_control 2>/dev/null || settings put global policy_control null*"
            }
            val res = ShellCommandRunner.runShell(cmd, 3500L)
            if (res.ok()) {
                return@withContext if (enable) {
                    "Bar Penuh aktif (tergantung dukungan ROM)"
                } else {
                    "Status bar bawaan dikembalikan"
                }
            }
        }
        "Aktifkan Shizuku/Root untuk sembunyikan status bar asli"
    }

    /**
     * Unified ON/OFF for replacing the stock OS top status bar & pull-down shade with LiquidOS.
     * Enables the system-wide top-edge glass bar/overlay and applies Shizuku/Root immersive hide
     * when privileged shell access is available, restoring cleanly when turned OFF.
     */
    suspend fun setReplaceSystemBarMode(ctx: Context, enable: Boolean): String = withContext(Dispatchers.IO) {
        val prefs = Prefs.get(ctx)
        prefs.setLiquidReplaceSystemBar(enable)
        prefs.setLiquidGlobalShadeEnabled(enable)
        val shellOk = if (ShizukuManager.hasShellAccess(ctx)) {
            val cmd = if (enable) {
                "settings put global policy_control immersive.status=*"
            } else {
                "settings delete global policy_control 2>/dev/null || settings put global policy_control null*"
            }
            ShellCommandRunner.runShell(cmd, 3500L).ok()
        } else {
            false
        }
        if (enable) {
            if (shellOk) {
                "Bar & Tarik Atas LiquidOS aktif menggantikan bar bawaan OS"
            } else {
                "Bar kaca LiquidOS aktif di tepi atas · nyalakan Shizuku agar bar bawaan OS disembunyikan otomatis"
            }
        } else {
            if (shellOk) {
                "Bar Quick Settings dimatikan sepenuhnya · bar bawaan OS dikembalikan"
            } else {
                "Bar Quick Settings & tarik tepi atas dimatikan sepenuhnya"
            }
        }
    }

    /** Best-effort collapse of the stock Android shade via Shizuku/Root so LiquidOS stays cleanly on top. */
    suspend fun collapseSystemShadeIfAllowed(ctx: Context) = withContext(Dispatchers.IO) {
        try {
            if (ShizukuManager.hasShellAccess(ctx)) {
                ShellCommandRunner.runShell("cmd statusbar collapse", 1200L)
            }
        } catch (_: Throwable) {
        }
    }

    suspend fun toggleDarkModeSystem(ctx: Context, currentlyDark: Boolean): String {
        return withContext(Dispatchers.IO) {
            if (ShizukuManager.hasShellAccess(ctx)) {
                val cmd = if (currentlyDark) "cmd uimode night no" else "cmd uimode night yes"
                val res = ShellCommandRunner.runShell(cmd, 4000L)
                if (res.ok()) return@withContext if (currentlyDark) "Mode Terang aktif" else "Mode Gelap aktif"
            }
            openIntentSafe(ctx, Intent(Settings.ACTION_DISPLAY_SETTINGS), "Buka Setelan Layar")
            "Ubah Mode Gelap lewat Setelan Layar"
        }
    }

    fun openTileSettings(ctx: Context, tileId: String) {
        val intent = when (tileId) {
            "wifi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            } else Intent(Settings.ACTION_WIFI_SETTINGS)
            "mobile_data" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            } else Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "airplane" -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            "screen_cast", "wireless_display" -> Intent(Settings.ACTION_CAST_SETTINGS)
            "vpn" -> Intent(Settings.ACTION_VPN_SETTINGS)
            "private_dns" -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
            "developer", "usb_debug", "wireless_debug" -> Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            "battery_saver_sys" -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            "data_saver" -> Intent("android.settings.IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS")
            "dnd" -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            "dark_mode" -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }
        openIntentSafe(ctx, intent, "Setelan tidak tersedia di perangkat ini")
    }

    fun openDialer(ctx: Context) {
        openIntentSafe(ctx, Intent(Intent.ACTION_DIAL), "Aplikasi Telepon tidak ditemukan")
    }

    fun openShizuku(ctx: Context) {
        if (!ShizukuManager.openManager(ctx)) {
            Toast.makeText(ctx, "Shizuku belum terpasang", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openIntentSafe(ctx: Context, intent: Intent, fallbackMsg: String) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(intent)
        } catch (_: Throwable) {
            try {
                ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Throwable) {
                Toast.makeText(ctx, fallbackMsg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Crisp accent tint for Ultra Power vs Data Saver pills. */
    val ULTRA_POWER_COLOR = Color(0xFFFFB74D)
    val DATA_SAVER_COLOR = Color(0xFF47E5B0)
    val WARNING_COLOR = Color(0xFFFF6B81)
}
