package com.wakanakinme.aiservise.launcher

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks recently opened apps (newest first) via Accessibility window changes
 * and Launcher opens, with optional UsageStats fallback and scaled real-screen preview cache.
 */
object RecentAppsTracker {
    data class RecentRecord(
        val packageName: String,
        val lastOpenedMs: Long,
    )

    private val lock = Any()
    private val inMemory = ArrayList<RecentRecord>(24)
    private var loadedFromPrefs = false

    private val previewCache = LruCache<String, ImageBitmap>(16)
    private val _previewVersion = MutableStateFlow(0)
    val previewVersion: StateFlow<Int> = _previewVersion.asStateFlow()

    private var legacyCleared = false

    private fun shotsDir(ctx: Context): File {
        if (!legacyCleared) {
            legacyCleared = true
            try {
                val oldDir = File(ctx.cacheDir, "recents_shots")
                if (oldDir.exists()) oldDir.deleteRecursively()
            } catch (_: Throwable) {
            }
        }
        return File(ctx.cacheDir, "recents_shots_v2").apply { if (!exists()) mkdirs() }
    }

    private fun shotFile(ctx: Context, pkg: String): File {
        val safeName = pkg.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(shotsDir(ctx), "$safeName.jpg")
    }

    @JvmStatic
    fun savePreviewBitmap(ctx: Context, pkg: String, source: Bitmap) {
        if (pkg.isBlank() || isIgnoredPackage(ctx, pkg)) return
        if (source.width <= 0 || source.height <= 0) return
        try {
            val targetW = 540
            val scaled = if (source.width > targetW) {
                val targetH = ((source.height.toFloat() / source.width.toFloat()) * targetW)
                    .toInt()
                    .coerceAtLeast(1)
                Bitmap.createScaledBitmap(source, targetW, targetH, true)
            } else {
                source.copy(Bitmap.Config.ARGB_8888, false)
            }
            if (scaled != null) {
                val out = shotFile(ctx, pkg)
                val tmp = File(out.parentFile, "${out.name}.tmp")
                FileOutputStream(tmp).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
                if (tmp.exists()) {
                    if (out.exists()) out.delete()
                    tmp.renameTo(out)
                }
                previewCache.put(pkg, scaled.asImageBitmap())
                _previewVersion.value = _previewVersion.value + 1
            }
        } catch (_: Throwable) {
        }
    }

    fun loadPreviewImage(ctx: Context, pkg: String): ImageBitmap? {
        previewCache.get(pkg)?.let { return it }
        val file = shotFile(ctx, pkg)
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val img = bmp.asImageBitmap()
            previewCache.put(pkg, img)
            img
        } catch (_: Throwable) {
            null
        }
    }

    private fun deletePreview(ctx: Context, pkg: String) {
        previewCache.remove(pkg)
        try {
            shotFile(ctx, pkg).delete()
        } catch (_: Throwable) {
        }
    }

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
        val low = pkg.lowercase()
        if (low.contains("launcher3") || low.contains("nexuslauncher") ||
            low.contains("xoslauncher") || low.contains("hilauncher") ||
            low == "com.miui.home" || low == "com.sec.android.app.launcher"
        ) {
            return true
        }
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = ctx.packageManager.queryIntentActivities(homeIntent, 0)
            if (resolved.any { it.activityInfo?.packageName == pkg }) return true
        } catch (_: Throwable) {
        }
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
                val dropped = inMemory.removeAt(inMemory.lastIndex)
                deletePreview(ctx, dropped.packageName)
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
            if (!IosLauncherManager.isPackageActiveAndUnfrozen(pm, rec.packageName)) continue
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

    fun removePackage(ctx: Context, pkg: String) {
        if (pkg.isBlank()) return
        synchronized(lock) {
            ensureLoaded(ctx)
            inMemory.removeAll { it.packageName == pkg }
            Prefs.get(ctx).setLauncherRecentPackages(inMemory.map { it.packageName to it.lastOpenedMs })
        }
        deletePreview(ctx, pkg)
    }

    fun dismissAndForceStopIfPossible(ctx: Context, pkg: String) {
        removePackage(ctx, pkg)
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
        for (pkg in toKill) {
            deletePreview(ctx, pkg)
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
