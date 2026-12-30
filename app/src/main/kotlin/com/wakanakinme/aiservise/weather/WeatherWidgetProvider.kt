package com.wakanakinme.aiservise.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.launcher.WeatherRepository
import kotlin.math.roundToInt

/**
 * Standalone Android AppWidget displaying live dual-city weather (Indonesia & Japan)
 * powered by Open-Meteo via [WeatherRepository]. Works on any Android home screen launcher.
 */
class WeatherWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        // Render cached snapshot immediately so the widget is never blank
        val prefs = Prefs.get(context)
        val cityIdx = prefs.launcherWeatherCityIdx().coerceIn(0, WeatherRepository.INDONESIA_CITIES.lastIndex)
        val jpCityIdx = prefs.launcherWeatherJpCityIdx().coerceIn(0, WeatherRepository.JAPAN_CITIES.lastIndex)
        val cached = WeatherRepository.loadCachedSnapshot(context, cityIdx, jpCityIdx)
        val cachedViews = buildViews(context, cached, loading = false)
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, cachedViews)
        }
        fetchAndUpdateAsync(context, force = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val prefs = Prefs.get(context)
            val cityIdx = prefs.launcherWeatherCityIdx().coerceIn(0, WeatherRepository.INDONESIA_CITIES.lastIndex)
            val jpCityIdx = prefs.launcherWeatherJpCityIdx().coerceIn(0, WeatherRepository.JAPAN_CITIES.lastIndex)
            val cached = WeatherRepository.loadCachedSnapshot(context, cityIdx, jpCityIdx)
            pushToAll(context, buildViews(context, cached, loading = true))
            fetchAndUpdateAsync(context, force = true)
        }
    }

    private fun fetchAndUpdateAsync(context: Context, force: Boolean) {
        val pending = goAsync()
        val appCtx = context.applicationContext
        Thread({
            try {
                val prefs = Prefs.get(appCtx)
                val cityIdx = prefs.launcherWeatherCityIdx().coerceIn(0, WeatherRepository.INDONESIA_CITIES.lastIndex)
                val jpCityIdx = prefs.launcherWeatherJpCityIdx().coerceIn(0, WeatherRepository.JAPAN_CITIES.lastIndex)
                val snap = WeatherRepository.loadDualWeather(appCtx, cityIdx, jpCityIdx, forceRefresh = force)
                pushToAll(appCtx, buildViews(appCtx, snap, loading = false))
            } catch (_: Throwable) {
                // Keep cached display intact if network fails
                val prefs = Prefs.get(appCtx)
                val cityIdx = prefs.launcherWeatherCityIdx().coerceIn(0, WeatherRepository.INDONESIA_CITIES.lastIndex)
                val jpCityIdx = prefs.launcherWeatherJpCityIdx().coerceIn(0, WeatherRepository.JAPAN_CITIES.lastIndex)
                val cached = WeatherRepository.loadCachedSnapshot(appCtx, cityIdx, jpCityIdx)
                pushToAll(appCtx, buildViews(appCtx, cached, loading = false))
            } finally {
                try {
                    pending.finish()
                } catch (_: Throwable) {
                }
            }
        }, "wk-weather-widget").apply {
            isDaemon = true
            start()
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.wakanakinme.aiservise.weather.ACTION_REFRESH"

        fun canPinWidget(ctx: Context): Boolean {
            if (Build.VERSION.SDK_INT < 26) return false
            return try {
                AppWidgetManager.getInstance(ctx).isRequestPinAppWidgetSupported
            } catch (_: Throwable) {
                false
            }
        }

        fun requestPin(ctx: Context): Boolean {
            if (Build.VERSION.SDK_INT < 26) return false
            return try {
                val awm = AppWidgetManager.getInstance(ctx)
                if (!awm.isRequestPinAppWidgetSupported) return false
                awm.requestPinAppWidget(ComponentName(ctx, WeatherWidgetProvider::class.java), null, null)
            } catch (_: Throwable) {
                false
            }
        }

        fun refreshAll(ctx: Context, force: Boolean = false) {
            val awm = AppWidgetManager.getInstance(ctx)
            val ids = awm.getAppWidgetIds(ComponentName(ctx, WeatherWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val prefs = Prefs.get(ctx)
            val cityIdx = prefs.launcherWeatherCityIdx().coerceIn(0, WeatherRepository.INDONESIA_CITIES.lastIndex)
            val jpCityIdx = prefs.launcherWeatherJpCityIdx().coerceIn(0, WeatherRepository.JAPAN_CITIES.lastIndex)
            val cached = WeatherRepository.loadCachedSnapshot(ctx, cityIdx, jpCityIdx)
            val rv = buildViews(ctx, cached, loading = force)
            for (id in ids) awm.updateAppWidget(id, rv)
            if (force) {
                val intent = Intent(ctx, WeatherWidgetProvider::class.java).setAction(ACTION_REFRESH)
                ctx.sendBroadcast(intent)
            }
        }

        internal fun pushToAll(ctx: Context, rv: RemoteViews) {
            try {
                val awm = AppWidgetManager.getInstance(ctx)
                val ids = awm.getAppWidgetIds(ComponentName(ctx, WeatherWidgetProvider::class.java))
                for (id in ids) {
                    awm.updateAppWidget(id, rv)
                }
            } catch (_: Throwable) {
            }
        }

        internal fun buildViews(
            ctx: Context,
            snapshot: WeatherRepository.DualWeatherSnapshot?,
            loading: Boolean,
        ): RemoteViews {
            val prefs = Prefs.get(ctx)
            val indoFallback = WeatherRepository.INDONESIA_CITIES[
                prefs.launcherWeatherCityIdx().coerceIn(0, WeatherRepository.INDONESIA_CITIES.lastIndex),
            ].name
            val jpFallback = WeatherRepository.JAPAN_CITIES[
                prefs.launcherWeatherJpCityIdx().coerceIn(0, WeatherRepository.JAPAN_CITIES.lastIndex),
            ].name

            val rv = RemoteViews(ctx.packageName, R.layout.widget_weather)

            val headerText = when {
                loading -> "CUACA · MEMUAT…"
                snapshot?.errorNote?.isNotEmpty() == true -> "CUACA · OFFLINE"
                else -> "CUACA · AUTO 30 MNT"
            }
            rv.setTextViewText(R.id.weather_header_title, headerText)

            val indoName = snapshot?.indonesia?.cityName ?: indoFallback
            val jpName = snapshot?.atami?.cityName ?: jpFallback
            rv.setTextViewText(R.id.weather_city_chip, "$indoName / $jpName ▾")

            // Indonesia panel
            bindCityPanel(
                rv = rv,
                city = snapshot?.indonesia,
                fallbackName = indoFallback,
                loading = loading,
                accentColor = 0xFF64D2FF.toInt(),
                timeId = R.id.weather_indo_time,
                cityId = R.id.weather_indo_city,
                iconId = R.id.weather_indo_icon,
                tempId = R.id.weather_indo_temp,
                minMaxId = R.id.weather_indo_minmax,
                condId = R.id.weather_indo_cond,
            )

            // Japan panel
            bindCityPanel(
                rv = rv,
                city = snapshot?.atami,
                fallbackName = jpFallback,
                loading = loading,
                accentColor = 0xFFFF9CE3.toInt(),
                timeId = R.id.weather_jp_time,
                cityId = R.id.weather_jp_city,
                iconId = R.id.weather_jp_icon,
                tempId = R.id.weather_jp_temp,
                minMaxId = R.id.weather_jp_minmax,
                condId = R.id.weather_jp_cond,
            )

            rv.setInt(R.id.weather_refresh_btn, "setColorFilter", if (loading) 0xFF7FD0FF.toInt() else 0xFFFFFFFF.toInt())

            // Click intents
            val refreshIntent = Intent(ctx, WeatherWidgetProvider::class.java).setAction(ACTION_REFRESH)
            val refreshPi = PendingIntent.getBroadcast(
                ctx,
                701,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.weather_refresh_btn, refreshPi)

            rv.setOnClickPendingIntent(R.id.weather_city_chip, configPendingIntent(ctx, 702, 0))
            rv.setOnClickPendingIntent(R.id.weather_panel_indo, configPendingIntent(ctx, 703, 0))
            rv.setOnClickPendingIntent(R.id.weather_panel_jp, configPendingIntent(ctx, 704, 1))
            return rv
        }

        private fun configPendingIntent(ctx: Context, reqCode: Int, initialTab: Int): PendingIntent {
            val intent = Intent(ctx, WeatherWidgetConfigActivity::class.java).apply {
                putExtra(WeatherWidgetConfigActivity.EXTRA_INITIAL_TAB, initialTab)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            return PendingIntent.getActivity(
                ctx,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun bindCityPanel(
            rv: RemoteViews,
            city: WeatherRepository.CityWeather?,
            fallbackName: String,
            loading: Boolean,
            accentColor: Int,
            timeId: Int,
            cityId: Int,
            iconId: Int,
            tempId: Int,
            minMaxId: Int,
            condId: Int,
        ) {
            if (city != null) {
                rv.setTextViewText(timeId, city.localTime)
                rv.setTextViewText(cityId, "${city.cityName} · ${city.region.substringBefore(",")}")
                rv.setImageViewResource(iconId, weatherDrawableFor(city.weatherCode, city.isDay))
                rv.setInt(iconId, "setColorFilter", accentColor)
                rv.setTextViewText(tempId, "${city.tempC.roundToInt()}°C")
                rv.setTextViewText(minMaxId, "${city.minC.roundToInt()}°/${city.maxC.roundToInt()}°")
                rv.setTextViewText(condId, "${city.conditionId} · Lembap ${city.humidityPct}%")
            } else {
                rv.setTextViewText(timeId, "--:--")
                rv.setTextViewText(cityId, fallbackName)
                rv.setImageViewResource(iconId, R.drawable.ic_weather_cloud)
                rv.setInt(iconId, "setColorFilter", accentColor)
                rv.setTextViewText(tempId, "--°C")
                rv.setTextViewText(minMaxId, "")
                rv.setTextViewText(condId, if (loading) "Mengambil cuaca…" else "Ketuk ↻ muat ulang")
            }
        }

        private fun weatherDrawableFor(code: Int, isDay: Boolean): Int = when {
            code == 0 || code == 1 -> if (isDay) R.drawable.ic_weather_sun else R.drawable.ic_weather_moon
            code in listOf(2, 3, 45, 48) -> R.drawable.ic_weather_cloud
            code in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82) -> R.drawable.ic_weather_rain
            code in listOf(71, 73, 75, 77, 85, 86) -> R.drawable.ic_weather_snow
            code in listOf(95, 96, 99) -> R.drawable.ic_weather_storm
            else -> R.drawable.ic_weather_cloud
        }
    }
}
