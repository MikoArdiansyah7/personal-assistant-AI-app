package com.wakanakinme.aiservise.features

import java.util.Collections

/** Central list of features. */
object FeatureRegistry {
    private val ALL = ArrayList<Feature>()

    init {
        register(NavigationFeature())
        register(BrightnessFeature())
        register(HardwareHudFeature())
        register(NetFpsGraphFeature())
        register(LowLatencyFeature())
        register(AutoTapFeature())
        register(VolumeFeature())
        register(NotificationSoundFeature())
        register(AudioBoostFeature())
        register(RotationFeature())
        register(RefreshRateFeature())
        register(FlashlightFeature())
        register(FpsFeature())
        register(FirewallFeature())
        register(RecorderFeature())
        register(SystemInfoFeature())
        register(WakanaAssistantFeature())
        register(GameTranslateFeature())
        register(com.wakanakinme.aiservise.pro.StandByFeature())
        register(com.wakanakinme.aiservise.pro.NightShiftFeature())
        register(com.wakanakinme.aiservise.pro.AmbientSoundFeature())
    }

    @JvmStatic
    @Synchronized
    fun register(f: Feature) {
        if (ALL.any { it.id() == f.id() }) return
        ALL.add(f)
    }

    @JvmStatic
    @Synchronized
    fun all(): List<Feature> = Collections.unmodifiableList(ArrayList(ALL))
}
