package com.wakanakinme.aiservise.features

import java.util.Collections

/** Central list of features. */
object FeatureRegistry {
    private val ALL = ArrayList<Feature>()

    init {
        register(NavigationFeature())
        register(BrightnessFeature())
        register(VolumeFeature())
        register(NotificationSoundFeature())
        register(RotationFeature())
        register(RefreshRateFeature())
        register(FlashlightFeature())
        register(FpsFeature())
        register(FirewallFeature())
        register(RecorderFeature())
        register(SystemInfoFeature())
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
