package com.wakanakinme.aiservise.launcher

import android.app.ActivityManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.hardware.display.DisplayManager
import android.net.VpnService
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.view.Display
import android.widget.RemoteViews
import android.widget.Toast
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.RamCleaner
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.firewall.VpnPermissionActivity
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.pro.ProFeaturesEngine
import com.wakanakinme.aiservise.record.RecorderService
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Optional Android Home Screen Widget: iPhone 17/18 Pro Max Liquid Glass Clock, Battery & FPS.
 * Uses native TextClock for zero-CPU live time rendering.
 */
class IosClockSystemWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    companion object {
        internal fun buildViews(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_ios_clock_system)
            val sticky = try {
                ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            } catch (_: Throwable) {
                null
            }
            var battText = "BAT –"
            if (sticky != null) {
                val lv = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val tp = sticky.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                val pct = if (lv >= 0 && sc > 0) (lv * 100f / sc).roundToInt() else -1
                val temp = if (tp != Int.MIN_VALUE) String.format(Locale.US, " %.0f°C", tp / 10f) else ""
                if (pct >= 0) battText = "BAT $pct%$temp"
            }
            val fps = FpsRepository.get()
            val fpsText = if (fps.ok()) "${fps.fps.roundToInt()} FPS · Wakana" else "Ketuk · Wakana"
            rv.setTextViewText(R.id.widget_batt_text, battText)
            rv.setTextViewText(R.id.widget_fps_text, fpsText)

            val clockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val clockPi = PendingIntent.getActivity(
                ctx, 51, clockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.widget_clock_left, clockPi)

            val mainIntent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val mainPi = PendingIntent.getActivity(
                ctx, 52, mainIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.widget_clock_right, mainPi)
            return rv
        }
    }
}

/**
 * Optional Android Home Screen Widget: iPhone 17/18 Pro Max Liquid Glass Quick Controls
 * (Firewall, Screen Recorder, Torch, RAM Cleaner, StandBy OLED).
 */
class IosControlWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE_FW -> {
                if (FirewallVpnService.running) {
                    FirewallVpnService.stop(context)
                } else if (!Perms.accessibilityEnabled(context)) {
                    Toast.makeText(context, "Aktifkan Aksesibilitas untuk Firewall", Toast.LENGTH_SHORT).show()
                    Perms.launch(context, Perms.accessibilitySettings())
                } else if (VpnService.prepare(context) != null) {
                    context.startActivity(
                        Intent(context, VpnPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                } else {
                    FirewallVpnService.start(context)
                }
                IosWidgetUpdater.refreshAll(context)
            }
            ACTION_TOGGLE_REC -> {
                RecorderService.toggle(context)
                IosWidgetUpdater.refreshAll(context)
            }
            ACTION_TOGGLE_TORCH -> {
                ProFeaturesEngine.toggleTorch(context)
                IosWidgetUpdater.refreshAll(context)
            }
            ACTION_CLEAN_RAM -> {
                val pending = goAsync()
                val appCtx = context.applicationContext
                val mainH = Handler(Looper.getMainLooper())
                Thread({
                    try {
                        val r = RamCleaner.clean(appCtx)
                        val mb = r.freedBytes / 1048576L
                        mainH.post {
                            val msg = when {
                                r.limited -> "Android 14+ butuh Shizuku/Root untuk bersihkan RAM penuh"
                                mb >= 20L -> "RAM dibebaskan ~$mb MB"
                                else -> "Pembersihan RAM selesai"
                            }
                            Toast.makeText(appCtx, msg, Toast.LENGTH_SHORT).show()
                            IosWidgetUpdater.refreshAll(appCtx)
                        }
                    } finally {
                        pending.finish()
                    }
                }, "wk-widget-ram").start()
            }
            ACTION_OPEN_STANDBY -> {
                ProFeaturesEngine.launchStandBy(context)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_FW = "com.wakanakinme.aiservise.widget.TOGGLE_FW"
        const val ACTION_TOGGLE_REC = "com.wakanakinme.aiservise.widget.TOGGLE_REC"
        const val ACTION_TOGGLE_TORCH = "com.wakanakinme.aiservise.widget.TOGGLE_TORCH"
        const val ACTION_CLEAN_RAM = "com.wakanakinme.aiservise.widget.CLEAN_RAM"
        const val ACTION_OPEN_STANDBY = "com.wakanakinme.aiservise.widget.OPEN_STANDBY"

        internal fun buildViews(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_ios_controls)
            val fwOn = FirewallVpnService.running
            val recOn = RecorderService.running
            val torchOn = ProFeaturesEngine.torchOn

            rv.setInt(
                R.id.w_btn_firewall,
                "setBackgroundResource",
                if (fwOn) R.drawable.bg_ios_widget_pill_active else R.drawable.bg_ios_widget_pill,
            )
            rv.setTextViewText(R.id.w_btn_firewall, if (fwOn) "Firewall\nON" else "Firewall")

            rv.setInt(
                R.id.w_btn_record,
                "setBackgroundResource",
                if (recOn) R.drawable.bg_ios_widget_pill_active else R.drawable.bg_ios_widget_pill,
            )
            rv.setTextViewText(R.id.w_btn_record, if (recOn) "Rekam\nON" else "Rekam")

            rv.setInt(
                R.id.w_btn_torch,
                "setBackgroundResource",
                if (torchOn) R.drawable.bg_ios_widget_pill_active else R.drawable.bg_ios_widget_pill,
            )
            rv.setTextViewText(R.id.w_btn_torch, if (torchOn) "Senter\nON" else "Senter")

            val ramPct = try {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(mi)
                if (mi.totalMem > 0) (((mi.totalMem - mi.availMem) * 100.0) / mi.totalMem).roundToInt() else -1
            } catch (_: Throwable) {
                -1
            }
            rv.setTextViewText(R.id.w_btn_ram, if (ramPct >= 0) "RAM\n$ramPct%" else "RAM")

            rv.setOnClickPendingIntent(R.id.w_btn_firewall, broadcastPi(ctx, 61, ACTION_TOGGLE_FW))
            rv.setOnClickPendingIntent(R.id.w_btn_record, broadcastPi(ctx, 62, ACTION_TOGGLE_REC))
            rv.setOnClickPendingIntent(R.id.w_btn_torch, broadcastPi(ctx, 63, ACTION_TOGGLE_TORCH))
            rv.setOnClickPendingIntent(R.id.w_btn_ram, broadcastPi(ctx, 65, ACTION_CLEAN_RAM))
            rv.setOnClickPendingIntent(R.id.w_btn_standby, broadcastPi(ctx, 64, ACTION_OPEN_STANDBY))
            return rv
        }

        private fun broadcastPi(ctx: Context, req: Int, action: String): PendingIntent {
            val i = Intent(ctx, IosControlWidgetProvider::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                ctx, req, i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

class IosPhoto4x4WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = IosPhotoWidgetHelper.buildViews(context, 420, 420, 71)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }
}

class IosPhoto6x4WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = IosPhotoWidgetHelper.buildViews(context, 580, 380, 72)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }
}

