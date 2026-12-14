package com.wakanakinme.aiservise.launcher

import android.content.Context
import com.wakanakinme.aiservise.data.Prefs
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import org.json.JSONObject

/**
 * Fetches live weather for Indonesian cities and Atami, Shizuoka (Japan) using the
 * free, open-source Open-Meteo API (no API key required) with 20-minute local caching.
 */
object WeatherRepository {
    data class CityDef(
        val name: String,
        val region: String,
        val lat: Double,
        val lon: Double,
        val tz: String,
    )

    data class CityWeather(
        val cityName: String,
        val region: String,
        val tempC: Double,
        val feelsLikeC: Double,
        val minC: Double,
        val maxC: Double,
        val humidityPct: Int,
        val windKmh: Double,
        val weatherCode: Int,
        val isDay: Boolean,
        val conditionId: String,
        val localTime: String,
    )

    data class DualWeatherSnapshot(
        val indonesia: CityWeather,
        val atami: CityWeather,
        val fetchedAtMs: Long,
        val fromCache: Boolean = false,
        val errorNote: String = "",
    )

    val INDONESIA_CITIES = listOf(
        CityDef("Jakarta", "DKI Jakarta, ID", -6.2088, 106.8456, "Asia/Jakarta"),
        CityDef("Cakung", "Jakarta Timur, ID", -6.1836, 106.9425, "Asia/Jakarta"),
        CityDef("Jakarta Timur", "DKI Jakarta, ID", -6.2250, 106.9004, "Asia/Jakarta"),
        CityDef("Jakarta Selatan", "DKI Jakarta, ID", -6.2615, 106.8106, "Asia/Jakarta"),
        CityDef("Bandung", "Jawa Barat, ID", -6.9175, 107.6191, "Asia/Jakarta"),
        CityDef("Pangandaran", "Jawa Barat, ID", -7.6844, 108.6500, "Asia/Jakarta"),
        CityDef("Surabaya", "Jawa Timur, ID", -7.2575, 112.7521, "Asia/Jakarta"),
        CityDef("Yogyakarta", "DIY, ID", -7.7956, 110.3695, "Asia/Jakarta"),
        CityDef("Semarang", "Jawa Tengah, ID", -6.9667, 110.4167, "Asia/Jakarta"),
        CityDef("Medan", "Sumatera Utara, ID", 3.5952, 98.6722, "Asia/Jakarta"),
        CityDef("Denpasar", "Bali, ID", -8.6705, 115.2126, "Asia/Makassar"),
        CityDef("Makassar", "Sulawesi Selatan, ID", -5.1477, 119.4327, "Asia/Makassar"),
    )

    val ATAMI = CityDef(
        name = "Atami",
        region = "Shizuoka, Jepang",
        lat = 35.0964,
        lon = 139.0717,
        tz = "Asia/Tokyo",
    )

    private const val CACHE_TTL_MS = 20L * 60L * 1000L

    fun loadCachedSnapshot(ctx: Context, cityIdx: Int): DualWeatherSnapshot? {
        val prefs = Prefs.get(ctx)
        val idx = cityIdx.coerceIn(0, INDONESIA_CITIES.lastIndex)
        if (prefs.launcherWeatherCacheCity() != idx) return null
        val raw = prefs.launcherWeatherCacheJson()
        if (raw.isBlank()) return null
        return parseSnapshotJson(raw, prefs.launcherWeatherCacheMs(), fromCache = true)
    }

    fun loadDualWeather(
        ctx: Context,
        cityIdx: Int,
        forceRefresh: Boolean = false,
    ): DualWeatherSnapshot? {
        val prefs = Prefs.get(ctx)
        val idx = cityIdx.coerceIn(0, INDONESIA_CITIES.lastIndex)
        val now = System.currentTimeMillis()
        val cachedAt = prefs.launcherWeatherCacheMs()
        if (!forceRefresh &&
            prefs.launcherWeatherCacheCity() == idx &&
            now - cachedAt < CACHE_TTL_MS
        ) {
            loadCachedSnapshot(ctx, idx)?.let { return it }
        }

        val indoDef = INDONESIA_CITIES[idx]
        val indoFresh = fetchCityWeather(indoDef)
        val atamiFresh = fetchCityWeather(ATAMI)
        if (indoFresh != null && atamiFresh != null) {
            val snap = DualWeatherSnapshot(
                indonesia = indoFresh,
                atami = atamiFresh,
                fetchedAtMs = now,
                fromCache = false,
            )
            saveSnapshot(prefs, idx, snap)
            return snap
        }

        // Fall back to stale cache if offline
        val cached = loadCachedSnapshot(ctx, idx)
        if (cached != null) {
            return cached.copy(
                errorNote = "Offline · menampilkan data terakhir",
            )
        }
        return null
    }

