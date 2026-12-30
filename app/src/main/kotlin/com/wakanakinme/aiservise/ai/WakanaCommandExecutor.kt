package com.wakanakinme.aiservise.ai

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.access.WakanaUiAutomation
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.RamCleaner
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.wakanakinme.aiservise.firewall.VpnPermissionActivity
import com.wakanakinme.aiservise.record.RecorderService
import java.util.Locale

/**
 * Executes real Android OS actions, app launches, messaging intents, web searches, alarms,
 * YouTube auto-play & WhatsApp auto-send via [WakanaUiAutomation], and Wakana hardware controls.
 */
object WakanaCommandExecutor {

    private data class InstalledApp(val label: String, val packageName: String)

    fun listAppNamesHint(ctx: Context): String {
        return try {
            loadInstalledApps(ctx)
                .take(24)
                .joinToString(", ") { it.label }
        } catch (_: Throwable) {
            ""
        }
    }

    fun execute(ctx: Context, reply: WakanaAiReply): String {
        return when (reply.actionType.lowercase(Locale.ROOT)) {
            "none", "ignore", "" -> ""
            "open_app" -> openAppByName(ctx, reply.target)
            "send_message" -> sendMessage(ctx, reply.target, reply.argument)
            "search_web" -> searchWeb(ctx, reply.target)
            "play_youtube" -> searchYouTube(ctx, reply.target, reply.argument)
            "set_alarm" -> setAlarm(ctx, reply.target, reply.argument)
            "device_toggle" -> toggleDeviceFeature(ctx, reply.target, reply.argument)
            "translate_screen" -> translateScreen(ctx)
            else -> ""
        }
    }

