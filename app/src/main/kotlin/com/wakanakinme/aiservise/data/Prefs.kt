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
    /** True (default) = lock CFR via GPU EGL/GLES pass for steady 60 fps on 90/120 Hz screens; false = direct encoder surface. */
    fun recCfrGlEnabled(): Boolean = bool("rec_cfr_gl_enabled", true)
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

    /** When true, falls back to virtual GPU load/clock and CPU/GPU temp if kernel sensors are unreadable. */
    fun hud1VirtualSensors(): Boolean = bool("hud1_virtual_sensors", true)
    fun setHud1VirtualSensors(v: Boolean) = setBool("hud1_virtual_sensors", v)

    /** Manual GPU max frequency cap in MHz (0 = Auto from kernel; 200..5000 = manual override up to 5 GHz). */
    fun hud1GpuMaxMhzManual(): Int = integer("hud1_gpu_max_mhz_manual", 0).let {
        if (it <= 0) 0 else it.coerceIn(200, 5000)
    }
    fun setHud1GpuMaxMhzManual(v: Int) = setInt(
        "hud1_gpu_max_mhz_manual",
        if (v <= 0) 0 else v.coerceIn(200, 5000),
    )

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

    // ---- overlay 3: running app process monitor (RAM in MB, CPU in %, filter All/Bloat+Sys/User) ----
    fun hud3Enabled(): Boolean = bool("hud3_enabled", false)
    fun setHud3Enabled(v: Boolean) = setBool("hud3_enabled", v)

    /** 0 = Semua, 1 = Bloatware & Sistem (XOS/Transsion/System), 2 = Aplikasi Sendiri (User). */
    fun hud3Filter(): Int = integer("hud3_filter", 0).coerceIn(0, 2)
    fun setHud3Filter(v: Int) = setInt("hud3_filter", v.coerceIn(0, 2))

    fun hud3Scale(): Int = integer("hud3_scale", 100).coerceIn(30, 160)
    fun setHud3Scale(v: Int) = setInt("hud3_scale", v.coerceIn(30, 160))

    fun hud3Opacity(): Int = integer("hud3_opacity", 82).coerceIn(15, 100)
    fun setHud3Opacity(v: Int) = setInt("hud3_opacity", v.coerceIn(15, 100))

    fun hud3MaxRows(): Int = integer("hud3_max_rows", 7).coerceIn(4, 15)
    fun setHud3MaxRows(v: Int) = setInt("hud3_max_rows", v.coerceIn(4, 15))

    fun hud3Xf(): Float = flt("hud3_xf", 0.06f).coerceIn(0f, 1f)
    fun hud3Yf(): Float = flt("hud3_yf", 0.34f).coerceIn(0f, 1f)
    fun setHud3Pos(xf: Float, yf: Float) {
        sp.edit()
            .putFloat("hud3_xf", xf.coerceIn(0f, 1f))
            .putFloat("hud3_yf", yf.coerceIn(0f, 1f))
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

    /** Legacy flag retained solely so MasterPowerController can restore stock bar if previously enabled. */
    fun setLiquidGlobalShadeEnabled(v: Boolean) = setBool("liquid_global_shade_enabled", v)

    /** Legacy flag retained solely so MasterPowerController can restore stock bar if previously enabled. */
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
