package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import java.util.concurrent.ConcurrentHashMap

/**
 * Classifies installed packages so the Dynamic Island equalizer only activates for
 * genuine music/media playback — never for games, the home launcher, or (by default)
 * short-video/social feeds like YouTube & TikTok.
 */
internal object MediaFilter {
    private const val KIND_OTHER = 0
    private const val KIND_GAME = 1
    private const val KIND_VIDEO_SOCIAL = 2
    private const val KIND_AUDIO = 3
    private const val KIND_LAUNCHER = 4

    private val pkgKindCache = ConcurrentHashMap<String, Int>()
    @Volatile
    private var cachedHomePkgs: Set<String>? = null

    private val VIDEO_SOCIAL_EXACT = setOf(
        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
        "app.revanced.android.youtube",
        "app.rvx.android.youtube",
        "com.vanced.android.youtube",
        "com.zhiliaoapp.musically",
        "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.trill",
        "com.ss.android.ugc.trill.go",
        "com.ss.android.ugc.aweme",
        "com.tiktok.android",
        "com.instagram.android",
        "com.instagram.lite",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.kwai.bulldog",
        "com.kwai.video",
        "video.like",
        "com.twitter.android",
        "tv.danmaku.bili",
        "com.bstar.intl",
        "com.netflix.mediaclient",
        "com.disney.disneyplus",
        "com.amazon.avod.thirdpartyclient",
    )

    private val AUDIO_EXACT = setOf(
        "com.google.android.apps.youtube.music",
        "com.spotify.music",
        "com.spotify.lite",
        "com.apple.android.music",
        "com.aspiro.tidal",
        "deezer.android.app",
        "com.soundcloud.android",
        "com.resso.app",
        "com.moonvideo.android.resso",
        "in.krosbits.musicolet",
        "com.maxmpz.audioplayer",
        "com.aimp.player",
        "com.rhmsoft.pulsar",
        "com.rhmsoft.pulsar.pro",
        "com.dywx.larkplayer",
        "com.miui.player",
        "com.sec.android.app.music",
        "com.transsion.music",
        "com.anghami",
        "com.joox.music",
    )

    private val GAME_PREFIXES = arrayOf(
        "com.mobile.legends",
        "com.tencent.ig",
        "com.pubg.",
        "com.dts.freefire",
        "com.garena.",
        "com.miHoYo.",
        "com.HoYoverse.",
        "com.roblox.client",
        "com.activision.callofduty",
        "com.supercell.",
        "com.mojang.",
        "com.riotgames.",
        "com.netease.",
        "com.kurogame.",
        "com.epicgames.",
    )

    fun isGamePackage(ctx: Context, pkg: String): Boolean {
        if (pkg.isBlank()) return false
        return classify(ctx, pkg) == KIND_GAME
    }

    fun isLauncherOrSystem(ctx: Context, pkg: String): Boolean {
        if (pkg.isBlank()) return false
        if (pkg == "com.android.systemui" || pkg == "android" || pkg == ctx.packageName) return true
        return classify(ctx, pkg) == KIND_LAUNCHER
    }

    fun isVideoOrSocialPackage(ctx: Context, pkg: String): Boolean {
        if (pkg.isBlank()) return false
        return classify(ctx, pkg) == KIND_VIDEO_SOCIAL
    }

    fun isAudioAppPackage(ctx: Context, pkg: String): Boolean {
        if (pkg.isBlank()) return false
        return classify(ctx, pkg) == KIND_AUDIO
    }

    fun isSessionAllowed(ctx: Context, pkg: String, includeVideoApps: Boolean): Boolean {
        if (pkg.isBlank()) return true
        if (pkg == ctx.packageName) return false
        val kind = classify(ctx, pkg)
        if (kind == KIND_GAME || kind == KIND_LAUNCHER) return false
        if (!includeVideoApps && kind == KIND_VIDEO_SOCIAL) return false
        return true
    }

    private fun classify(ctx: Context, pkg: String): Int {
        pkgKindCache[pkg]?.let { return it }
        if (pkgKindCache.size > 256) pkgKindCache.clear()

        val homePkgs = homePackages(ctx)
        val kind = when {
            pkg in homePkgs || pkg == "com.android.systemui" -> KIND_LAUNCHER
            pkg in AUDIO_EXACT -> KIND_AUDIO
            pkg in VIDEO_SOCIAL_EXACT -> KIND_VIDEO_SOCIAL
            else -> classifyFromPm(ctx, pkg)
        }
        pkgKindCache[pkg] = kind
        return kind
    }

    @Suppress("DEPRECATION")
    private fun classifyFromPm(ctx: Context, pkg: String): Int {
        val ai = try {
            ctx.packageManager.getApplicationInfo(pkg, 0)
        } catch (_: Throwable) {
            null
        }
        if (ai != null) {
            if ((ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return KIND_GAME
            if (Build.VERSION.SDK_INT >= 26) {
                when (ai.category) {
                    ApplicationInfo.CATEGORY_GAME -> return KIND_GAME
                    ApplicationInfo.CATEGORY_AUDIO -> return KIND_AUDIO
                    ApplicationInfo.CATEGORY_VIDEO -> return KIND_VIDEO_SOCIAL
                }
            }
        }
        for (prefix in GAME_PREFIXES) {
            if (pkg.startsWith(prefix, ignoreCase = true)) return KIND_GAME
        }
        return KIND_OTHER
    }

    private fun homePackages(ctx: Context): Set<String> {
        cachedHomePkgs?.let { return it }
        val out = HashSet<String>()
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = ctx.packageManager.queryIntentActivities(intent, 0)
            for (ri in resolved) {
                val p = ri.activityInfo?.packageName
                if (!p.isNullOrBlank()) out.add(p)
            }
        } catch (_: Throwable) {
        }
        cachedHomePkgs = out
        return out
    }
}
