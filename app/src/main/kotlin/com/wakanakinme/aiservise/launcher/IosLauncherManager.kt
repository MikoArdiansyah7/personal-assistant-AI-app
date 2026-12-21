package com.wakanakinme.aiservise.launcher

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.wakanakinme.aiservise.data.Prefs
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
 * Manages optional iPhone 17/18 Pro Max launcher state, Home alias registration,
 * app catalog + App Library grouping, home-screen widget pinning, and custom iOS shortcut pinning.
 */
object IosLauncherManager {
    private const val HOME_ALIAS_CLASS = "com.wakanakinme.aiservise.launcher.IosLauncherHomeAlias"

    val THEME_LABELS = listOf("iPhone 18", "Android 17/18", "Waifu", "OriginOS 7")

    val SYSTEM_BAR_LABELS = listOf("Bar iPhone 18", "Bar Android 17/18", "Bar Waifu", "Minimal", "Bar OriginOS 7")

    val WALLPAPER_LABELS = listOf(
        "Obsidian Titanium",
        "Pacific Blue",
        "Desert Titanium",
        "Emerald Aurora",
        "Pure OLED",
        "Ilustrasi",
        "Galeri Kustom",
        "Android 17/18",
        "Waifu Sakura",
        "OriginOS 7",
    )

    val PHOTO_ASPECT_LABELS = listOf("4×4", "6×4", "4×6")

    val SPEC_LAYOUT_LABELS = listOf("Panjang", "Kotak 4×4", "Kombo")

    fun homeAliasComponent(ctx: Context): ComponentName =
        ComponentName(ctx, HOME_ALIAS_CLASS)

    fun syncHomeAlias(ctx: Context) {
        val wantEnabled = Prefs.get(ctx).iosLauncherHomeEnabled()
        val target = if (wantEnabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        try {
            val pm = ctx.packageManager
            val cn = homeAliasComponent(ctx)
            if (pm.getComponentEnabledSetting(cn) != target) {
                pm.setComponentEnabledSetting(cn, target, PackageManager.DONT_KILL_APP)
            }
        } catch (_: Throwable) {
        }
    }

    fun setHomeLauncherEnabled(ctx: Context, enabled: Boolean) {
        Prefs.get(ctx).setIosLauncherHomeEnabled(enabled)
        syncHomeAlias(ctx)
    }

    fun isDefaultHomeLauncher(ctx: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = ctx.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == ctx.packageName
        } catch (_: Throwable) {
            false
        }
    }

    fun openHomeSettings(ctx: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
        )
        for (i in candidates) {
            try {
                if (ctx !is android.app.Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
                return true
            } catch (_: Throwable) {
            }
        }
        return false
    }

