package com.wakanakinme.aiservise.features

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.provider.Settings
import com.wakanakinme.aiservise.fps.ForegroundTracker
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager

/** Frees RAM by ending background processes of installed apps (plus am kill-all via Shizuku). */
object RamCleaner {
    class Result(
        @JvmField val freedBytes: Long,
        @JvmField val apps: Int,
        @JvmField val deep: Boolean,
        @JvmField val limited: Boolean
    )

    @JvmStatic
    fun availMem(c: Context): Long {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem
    }

    private fun protectedPackages(c: Context): Set<String> {
        val keep = HashSet<String>()
        keep.add(c.packageName)
        keep.add("android")
        keep.add("com.android.systemui")
        keep.add("com.android.phone")
        keep.add("com.android.vending")
        keep.add("com.google.android.gms")
        keep.add("com.google.android.gsf")
        keep.add(ShizukuManager.MANAGER_PACKAGE)
        val fg = ForegroundTracker.raw()
        if (fg.isNotEmpty()) keep.add(fg)
        val hint = ForegroundTracker.pkg()
        if (hint.isNotEmpty()) keep.add(hint)
        try {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            for (ri in c.packageManager.queryIntentActivities(home, 0)) {
                keep.add(ri.activityInfo.packageName)
            }
            val ime = Settings.Secure.getString(c.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            if (ime != null && ime.contains("/")) keep.add(ime.substring(0, ime.indexOf('/')))
        } catch (_: Throwable) {
        }
        return keep
    }

    @Suppress("DEPRECATION")
    @JvmStatic
    fun clean(c: Context): Result {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val pm = c.packageManager
        val before = availMem(c)
        val keep = protectedPackages(c)
        var n = 0
        val shizuku = ShizukuManager.state(c) == ShizukuManager.READY
        val oldRules = Build.VERSION.SDK_INT < 34
        try {
            if (!oldRules) throw IllegalStateException("killBackgroundProcesses only reaches this app on Android 14+")
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val seen = HashSet<String>()
            for (ri in pm.queryIntentActivities(main, 0)) {
                val p = ri.activityInfo.packageName
                if (keep.contains(p) || !seen.add(p)) continue
                val ai = ri.activityInfo.applicationInfo
                val system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                if (system) continue
                try {
                    am.killBackgroundProcesses(p)
                    n++
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
        var deep = false
        if (shizuku) {
            deep = ShellCommandRunner.runShell("am kill-all", 6000).ok()
        }
        try {
            Thread.sleep(800)
        } catch (_: InterruptedException) {
        }
        return Result(availMem(c) - before, n, deep, !oldRules && !shizuku)
    }
}
