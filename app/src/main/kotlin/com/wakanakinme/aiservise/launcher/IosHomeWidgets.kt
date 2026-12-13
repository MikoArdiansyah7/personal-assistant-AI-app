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
import android.net.VpnService
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.widget.RemoteViews
import android.widget.Toast
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.Perms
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

private object IosPhotoWidgetHelper {
    fun buildViews(ctx: Context, targetW: Int, targetH: Int, reqCode: Int): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_ios_photo)
        val raw = CustomImageStore.loadWidgetPhotoBitmap(ctx, maxDim = maxOf(targetW, targetH))
            ?: BitmapFactory.decodeResource(ctx.resources, R.drawable.app_bg_custom)
        if (raw != null) {
            val rounded = cropRounded(raw, targetW, targetH, 40f)
            rv.setImageViewBitmap(R.id.widget_photo_image, rounded)
        }
        val hasCustom = CustomImageStore.hasCustomWidgetPhoto(ctx)
        rv.setTextViewText(R.id.widget_photo_badge, if (hasCustom) "Foto iOS · Ketuk ganti" else "Ketuk pilih foto")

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

    private fun cropRounded(src: Bitmap, outW: Int, outH: Int, radius: Float): Bitmap {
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
        } catch (_: Throwable) {
        }
    }
}