    private fun fetchCityWeather(city: CityDef): CityWeather? {
        var conn: HttpURLConnection? = null
        return try {
            val urlStr = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
                    "&daily=temperature_2m_max,temperature_2m_min&timezone=%s&forecast_days=1",
                city.lat,
                city.lon,
                java.net.URLEncoder.encode(city.tz, "UTF-8"),
            )
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "WakanaKinme/1.9.7")
            }
            if (conn.responseCode !in 200..299) return null
            val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            val root = JSONObject(body)
            val cur = root.getJSONObject("current")
            val daily = root.optJSONObject("daily")
            val minArr = daily?.optJSONArray("temperature_2m_min")
            val maxArr = daily?.optJSONArray("temperature_2m_max")
            val tempC = cur.optDouble("temperature_2m", 0.0)
            val feelsC = cur.optDouble("apparent_temperature", tempC)
            val hum = cur.optInt("relative_humidity_2m", 0)
            val wind = cur.optDouble("wind_speed_10m", 0.0)
            val code = cur.optInt("weather_code", 0)
            val isDay = cur.optInt("is_day", 1) == 1
            val minC = if (minArr != null && minArr.length() > 0) minArr.optDouble(0, tempC - 2) else tempC - 2
            val maxC = if (maxArr != null && maxArr.length() > 0) maxArr.optDouble(0, tempC + 2) else tempC + 2

            CityWeather(
                cityName = city.name,
                region = city.region,
                tempC = tempC,
                feelsLikeC = feelsC,
                minC = minC,
                maxC = maxC,
                humidityPct = hum,
                windKmh = wind,
                weatherCode = code,
                isDay = isDay,
                conditionId = wmoToIndonesian(code),
                localTime = formatCityTime(city.tz),
            )
        } catch (_: Throwable) {
            null
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    private fun saveSnapshot(prefs: Prefs, cityIdx: Int, snap: DualWeatherSnapshot) {
        try {
            val root = JSONObject()
            root.put("indo", cityToJson(snap.indonesia))
            root.put("atami", cityToJson(snap.atami))
            prefs.setLauncherWeatherCacheCity(cityIdx)
            prefs.setLauncherWeatherCacheMs(snap.fetchedAtMs)
            prefs.setLauncherWeatherCacheJson(root.toString())
        } catch (_: Throwable) {
        }
    }

    private fun parseSnapshotJson(raw: String, fetchedAtMs: Long, fromCache: Boolean): DualWeatherSnapshot? {
        return try {
            val root = JSONObject(raw)
            val indo = jsonToCity(root.getJSONObject("indo"), "Asia/Jakarta")
            val atami = jsonToCity(root.getJSONObject("atami"), ATAMI.tz)
            DualWeatherSnapshot(
                indonesia = indo,
                atami = atami,
                fetchedAtMs = fetchedAtMs,
                fromCache = fromCache,
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun cityToJson(c: CityWeather): JSONObject = JSONObject().apply {
        put("cityName", c.cityName)
        put("region", c.region)
        put("tempC", c.tempC)
        put("feelsLikeC", c.feelsLikeC)
        put("minC", c.minC)
        put("maxC", c.maxC)
        put("humidityPct", c.humidityPct)
        put("windKmh", c.windKmh)
        put("weatherCode", c.weatherCode)
        put("isDay", c.isDay)
        put("conditionId", c.conditionId)
    }

    private fun jsonToCity(o: JSONObject, tz: String): CityWeather {
        val code = o.optInt("weatherCode", 0)
        return CityWeather(
            cityName = o.optString("cityName", ""),
            region = o.optString("region", ""),
            tempC = o.optDouble("tempC", 0.0),
            feelsLikeC = o.optDouble("feelsLikeC", 0.0),
            minC = o.optDouble("minC", 0.0),
            maxC = o.optDouble("maxC", 0.0),
            humidityPct = o.optInt("humidityPct", 0),
            windKmh = o.optDouble("windKmh", 0.0),
            weatherCode = code,
            isDay = o.optBoolean("isDay", true),
            conditionId = o.optString("conditionId", wmoToIndonesian(code)),
            localTime = formatCityTime(tz),
        )
    }

    fun formatCityTime(tz: String): String = try {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone(tz)
        sdf.format(Date())
    } catch (_: Throwable) {
        "--:--"
    }

    fun wmoToIndonesian(code: Int): String = when (code) {
        0 -> "Cerah"
        1 -> "Umumnya Cerah"
        2 -> "Berawan Sebagian"
        3 -> "Mendung"
        45, 48 -> "Berkabut"
        51 -> "Gerimis Ringan"
        53 -> "Gerimis Sedang"
        55 -> "Gerimis Lebat"
        56, 57 -> "Gerimis Dingin"
        61 -> "Hujan Ringan"
        63 -> "Hujan Sedang"
        65 -> "Hujan Lebat"
        66, 67 -> "Hujan Beku"
        71 -> "Salju Ringan"
        73 -> "Salju Sedang"
        75 -> "Salju Lebat"
        77 -> "Butiran Salju"
        80 -> "Hujan Lokal Ringan"
        81 -> "Hujan Lokal Sedang"
        82 -> "Hujan Deras"
        85, 86 -> "Hujan Salju"
        95 -> "Badai Petir"
        96, 99 -> "Badai Petir & Es"
        else -> "Berawan"
    }
}