    private fun translateScreen(ctx: Context): String {
        val appCtx = ctx.applicationContext
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return "Terjemah layar membutuhkan Android 11+"
        }
        if (!Perms.accessibilityEnabled(appCtx)) {
            return "Aktifkan Aksesibilitas Wakana untuk menerjemahkan layar"
        }
        Handler(Looper.getMainLooper()).postDelayed(
            {
                GameScreenTranslator.translateScreenNow(appCtx, fromWakanaVoice = true) { src, orig, trId, err ->
                    if (err != null) {
                        WakanaAssistantState.appendTurn(
                            isUser = false,
                            textId = "Maaf Anata, terjemah layar belum berhasil: $err",
                        )
                    } else {
                        WakanaAssistantState.appendTurn(
                            isUser = false,
                            textId = "Terjemahan [$src → ID]:\n$trId",
                            jpLine = if (orig.isNotBlank()) orig.take(140) else "翻訳完了、あなた♡",
                        )
                    }
                }
            },
            220L,
        )
        return "Membaca & menerjemahkan layar game"
    }

    private fun loadInstalledApps(ctx: Context): List<InstalledApp> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved.mapNotNull { ri ->
            val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
            val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            InstalledApp(label = label, packageName = pkg)
        }.distinctBy { it.packageName }
    }

    private fun findWhatsAppPackage(ctx: Context): String? {
        val pm = ctx.packageManager
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                if (pm.getLaunchIntentForPackage(pkg) != null) return pkg
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun findYouTubePackage(ctx: Context): String? {
        val pm = ctx.packageManager
        for (pkg in listOf("com.google.android.youtube", "app.revanced.android.youtube", "com.vanced.android.youtube")) {
            try {
                if (pm.getLaunchIntentForPackage(pkg) != null) return pkg
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun openAppByName(ctx: Context, rawTarget: String): String {
        val q = rawTarget.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return ""
        val apps = loadInstalledApps(ctx)
        val match = apps.firstOrNull { it.label.lowercase(Locale.ROOT) == q }
            ?: apps.firstOrNull { it.label.lowercase(Locale.ROOT).startsWith(q) }
            ?: apps.firstOrNull { it.label.lowercase(Locale.ROOT).contains(q) }
            ?: apps.firstOrNull {
                q.split(" ").filter { w -> w.length >= 3 }.any { w ->
                    it.label.lowercase(Locale.ROOT).contains(w) ||
                        it.packageName.lowercase(Locale.ROOT).contains(w)
                }
            }
        if (match == null) {
            return "Aplikasi \"$rawTarget\" tidak ditemukan"
        }
        val launch = ctx.packageManager.getLaunchIntentForPackage(match.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return "Tidak bisa membuka ${match.label}"
        return try {
            ctx.startActivity(launch)
            "Membuka ${match.label}"
        } catch (_: Throwable) {
            "Gagal membuka ${match.label}"
        }
    }

    private fun sendMessage(ctx: Context, recipient: String, message: String): String {
        val cleanRecipient = recipient.trim()
        val cleanMsg = message.trim()
        val digits = cleanRecipient.filter { it.isDigit() }
        val waPkg = findWhatsAppPackage(ctx)
        val a11yActive = Perms.accessibilityEnabled(ctx)

        // 1. Phone number supplied: open WhatsApp direct chat URL + auto-send via Accessibility if enabled
        if (digits.length >= 8) {
            val normalized = when {
                digits.startsWith("0") -> "62${digits.substring(1)}"
                else -> digits
            }
            val waUri = Uri.parse("https://wa.me/$normalized?text=${Uri.encode(cleanMsg)}")
            val waIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
                if (waPkg != null) setPackage(waPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            try {
                ctx.startActivity(waIntent)
                if (a11yActive && cleanMsg.isNotEmpty()) {
                    WakanaUiAutomation.scheduleWhatsAppAutoSend(
                        recipient = cleanRecipient,
                        message = cleanMsg,
                        isDirectNumber = true,
                    )
                    return "Membuka WhatsApp ke $cleanRecipient & mengirim otomatis"
                }
                return "Membuka chat WhatsApp ke $cleanRecipient"
            } catch (_: Throwable) {
            }
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
                putExtra("sms_body", cleanMsg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                ctx.startActivity(smsIntent)
                "Membuka SMS ke $cleanRecipient"
            } catch (_: Throwable) {
                "Gagal membuka aplikasi pesan"
            }
        }

        // 2. Contact name supplied: open WhatsApp ContactPicker / Home + automate search, tap & send
        if (waPkg != null) {
            val waIntent = if (cleanMsg.isNotEmpty()) {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(waPkg)
                    putExtra(Intent.EXTRA_TEXT, cleanMsg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            } else {
                ctx.packageManager.getLaunchIntentForPackage(waPkg)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            if (waIntent != null) {
                try {
                    ctx.startActivity(waIntent)
                    if (a11yActive && cleanRecipient.isNotEmpty()) {
                        WakanaUiAutomation.scheduleWhatsAppAutoSend(
                            recipient = cleanRecipient,
                            message = cleanMsg,
                            isDirectNumber = false,
                        )
                        return if (cleanMsg.isNotEmpty()) {
                            "Mencari $cleanRecipient di WhatsApp & mengirim otomatis"
                        } else {
                            "Mencari & membuka chat $cleanRecipient di WhatsApp"
                        }
                    }
                    return if (cleanRecipient.isNotEmpty()) {
                        "Pilih $cleanRecipient di WhatsApp (aktifkan Aksesibilitas agar otomatis kirim)"
                    } else {
                        "Membuka WhatsApp dengan pesan siap kirim"
                    }
                } catch (_: Throwable) {
                }
            }
        }

        val fallbackShare = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cleanMsg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            ctx.startActivity(
                Intent.createChooser(fallbackShare, "Kirim pesan ke $cleanRecipient")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "Membuka pemilih pesan"
        } catch (_: Throwable) {
            "Tidak ada aplikasi pesan tersedia"
        }
    }

    private fun searchWeb(ctx: Context, query: String): String {
        val q = query.trim()
        if (q.isEmpty()) return ""
        val webSearch = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, q)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            ctx.startActivity(webSearch)
            "Mencari \"$q\""
        } catch (_: Throwable) {
            try {
                val browser = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=${Uri.encode(q)}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(browser)
                "Mencari \"$q\" di browser"
            } catch (_: Throwable) {
                "Tidak bisa membuka pencarian web"
            }
        }
    }

    private fun searchYouTube(ctx: Context, query: String, argument: String): String {
        val q = query.trim()
        if (q.isEmpty()) return openAppByName(ctx, "YouTube")

        val autoPlay = !argument.trim().equals("list", ignoreCase = true)
        val a11yActive = Perms.accessibilityEnabled(ctx)
        val ytPkg = findYouTubePackage(ctx)

        val ytApp = Intent(Intent.ACTION_SEARCH).apply {
            setPackage(ytPkg ?: "com.google.android.youtube")
            putExtra(SearchManager.QUERY, q)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return try {
            ctx.startActivity(ytApp)
            if (autoPlay && a11yActive) {
                WakanaUiAutomation.scheduleYouTubeAutoPlay(q)
                "Membuka YouTube & memutar \"$q\" otomatis"
            } else if (autoPlay) {
                "Mencari \"$q\" di YouTube (aktifkan Aksesibilitas agar otomatis putar)"
            } else {
                "Menampilkan daftar \"$q\" di YouTube"
            }
        } catch (_: Throwable) {
            try {
                val ytWeb = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}"),
                ).apply {
                    if (ytPkg != null) setPackage(ytPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                ctx.startActivity(ytWeb)
                if (autoPlay && a11yActive && ytPkg != null) {
                    WakanaUiAutomation.scheduleYouTubeAutoPlay(q)
                    "Membuka YouTube & memutar \"$q\" otomatis"
                } else {
                    "Membuka YouTube untuk \"$q\""
                }
            } catch (_: Throwable) {
                "YouTube tidak tersedia"
            }
        }
    }

    private fun setAlarm(ctx: Context, label: String, timeStr: String): String {
        val parts = Regex("(\\d{1,2})[:.](\\d{2})").find(timeStr.trim())
        val hour = parts?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val minute = parts?.groupValues?.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val alarm = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            if (label.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label.take(60))
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            ctx.startActivity(alarm)
            String.format(Locale.US, "Menyetel alarm %02d:%02d", hour, minute)
        } catch (_: Throwable) {
            "Aplikasi Jam/Alarm tidak mendukung setelan otomatis"
        }
    }

    private fun toggleDeviceFeature(ctx: Context, rawTarget: String, rawArg: String): String {
        val target = rawTarget.trim().lowercase(Locale.ROOT)
        val arg = rawArg.trim().lowercase(Locale.ROOT)
        val wantOff = arg == "off" || arg == "mati" || arg == "matikan" || arg == "false"
        val wantOn = arg == "on" || arg == "nyala" || arg == "nyalakan" || arg == "true"

        return when {
            "flash" in target || "senter" in target || "torch" in target -> {
                val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                val camId = cm?.let { mgr ->
                    try {
                        mgr.cameraIdList.firstOrNull { id ->
                            val ch = mgr.getCameraCharacteristics(id)
                            ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                                ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                        } ?: mgr.cameraIdList.firstOrNull { id ->
                            mgr.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                        }
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (cm == null || camId == null) {
                    "Perangkat tidak mendukung lampu senter"
                } else {
                    val enable = wantOn || (!wantOff)
                    try {
                        cm.setTorchMode(camId, enable)
                        if (enable) "Senter dinyalakan" else "Senter dimatikan"
                    } catch (_: Throwable) {
                        "Gagal mengubah lampu senter"
                    }
                }
            }

            "wifi" in target -> {
                val panelAction = if (Build.VERSION.SDK_INT >= 29) {
                    Settings.Panel.ACTION_WIFI
                } else {
                    Settings.ACTION_WIFI_SETTINGS
                }
                launchSafe(ctx, Intent(panelAction), "Panel Wi-Fi dibuka")
            }

            "bluetooth" in target -> {
                launchSafe(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Pengaturan Bluetooth dibuka")
            }

            "record" in target || "rekam" in target -> {
                val isRunning = RecorderService.running
                if (wantOff && isRunning) {
                    RecorderService.stop(ctx)
                    "Perekam layar dihentikan"
                } else if (!wantOff && !isRunning) {
                    RecorderService.toggle(ctx)
                    "Menyiapkan perekam layar"
                } else if (isRunning) {
                    "Perekam layar sudah aktif"
                } else {
                    "Perekam layar sudah mati"
                }
            }

            "firewall" in target -> {
                val running = FirewallVpnService.running
                if (wantOff && running) {
                    FirewallVpnService.stop(ctx)
                    "Firewall dimatikan"
                } else if (!wantOff && !running) {
                    if (!Perms.accessibilityEnabled(ctx)) {
                        Perms.launch(ctx, Perms.accessibilitySettings())
                        "Aktifkan Aksesibilitas untuk Firewall"
                    } else {
                        val prep = VpnService.prepare(ctx)
                        if (prep != null) {
                            launchSafe(ctx, Intent(ctx, VpnPermissionActivity::class.java), "Konfirmasi izin VPN")
                        } else {
                            FirewallVpnService.start(ctx)
                            "Firewall diaktifkan"
                        }
                    }
                } else {
                    if (running) "Firewall sudah aktif" else "Firewall sudah mati"
                }
            }

            "ram" in target || "clean" in target || "bersih" in target -> {
                val r = RamCleaner.clean(ctx)
                val mb = r.freedBytes / 1048576L
                if (r.limited) "Pembersihan dasar dijalankan" else if (mb >= 10) "RAM dibersihkan ~$mb MB" else "RAM dibersihkan"
            }

            "volume_up" in target || "naik" in target -> {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "Volume dinaikkan"
            }

            "volume_down" in target || "turun" in target -> {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "Volume diturunkan"
            }

            "mute" in target || "hening" in target || "silent" in target -> {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (am != null && Perms.dndAccess(ctx)) {
                    am.ringerMode = if (wantOff) AudioManager.RINGER_MODE_NORMAL else AudioManager.RINGER_MODE_VIBRATE
                    if (wantOff) "Mode dering aktif" else "Mode hening/getar aktif"
                } else {
                    Perms.launch(ctx, Perms.dndSettings())
                    "Buka izin Jangan Ganggu"
                }
            }

            "home" in target || "beranda" in target -> {
                if (WakanaAccessibilityService.perform(WakanaAccessibilityService.HOME)) "Ke Beranda"
                else "Aktifkan Aksesibilitas untuk navigasi"
            }

            "back" in target || "kembali" in target -> {
                if (WakanaAccessibilityService.perform(WakanaAccessibilityService.BACK)) "Kembali"
                else "Aktifkan Aksesibilitas untuk navigasi"
            }

            "recent" in target || "terbaru" in target -> {
                if (WakanaAccessibilityService.perform(WakanaAccessibilityService.RECENTS)) {
                    "Membuka Terbaru"
                } else {
                    "Aktifkan Aksesibilitas untuk Terbaru"
                }
            }

            "notif" in target -> {
                if (WakanaAccessibilityService.perform(WakanaAccessibilityService.NOTIFICATIONS)) "Panel notifikasi dibuka"
                else "Aktifkan Aksesibilitas untuk panel notifikasi"
            }

            "quick" in target -> {
                if (WakanaAccessibilityService.perform(WakanaAccessibilityService.QUICK_SETTINGS)) "Panel cepat dibuka"
                else "Aktifkan Aksesibilitas untuk panel cepat"
            }

            "lock" in target || "kunci" in target -> {
                if (Build.VERSION.SDK_INT >= 28 && WakanaAccessibilityService.perform(WakanaAccessibilityService.LOCK_SCREEN)) {
                    "Layar dikunci"
                } else {
                    "Aktifkan Aksesibilitas (Android 9+) untuk kunci layar"
                }
            }

            "shot" in target || "screenshot" in target || "tangkap" in target -> {
                if (Build.VERSION.SDK_INT >= 28 && WakanaAccessibilityService.perform(WakanaAccessibilityService.SCREENSHOT)) {
                    "Mengambil tangkapan layar"
                } else {
                    "Aktifkan Aksesibilitas (Android 9+) untuk SS"
                }
            }

            else -> ""
        }
    }

    private fun launchSafe(ctx: Context, i: Intent, okMsg: String): String {
        return try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            okMsg
        } catch (_: Throwable) {
            "Tidak dapat membuka pengaturan"
        }
    }
}