class IosPhoto4x6WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = IosPhotoWidgetHelper.buildViews(context, 380, 580, 73)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }
}

class IosAndroid18WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildViews(context)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }

    companion object {
        internal fun buildViews(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_ios_android18)
            val batt = readBatteryQuick(ctx)
            val ramPct = readRamPctQuick(ctx)
            val fps = FpsRepository.get()
            val fpsPart = if (fps.ok()) " · ${fps.fps.roundToInt()} FPS" else ""
            val tempPart = if (batt.tempC > 0f) String.format(Locale.US, " · %.0f°C", batt.tempC) else ""
            val glance = when {
                batt.charging -> "Mengisi daya${tempPart}${fpsPart}"
                fps.ok() -> "Android 18 · ${fps.fps.roundToInt()} FPS"
                else -> "Android 17/18 Expressive"
            }
            rv.setTextViewText(R.id.widget_a18_glance, glance)
            rv.setTextViewText(
                R.id.widget_a18_stats,
                "BAT ${if (batt.pct >= 0) "${batt.pct}%" else "–"} · RAM ${if (ramPct >= 0) "$ramPct%" else "–"}$tempPart",
            )
            rv.setOnClickPendingIntent(
                R.id.widget_a18_ram_btn,
                PendingIntent.getBroadcast(
                    ctx,
                    81,
                    Intent(ctx, IosControlWidgetProvider::class.java).setAction(IosControlWidgetProvider.ACTION_CLEAN_RAM),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            val openLauncher = Intent(ctx, IosLauncherActivity::class.java).apply {
                putExtra(IosLauncherActivity.EXTRA_PREVIEW_ONLY, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            rv.setOnClickPendingIntent(
                R.id.widget_a18_launcher_btn,
                PendingIntent.getActivity(ctx, 82, openLauncher, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            )
            rv.setOnClickPendingIntent(
                R.id.widget_a18_left,
                PendingIntent.getActivity(
                    ctx,
                    83,
                    Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            return rv
        }
    }
}

class IosWaifuWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildViews(context)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_NEXT_QUOTE) {
            val prefs = Prefs.get(context)
            prefs.setWaifuQuoteOffset(prefs.waifuQuoteOffset() + 1)
            val awm = AppWidgetManager.getInstance(context)
            val ids = awm?.getAppWidgetIds(ComponentName(context, IosWaifuWidgetProvider::class.java))
            if (ids != null && ids.isNotEmpty()) {
                val views = buildViews(context)
                for (id in ids) awm.updateAppWidget(id, views)
            }
        }
    }

    companion object {
        const val ACTION_NEXT_QUOTE = "com.wakanakinme.aiservise.widget.NEXT_WAIFU_QUOTE"

        internal fun buildViews(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_ios_waifu)
            val raw = CustomImageStore.loadWidgetPhotoBitmap(ctx, maxDim = 256)
                ?: BitmapFactory.decodeResource(ctx.resources, R.drawable.app_bg_custom)
            if (raw != null) {
                rv.setImageViewBitmap(R.id.widget_waifu_avatar, IosPhotoWidgetHelper.cropRounded(raw, 192, 192, 36f))
            }
            val batt = readBatteryQuick(ctx)
            val ramPct = readRamPctQuick(ctx)
            val fps = FpsRepository.get()
            val maxHz = detectMaxDisplayHz(ctx)
            val q = WaifuDailyQuotes.getQuote(
                offset = Prefs.get(ctx).waifuQuoteOffset(),
                battPct = batt.pct,
                battCharging = batt.charging,
                battTemp = if (batt.tempC > 0f) batt.tempC else Float.NaN,
                ramPct = ramPct,
                fps = if (fps.ok()) fps.fps.roundToInt() else -1,
                maxHz = maxHz,
            )
            rv.setTextViewText(R.id.widget_waifu_title, "Wakana · ${q.badge}")
            rv.setTextViewText(R.id.widget_waifu_quote, q.text)
            val fpsStr = if (fps.ok()) " · ${fps.fps.roundToInt()} FPS" else ""
            rv.setTextViewText(
                R.id.widget_waifu_stats,
                "BAT ${if (batt.pct >= 0) "${batt.pct}%" else "–"} · RAM ${if (ramPct >= 0) "$ramPct%" else "–"}$fpsStr · Ketuk ganti kata",
            )
            rv.setOnClickPendingIntent(
                R.id.widget_waifu_ram_btn,
                PendingIntent.getBroadcast(
                    ctx,
                    91,
                    Intent(ctx, IosControlWidgetProvider::class.java).setAction(IosControlWidgetProvider.ACTION_CLEAN_RAM),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            val openLauncher = Intent(ctx, IosLauncherActivity::class.java).apply {
                putExtra(IosLauncherActivity.EXTRA_PREVIEW_ONLY, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            rv.setOnClickPendingIntent(
                R.id.widget_waifu_avatar,
                PendingIntent.getActivity(ctx, 92, openLauncher, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            )
            rv.setOnClickPendingIntent(
                R.id.widget_waifu_text_box,
                PendingIntent.getBroadcast(
                    ctx,
                    93,
                    Intent(ctx, IosWaifuWidgetProvider::class.java).setAction(ACTION_NEXT_QUOTE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            return rv
        }
    }
}

class IosSpecs4x4WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildViews(context)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }

    companion object {
        internal fun buildViews(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_ios_specs_4x4)
            val maxHz = detectMaxDisplayHz(ctx)
            val batt = readBatteryQuick(ctx)
            val ramPct = readRamPctQuick(ctx)
            val cores = Runtime.getRuntime().availableProcessors()
            val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64"
            val fps = FpsRepository.get()

            rv.setTextViewText(R.id.widget_specs44_device, "${Build.MANUFACTURER} ${Build.MODEL}".trim())
            rv.setTextViewText(R.id.widget_specs44_hz, "$maxHz Hz")
            rv.setTextViewText(
                R.id.widget_specs44_soc,
                "Android ${Build.VERSION.RELEASE} · $cores Core · $abi",
            )
            val tempStr = if (batt.tempC > 0f) String.format(Locale.US, "%.1f°C", batt.tempC) else "–°C"
            val voltStr = if (batt.voltMv > 0) String.format(Locale.US, "%.2fV", batt.voltMv / 1000f) else "–V"
            val chargeLabel = if (batt.charging) "Cas" else "Daya"
            rv.setTextViewText(
                R.id.widget_specs44_batt,
                "Baterai ${if (batt.pct >= 0) "${batt.pct}%" else "–"} ($chargeLabel)\n$tempStr · $voltStr",
            )
            val ramText = if (ramPct >= 0) "$ramPct%" else "–"
            rv.setTextViewText(
                R.id.widget_specs44_ram_cpu,
                "RAM Terpakai $ramText · $cores Core CPU",
            )
            rv.setTextViewText(
                R.id.widget_specs44_net,
                if (fps.ok()) "FPS Aktif: ${fps.fps.roundToInt()} FPS · Refresh Maks $maxHz Hz" else "Refresh Layar Maks: $maxHz Hz",
            )
            rv.setOnClickPendingIntent(
                R.id.widget_specs44_ram_btn,
                PendingIntent.getBroadcast(
                    ctx,
                    101,
                    Intent(ctx, IosControlWidgetProvider::class.java).setAction(IosControlWidgetProvider.ACTION_CLEAN_RAM),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            rv.setOnClickPendingIntent(
                R.id.widget_specs44_open_btn,
                PendingIntent.getActivity(
                    ctx,
                    102,
                    Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            return rv
        }
    }
}

class IosSpecsWideWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildViews(context)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }

    companion object {
        internal fun buildViews(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_ios_specs_wide)
            val maxHz = detectMaxDisplayHz(ctx)
            val batt = readBatteryQuick(ctx)
            val ramPct = readRamPctQuick(ctx)
            val cores = Runtime.getRuntime().availableProcessors()
            val fps = FpsRepository.get()

            rv.setTextViewText(
                R.id.widget_specs_wide_title,
                "${Build.MODEL} · $maxHz Hz · Android ${Build.VERSION.RELEASE}",
            )
            val tempStr = if (batt.tempC > 0f) String.format(Locale.US, "%.1f°C", batt.tempC) else "–"
            val fpsStr = if (fps.ok()) "${fps.fps.roundToInt()} FPS" else "$maxHz Hz"
            rv.setTextViewText(
                R.id.widget_specs_wide_line1,
                "BAT ${if (batt.pct >= 0) "${batt.pct}%" else "–"} ($tempStr) · RAM ${if (ramPct >= 0) "$ramPct%" else "–"} · $fpsStr",
            )
            rv.setTextViewText(
                R.id.widget_specs_wide_line2,
                "$cores Core CPU · ${Build.HARDWARE} · Ketuk Bersih RAM",
            )
            rv.setOnClickPendingIntent(
                R.id.widget_specs_wide_ram_btn,
                PendingIntent.getBroadcast(
                    ctx,
                    111,
                    Intent(ctx, IosControlWidgetProvider::class.java).setAction(IosControlWidgetProvider.ACTION_CLEAN_RAM),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            rv.setOnClickPendingIntent(
                R.id.widget_specs_wide_info,
                PendingIntent.getActivity(
                    ctx,
                    112,
                    Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            return rv
        }
    }
}

internal fun detectMaxDisplayHz(ctx: Context): Int {
    return try {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val maxRate = display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: display?.refreshRate ?: 60f
        maxRate.roundToInt().coerceAtLeast(60)
    } catch (_: Throwable) {
        60
    }
}

private data class QuickBattInfo(val pct: Int, val tempC: Float, val charging: Boolean, val voltMv: Int)

private fun readBatteryQuick(ctx: Context): QuickBattInfo {
    val sticky = try {
        ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    } catch (_: Throwable) {
        null
    } ?: return QuickBattInfo(-1, 0f, false, 0)
    val lv = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val sc = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    val tp = sticky.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
    val mv = sticky.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
    val st = sticky.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val plugged = sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    val pct = if (lv >= 0 && sc > 0) (lv * 100f / sc).roundToInt() else -1
    val tempC = if (tp != Int.MIN_VALUE) tp / 10f else 0f
    return QuickBattInfo(pct, tempC, st == BatteryManager.BATTERY_STATUS_CHARGING || plugged, mv)
}

private fun readRamPctQuick(ctx: Context): Int {
    return try {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        if (mi.totalMem > 0) (((mi.totalMem - mi.availMem) * 100.0) / mi.totalMem).roundToInt() else -1
    } catch (_: Throwable) {
        -1
    }
}

private object IosPhotoWidgetHelper {
    fun buildViews(ctx: Context, targetW: Int, targetH: Int, reqCode: Int): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_ios_photo)
        val raw = CustomImageStore.loadWidgetPhotoBitmap(ctx, maxDim = maxOf(targetW, targetH))
            ?: BitmapFactory.decodeResource(ctx.resources, R.drawable.app_bg_custom)
        if (raw != null) {
            val rounded = cropRounded(raw, targetW, targetH, 40f)
            rv.setImageViewBitmap(R.id.widget_photo_image, rounded)
        }
        val quote = WaifuDailyQuotes.getQuote(offset = Prefs.get(ctx).waifuQuoteOffset())
        rv.setTextViewText(R.id.widget_photo_badge, "♡ ${quote.text}")

        val pickIntent = Intent(ctx, IosLauncherActivity::class.java).apply {
            putExtra(IosLauncherActivity.EXTRA_PREVIEW_ONLY, true)
            putExtra(IosLauncherActivity.EXTRA_PICK_WIDGET_PHOTO, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pi = PendingIntent.getActivity(
            ctx,
            reqCode,
            pickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        rv.setOnClickPendingIntent(R.id.widget_photo_root, pi)
        return rv
    }

    internal fun cropRounded(src: Bitmap, outW: Int, outH: Int, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = maxOf(outW.toFloat() / src.width.toFloat(), outH.toFloat() / src.height.toFloat())
        val dx = (outW - src.width * scale) * 0.5f
        val dy = (outH - src.height * scale) * 0.5f
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        shader.setLocalMatrix(m)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = shader
            isFilterBitmap = true
        }
        canvas.drawRoundRect(RectF(0f, 0f, outW.toFloat(), outH.toFloat()), radius, radius, paint)
        return out
    }
}

object IosWidgetUpdater {
    fun refreshAll(ctx: Context) {
        try {
            val awm = AppWidgetManager.getInstance(ctx) ?: return
            val clockIds = awm.getAppWidgetIds(ComponentName(ctx, IosClockSystemWidgetProvider::class.java))
            if (clockIds.isNotEmpty()) {
                val views = IosClockSystemWidgetProvider.buildViews(ctx)
                for (id in clockIds) awm.updateAppWidget(id, views)
            }
            val ctrlIds = awm.getAppWidgetIds(ComponentName(ctx, IosControlWidgetProvider::class.java))
            if (ctrlIds.isNotEmpty()) {
                val views = IosControlWidgetProvider.buildViews(ctx)
                for (id in ctrlIds) awm.updateAppWidget(id, views)
            }
            val p44 = awm.getAppWidgetIds(ComponentName(ctx, IosPhoto4x4WidgetProvider::class.java))
            if (p44.isNotEmpty()) {
                val views = IosPhotoWidgetHelper.buildViews(ctx, 420, 420, 71)
                for (id in p44) awm.updateAppWidget(id, views)
            }
            val p64 = awm.getAppWidgetIds(ComponentName(ctx, IosPhoto6x4WidgetProvider::class.java))
            if (p64.isNotEmpty()) {
                val views = IosPhotoWidgetHelper.buildViews(ctx, 580, 380, 72)
                for (id in p64) awm.updateAppWidget(id, views)
            }
            val p46 = awm.getAppWidgetIds(ComponentName(ctx, IosPhoto4x6WidgetProvider::class.java))
            if (p46.isNotEmpty()) {
                val views = IosPhotoWidgetHelper.buildViews(ctx, 380, 580, 73)
                for (id in p46) awm.updateAppWidget(id, views)
            }
            val a18Ids = awm.getAppWidgetIds(ComponentName(ctx, IosAndroid18WidgetProvider::class.java))
            if (a18Ids.isNotEmpty()) {
                val views = IosAndroid18WidgetProvider.buildViews(ctx)
                for (id in a18Ids) awm.updateAppWidget(id, views)
            }
            val waifuIds = awm.getAppWidgetIds(ComponentName(ctx, IosWaifuWidgetProvider::class.java))
            if (waifuIds.isNotEmpty()) {
                val views = IosWaifuWidgetProvider.buildViews(ctx)
                for (id in waifuIds) awm.updateAppWidget(id, views)
            }
            val specs44Ids = awm.getAppWidgetIds(ComponentName(ctx, IosSpecs4x4WidgetProvider::class.java))
            if (specs44Ids.isNotEmpty()) {
                val views = IosSpecs4x4WidgetProvider.buildViews(ctx)
                for (id in specs44Ids) awm.updateAppWidget(id, views)
            }
            val specsWideIds = awm.getAppWidgetIds(ComponentName(ctx, IosSpecsWideWidgetProvider::class.java))
            if (specsWideIds.isNotEmpty()) {
                val views = IosSpecsWideWidgetProvider.buildViews(ctx)
                for (id in specsWideIds) awm.updateAppWidget(id, views)
            }
        } catch (_: Throwable) {
        }
    }
}
