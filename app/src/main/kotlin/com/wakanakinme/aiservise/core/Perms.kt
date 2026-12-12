package com.wakanakinme.aiservise.core

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.wakanakinme.aiservise.access.WakanaAccessibilityService

/** Permission checks and the settings screens that fix them. */
object Perms {
    @JvmStatic
    fun canDrawOverlays(c: Context): Boolean = Settings.canDrawOverlays(c)

    @JvmStatic
    fun canWriteSettings(c: Context): Boolean = Settings.System.canWrite(c)

    @JvmStatic
    fun dndAccess(c: Context): Boolean {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        return nm != null && nm.isNotificationPolicyAccessGranted
    }

    @JvmStatic
    fun ignoringBattery(c: Context): Boolean {
        val pm = c.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return pm != null && pm.isIgnoringBatteryOptimizations(c.packageName)
    }

    @JvmStatic
    fun notificationsGranted(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    @JvmStatic
    fun accessibilityEnabled(c: Context): Boolean {
        if (WakanaAccessibilityService.instance != null) return true
        val enabled = Settings.Secure.getString(
            c.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = ComponentName(c, WakanaAccessibilityService::class.java)
        val full = me.flattenToString()
        val shortName = me.flattenToShortString()
        return enabled.split(':').any {
            it.equals(full, ignoreCase = true) || it.equals(shortName, ignoreCase = true)
        }
    }

    @JvmStatic
    fun notificationListenerEnabled(c: Context): Boolean {
        val enabled = Settings.Secure.getString(
            c.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val pkgPrefix = "${c.packageName}/"
        return enabled.split(':').any {
            it.startsWith(pkgPrefix, ignoreCase = true)
        }
    }

    @JvmStatic
    fun overlaySettings(c: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))

    @JvmStatic
    fun accessibilitySettings(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    @JvmStatic
    fun notificationListenerSettings(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    @JvmStatic
    fun writeSettings(c: Context): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${c.packageName}"))

    @JvmStatic
    fun dndSettings(): Intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    @JvmStatic
    @SuppressLint("BatteryLife")
    fun batteryRequest(c: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}"))

    @JvmStatic
    fun appDetails(c: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))

    @JvmStatic
    fun duraSpeedEnabled(c: Context): Int = try {
        Settings.Global.getInt(c.contentResolver, "setting.duraspeed.enabled", -1)
    } catch (_: Throwable) {
        -1
    }

    @JvmStatic
    fun hasPackage(c: Context, pkg: String): Boolean = try {
        c.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Throwable) {
        false
    }

    @JvmStatic
    fun isTranssionOrMtk(c: Context): Boolean {
        val mfg = Build.MANUFACTURER.lowercase()
        if (mfg.contains("infinix") || mfg.contains("tecno") || mfg.contains("itel")) return true
        return hasPackage(c, "com.transsion.phonemaster") ||
            hasPackage(c, "com.mediatek.duraspeed")
    }

    @JvmStatic
    fun openOemBackgroundSettings(c: Context): Boolean {
        val pm = c.packageManager
        val candidates = listOf(
            ComponentName("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"),
            ComponentName("com.transsion.phonemaster", "com.transsion.phonemaster.startupmanager.StartupManagerActivity"),
            ComponentName("com.transsion.phonemaster", "com.cyin.himgr.application.StartupManagerActivity"),
            ComponentName("com.transsion.batterymanagement", "com.transsion.batterymanagement.PowerManagementActivity"),
            ComponentName("com.mediatek.duraspeed", "com.mediatek.duraspeed.MainActivity"),
        )
        for (cn in candidates) {
            val i = Intent().setComponent(cn)
            if (pm.resolveActivity(i, 0) != null && launchDirect(c, i)) return true
        }
        val pkgIntents = listOf("com.transsion.phonemaster", "com.mediatek.duraspeed")
        for (pkg in pkgIntents) {
            val i = pm.getLaunchIntentForPackage(pkg)
            if (i != null && launchDirect(c, i)) return true
        }
        if (!ignoringBattery(c) && launchDirect(c, batteryRequest(c))) return true
        if (launchDirect(c, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) return true
        return launch(c, appDetails(c))
    }

    private fun launchDirect(c: Context, i: Intent): Boolean = try {
        if (c !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i)
        true
    } catch (_: Throwable) {
        false
    }

    @JvmStatic
    fun launch(c: Context, i: Intent): Boolean = try {
        if (c !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i)
        true
    } catch (t: Throwable) {
        Dbg.d("perms", "gagal buka ${i.action}: $t")
        try {
            val d = appDetails(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(d)
        } catch (_: Throwable) {
        }
        false
    }
}
