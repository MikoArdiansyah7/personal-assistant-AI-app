package com.wakanakinme.aiservise.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build

/** All user preferences, stored locally. Defaults are safe and battery friendly. */
class Prefs private constructor(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("wakana_prefs", Context.MODE_PRIVATE)

    internal fun rawPrefs(): SharedPreferences = sp

    companion object {
        @Volatile
        private var inst: Prefs? = null

        @JvmStatic
        fun get(c: Context): Prefs =
            inst ?: synchronized(this) {
                inst ?: Prefs(c.applicationContext).also { inst = it }
            }
    }

    fun bool(k: String, d: Boolean): Boolean = sp.getBoolean(k, d)
    fun setBool(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()
    fun integer(k: String, d: Int): Int = sp.getInt(k, d)
    fun setInt(k: String, v: Int) = sp.edit().putInt(k, v).apply()
    fun flt(k: String, d: Float): Float = sp.getFloat(k, d)
    fun setFloat(k: String, v: Float) = sp.edit().putFloat(k, v).apply()
    fun str(k: String, d: String): String = sp.getString(k, d) ?: d
    fun setStr(k: String, v: String) = sp.edit().putString(k, v).apply()

    // ---- overlay ----
    fun overlayEnabled(): Boolean = bool("overlay_enabled", false)
    fun setOverlayEnabled(v: Boolean) = setBool("overlay_enabled", v)
    fun bubbleSizeDp(): Int = integer("bubble_size_dp", 52)
    fun setBubbleSizeDp(v: Int) = setInt("bubble_size_dp", v)
    fun bubbleOpacity(): Int = integer("bubble_opacity", 90)
    fun setBubbleOpacity(v: Int) = setInt("bubble_opacity", v)
    fun bubbleXf(): Float = flt("bubble_xf", 1f)
    fun bubbleYf(): Float = flt("bubble_yf", 0.62f)
    fun setBubblePos(xf: Float, yf: Float) {
        sp.edit().putFloat("bubble_xf", xf).putFloat("bubble_yf", yf).apply()
    }
    fun snapToEdge(): Boolean = bool("snap_edge", true)
    fun setSnapToEdge(v: Boolean) = setBool("snap_edge", v)
    fun showFpsNumber(): Boolean = bool("show_fps", true)
    fun setShowFpsNumber(v: Boolean) = setBool("show_fps", v)
    fun hideNumberWhenUnavailable(): Boolean = bool("hide_unavailable", false)
    fun setHideNumberWhenUnavailable(v: Boolean) = setBool("hide_unavailable", v)

    /** 0 = hitam, 1 = putih, 2 = perak */
    fun bubbleTheme(): Int = integer("bubble_theme", 0)
    fun setBubbleTheme(v: Int) = setInt("bubble_theme", v)

    /** Menu size in percent: 85 small, 100 medium, 118 large. */
    fun menuScale(): Int = integer("menu_scale", 100)
    fun setMenuScale(v: Int) = setInt("menu_scale", v)

    /** 0 = next to the ball, 1 = same side of the screen as the ball (default). */
    fun menuPosition(): Int = integer("menu_pos", 1)
    fun setMenuPosition(v: Int) = setInt("menu_pos", v)

    /** Ball gestures: 0 = none, otherwise an accessibility global action id. */
    fun gestureDouble(): Int = integer("gesture_double", 0)
    fun setGestureDouble(v: Int) = setInt("gesture_double", v)
    fun gestureLong(): Int = integer("gesture_long", 0)
    fun setGestureLong(v: Int) = setInt("gesture_long", v)

    /** Vertical position of the menu in portrait, 20..80 (% of the free height, 50 = centred). */
    fun menuPortraitY(): Int = integer("menu_portrait_y", 50)
    fun setMenuPortraitY(v: Int) = setInt("menu_portrait_y", v)

    /** Battery ring around the ball with temperature and charging blinks. */
    fun ringEnabled(): Boolean = bool("ring_enabled", true)
    fun setRingEnabled(v: Boolean) = setBool("ring_enabled", v)
    fun tempLimit(): Int = integer("temp_limit", 40)
    fun setTempLimit(v: Int) = setInt("temp_limit", v)

    /** Headset full volume: lift the safe-volume cap without asking each time. */
    fun fullHeadsetVolume(): Boolean = bool("full_headset_volume", false)
    fun setFullHeadsetVolume(v: Boolean) = setBool("full_headset_volume", v)

    // ---- audio boost & bass (overlay FPS sound tab) ----
    fun audioBoostEnabled(): Boolean = bool("audio_boost_on", false)
    fun setAudioBoostEnabled(v: Boolean) = setBool("audio_boost_on", v)
    fun audioBoostGain(): Int = integer("audio_boost_gain", 40).coerceIn(0, 100)
    fun setAudioBoostGain(v: Int) = setInt("audio_boost_gain", v.coerceIn(0, 100))
    fun audioBassLevel(): Int = integer("audio_bass_level", 35).coerceIn(0, 100)
    fun setAudioBassLevel(v: Int) = setInt("audio_bass_level", v.coerceIn(0, 100))

    /** Apps that keep internet while the firewall is on (comma separated package names). */
    fun fwExceptions(): Set<String> {
        val out = LinkedHashSet<String>()
        for (x in str("fw_exceptions", "").split(",")) {
            val trimmed = x.trim()
            if (trimmed.isNotEmpty()) out.add(trimmed)
        }
        return out
    }

    fun setFwExceptions(v: Set<String>) {
        setStr("fw_exceptions", v.joinToString(","))
    }

    /** How this phone reports battery current: 0 unknown, 1 positive = charging, 2 positive = discharging. */
    fun powerConvention(): Int = integer("power_conv", 0)
    fun setPowerConvention(v: Int) = setInt("power_conv", v)
    fun restoreOnBoot(): Boolean = bool("restore_on_boot", true)
    fun setRestoreOnBoot(v: Boolean) = setBool("restore_on_boot", v)

    // ---- screen recorder ----
    fun recSizeMode(): Int = integer("rec_size_mode", 1)
    fun setRecSizeMode(v: Int) = setInt("rec_size_mode", v)
    fun recSizeShort(): Int = integer("rec_size_short", 720)
    fun setRecSizeShort(v: Int) = setInt("rec_size_short", v)
    fun recCustomW(): Int = integer("rec_custom_w", 1280)
    fun recCustomH(): Int = integer("rec_custom_h", 720)
    fun setRecCustom(w: Int, h: Int) {
        sp.edit().putInt("rec_custom_w", w).putInt("rec_custom_h", h).apply()
    }
    fun recVideoKbps(): Int = integer("rec_video_kbps", 8000)
    fun setRecVideoKbps(v: Int) = setInt("rec_video_kbps", v)

    /** 0 = H.264, 1 = MPEG_4_SP, 2 = H.265 (HEVC). */
    fun recCodec(): Int = integer("rec_codec", 0)
    fun setRecCodec(v: Int) = setInt("rec_codec", v)
    fun recFps(): Int = integer("rec_fps", 30)
    fun setRecFps(v: Int) = setInt("rec_fps", v)
    /** True = lock CFR via extra EGL/GLES pass; false (default) = lightweight direct encoder surface. */
    fun recCfrGlEnabled(): Boolean = bool("rec_cfr_gl_enabled", false)
    fun setRecCfrGlEnabled(v: Boolean) = setBool("rec_cfr_gl_enabled", v)
    fun recAudioOn(): Boolean = bool("rec_audio_on", true)
    fun setRecAudioOn(v: Boolean) = setBool("rec_audio_on", v)
    fun recAudioKbps(): Int = integer("rec_audio_kbps", 128)
    fun setRecAudioKbps(v: Int) = setInt("rec_audio_kbps", v)
    fun recSampleRate(): Int = integer("rec_sample_rate", 48000)
    fun setRecSampleRate(v: Int) = setInt("rec_sample_rate", v)

    /** 2 = stereo, 1 = mono. */
    fun recChannels(): Int = integer("rec_channels", 2)
    fun setRecChannels(v: Int) = setInt("rec_channels", v)

    /** 0 = internal sound, 1 = internal + microphone, 2 = microphone. */
    fun recAudioSource(): Int =
        integer("rec_audio_source", if (Build.VERSION.SDK_INT >= 29) 0 else 2)
    fun setRecAudioSource(v: Int) = setInt("rec_audio_source", v)

    fun recSplitOn(): Boolean = bool("rec_split_on", true)
    fun setRecSplitOn(v: Boolean) = setBool("rec_split_on", v)

    /** File size at which a new file starts, always kept inside 100..4000 MB. */
    fun recSplitMb(): Int = integer("rec_split_mb", 1000).coerceIn(100, 4000)
    fun setRecSplitMb(v: Int) = setInt("rec_split_mb", v.coerceIn(100, 4000))

    fun recFolderUri(): String = str("rec_folder_uri", "")
    fun recFolderLabel(): String = str("rec_folder_label", "")
    fun setRecFolder(uri: String, label: String) {
        sp.edit().putString("rec_folder_uri", uri).putString("rec_folder_label", label).apply()
    }

    fun recLastReport(): String = str("rec_last_report", "")
    fun setRecLastReport(v: String?) {
        val clean = v ?: ""
        setStr("rec_last_report", if (clean.length > 6000) clean.substring(0, 6000) else clean)
    }

    fun hideBubbleOnShot(): Boolean = bool("hide_bubble_on_shot", false)
    fun setHideBubbleOnShot(v: Boolean) = setBool("hide_bubble_on_shot", v)

    fun showOverlayOnShot(): Boolean = !hideBubbleOnShot()
    fun setShowOverlayOnShot(v: Boolean) = setHideBubbleOnShot(!v)

    fun showOverlayOnRecord(): Boolean = bool("show_overlay_on_record", true)
    fun setShowOverlayOnRecord(v: Boolean) = setBool("show_overlay_on_record", v)

    // ---- network line on the Info page ----
    fun netInfoEnabled(): Boolean = bool("net_info", true)
    fun setNetInfoEnabled(v: Boolean) = setBool("net_info", v)
    fun netTarget(): Int = integer("net_target", 0)
    fun setNetTarget(v: Int) = setInt("net_target", v)
    fun netHost(): String = str("net_host", "")
    fun setNetHost(v: String) = setStr("net_host", v)
    fun netUnit(): Int = integer("net_unit", 0)
    fun setNetUnit(v: Int) = setInt("net_unit", v)

    // ---- fps ----
    fun autoFps(): Boolean = bool("auto_fps", true)
    fun setAutoFps(v: Boolean) = setBool("auto_fps", v)
    fun intervalMs(): Int = integer("interval_ms", 1000)
    fun setIntervalMs(v: Int) = setInt("interval_ms", v)

    // ---- features ----
    fun featureEnabled(id: String): Boolean = bool("feature_$id", true)
    fun setFeatureEnabled(id: String, v: Boolean) = setBool("feature_$id", v)

    /** 0 = otomatis, otherwise the Hz the user asked for. */
    fun hzChoice(): Int = integer("hz_choice", 0)
    fun setHzChoice(v: Int) = setInt("hz_choice", v)

    // ---- root ----
    fun rootEnabled(): Boolean = bool("root_enabled", true)
    fun setRootEnabled(v: Boolean) = setBool("root_enabled", v)

    // ---- dynamic island ----
    fun islandEnabled(): Boolean = bool("island_enabled", false)
    fun setIslandEnabled(v: Boolean) = setBool("island_enabled", v)

    // Portrait (Berdiri) — independent settings
    fun islandPortEnabled(): Boolean = bool("island_port_enabled", true)
    fun setIslandPortEnabled(v: Boolean) = setBool("island_port_enabled", v)
    fun islandScale(): Int = integer("island_scale", 100).coerceIn(65, 150)
    fun setIslandScale(v: Int) = setInt("island_scale", v.coerceIn(65, 150))
    fun islandHeightDp(): Int = integer("island_height_dp", 28).coerceIn(20, 48)
    fun setIslandHeightDp(v: Int) = setInt("island_height_dp", v.coerceIn(20, 48))

    /** Portrait: 0 = auto (follow camera), 1 = left, 2 = center, 3 = right */
    fun islandAlign(): Int = integer("island_align", 0).coerceIn(0, 3)
    fun setIslandAlign(v: Int) = setInt("island_align", v.coerceIn(0, 3))

    /** Portrait fine horizontal offset in dp (-150..150). */
    fun islandOffsetX(): Int = integer("island_offset_x", 0).coerceIn(-150, 150)
    fun setIslandOffsetX(v: Int) = setInt("island_offset_x", v.coerceIn(-150, 150))

    /** Portrait vertical offset in dp (-12..140). */
    fun islandOffsetY(): Int = integer("island_offset_y", 6).coerceIn(-12, 140)
    fun setIslandOffsetY(v: Int) = setInt("island_offset_y", v.coerceIn(-12, 140))

    // Horizontal Kiri (ROTATION_90, camera on left edge) — independent settings
    fun islandLeftEnabled(): Boolean = bool("island_left_enabled", true)
    fun setIslandLeftEnabled(v: Boolean) = setBool("island_left_enabled", v)
    fun islandLeftScale(): Int = integer("island_left_scale", 100).coerceIn(65, 150)
    fun setIslandLeftScale(v: Int) = setInt("island_left_scale", v.coerceIn(65, 150))
    fun islandLeftHeightDp(): Int = integer("island_left_height_dp", 28).coerceIn(20, 48)
    fun setIslandLeftHeightDp(v: Int) = setInt("island_left_height_dp", v.coerceIn(20, 48))

    /** Horizontal Kiri: 0 = auto (follow camera), 1 = atas, 2 = tengah, 3 = bawah */
    fun islandLeftAlign(): Int = integer("island_left_align", 0).coerceIn(0, 3)
    fun setIslandLeftAlign(v: Int) = setInt("island_left_align", v.coerceIn(0, 3))

    /** Horizontal Kiri inset offset from left edge in dp (-30..140). */
    fun islandLeftOffsetX(): Int = integer("island_left_offset_x", 0).coerceIn(-30, 140)
    fun setIslandLeftOffsetX(v: Int) = setInt("island_left_offset_x", v.coerceIn(-30, 140))

    /** Horizontal Kiri vertical offset along left edge in dp (-180..180). */
    fun islandLeftOffsetY(): Int = integer("island_left_offset_y", 0).coerceIn(-180, 180)
    fun setIslandLeftOffsetY(v: Int) = setInt("island_left_offset_y", v.coerceIn(-180, 180))

    /** Touch-through in Horizontal Kiri (gaming anti-accidental tap). */
    fun islandLeftLockTouch(): Boolean = bool("island_left_lock_touch", false)
    fun setIslandLeftLockTouch(v: Boolean) = setBool("island_left_lock_touch", v)

    // Horizontal Kanan (ROTATION_270, camera on right edge) — independent settings
    fun islandRightEnabled(): Boolean = bool("island_right_enabled", true)
    fun setIslandRightEnabled(v: Boolean) = setBool("island_right_enabled", v)
    fun islandRightScale(): Int = integer("island_right_scale", 100).coerceIn(65, 150)
    fun setIslandRightScale(v: Int) = setInt("island_right_scale", v.coerceIn(65, 150))
    fun islandRightHeightDp(): Int = integer("island_right_height_dp", 28).coerceIn(20, 48)
    fun setIslandRightHeightDp(v: Int) = setInt("island_right_height_dp", v.coerceIn(20, 48))

    /** Horizontal Kanan: 0 = auto (follow camera), 1 = atas, 2 = tengah, 3 = bawah */
    fun islandRightAlign(): Int = integer("island_right_align", 0).coerceIn(0, 3)
    fun setIslandRightAlign(v: Int) = setInt("island_right_align", v.coerceIn(0, 3))

    /** Horizontal Kanan inset offset from right edge in dp (-30..140). */
    fun islandRightOffsetX(): Int = integer("island_right_offset_x", 0).coerceIn(-30, 140)
    fun setIslandRightOffsetX(v: Int) = setInt("island_right_offset_x", v.coerceIn(-30, 140))

    /** Horizontal Kanan vertical offset along right edge in dp (-180..180). */
    fun islandRightOffsetY(): Int = integer("island_right_offset_y", 0).coerceIn(-180, 180)
    fun setIslandRightOffsetY(v: Int) = setInt("island_right_offset_y", v.coerceIn(-180, 180))

    /** Touch-through in Horizontal Kanan (gaming anti-accidental tap). */
    fun islandRightLockTouch(): Boolean = bool("island_right_lock_touch", false)
    fun setIslandRightLockTouch(v: Boolean) = setBool("island_right_lock_touch", v)

    /** 0 = Oranye iPhone (#FF9F0A), 1 = Kuning (#FFCC00), 2 = Merah (#FF3B30), 3 = Hijau (#30D158) */
    fun islandRecDotColor(): Int = integer("island_rec_dot_color", 0).coerceIn(0, 3)
    fun setIslandRecDotColor(v: Int) = setInt("island_rec_dot_color", v.coerceIn(0, 3))

    /** Per-orientation recording dot position (0..100%). 50 = center; Berdiri defaults to 58 (tengah agak kanan). */
    fun islandPortDotPos(): Int = integer("island_port_dot_pos", 58).coerceIn(0, 100)
    fun setIslandPortDotPos(v: Int) = setInt("island_port_dot_pos", v.coerceIn(0, 100))
    fun islandLeftDotPos(): Int = integer("island_left_dot_pos", 40).coerceIn(0, 100)
    fun setIslandLeftDotPos(v: Int) = setInt("island_left_dot_pos", v.coerceIn(0, 100))
    fun islandRightDotPos(): Int = integer("island_right_dot_pos", 60).coerceIn(0, 100)
    fun setIslandRightDotPos(v: Int) = setInt("island_right_dot_pos", v.coerceIn(0, 100))

    fun islandShowNotif(): Boolean = bool("island_show_notif", true)
    fun setIslandShowNotif(v: Boolean) = setBool("island_show_notif", v)
    fun islandShowMedia(): Boolean = bool("island_show_media", true)
    fun setIslandShowMedia(v: Boolean) = setBool("island_show_media", v)
    fun islandMediaVideoApps(): Boolean = bool("island_media_video_apps", false)
    fun setIslandMediaVideoApps(v: Boolean) = setBool("island_media_video_apps", v)
    fun islandShowRecorderDot(): Boolean = bool("island_show_recorder_dot", true)
    fun setIslandShowRecorderDot(v: Boolean) = setBool("island_show_recorder_dot", v)
    fun islandRecDotAlwaysOn(): Boolean = bool("island_rec_dot_always_on", false)
    fun setIslandRecDotAlwaysOn(v: Boolean) = setBool("island_rec_dot_always_on", v)
    fun islandShowFps(): Boolean = bool("island_show_fps", true)
    fun setIslandShowFps(v: Boolean) = setBool("island_show_fps", v)

    // Detected cutout caches stored independently per orientation
    fun islandCutoutAlign(): Int = integer("island_cutout_align", 2).coerceIn(1, 3)
    fun setIslandCutoutAlign(v: Int) = setInt("island_cutout_align", v.coerceIn(1, 3))
    fun islandCutoutXRatio(): Float = flt("island_cutout_x_ratio", 0.5f).coerceIn(0.05f, 0.95f)
    fun setIslandCutoutXRatio(v: Float) = setFloat("island_cutout_x_ratio", v.coerceIn(0.05f, 0.95f))
    fun islandCutoutTopDp(): Int = integer("island_cutout_top_dp", 6).coerceIn(0, 48)
    fun setIslandCutoutTopDp(v: Int) = setInt("island_cutout_top_dp", v.coerceIn(0, 48))

    fun islandCutoutLeftYRatio(): Float = flt("island_cutout_left_y_ratio", -1f)
    fun setIslandCutoutLeftYRatio(v: Float) = setFloat("island_cutout_left_y_ratio", v.coerceIn(0.05f, 0.95f))
    fun islandCutoutLeftInsetDp(): Int = integer("island_cutout_left_inset_dp", -1)
    fun setIslandCutoutLeftInsetDp(v: Int) = setInt("island_cutout_left_inset_dp", v.coerceIn(0, 48))

    fun islandCutoutRightYRatio(): Float = flt("island_cutout_right_y_ratio", -1f)
    fun setIslandCutoutRightYRatio(v: Float) = setFloat("island_cutout_right_y_ratio", v.coerceIn(0.05f, 0.95f))
    fun islandCutoutRightInsetDp(): Int = integer("island_cutout_right_inset_dp", -1)
    fun setIslandCutoutRightInsetDp(v: Int) = setInt("island_cutout_right_inset_dp", v.coerceIn(0, 48))

    fun clearIslandCutoutCache() {
        sp.edit()
            .remove("island_cutout_align")
            .remove("island_cutout_x_ratio")
            .remove("island_cutout_top_dp")
            .remove("island_cutout_left_y_ratio")
            .remove("island_cutout_left_inset_dp")
            .remove("island_cutout_right_y_ratio")
            .remove("island_cutout_right_inset_dp")
            .apply()
    }

    // ---- iPhone 17 / 18 Pro Max suite ----
    /** 0=Senter, 1=Kamera Foto, 2=Kamera Video, 3=Rekam Layar, 4=Mode Hening, 5=Kunci Layar, 6=Tangkap Layar, 7=Firewall, 8=StandBy, 9=Timer Fokus */
    fun actionButtonType(): Int = integer("pro_action_btn", 0).coerceIn(0, 9)
    fun setActionButtonType(v: Int) = setInt("pro_action_btn", v.coerceIn(0, 9))
    fun shakeActionEnabled(): Boolean = bool("pro_shake_action", false)
    fun setShakeActionEnabled(v: Boolean) = setBool("pro_shake_action", v)

    fun nightShiftEnabled(): Boolean = bool("pro_night_shift", false)
    fun setNightShiftEnabled(v: Boolean) = setBool("pro_night_shift", v)
    fun nightShiftWarmth(): Int = integer("pro_night_warmth", 45).coerceIn(10, 100)
    fun setNightShiftWarmth(v: Int) = setInt("pro_night_warmth", v.coerceIn(10, 100))
    fun extraDimLevel(): Int = integer("pro_extra_dim", 0).coerceIn(0, 60)
    fun setExtraDimLevel(v: Int) = setInt("pro_extra_dim", v.coerceIn(0, 60))

    fun keepAwakeEnabled(): Boolean = bool("pro_keep_awake", false)
    fun setKeepAwakeEnabled(v: Boolean) = setBool("pro_keep_awake", v)

    fun chargeLimitEnabled(): Boolean = bool("pro_charge_limit_on", false)
    fun setChargeLimitEnabled(v: Boolean) = setBool("pro_charge_limit_on", v)
    fun chargeLimitPct(): Int = integer("pro_charge_limit_pct", 80).coerceIn(70, 95)
    fun setChargeLimitPct(v: Int) = setInt("pro_charge_limit_pct", v.coerceIn(70, 95))

    /** 0=Mati, 1=Hujan, 2=White Noise, 3=Brown Noise, 4=Ombak */
    fun ambientSoundType(): Int = integer("pro_ambient_type", 0).coerceIn(0, 4)
    fun setAmbientSoundType(v: Int) = setInt("pro_ambient_type", v.coerceIn(0, 4))
    fun ambientSoundVol(): Int = integer("pro_ambient_vol", 45).coerceIn(10, 100)
    fun setAmbientSoundVol(v: Int) = setInt("pro_ambient_vol", v.coerceIn(10, 100))

    fun torchStrengthPct(): Int = integer("pro_torch_strength", 100).coerceIn(20, 100)
    fun setTorchStrengthPct(v: Int) = setInt("pro_torch_strength", v.coerceIn(20, 100))

    fun focusTimerMinutes(): Int = integer("pro_focus_minutes", 25).coerceIn(1, 120)
    fun setFocusTimerMinutes(v: Int) = setInt("pro_focus_minutes", v.coerceIn(1, 120))

    fun autoClearClipEnabled(): Boolean = bool("pro_auto_clear_clip", false)
    fun setAutoClearClipEnabled(v: Boolean) = setBool("pro_auto_clear_clip", v)

    // ---- optional iPhone 17/18, Android 17/18 & Waifu launcher, widgets & icons ----
    fun iosLauncherHomeEnabled(): Boolean = bool("ios_launcher_home_enabled", false)
    fun setIosLauncherHomeEnabled(v: Boolean) = setBool("ios_launcher_home_enabled", v)

    /** 0 = iPhone 18 Pro Max, 1 = Android 17/18 Expressive, 2 = Waifu Liquid Glass, 3 = OriginOS 7 */
    fun launcherThemeMode(): Int = integer("launcher_theme_mode", 0).coerceIn(0, 3)
    fun setLauncherThemeMode(v: Int) = setInt("launcher_theme_mode", v.coerceIn(0, 3))

    /** 0 = Bar iPhone 18, 1 = Bar Android 17/18, 2 = Bar Waifu, 3 = Minimal, 4 = Bar OriginOS 7 */
    fun launcherSystemBarStyle(): Int {
        if (!bool("migrated_clean_bar_195", false)) {
            setBool("migrated_clean_bar_195", true)
            setInt("launcher_sys_bar_style", 3)
        }
        return integer("launcher_sys_bar_style", 3).coerceIn(0, 4)
    }
    fun setLauncherSystemBarStyle(v: Int) = setInt("launcher_sys_bar_style", v.coerceIn(0, 4))

    /** 0 = Asli HP, 1 = Squircle, 2 = Dark Glass, 3 = Tinted Glass, 4 = Android 17/18, 5 = Waifu Pastel, 6 = OriginOS 7 */
    fun launcherIconStyle(): Int {
        if (!bool("migrated_icon_normal_193", false)) {
            setBool("migrated_icon_normal_193", true)
            if (sp.contains("launcher_icon_style")) {
                setInt("launcher_icon_style", 0)
            }
        }
        return integer("launcher_icon_style", 0).coerceIn(0, 6)
    }
    fun setLauncherIconStyle(v: Int) = setInt("launcher_icon_style", v.coerceIn(0, 6))

    /** 0 = Titanium Perak, 1 = Biru Pasifik, 2 = Oranye Desert, 3 = Zamrud, 4 = Ungu Cosmic */
    fun launcherTintIndex(): Int = integer("launcher_tint_index", 0).coerceIn(0, 4)
    fun setLauncherTintIndex(v: Int) = setInt("launcher_tint_index", v.coerceIn(0, 4))

    /** 0..6 existing presets/custom + 7 = Android 17/18 Expressive + 8 = Waifu Sakura + 9 = OriginOS 7 */
    fun launcherWallpaper(): Int = integer("launcher_wallpaper", 5).coerceIn(0, 9)
    fun setLauncherWallpaper(v: Int) = setInt("launcher_wallpaper", v.coerceIn(0, 9))

    private fun ensureCompactWidgetMigration194() {
        if (!bool("migrated_compact_widgets_194", false)) {
            setBool("migrated_compact_widgets_194", true)
            setBool("launcher_w_clock", false)
            setBool("launcher_w_telemetry", true)
            setBool("launcher_w_at_a_glance", false)
            setBool("launcher_w_waifu", true)
            setBool("launcher_w_network", false)
            setBool("launcher_w_cores", false)
            setBool("launcher_w_controls", false)
            setBool("launcher_w_photo", false)
            setInt("launcher_spec_layout", 1)
        }
    }

    fun launcherWidgetClock(): Boolean {
        ensureCompactWidgetMigration194()
        return bool("launcher_w_clock", false)
    }
    fun setLauncherWidgetClock(v: Boolean) = setBool("launcher_w_clock", v)
    fun launcherWidgetTelemetry(): Boolean {
        ensureCompactWidgetMigration194()
        return bool("launcher_w_telemetry", true)
    }
    fun setLauncherWidgetTelemetry(v: Boolean) = setBool("launcher_w_telemetry", v)
    fun launcherWidgetAtAGlance(): Boolean {
        ensureCompactWidgetMigration194()
        return bool("launcher_w_at_a_glance", false)
    }
    fun setLauncherWidgetAtAGlance(v: Boolean) = setBool("launcher_w_at_a_glance", v)
    fun launcherWidgetWaifu(): Boolean {
        ensureCompactWidgetMigration194()
        return bool("launcher_w_waifu", true)
    }
    fun setLauncherWidgetWaifu(v: Boolean) = setBool("launcher_w_waifu", v)
    fun launcherWidgetNetwork(): Boolean {
        ensureCompactWidgetMigration194()
        return bool("launcher_w_network", false)
    }
    fun setLauncherWidgetNetwork(v: Boolean) = setBool("launcher_w_network", v)
    fun launcherWidgetCores(): Boolean {
        ensureCompactWidgetMigration194()
        return bool("launcher_w_cores", false)
    }
    fun setLauncherWidgetCores(v: Boolean) = setBool("launcher_w_cores", v)
    fun launcherWidgetControls(): Boolean {
        ensureCompactWidgetMigration194()
        return bool("launcher_w_controls", false)
    }
    fun setLauncherWidgetControls(v: Boolean) = setBool("launcher_w_controls", v)
    fun launcherWidgetPhoto(): Boolean = bool("launcher_w_photo", false)
    fun setLauncherWidgetPhoto(v: Boolean) = setBool("launcher_w_photo", v)
    fun launcherWidgetPhotoClean(): Boolean = bool("launcher_w_photo_clean", false)
    fun setLauncherWidgetPhotoClean(v: Boolean) = setBool("launcher_w_photo_clean", v)
    fun launcherWidgetWeather(): Boolean = bool("launcher_w_weather", true)
    fun setLauncherWidgetWeather(v: Boolean) = setBool("launcher_w_weather", v)
    fun launcherWidgetAssistant(): Boolean = bool("launcher_w_assistant", true)
    fun setLauncherWidgetAssistant(v: Boolean) = setBool("launcher_w_assistant", v)
    fun launcherWidgetOriginClock(): Boolean = bool("launcher_w_origin_clock", false)
    fun setLauncherWidgetOriginClock(v: Boolean) = setBool("launcher_w_origin_clock", v)

    // ---- wakana kinme ai voice assistant (off by default for zero load) ----
    fun wakanaAiAssistantEnabled(): Boolean = bool("wakana_ai_assistant_on", false)
    fun setWakanaAiAssistantEnabled(v: Boolean) = setBool("wakana_ai_assistant_on", v)
    fun wakanaAutoVoiceContinue(): Boolean = bool("wakana_auto_voice_continue", true)
    fun setWakanaAutoVoiceContinue(v: Boolean) = setBool("wakana_auto_voice_continue", v)

    fun launcherWeatherCityIdx(): Int = integer("launcher_weather_city_idx", 0).coerceAtLeast(0)
    fun setLauncherWeatherCityIdx(v: Int) = setInt("launcher_weather_city_idx", v.coerceAtLeast(0))

    fun launcherWeatherJpCityIdx(): Int = integer("launcher_weather_jp_city_idx", 0).coerceAtLeast(0)
    fun setLauncherWeatherJpCityIdx(v: Int) = setInt("launcher_weather_jp_city_idx", v.coerceAtLeast(0))

    fun launcherWeatherCacheJson(): String = str("launcher_weather_cache_json", "")
    fun setLauncherWeatherCacheJson(v: String) = setStr("launcher_weather_cache_json", v)
    fun launcherWeatherCacheMs(): Long = str("launcher_weather_cache_ms", "0").toLongOrNull() ?: 0L
    fun setLauncherWeatherCacheMs(v: Long) = setStr("launcher_weather_cache_ms", v.toString())
    fun launcherWeatherCacheCity(): Int = integer("launcher_weather_cache_city", -1)
    fun setLauncherWeatherCacheCity(v: Int) = setInt("launcher_weather_cache_city", v)
    fun launcherWeatherCacheJpCity(): Int = integer("launcher_weather_cache_jp_city", -1)
    fun setLauncherWeatherCacheJpCity(v: Int) = setInt("launcher_weather_cache_jp_city", v)

    /** Telemetry reload cadence in launcher when visible (default 2500ms for low CPU/GPU/battery). */
    fun launcherRefreshIntervalMs(): Int = integer("launcher_refresh_ms", 2500).coerceIn(2000, 5000)
    fun setLauncherRefreshIntervalMs(v: Int) = setInt("launcher_refresh_ms", v.coerceIn(2000, 5000))

    /** 0 = Panjang, 1 = Kotak 4x4, 2 = Kombo 4x4 + Panjang */
    fun launcherSpecLayout(): Int = integer("launcher_spec_layout", 1).coerceIn(0, 2)
    fun setLauncherSpecLayout(v: Int) = setInt("launcher_spec_layout", v.coerceIn(0, 2))

    /** 0 = 4x4, 1 = 6x4 (lebar), 2 = 4x6 (tinggi) */
    fun launcherPhotoAspect(): Int = integer("launcher_photo_aspect", 0).coerceIn(0, 2)
    fun setLauncherPhotoAspect(v: Int) = setInt("launcher_photo_aspect", v.coerceIn(0, 2))

    /** Clean Photo Widget grid size: 0 = 4x4, 1 = 4x6 (tinggi), 2 = 6x4 (lebar), 3 = 2x2 (mini), 4 = Penuh */
    fun launcherCleanPhotoAspect(): Int = integer("launcher_clean_photo_aspect", 0).coerceIn(0, 4)
    fun setLauncherCleanPhotoAspect(v: Int) = setInt("launcher_clean_photo_aspect", v.coerceIn(0, 4))

    /** 0 = Crop Penuh (Isi petak), 1 = Utuh (Tampilkan semua foto) */
    fun launcherCleanPhotoScaleMode(): Int = integer("launcher_clean_photo_scale_mode", 0).coerceIn(0, 1)
    fun setLauncherCleanPhotoScaleMode(v: Int) = setInt("launcher_clean_photo_scale_mode", v.coerceIn(0, 1))

    /** Full-screen viewer default mode: 0 = Utuh (Semua foto terlihat), 1 = Crop penuh layar */
    fun launcherCleanPhotoViewerMode(): Int = integer("launcher_clean_photo_viewer_mode", 0).coerceIn(0, 1)
    fun setLauncherCleanPhotoViewerMode(v: Int) = setInt("launcher_clean_photo_viewer_mode", v.coerceIn(0, 1))

    /** JSON list of multiple independent Clean Photo Widget instances */
    fun launcherCleanPhotoItemsJson(): String = str("launcher_clean_photo_items_json", "")
    fun setLauncherCleanPhotoItemsJson(json: String) = setStr("launcher_clean_photo_items_json", json)

    fun waifuQuoteOffset(): Int = integer("launcher_waifu_quote_offset", 0)
    fun setWaifuQuoteOffset(v: Int) = setInt("launcher_waifu_quote_offset", v)

    fun iosRecentsEnabled(): Boolean = bool("ios_recents_enabled", true)
    fun setIosRecentsEnabled(v: Boolean) = setBool("ios_recents_enabled", v)

    fun launcherLockedRecentPackages(): Set<String> =
        str("launcher_locked_recent_pkgs", "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun setLauncherLockedRecentPackages(pkgs: Set<String>) {
        setStr("launcher_locked_recent_pkgs", pkgs.sorted().joinToString(","))
    }

    fun launcherRecentPackages(): List<Pair<String, Long>> =
        str("launcher_recent_pkgs", "")
            .split(",")
            .mapNotNull { entry ->
                val parts = entry.split("@")
                val pkg = parts.getOrNull(0)?.trim().orEmpty()
                val ts = parts.getOrNull(1)?.trim()?.toLongOrNull() ?: 0L
                if (pkg.isNotEmpty()) pkg to ts else null
            }

    fun setLauncherRecentPackages(items: List<Pair<String, Long>>) {
        setStr("launcher_recent_pkgs", items.take(20).joinToString(",") { "${it.first}@${it.second}" })
    }

    fun launcherDockPackages(): List<String> =
        str("launcher_dock_pkgs", "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun setLauncherDockPackages(pkgs: List<String>) {
        setStr("launcher_dock_pkgs", pkgs.take(5).joinToString(","))
    }

    fun launcherActiveDockGroup(): Int = integer("launcher_active_dock_group", 0).coerceIn(0, 3)
    fun setLauncherActiveDockGroup(v: Int) = setInt("launcher_active_dock_group", v.coerceIn(0, 3))

    fun launcherFavoriteApps(): List<String> =
        str("launcher_favorite_pkgs", "").split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun setLauncherFavoriteApps(pkgs: List<String>) {
        setStr("launcher_favorite_pkgs", pkgs.distinct().joinToString(","))
    }

    fun launcherToolAppsCustomized(): Boolean = bool("launcher_tool_pkgs_custom", false)
    fun launcherToolApps(): List<String> =
        str("launcher_tool_pkgs", "").split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun setLauncherToolApps(pkgs: List<String>) {
        setBool("launcher_tool_pkgs_custom", true)
        setStr("launcher_tool_pkgs", pkgs.distinct().joinToString(","))
    }

    fun launcherHealingAppsCustomized(): Boolean = bool("launcher_healing_pkgs_custom", false)
    fun launcherHealingApps(): List<String> =
        str("launcher_healing_pkgs", "").split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun setLauncherHealingApps(pkgs: List<String>) {
        setBool("launcher_healing_pkgs_custom", true)
        setStr("launcher_healing_pkgs", pkgs.distinct().joinToString(","))
    }

    data class LauncherCellPos(val page: Int, val row: Int, val col: Int)

    data class WidgetSlotPos(val page: Int, val row: Int, val col: Int = 0)

    fun launcherGridV2Migrated(): Boolean = bool("launcher_grid_v2_migrated", false)
    fun setLauncherGridV2Migrated(v: Boolean) = setBool("launcher_grid_v2_migrated", v)

    fun launcherExtraPages(): Int = integer("launcher_extra_pages", 0).coerceIn(0, 12)
    fun setLauncherExtraPages(v: Int) = setInt("launcher_extra_pages", v.coerceIn(0, 12))

    fun launcherAppPageMap(): Map<String, Int> {
        val raw = str("launcher_app_page_map", "")
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, Int>()
        for (item in raw.split(",")) {
            val parts = item.split("=")
            if (parts.size == 2) {
                val pkg = parts[0].trim()
                val idx = parts[1].trim().toIntOrNull()
                if (pkg.isNotEmpty() && idx != null && idx >= 0) {
                    out[pkg] = idx.coerceIn(0, 20)
                }
            }
        }
        return out
    }

    fun setLauncherAppPage(pkg: String, pageIdx: Int?) {
        val map = launcherAppPageMap().toMutableMap()
        if (pageIdx == null || pageIdx < 0) {
            map.remove(pkg)
            setLauncherAppSlot(pkg, null)
        } else {
            val p = pageIdx.coerceIn(0, 20)
            map[pkg] = p
            val existing = launcherAppSlotMap()[pkg]
            if (existing != null && existing.page != p) {
                setLauncherAppSlot(pkg, null)
            }
        }
        setStr("launcher_app_page_map", map.entries.joinToString(",") { "${it.key}=${it.value}" })
    }

    fun launcherAppSlotMap(): Map<String, LauncherCellPos> {
        val raw = str("launcher_app_slot_map", "")
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, LauncherCellPos>()
        for (item in raw.split(",")) {
            val parts = item.split("=")
            if (parts.size != 2) continue
            val pkg = parts[0].trim()
            val coords = parts[1].trim().split(":")
            if (pkg.isNotEmpty() && coords.size == 3) {
                val page = coords[0].toIntOrNull()
                val row = coords[1].toIntOrNull()
                val col = coords[2].toIntOrNull()
                if (page != null && row != null && col != null && page >= 0 && row in 0..11 && col in 0..4) {
                    out[pkg] = LauncherCellPos(page.coerceIn(0, 20), row, col)
                }
            }
        }
        return out
    }

    fun setLauncherAppSlot(pkg: String, pos: LauncherCellPos?) {
        val slots = launcherAppSlotMap().toMutableMap()
        val pageMap = launcherAppPageMap().toMutableMap()
        if (pos == null) {
            slots.remove(pkg)
        } else {
            val clean = LauncherCellPos(pos.page.coerceIn(0, 20), pos.row.coerceIn(0, 11), pos.col.coerceIn(0, 4))
            slots[pkg] = clean
            pageMap[pkg] = clean.page
            setStr("launcher_app_page_map", pageMap.entries.joinToString(",") { "${it.key}=${it.value}" })
        }
        setStr(
            "launcher_app_slot_map",
            slots.entries.joinToString(",") { "${it.key}=${it.value.page}:${it.value.row}:${it.value.col}" },
        )
    }

    fun saveAllLauncherAppSlots(slots: Map<String, LauncherCellPos>) {
        setStr(
            "launcher_app_slot_map",
            slots.entries.joinToString(",") {
                val p = it.value.page.coerceIn(0, 20)
                val r = it.value.row.coerceIn(0, 11)
                val c = it.value.col.coerceIn(0, 4)
                "${it.key}=$p:$r:$c"
            },
        )
        val pageMap = LinkedHashMap<String, Int>()
        for ((k, v) in slots) {
            pageMap[k] = v.page.coerceIn(0, 20)
        }
        setStr("launcher_app_page_map", pageMap.entries.joinToString(",") { "${it.key}=${it.value}" })
    }

    fun launcherWidgetOrder(): List<String> {
        val defaults = listOf(
            "origin_clock",
            "assistant",
            "photo",
            "photo_clean",
            "weather",
            "waifu",
            "specs44",
            "rings",
            "glance",
            "clock_row",
            "network",
            "cores",
            "controls",
        )
        val raw = str("launcher_widget_order", "")
        if (raw.isBlank()) return defaults
        val parsed = raw.split(",").map { it.trim() }.filter { it in defaults || it.startsWith("photo_clean:") }
        return (parsed + defaults.filter { it !in parsed }).distinct()
    }

    fun setLauncherWidgetOrder(order: List<String>) {
        setStr("launcher_widget_order", order.distinct().joinToString(","))
    }

    fun launcherWidgetPageMap(): Map<String, Int> {
        val raw = str("launcher_widget_page_map", "")
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, Int>()
        for (item in raw.split(",")) {
            val parts = item.split("=")
            if (parts.size == 2) {
                val id = parts[0].trim()
                val idx = parts[1].trim().toIntOrNull()
                if (id.isNotEmpty() && idx != null && idx >= 0) {
                    out[id] = idx.coerceIn(0, 20)
                }
            }
        }
        return out
    }

    fun setLauncherWidgetPage(id: String, pageIdx: Int?) {
        val map = launcherWidgetPageMap().toMutableMap()
        if (pageIdx == null || pageIdx < 0) {
            map.remove(id)
            setLauncherWidgetSlot(id, null)
        } else {
            val p = pageIdx.coerceIn(0, 20)
            map[id] = p
            val existing = launcherWidgetSlotMap()[id]
            if (existing != null && existing.page != p) {
                setLauncherWidgetSlot(id, null)
            }
        }
        setStr("launcher_widget_page_map", map.entries.joinToString(",") { "${it.key}=${it.value}" })
    }

    fun launcherWidgetSlotMap(): Map<String, WidgetSlotPos> {
        val raw = str("launcher_widget_slot_map", "")
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, WidgetSlotPos>()
        for (item in raw.split(",")) {
            val parts = item.split("=")
            if (parts.size != 2) continue
            val id = parts[0].trim()
            val coords = parts[1].trim().split(":")
            if (id.isNotEmpty() && (coords.size == 2 || coords.size == 3)) {
                val page = coords[0].toIntOrNull()
                val row = coords[1].toIntOrNull()
                val col = if (coords.size == 3) coords[2].toIntOrNull() else 0
                if (page != null && row != null && col != null && page >= 0 && row in 0..11 && col in 0..4) {
                    out[id] = WidgetSlotPos(page.coerceIn(0, 20), row, col)
                }
            }
        }
        return out
    }

    fun setLauncherWidgetSlot(id: String, pos: WidgetSlotPos?) {
        val slots = launcherWidgetSlotMap().toMutableMap()
        val pageMap = launcherWidgetPageMap().toMutableMap()
        if (pos == null) {
            slots.remove(id)
        } else {
            val clean = WidgetSlotPos(pos.page.coerceIn(0, 20), pos.row.coerceIn(0, 11), pos.col.coerceIn(0, 4))
            slots[id] = clean
            pageMap[id] = clean.page
            setStr("launcher_widget_page_map", pageMap.entries.joinToString(",") { "${it.key}=${it.value}" })
        }
        setStr(
            "launcher_widget_slot_map",
            slots.entries.joinToString(",") { "${it.key}=${it.value.page}:${it.value.row}:${it.value.col}" },
        )
    }

    fun saveAllLauncherWidgetSlots(slots: Map<String, WidgetSlotPos>) {
        setStr(
            "launcher_widget_slot_map",
            slots.entries.joinToString(",") {
                "${it.key}=${it.value.page.coerceIn(0, 20)}:${it.value.row.coerceIn(0, 11)}:${it.value.col.coerceIn(0, 4)}"
            },
        )
        val pageMap = LinkedHashMap<String, Int>()
        for ((k, v) in slots) {
            pageMap[k] = v.page.coerceIn(0, 20)
        }
        setStr("launcher_widget_page_map", pageMap.entries.joinToString(",") { "${it.key}=${it.value}" })
    }

    // ---- horizontal desktop mode (Samsung DeX / Windows style, independent from vertical) ----
    /** Manual toggle only: 0 = Mode HP (Berdiri, default), 1 = Mode DeX (Desktop Horizontal) */
    fun launcherDesktopMode(): Int = if (integer("launcher_desktop_mode", 0) == 1) 1 else 0
    fun setLauncherDesktopMode(v: Int) = setInt("launcher_desktop_mode", if (v == 1) 1 else 0)

    fun launcherDexModeEnabled(): Boolean = launcherDesktopMode() == 1
    fun setLauncherDexModeEnabled(enabled: Boolean) = setLauncherDesktopMode(if (enabled) 1 else 0)

    /** 0 = Tengah (Windows 11), 1 = Kiri (Samsung DeX) */
    fun launcherDesktopTaskbarAlign(): Int = integer("launcher_desktop_taskbar_align", 0).coerceIn(0, 1)
    fun setLauncherDesktopTaskbarAlign(v: Int) = setInt("launcher_desktop_taskbar_align", v.coerceIn(0, 1))

    fun launcherDesktopOpenAsFreeform(): Boolean = bool("launcher_desktop_open_freeform", true)
    fun setLauncherDesktopOpenAsFreeform(v: Boolean) = setBool("launcher_desktop_open_freeform", v)

    fun launcherDesktopShowWidgetPane(): Boolean = bool("launcher_desktop_show_widget_pane", true)
    fun setLauncherDesktopShowWidgetPane(v: Boolean) = setBool("launcher_desktop_show_widget_pane", v)

    fun launcherDesktopPinnedCustomized(): Boolean = bool("launcher_desktop_pinned_custom", false)
    fun launcherDesktopPinnedApps(): List<String> =
        str("launcher_desktop_pinned_pkgs", "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(30)

    fun setLauncherDesktopPinnedApps(pkgs: List<String>) {
        setBool("launcher_desktop_pinned_custom", true)
        setStr(
            "launcher_desktop_pinned_pkgs",
            pkgs.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(30).joinToString(","),
        )
    }

    fun launcherDesktopTaskbarCustomized(): Boolean = bool("launcher_desktop_taskbar_custom", false)
    fun launcherDesktopTaskbarApps(): List<String> =
        str("launcher_desktop_taskbar_pkgs", "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(8)

    fun setLauncherDesktopTaskbarApps(pkgs: List<String>) {
        setBool("launcher_desktop_taskbar_custom", true)
        setStr(
            "launcher_desktop_taskbar_pkgs",
            pkgs.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(8).joinToString(","),
        )
    }

    fun launcherDesktopAppPosMap(): Map<String, Pair<Int, Int>> {
        val raw = str("launcher_desktop_app_pos_map", "")
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, Pair<Int, Int>>()
        for (item in raw.split(",")) {
            val eq = item.indexOf('=')
            if (eq <= 0 || eq == item.lastIndex) continue
            val pkg = item.substring(0, eq).trim()
            val parts = item.substring(eq + 1).split(":")
            if (pkg.isEmpty() || parts.size != 2) continue
            val col = parts[0].toIntOrNull()?.coerceIn(0, 11) ?: continue
            val row = parts[1].toIntOrNull()?.coerceIn(0, 7) ?: continue
            out[pkg] = col to row
        }
        return out
    }

    fun saveLauncherDesktopAppPosMap(map: Map<String, Pair<Int, Int>>) {
        setStr(
            "launcher_desktop_app_pos_map",
            map.entries.joinToString(",") { (pkg, pos) ->
                "$pkg=${pos.first.coerceIn(0, 11)}:${pos.second.coerceIn(0, 7)}"
            },
        )
    }

    fun launcherDesktopWidgetsCustomized(): Boolean = bool("launcher_desktop_widgets_custom", false)
    fun launcherDesktopWidgets(): List<String> {
        if (!launcherDesktopWidgetsCustomized()) {
            return listOf("clock_row", "weather", "specs44", "waifu")
        }
        val raw = str("launcher_desktop_widgets", "")
        if (raw.isBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun setLauncherDesktopWidgets(ids: List<String>) {
        setBool("launcher_desktop_widgets_custom", true)
        setStr("launcher_desktop_widgets", ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(","))
    }

    fun desktopWorkspacesJson(): String = str("desktop_workspace_presets_json", "")
    fun setDesktopWorkspacesJson(json: String) = setStr("desktop_workspace_presets_json", json)

    fun resetLauncherDesktopLayout() {
        sp.edit()
            .remove("launcher_desktop_pinned_custom")
            .remove("launcher_desktop_pinned_pkgs")
            .remove("launcher_desktop_taskbar_custom")
            .remove("launcher_desktop_taskbar_pkgs")
            .remove("launcher_desktop_app_pos_map")
            .remove("launcher_desktop_widgets_custom")
            .remove("launcher_desktop_widgets")
            .putBoolean("launcher_desktop_show_widget_pane", true)
            .apply()
    }

    // ---- desktop live wallpaper (folder via SAF, eco RAM/CPU/battery) ----
    fun desktopLiveWpEnabled(): Boolean = bool("desktop_live_wp_enabled", false)
    fun setDesktopLiveWpEnabled(v: Boolean) = setBool("desktop_live_wp_enabled", v)

    fun desktopLiveWpFolderUri(): String = str("desktop_live_wp_folder_uri", "")
    fun setDesktopLiveWpFolderUri(v: String) = setStr("desktop_live_wp_folder_uri", v)

    fun desktopLiveWpFolderName(): String = str("desktop_live_wp_folder_name", "")
    fun setDesktopLiveWpFolderName(v: String) = setStr("desktop_live_wp_folder_name", v)

    /** 0 = Hemat Ekstra (RGB_565, <=1280px, no motion, strict auto-pause), 1 = Seimbang (<=1920px, smooth fade) */
    fun desktopLiveWpEcoMode(): Int = integer("desktop_live_wp_eco_mode", 0).coerceIn(0, 1)
    fun setDesktopLiveWpEcoMode(v: Int) = setInt("desktop_live_wp_eco_mode", v.coerceIn(0, 1))

    /** 0 = Semua (Foto & Video), 1 = Foto Saja, 2 = Video Saja */
    fun desktopLiveWpMediaFilter(): Int = integer("desktop_live_wp_media_filter", 0).coerceIn(0, 2)
    fun setDesktopLiveWpMediaFilter(v: Int) = setInt("desktop_live_wp_media_filter", v.coerceIn(0, 2))

    /** Slideshow interval in seconds (images only). Allowed: 8..300 */
    fun desktopLiveWpIntervalSec(): Int = integer("desktop_live_wp_interval_sec", 20).coerceIn(8, 300)
    fun setDesktopLiveWpIntervalSec(v: Int) = setInt("desktop_live_wp_interval_sec", v.coerceIn(8, 300))

    fun desktopLiveWpShuffle(): Boolean = bool("desktop_live_wp_shuffle", false)
    fun setDesktopLiveWpShuffle(v: Boolean) = setBool("desktop_live_wp_shuffle", v)

    /** Pause live video / slideshow when battery saver is on or battery <= 15% unplugged */
    fun desktopLiveWpPauseLowPower(): Boolean = bool("desktop_live_wp_pause_low_power", true)
    fun setDesktopLiveWpPauseLowPower(v: Boolean) = setBool("desktop_live_wp_pause_low_power", v)

    /** Pause video decoding when Start Menu or dialogs cover the Desktop */
    fun desktopLiveWpPauseOnMenu(): Boolean = bool("desktop_live_wp_pause_on_menu", true)
    fun setDesktopLiveWpPauseOnMenu(v: Boolean) = setBool("desktop_live_wp_pause_on_menu", v)

    /** Optional dark scrim opacity (0..70 %) for desktop icon readability; 0 preserves original photo brightness */
    fun desktopLiveWpScrimPct(): Int = integer("desktop_live_wp_scrim_pct", 0).coerceIn(0, 70)
    fun setDesktopLiveWpScrimPct(v: Int) = setInt("desktop_live_wp_scrim_pct", v.coerceIn(0, 70))

    fun clearDesktopLiveWpFolder() {
        sp.edit()
            .remove("desktop_live_wp_folder_uri")
            .remove("desktop_live_wp_folder_name")
            .putBoolean("desktop_live_wp_enabled", false)
            .apply()
    }

    // ---- freeform floating window launcher ----
    /** 0 = Mini, 1 = Kecil (default), 2 = Sedang, 3 = Besar, 4 = Kustom dp */
    fun freeformPreset(): Int {
        if (!sp.contains("freeform_preset_v2")) {
            val legacy = integer("freeform_preset", -1)
            val migrated = when (legacy) {
                0 -> 0 // old Kecil -> Mini
                2 -> 2 // old Besar -> Sedang
                3 -> 4 // old Kustom -> new Kustom index 4
                else -> 1 // default -> compact Kecil
            }
            setInt("freeform_preset_v2", migrated)
            return migrated
        }
        return integer("freeform_preset_v2", 1).coerceIn(0, 4)
    }
    fun setFreeformPreset(v: Int) = setInt("freeform_preset_v2", v.coerceIn(0, 4))

    fun freeformWidthDp(): Int = integer("freeform_width_dp", 220).coerceIn(120, 1200)
    fun setFreeformWidthDp(v: Int) = setInt("freeform_width_dp", v.coerceIn(120, 1200))

    fun freeformHeightDp(): Int = integer("freeform_height_dp", 300).coerceIn(150, 1600)
    fun setFreeformHeightDp(v: Int) = setInt("freeform_height_dp", v.coerceIn(150, 1600))

    /** 0 = Tengah, 1 = Kiri Atas, 2 = Kanan Atas, 3 = Kiri Bawah, 4 = Kanan Bawah */
    fun freeformAnchor(): Int = integer("freeform_anchor", 0).coerceIn(0, 4)
    fun setFreeformAnchor(v: Int) = setInt("freeform_anchor", v.coerceIn(0, 4))

    fun freeformMultipleTask(): Boolean = bool("freeform_multiple_task", true)
    fun setFreeformMultipleTask(v: Boolean) = setBool("freeform_multiple_task", v)

    fun freeformDeckPackages(): List<String> {
        val raw = str("freeform_deck_packages", "")
        if (raw.isBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(5)
    }

    fun setFreeformDeckPackages(pkgs: List<String>) {
        setStr(
            "freeform_deck_packages",
            pkgs.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(5).joinToString(","),
        )
    }

    /** Automatically match portrait apps (tall) vs landscape games (wide 16:9) in Freeform windows */
    fun freeformAutoOrient(): Boolean = bool("freeform_auto_orient", true)
    fun setFreeformAutoOrient(v: Boolean) = setBool("freeform_auto_orient", v)

    /** Force ALL apps launched in Freeform & Mode DeX into horizontal landscape orientation */
    fun freeformForceAllHorizontal(): Boolean = bool("freeform_force_all_horizontal", true)
    fun setFreeformForceAllHorizontal(v: Boolean) = setBool("freeform_force_all_horizontal", v)

    /** Show draggable Windows-style (_, □, ✕) floating control bar for Freeform windows */
    fun freeformControlBarEnabled(): Boolean = bool("freeform_control_bar", true)
    fun setFreeformControlBarEnabled(v: Boolean) = setBool("freeform_control_bar", v)

    /** Per-app Freeform orientation override: 0 = Auto, 1 = Vertikal, 2 = Horizontal */
    fun freeformAppOrientOverrideMap(): Map<String, Int> {
        val raw = str("freeform_app_orient_map", "")
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, Int>()
        for (item in raw.split(",")) {
            val eq = item.indexOf('=')
            if (eq <= 0 || eq == item.lastIndex) continue
            val pkg = item.substring(0, eq).trim()
            val mode = item.substring(eq + 1).trim().toIntOrNull()?.coerceIn(0, 2) ?: continue
            if (pkg.isNotEmpty() && mode != 0) out[pkg] = mode
        }
        return out
    }

    fun freeformAppOrientOverride(pkg: String): Int =
        freeformAppOrientOverrideMap()[pkg] ?: 0

    fun setFreeformAppOrientOverride(pkg: String, mode: Int) {
        val next = LinkedHashMap(freeformAppOrientOverrideMap())
        val clamped = mode.coerceIn(0, 2)
        if (clamped == 0) next.remove(pkg) else next[pkg] = clamped
        setStr(
            "freeform_app_orient_map",
            next.entries.joinToString(",") { "${it.key}=${it.value}" },
        )
    }

    // ---- game screen translator (JP/EN/CN/KR -> ID, off by default for zero load) ----
    fun gameTranslateOverlayEnabled(): Boolean = bool("game_translate_overlay", false)
    fun setGameTranslateOverlayEnabled(v: Boolean) = setBool("game_translate_overlay", v)

    fun gameTranslateShowOriginal(): Boolean = bool("game_translate_show_orig", false)
    fun setGameTranslateShowOriginal(v: Boolean) = setBool("game_translate_show_orig", v)

    fun gameTranslateAutoMode(): Boolean = bool("game_translate_auto", false)
    fun setGameTranslateAutoMode(v: Boolean) = setBool("game_translate_auto", v)

    fun gameTranslateBubbleXf(): Float = flt("game_tr_xf", 0.96f).coerceIn(0f, 1f)
    fun gameTranslateBubbleYf(): Float = flt("game_tr_yf", 0.36f).coerceIn(0f, 1f)
    fun setGameTranslateBubblePos(xf: Float, yf: Float) {
        sp.edit()
            .putFloat("game_tr_xf", xf.coerceIn(0f, 1f))
            .putFloat("game_tr_yf", yf.coerceIn(0f, 1f))
            .apply()
    }

    // ---- overlay 1: hardware monitor HUD (CPU/GPU/Battery + tap detail, off by default) ----
    fun hud1Enabled(): Boolean = bool("hud1_enabled", false)
    fun setHud1Enabled(v: Boolean) = setBool("hud1_enabled", v)

    fun hud1DetailMode(): Boolean = bool("hud1_detail_mode", false)
    fun setHud1DetailMode(v: Boolean) = setBool("hud1_detail_mode", v)

    fun hud1Scale(): Int = integer("hud1_scale", 100).coerceIn(30, 160)
    fun setHud1Scale(v: Int) = setInt("hud1_scale", v.coerceIn(30, 160))

    fun hud1Opacity(): Int = integer("hud1_opacity", 78).coerceIn(15, 100)
    fun setHud1Opacity(v: Int) = setInt("hud1_opacity", v.coerceIn(15, 100))

    fun hud1Xf(): Float = flt("hud1_xf", 0.06f).coerceIn(0f, 1f)
    fun hud1Yf(): Float = flt("hud1_yf", 0.14f).coerceIn(0f, 1f)
    fun setHud1Pos(xf: Float, yf: Float) {
        sp.edit()
            .putFloat("hud1_xf", xf.coerceIn(0f, 1f))
            .putFloat("hud1_yf", yf.coerceIn(0f, 1f))
            .apply()
    }

    // ---- overlay 2: FPS graph + ms + PING + UP/DOWN HUD (independent, off by default) ----
    fun hud2Enabled(): Boolean = bool("hud2_enabled", false)
    fun setHud2Enabled(v: Boolean) = setBool("hud2_enabled", v)

    fun hud2Scale(): Int = integer("hud2_scale", 100).coerceIn(30, 160)
    fun setHud2Scale(v: Int) = setInt("hud2_scale", v.coerceIn(30, 160))

    fun hud2Opacity(): Int = integer("hud2_opacity", 78).coerceIn(15, 100)
    fun setHud2Opacity(v: Int) = setInt("hud2_opacity", v.coerceIn(15, 100))

    fun hud2ShowSignal(): Boolean = bool("hud2_show_signal", false)
    fun setHud2ShowSignal(v: Boolean) = setBool("hud2_show_signal", v)

    fun hud2Xf(): Float = flt("hud2_xf", 0.50f).coerceIn(0f, 1f)
    fun hud2Yf(): Float = flt("hud2_yf", 0.08f).coerceIn(0f, 1f)
    fun setHud2Pos(xf: Float, yf: Float) {
        sp.edit()
            .putFloat("hud2_xf", xf.coerceIn(0f, 1f))
            .putFloat("hud2_yf", yf.coerceIn(0f, 1f))
            .apply()
    }

    // ---- Wi-Fi Low-Latency mode for cloud gaming (off by default for zero load) ----
    fun wifiLowLatencyEnabled(): Boolean = bool("wifi_low_latency_on", false)
    fun setWifiLowLatencyEnabled(v: Boolean) = setBool("wifi_low_latency_on", v)

    // ---- Auto Tap (1..20 sequential targets, ms interval, 2s human-touch auto pause; off by default) ----
    fun autoTapEnabled(): Boolean = bool("auto_tap_enabled", false)
    fun setAutoTapEnabled(v: Boolean) = setBool("auto_tap_enabled", v)

    fun autoTapIntervalMs(): Int = integer("auto_tap_interval_ms", 150).coerceIn(15, 10000)
    fun setAutoTapIntervalMs(v: Int) = setInt("auto_tap_interval_ms", v.coerceIn(15, 10000))

    fun autoTapHumanPauseEnabled(): Boolean = bool("auto_tap_human_pause_on", true)
    fun setAutoTapHumanPauseEnabled(v: Boolean) = setBool("auto_tap_human_pause_on", v)

    fun autoTapHumanPauseMs(): Int = integer("auto_tap_human_pause_ms", 2000).coerceIn(500, 10000)
    fun setAutoTapHumanPauseMs(v: Int) = setInt("auto_tap_human_pause_ms", v.coerceIn(500, 10000))

    fun autoTapBarXf(): Float = flt("auto_tap_bar_xf", 0.04f).coerceIn(0f, 1f)
    fun autoTapBarYf(): Float = flt("auto_tap_bar_yf", 0.28f).coerceIn(0f, 1f)
    fun setAutoTapBarPos(xf: Float, yf: Float) {
        sp.edit()
            .putFloat("auto_tap_bar_xf", xf.coerceIn(0f, 1f))
            .putFloat("auto_tap_bar_yf", yf.coerceIn(0f, 1f))
            .apply()
    }

    fun autoTapTargets(): List<Pair<Float, Float>> {
        val raw = str("auto_tap_targets", "")
        if (raw.isBlank()) return emptyList()
        val out = ArrayList<Pair<Float, Float>>(20)
        for (item in raw.split(",")) {
            val parts = item.trim().split(":")
            if (parts.size == 2) {
                val xf = parts[0].toFloatOrNull()
                val yf = parts[1].toFloatOrNull()
                if (xf != null && yf != null) {
                    out.add(xf.coerceIn(0.03f, 0.97f) to yf.coerceIn(0.04f, 0.96f))
                    if (out.size >= 20) break
                }
            }
        }
        return out
    }

    fun setAutoTapTargets(targets: List<Pair<Float, Float>>) {
        val encoded = targets.take(20).joinToString(",") {
            val x = it.first.coerceIn(0.03f, 0.97f)
            val y = it.second.coerceIn(0.04f, 0.96f)
            String.format(java.util.Locale.US, "%.4f:%.4f", x, y)
        }
        setStr("auto_tap_targets", encoded)
    }

    // ---- LiquidOS (OriginOS 7 inspired Status Bar, Control Center & Power Modes) ----
    /** 0 = Kapsul OriginOS, 1 = Persentase, 2 = Kompak */
    fun liquidBatteryStyle(): Int = integer("liquid_battery_style", 0).coerceIn(0, 2)
    fun setLiquidBatteryStyle(v: Int) = setInt("liquid_battery_style", v.coerceIn(0, 2))

    fun liquidShowNetSpeed(): Boolean = bool("liquid_show_net_speed", true)
    fun setLiquidShowNetSpeed(v: Boolean) = setBool("liquid_show_net_speed", v)

    fun liquidShowDualSim(): Boolean = bool("liquid_show_dual_sim", true)
    fun setLiquidShowDualSim(v: Boolean) = setBool("liquid_show_dual_sim", v)

    fun liquidHideSensitiveMode(): Boolean = bool("liquid_hide_sensitive", false)
    fun setLiquidHideSensitiveMode(v: Boolean) = setBool("liquid_hide_sensitive", v)

    fun liquidTileOrder(): List<String> {
        val raw = str("liquid_tile_order", "")
        if (raw.isBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    fun setLiquidTileOrder(order: List<String>) {
        setStr("liquid_tile_order", order.distinct().joinToString(","))
    }

    fun liquidHiddenTiles(): Set<String> {
        val raw = str("liquid_hidden_tiles", "")
        if (raw.isBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
    fun setLiquidHiddenTiles(hidden: Set<String>) {
        setStr("liquid_hidden_tiles", hidden.sorted().joinToString(","))
    }

    fun liquidUltraPowerOn(): Boolean = bool("liquid_ultra_power_on", false)
    fun setLiquidUltraPowerOn(v: Boolean) = setBool("liquid_ultra_power_on", v)

    fun liquidDataSaverOn(): Boolean = bool("liquid_data_saver_on", false)
    fun setLiquidDataSaverOn(v: Boolean) = setBool("liquid_data_saver_on", v)

    fun liquidUltraPowerAllowedPkgs(): Set<String> {
        val raw = str("liquid_ultra_allowed_pkgs", "")
        if (raw.isBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
    fun setLiquidUltraPowerAllowedPkgs(pkgs: Set<String>) {
        setStr("liquid_ultra_allowed_pkgs", pkgs.sorted().joinToString(","))
    }

    fun liquidUltraPowerStoppedPkgs(): Set<String> {
        val raw = str("liquid_ultra_stopped_pkgs", "")
        if (raw.isBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
    fun setLiquidUltraPowerStoppedPkgs(pkgs: Set<String>) {
        setStr("liquid_ultra_stopped_pkgs", pkgs.sorted().joinToString(","))
    }

    /** System-wide top-edge pull-down trigger for LiquidOS Control Center & Notifications. */
    fun liquidGlobalShadeEnabled(): Boolean = bool("liquid_global_shade_enabled", false)
    fun setLiquidGlobalShadeEnabled(v: Boolean) = setBool("liquid_global_shade_enabled", v)

    /** 0 = Split (Kiri Notif / Kanan Control Center), 1 = Penuh (Control Center), 2 = Kanan Saja */
    fun liquidShadeZoneMode(): Int = integer("liquid_shade_zone_mode", 0).coerceIn(0, 2)
    fun setLiquidShadeZoneMode(v: Int) = setInt("liquid_shade_zone_mode", v.coerceIn(0, 2))

    fun liquidShadeHeightDp(): Int = integer("liquid_shade_height_dp", 28).coerceIn(16, 52)
    fun setLiquidShadeHeightDp(v: Int) = setInt("liquid_shade_height_dp", v.coerceIn(16, 52))

    fun liquidShadeShowPill(): Boolean = bool("liquid_shade_show_pill", true)
    fun setLiquidShadeShowPill(v: Boolean) = setBool("liquid_shade_show_pill", v)

    /** Replace the stock OS top status bar visually with a live LiquidOS glass bar + hide stock bar via Shizuku/Root. */
    fun liquidReplaceSystemBar(): Boolean = bool("liquid_replace_system_bar", false)
    fun setLiquidReplaceSystemBar(v: Boolean) = setBool("liquid_replace_system_bar", v)

    // ---- Game Space Slot (Horizontal Console) ----
    /** Ordered list of package names explicitly added to Game Space Slot by the user. */
    fun gameSpaceSlotPackages(): List<String> {
        val raw = str("game_space_slot_pkgs", "")
        if (raw.isBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    fun setGameSpaceSlotPackages(pkgs: List<String>) {
        setStr("game_space_slot_pkgs", pkgs.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(","))
    }

    /** Automatically enable & show the floating overlay whenever Game Space or a slotted game opens. */
    fun gameSpaceAutoOverlay(): Boolean = bool("game_space_auto_overlay", true)
    fun setGameSpaceAutoOverlay(v: Boolean) = setBool("game_space_auto_overlay", v)

    /** Automatically enable & show Hardware HUD Monitor whenever a slotted game opens (inside or outside Game Space). */
    fun gameSpaceAutoHud1(): Boolean = bool("game_space_auto_hud1", true)
    fun setGameSpaceAutoHud1(v: Boolean) = setBool("game_space_auto_hud1", v)

    fun gameSpaceAutoLowLatency(): Boolean = bool("game_space_auto_low_latency", false)
    fun setGameSpaceAutoLowLatency(v: Boolean) = setBool("game_space_auto_low_latency", v)

    fun gameSpaceClearRamOnLaunch(): Boolean = bool("game_space_clear_ram_launch", false)
    fun setGameSpaceClearRamOnLaunch(v: Boolean) = setBool("game_space_clear_ram_launch", v)

    fun gameSpaceLastPlayedPkg(): String = str("game_space_last_played_pkg", "")
    fun setGameSpaceLastPlayedPkg(pkg: String) = setStr("game_space_last_played_pkg", pkg.trim())

    // ---- app ----
    fun lastSeenVersion(): Int = integer("last_seen_version", 0)
    fun setLastSeenVersion(v: Int) = setInt("last_seen_version", v)

    fun resetAll() {
        sp.edit().clear().apply()
    }
}
