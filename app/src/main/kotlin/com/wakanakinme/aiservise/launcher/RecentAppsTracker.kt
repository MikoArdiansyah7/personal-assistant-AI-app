package com.wakanakinme.aiservise.launcher

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager

/**
 * Tracks recently opened apps (newest first) via Accessibility window changes
 * and Launcher opens, with optional UsageStats fallback when granted.
 */
object RecentAppsTracker {
    data class RecentRecord(
        val packageName: String,
        val lastOpenedMs: Long,
    )

    private val lock = Any()
    private val inMemory = ArrayList<RecentRecord>(24)
    private var loadedFromPrefs = false

    private fun ensureLoaded(ctx: Context) {
        if (loadedFromPrefs) return
        loadedFromPrefs = true
        val raw = Prefs.get(ctx).launcherRecentPackages()
        for ((pkg, ts) in raw) {
            if (inMemory.none { it.packageName == pkg }) {
                inMemory.add(RecentRecord(pkg, ts))
            }
        }
    }

    private fun isIgnoredPackage(ctx: Context, pkg: String): Boolean {
        if (pkg.isBlank()) return true
        if (pkg == ctx.packageName) return true
        if (pkg == "com.android.systemui" || pkg == "android") return true
        if (pkg.contains("inputmethod") || pkg.contains("permissioncontroller")) return true
        if (pkg.contains("launcher3") || pkg.contains("nexuslauncher")) return true
        return false
    }

    @JvmStatic
    fun record(ctx: Context, pkg: String?) {
        if (pkg.isNullOrBlank() || isIgnoredPackage(ctx, pkg)) return
        val now = System.currentTimeMillis()
        synchronized(lock) {
            ensureLoaded(ctx)
            inMemory.removeAll { it.packageName == pkg }
            inMemory.add(0, RecentRecord(pkg, now))
            while (inMemory.size > 20) {
                inMemory.removeAt(inMemory.lastIndex)
            }
            Prefs.get(ctx).setLauncherRecentPackages(inMemory.map { it.packageName to it.lastOpenedMs })
        }
    }

    fun listRecent(ctx: Context, iconStyle: Int, tintIdx: Int): List<Pair<LauncherAppEntry, Long>> {
        val pm = ctx.packageManager
        val records = synchronized(lock) {
            ensureLoaded(ctx)
            inMemory.toMutableList()
        }

        // Enrich with UsageStats if permission happens to be granted on device
        try {
            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            val now = System.currentTimeMillis()
            val stats = usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 86_400_000L, now)
            if (!stats.isNullOrEmpty()) {
                val sorted = stats
                    .filter { it.lastTimeUsed > 0L && !isIgnoredPackage(ctx, it.packageName) }
                    .sortedByDescending { it.lastTimeUsed }
                for (st in sorted.take(15)) {
                    val existing = records.indexOfFirst { it.packageName == st.packageName }
                    if (existing < 0) {
                        records.add(RecentRecord(st.packageName, st.lastTimeUsed))
                    } else if (st.lastTimeUsed > records[existing].lastOpenedMs) {
                        records[existing] = RecentRecord(st.packageName, st.lastTimeUsed)
                    }
                }
                records.sortByDescending { it.lastOpenedMs }
            }
        } catch (_: Throwable) {
        }

        val tintColor = IosIconRenderer.tintColorFor(tintIdx)
        val out = ArrayList<Pair<LauncherAppEntry, Long>>(records.size)
        val seen = HashSet<String>()
        for (rec in records) {
            if (!seen.add(rec.packageName)) continue
            val launch = try {
                pm.getLaunchIntentForPackage(rec.packageName)
            } catch (_: Throwable) {
                null
            } ?: continue
            val comp = launch.component
            val actName = comp?.className ?: ""
            val ri = pm.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(rec.packageName),
                0,
            )
            val label = try {
                ri?.loadLabel(pm)?.toString()?.trim()?.ifEmpty { null }
                    ?: pm.getApplicationLabel(pm.getApplicationInfo(rec.packageName, 0)).toString()
            } catch (_: Throwable) {
                rec.packageName
            }
            val rawDrawable = try {
                ri?.loadIcon(pm) ?: pm.getApplicationIcon(rec.packageName)
            } catch (_: Throwable) {
                pm.defaultActivityIcon
            }
            val bmp = IosIconRenderer.renderAppIcon(pm, rawDrawable, iconStyle, tintColor, 168)
            val entry = LauncherAppEntry(
                packageName = rec.packageName,
                activityName = actName,
                label = label,
                categoryGroup = IosLauncherManager.categorizePackage(ctx, rec.packageName),
                icon = IosLauncherManager.bitmapToImage(bmp),
            )
            out.add(entry to rec.lastOpenedMs)
            if (out.size >= 16) break
        }
        return out
    }

    fun dismissAndForceStopIfPossible(ctx: Context, pkg: String) {
        synchronized(lock) {
            ensureLoaded(ctx)
            inMemory.removeAll { it.packageName == pkg }
            Prefs.get(ctx).setLauncherRecentPackages(inMemory.map { it.packageName to it.lastOpenedMs })
        }
        if (ShizukuManager.hasShellAccess(ctx)) {
            ShellCommandRunner.runShell("am force-stop \"$pkg\" 2>/dev/null", 2500L)
        }
    }

    fun clearUnlocked(ctx: Context, lockedPackages: Set<String>): Int {
        val toKill = synchronized(lock) {
            ensureLoaded(ctx)
            val unlocked = inMemory.filter { it.packageName !in lockedPackages }
            inMemory.retainAll { it.packageName in lockedPackages }
            Prefs.get(ctx).setLauncherRecentPackages(inMemory.map { it.packageName to it.lastOpenedMs })
            unlocked.map { it.packageName }
        }
        if (ShizukuManager.hasShellAccess(ctx) && toKill.isNotEmpty()) {
            val script = toKill.take(12).joinToString("; ") { "am force-stop \"$it\" 2>/dev/null" }
            ShellCommandRunner.runShell(script, 3500L)
        }
        return toKill.size
    }

    fun clearAll(ctx: Context) {
        clearUnlocked(ctx, emptySet())
    }
}
