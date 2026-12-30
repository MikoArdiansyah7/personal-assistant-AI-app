package com.wakanakinme.aiservise.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.wakanakinme.aiservise.overlay.MediaFilter
import java.util.Locale

data class LauncherAppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val categoryGroup: String,
    val icon: ImageBitmap,
) {
    val componentName: ComponentName
        get() = ComponentName(packageName, activityName)
}

/**
 * Shared app catalog helper used by Game Space.
 * Launcher Home screen, Recents switcher, Freeform windows, and non-weather widgets have been removed.
 */
object IosLauncherManager {

    /**
     * Returns true only when [pkg] is installed, enabled, and NOT frozen/suspended/disabled/archived.
     */
    @Suppress("DEPRECATION")
    fun isPackageActiveAndUnfrozen(
        pm: PackageManager,
        pkg: String,
        activityName: String? = null,
        cachedActivityInfo: android.content.pm.ActivityInfo? = null,
    ): Boolean {
        if (pkg.isBlank()) return false
        return try {
            val appInfo = pm.getApplicationInfo(pkg, 0)
            if (!appInfo.enabled) return false
            if ((appInfo.flags and ApplicationInfo.FLAG_INSTALLED) == 0) return false
            if ((appInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0) return false
            if (Build.VERSION.SDK_INT >= 35 && appInfo.isArchived) return false
            if (Build.VERSION.SDK_INT >= 29) {
                val suspended = try {
                    pm.isPackageSuspended(pkg)
                } catch (_: Throwable) {
                    false
                }
                if (suspended) return false
            }
            val appState = pm.getApplicationEnabledSetting(pkg)
            if (appState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                appState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
                appState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED
            ) {
                return false
            }
            if (cachedActivityInfo != null) {
                if (!cachedActivityInfo.enabled) return false
                val actState = pm.getComponentEnabledSetting(ComponentName(pkg, cachedActivityInfo.name))
                if (actState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                    actState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                ) {
                    return false
                }
            }
            if (!activityName.isNullOrBlank()) {
                val actState = pm.getComponentEnabledSetting(ComponentName(pkg, activityName))
                if (actState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                    actState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                ) {
                    return false
                }
            }
            pm.getLaunchIntentForPackage(pkg) != null
        } catch (_: Throwable) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun loadLaunchableApps(ctx: Context, iconStyle: Int, tintIdx: Int): List<LauncherAppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        val byPkg = LinkedHashMap<String, List<android.content.pm.ResolveInfo>>()
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            val list = byPkg[pkg] as? MutableList
                ?: ArrayList<android.content.pm.ResolveInfo>(2).also { byPkg[pkg] = it }
            list.add(ri)
        }

        val seenPkgs = HashSet<String>(byPkg.size)
        val tintColor = IosIconRenderer.tintColorFor(tintIdx)
        val out = ArrayList<LauncherAppEntry>(byPkg.size)

        for ((pkg, candidates) in byPkg) {
            if (!seenPkgs.add(pkg)) continue
            val primaryCls = try {
                pm.getLaunchIntentForPackage(pkg)?.component?.className
            } catch (_: Throwable) {
                null
            }
            val ri = candidates.firstOrNull { it.activityInfo?.name == primaryCls } ?: candidates.first()
            val ai = ri.activityInfo ?: continue
            val act = ai.name ?: continue
            if (!isPackageActiveAndUnfrozen(pm, pkg, act, ai)) continue
            val label = try {
                ri.loadLabel(pm).toString().trim().ifEmpty { pkg }
            } catch (_: Throwable) {
                pkg
            }
            val rawDrawable = try {
                ri.loadIcon(pm)
            } catch (_: Throwable) {
                pm.defaultActivityIcon
            }
            val bmp = IosIconRenderer.renderAppIcon(pm, rawDrawable, iconStyle, tintColor, 168)
            out.add(
                LauncherAppEntry(
                    packageName = pkg,
                    activityName = act,
                    label = label,
                    categoryGroup = categorizeApp(ctx, ai.applicationInfo, pkg),
                    icon = bmp.asImageBitmap(),
                ),
            )
        }

        out.sortBy { it.label.lowercase(Locale.getDefault()) }
        return out
    }

    fun launchApp(ctx: Context, entry: LauncherAppEntry): Boolean {
        GameSpaceManager.onAppOpened(ctx, entry.packageName)
        return try {
            val i = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                if (entry.activityName.isNotEmpty()) {
                    component = entry.componentName
                } else {
                    setPackage(entry.packageName)
                }
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            ctx.startActivity(i)
            true
        } catch (_: Throwable) {
            try {
                val fallback = ctx.packageManager.getLaunchIntentForPackage(entry.packageName)
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(fallback)
                    true
                } else {
                    false
                }
            } catch (_: Throwable) {
                false
            }
        }
    }

    fun bitmapToImage(bmp: Bitmap): ImageBitmap = bmp.asImageBitmap()

    fun categorizePackage(ctx: Context, pkg: String): String {
        val ai = try {
            ctx.packageManager.getApplicationInfo(pkg, 0)
        } catch (_: Throwable) {
            null
        }
        return categorizeApp(ctx, ai, pkg)
    }

    @Suppress("DEPRECATION")
    private fun categorizeApp(ctx: Context, ai: ApplicationInfo?, pkg: String): String {
        if (MediaFilter.isGamePackage(ctx, pkg)) return "Game"
        if (ai != null && Build.VERSION.SDK_INT >= 26) {
            return when (ai.category) {
                ApplicationInfo.CATEGORY_GAME -> "Game"
                ApplicationInfo.CATEGORY_SOCIAL -> "Sosial & Chat"
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> "Hiburan & Media"
                ApplicationInfo.CATEGORY_PRODUCTIVITY,
                ApplicationInfo.CATEGORY_MAPS,
                ApplicationInfo.CATEGORY_NEWS -> "Produktivitas"
                ApplicationInfo.CATEGORY_IMAGE -> "Foto & Kamera"
                else -> "Utilitas & Lainnya"
            }
        }
        return if (MediaFilter.isVideoOrSocialPackage(ctx, pkg)) "Sosial & Hiburan" else "Utilitas & Lainnya"
    }
}