    fun openPreviewLauncher(
        ctx: Context,
        openControlCenterTab: Int? = null,
        openLockScreen: Boolean = false,
    ) {
        try {
            val i = Intent(ctx, IosLauncherActivity::class.java)
                .putExtra(IosLauncherActivity.EXTRA_PREVIEW_ONLY, true)
            if (openControlCenterTab != null) {
                i.putExtra(IosLauncherActivity.EXTRA_OPEN_CONTROL_CENTER_TAB, openControlCenterTab)
            }
            if (openLockScreen) {
                i.putExtra(IosLauncherActivity.EXTRA_OPEN_LOCK_SCREEN, true)
            }
            if (ctx !is android.app.Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        } catch (_: Throwable) {
        }
    }

    fun isLiquidOsActive(ctx: Context): Boolean {
        val prefs = Prefs.get(ctx)
        return prefs.launcherThemeMode() == 3 &&
            prefs.launcherSystemBarStyle() == 4 &&
            prefs.launcherIconStyle() == IosIconRenderer.STYLE_ORIGIN_OS
    }

    /** Enables Full Liquid Glass / LiquidOS visual stack in one tap while preserving any custom gallery wallpaper. */
    fun activateLiquidOs(ctx: Context) {
        val prefs = Prefs.get(ctx)
        prefs.setLauncherThemeMode(3)
        prefs.setLauncherSystemBarStyle(4)
        prefs.setLauncherIconStyle(IosIconRenderer.STYLE_ORIGIN_OS)
        if (prefs.launcherWallpaper() != 6) {
            prefs.setLauncherWallpaper(9)
        }
        prefs.setIosLauncherHomeEnabled(true)
        syncHomeAlias(ctx)
    }

    fun openDesktopLauncher(ctx: Context) {
        try {
            val i = Intent(ctx, IosLauncherActivity::class.java)
                .putExtra(IosLauncherActivity.EXTRA_PREVIEW_ONLY, true)
                .putExtra(IosLauncherActivity.EXTRA_FORCE_DESKTOP, true)
            if (ctx !is android.app.Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        } catch (_: Throwable) {
        }
    }

    /**
     * Returns true only when [pkg] is installed, enabled, and NOT frozen/suspended/disabled/archived.
     * Covers system/OEM Freezers (`pm suspend`, `pm disable-user`, `pm hide`, component disable, Android 15 archive).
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
            // Also verify a launcher entry still resolves for the package
            pm.getLaunchIntentForPackage(pkg) != null
        } catch (_: Throwable) {
            false
        }
    }

    fun pruneUninstalledPackage(ctx: Context, pkg: String) {
        if (pkg.isBlank()) return
        val prefs = Prefs.get(ctx)
        if (prefs.launcherAppPageMap().containsKey(pkg) || prefs.launcherAppSlotMap().containsKey(pkg)) {
            prefs.setLauncherAppPage(pkg, null)
        }
        val dock = prefs.launcherDockPackages()
        if (pkg in dock) {
            prefs.setLauncherDockPackages(dock.filterNot { it == pkg })
        }
        val locked = prefs.launcherLockedRecentPackages()
        if (pkg in locked) {
            prefs.setLauncherLockedRecentPackages(locked - pkg)
        }
        val fav = prefs.launcherFavoriteApps()
        if (pkg in fav) {
            prefs.setLauncherFavoriteApps(fav.filterNot { it == pkg })
        }
        if (prefs.launcherToolAppsCustomized()) {
            val tools = prefs.launcherToolApps()
            if (pkg in tools) prefs.setLauncherToolApps(tools.filterNot { it == pkg })
        }
        if (prefs.launcherHealingAppsCustomized()) {
            val healing = prefs.launcherHealingApps()
            if (pkg in healing) prefs.setLauncherHealingApps(healing.filterNot { it == pkg })
        }
        RecentAppsTracker.removePackage(ctx, pkg)
    }

    @Suppress("DEPRECATION")
    fun loadLaunchableApps(ctx: Context, iconStyle: Int, tintIdx: Int): List<LauncherAppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        val byPkg = LinkedHashMap<String, List<android.content.pm.ResolveInfo>>()
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            val list = byPkg[pkg] as? MutableList ?: ArrayList<android.content.pm.ResolveInfo>(2).also { byPkg[pkg] = it }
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

    fun resolveDockApps(ctx: Context, allApps: List<LauncherAppEntry>): List<LauncherAppEntry> {
        val prefs = Prefs.get(ctx)
        val byPkg = allApps.associateBy { it.packageName }
        val saved = prefs.launcherDockPackages().mapNotNull { byPkg[it] }
        if (saved.isNotEmpty()) {
            return saved.take(5)
        }
        val preferredDefaults = listOf(
            "com.android.dialer",
            "com.google.android.dialer",
            "com.whatsapp",
            "com.android.mms",
            "com.google.android.apps.messaging",
            "com.android.chrome",
            "com.android.camera",
            "com.transsion.camera",
            ctx.packageName,
        )
        val picked = ArrayList<LauncherAppEntry>(5)
        for (pkg in preferredDefaults) {
            val match = byPkg[pkg]
            if (match != null && picked.none { it.packageName == match.packageName }) {
                picked.add(match)
                if (picked.size == 5) break
            }
        }
        for (app in allApps) {
            if (picked.size == 5) break
            if (picked.none { it.packageName == app.packageName }) {
                picked.add(app)
            }
        }
        return picked
    }

    fun resolveFavoriteApps(ctx: Context, allApps: List<LauncherAppEntry>): List<LauncherAppEntry> {
        val prefs = Prefs.get(ctx)
        val byPkg = allApps.associateBy { it.packageName }
        return prefs.launcherFavoriteApps().mapNotNull { byPkg[it] }
    }

    fun resolveToolApps(ctx: Context, allApps: List<LauncherAppEntry>): List<LauncherAppEntry> {
        val prefs = Prefs.get(ctx)
        val byPkg = allApps.associateBy { it.packageName }
        if (prefs.launcherToolAppsCustomized()) {
            return prefs.launcherToolApps().mapNotNull { byPkg[it] }
        }
        return allApps.filter { app ->
            val pkg = app.packageName.lowercase(Locale.ROOT)
            val lbl = app.label.lowercase(Locale.ROOT)
            pkg == ctx.packageName.lowercase(Locale.ROOT) ||
                TOOL_KEYWORDS.any { pkg.contains(it) || lbl.contains(it) } ||
                app.categoryGroup == "Produktivitas"
        }.sortedWith(
            compareBy<LauncherAppEntry>(
                { if (it.packageName == ctx.packageName) 0 else 1 },
                { it.label.lowercase(Locale.getDefault()) },
            ),
        ).take(12)
    }

    fun resolveHealingApps(ctx: Context, allApps: List<LauncherAppEntry>): List<LauncherAppEntry> {
        val prefs = Prefs.get(ctx)
        val byPkg = allApps.associateBy { it.packageName }
        if (prefs.launcherHealingAppsCustomized()) {
            return prefs.launcherHealingApps().mapNotNull { byPkg[it] }
        }
        return allApps.filter { app ->
            val pkg = app.packageName.lowercase(Locale.ROOT)
            val lbl = app.label.lowercase(Locale.ROOT)
            app.categoryGroup == "Game" ||
                app.categoryGroup == "Hiburan & Media" ||
                app.categoryGroup == "Sosial & Hiburan" ||
                HEALING_KEYWORDS.any { pkg.contains(it) || lbl.contains(it) }
        }.sortedBy { it.label.lowercase(Locale.getDefault()) }.take(12)
    }

    private val TOOL_KEYWORDS = listOf(
        "shizuku", "termux", "zarchiver", "mt.plus", "bin.mt", "apktool",
        "luckypatcher", "npmanager", "manager", "file", "files", "terminal",
        "shell", "adb", "devcheck", "aida", "cpuz", "speedtest", "cleaner",
        "booster", "settings", "setelan", "calculator", "kalkulator",
        "compass", "editor", "note", "catatan", "vpn", "browser", "chrome",
    )

    private val HEALING_KEYWORDS = listOf(
        "youtube", "revanced", "spotify", "joox", "resso", "music", "musik",
        "tiktok", "bilibili", "netflix", "viu", "iqiyi", "wetv", "crunchyroll",
        "anime", "manga", "tachiyomi", "mihon", "kotatsu", "webtoon", "wattpad",
        "game", "pubg", "mobilelegends", "mlbb", "genshin", "honkai", "starrail",
        "zenless", "bluearchive", "nikke", "wuthering", "roblox", "minecraft",
        "discord", "instagram", "reddit", "pinterest",
    )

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
            RecentAppsTracker.record(ctx, entry.packageName)
            true
        } catch (_: Throwable) {
            try {
                val fallback = ctx.packageManager.getLaunchIntentForPackage(entry.packageName)
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(fallback)
                    RecentAppsTracker.record(ctx, entry.packageName)
                    true
                } else {
                    false
                }
            } catch (_: Throwable) {
                false
            }
        }
    }

    fun openAppInfo(ctx: Context, pkg: String) {
        try {
            val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        } catch (_: Throwable) {
        }
    }

    fun canPinWidget(ctx: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= 26) {
            try {
                AppWidgetManager.getInstance(ctx).isRequestPinAppWidgetSupported
            } catch (_: Throwable) {
                false
            }
        } else {
            false
        }
    }

    fun requestPinClockWidget(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 26) return false
        return try {
            val awm = AppWidgetManager.getInstance(ctx)
            if (!awm.isRequestPinAppWidgetSupported) return false
            awm.requestPinAppWidget(ComponentName(ctx, IosClockSystemWidgetProvider::class.java), null, null)
        } catch (_: Throwable) {
            false
        }
    }

    fun requestPinControlWidget(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 26) return false
        return try {
            val awm = AppWidgetManager.getInstance(ctx)
            if (!awm.isRequestPinAppWidgetSupported) return false
            awm.requestPinAppWidget(ComponentName(ctx, IosControlWidgetProvider::class.java), null, null)
        } catch (_: Throwable) {
            false
        }
    }

    fun requestPinPhoto4x4Widget(ctx: Context): Boolean = pinWidgetProvider(ctx, IosPhoto4x4WidgetProvider::class.java)
    fun requestPinPhoto6x4Widget(ctx: Context): Boolean = pinWidgetProvider(ctx, IosPhoto6x4WidgetProvider::class.java)
    fun requestPinPhoto4x6Widget(ctx: Context): Boolean = pinWidgetProvider(ctx, IosPhoto4x6WidgetProvider::class.java)
    fun requestPinAndroid18Widget(ctx: Context): Boolean = pinWidgetProvider(ctx, IosAndroid18WidgetProvider::class.java)
    fun requestPinWaifuWidget(ctx: Context): Boolean = pinWidgetProvider(ctx, IosWaifuWidgetProvider::class.java)
    fun requestPinSpecs4x4Widget(ctx: Context): Boolean = pinWidgetProvider(ctx, IosSpecs4x4WidgetProvider::class.java)
    fun requestPinSpecsWideWidget(ctx: Context): Boolean = pinWidgetProvider(ctx, IosSpecsWideWidgetProvider::class.java)

    private fun pinWidgetProvider(ctx: Context, cls: Class<*>): Boolean {
        if (Build.VERSION.SDK_INT < 26) return false
        return try {
            val awm = AppWidgetManager.getInstance(ctx)
            if (!awm.isRequestPinAppWidgetSupported) return false
            awm.requestPinAppWidget(ComponentName(ctx, cls), null, null)
        } catch (_: Throwable) {
            false
        }
    }

    fun canPinShortcut(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 26) return false
        return try {
            ctx.getSystemService(ShortcutManager::class.java)?.isRequestPinShortcutSupported == true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Pins an individual iPhone-styled app icon shortcut to the user's regular launcher
     * (100% optional, works even without enabling Wakana as the Home launcher).
     */
    fun pinStyledAppShortcut(ctx: Context, pkg: String, style: Int, tintIdx: Int): Boolean {
        if (Build.VERSION.SDK_INT < 26) return false
        return try {
            val sm = ctx.getSystemService(ShortcutManager::class.java) ?: return false
            if (!sm.isRequestPinShortcutSupported) return false
            val pm = ctx.packageManager
            val launchIntent = pm.getLaunchIntentForPackage(pkg) ?: return false
            if (launchIntent.action == null) launchIntent.action = Intent.ACTION_MAIN
            val ai = pm.getApplicationInfo(pkg, 0)
            val label = pm.getApplicationLabel(ai).toString().ifBlank { pkg }
            val drawable = pm.getApplicationIcon(ai)
            val bmp: Bitmap = IosIconRenderer.renderAppIcon(
                pm,
                drawable,
                if (style == IosIconRenderer.STYLE_ORIGINAL) IosIconRenderer.STYLE_SQUIRCLE else style,
                IosIconRenderer.tintColorFor(tintIdx),
                168,
            )
            val info = ShortcutInfo.Builder(ctx, "wakana_ios_sc_${pkg}_${style}_$tintIdx")
                .setShortLabel(label)
                .setLongLabel(label)
                .setIcon(Icon.createWithBitmap(bmp))
                .setIntent(launchIntent)
                .build()
            sm.requestPinShortcut(info, null)
        } catch (_: Throwable) {
            false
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
