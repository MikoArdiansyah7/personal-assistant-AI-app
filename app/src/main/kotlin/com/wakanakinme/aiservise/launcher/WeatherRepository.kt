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
 * Fetches live weather for Indonesian cities/provinces and Japanese cities/prefectures
 * using the free, open-source Open-Meteo API (no API key required) with 5-minute caching
 * and automatic periodic refresh.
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
    ) {
        val japan: CityWeather get() = atami
    }

    /** Preserves indices 0..11, then covers all 38 Indonesian provinces & major cities. */
    val INDONESIA_CITIES = listOf(
        // Indices 0..11 (existing defaults preserved)
        CityDef("Jakarta", "DKI Jakarta, ID", -6.2088, 106.8456, "Asia/Jakarta"),
        CityDef("Cakung", "Jakarta Timur, DKI Jakarta", -6.1836, 106.9425, "Asia/Jakarta"),
        CityDef("Jakarta Timur", "DKI Jakarta, ID", -6.2250, 106.9004, "Asia/Jakarta"),
        CityDef("Jakarta Selatan", "DKI Jakarta, ID", -6.2615, 106.8106, "Asia/Jakarta"),
        CityDef("Bandung", "Jawa Barat, ID", -6.9175, 107.6191, "Asia/Jakarta"),
        CityDef("Pangandaran", "Jawa Barat, ID", -7.6844, 108.6500, "Asia/Jakarta"),
        CityDef("Surabaya", "Jawa Timur, ID", -7.2575, 112.7521, "Asia/Jakarta"),
        CityDef("Yogyakarta", "DI Yogyakarta, ID", -7.7956, 110.3695, "Asia/Jakarta"),
        CityDef("Semarang", "Jawa Tengah, ID", -6.9667, 110.4167, "Asia/Jakarta"),
        CityDef("Medan", "Sumatera Utara, ID", 3.5952, 98.6722, "Asia/Jakarta"),
        CityDef("Denpasar", "Bali, ID", -8.6705, 115.2126, "Asia/Makassar"),
        CityDef("Makassar", "Sulawesi Selatan, ID", -5.1477, 119.4327, "Asia/Makassar"),
        // Jabodetabek, Jawa & Banten
        CityDef("Jakarta Barat", "DKI Jakarta, ID", -6.1683, 106.7588, "Asia/Jakarta"),
        CityDef("Jakarta Utara", "DKI Jakarta, ID", -6.1384, 106.8639, "Asia/Jakarta"),
        CityDef("Bekasi", "Jawa Barat, ID", -6.2383, 106.9756, "Asia/Jakarta"),
        CityDef("Bogor", "Jawa Barat, ID", -6.5971, 106.8060, "Asia/Jakarta"),
        CityDef("Depok", "Jawa Barat, ID", -6.4025, 106.7942, "Asia/Jakarta"),
        CityDef("Cirebon", "Jawa Barat, ID", -6.7320, 108.5523, "Asia/Jakarta"),
        CityDef("Serang", "Banten, ID", -6.1149, 106.1502, "Asia/Jakarta"),
        CityDef("Tangerang", "Banten, ID", -6.1783, 106.6319, "Asia/Jakarta"),
        CityDef("Surakarta", "Jawa Tengah, ID", -7.5755, 110.8243, "Asia/Jakarta"),
        CityDef("Malang", "Jawa Timur, ID", -7.9666, 112.6326, "Asia/Jakarta"),
        // Sumatera (seluruh provinsi)
        CityDef("Banda Aceh", "Aceh, ID", 5.5483, 95.3238, "Asia/Jakarta"),
        CityDef("Padang", "Sumatera Barat, ID", -0.9471, 100.4172, "Asia/Jakarta"),
        CityDef("Pekanbaru", "Riau, ID", 0.5071, 101.4478, "Asia/Jakarta"),
        CityDef("Tanjungpinang", "Kepulauan Riau, ID", 0.9168, 104.4433, "Asia/Jakarta"),
        CityDef("Batam", "Kepulauan Riau, ID", 1.0456, 104.0305, "Asia/Jakarta"),
        CityDef("Jambi", "Jambi, ID", -1.6101, 103.6131, "Asia/Jakarta"),
        CityDef("Palembang", "Sumatera Selatan, ID", -2.9761, 104.7754, "Asia/Jakarta"),
        CityDef("Pangkalpinang", "Kep. Bangka Belitung, ID", -2.1316, 106.1169, "Asia/Jakarta"),
        CityDef("Bengkulu", "Bengkulu, ID", -3.7928, 102.2608, "Asia/Jakarta"),
        CityDef("Bandar Lampung", "Lampung, ID", -5.4292, 105.2610, "Asia/Jakarta"),
        // Nusa Tenggara
        CityDef("Mataram", "Nusa Tenggara Barat, ID", -8.5833, 116.1167, "Asia/Makassar"),
        CityDef("Kupang", "Nusa Tenggara Timur, ID", -10.1772, 123.6070, "Asia/Makassar"),
        // Kalimantan (seluruh provinsi + IKN)
        CityDef("Pontianak", "Kalimantan Barat, ID", -0.0263, 109.3425, "Asia/Jakarta"),
        CityDef("Palangka Raya", "Kalimantan Tengah, ID", -2.2136, 113.9108, "Asia/Jakarta"),
        CityDef("Banjarmasin", "Kalimantan Selatan, ID", -3.3194, 114.5908, "Asia/Makassar"),
        CityDef("Samarinda", "Kalimantan Timur, ID", -0.5022, 117.1536, "Asia/Makassar"),
        CityDef("Balikpapan", "Kalimantan Timur, ID", -1.2379, 116.8529, "Asia/Makassar"),
        CityDef("IKN Nusantara", "Kalimantan Timur, ID", -0.9730, 116.7089, "Asia/Makassar"),
        CityDef("Tanjung Selor", "Kalimantan Utara, ID", 2.8375, 117.3653, "Asia/Makassar"),
        // Sulawesi (seluruh provinsi)
        CityDef("Manado", "Sulawesi Utara, ID", 1.4748, 124.8421, "Asia/Makassar"),
        CityDef("Gorontalo", "Gorontalo, ID", 0.5435, 123.0568, "Asia/Makassar"),
        CityDef("Palu", "Sulawesi Tengah, ID", -0.8917, 119.8707, "Asia/Makassar"),
        CityDef("Mamuju", "Sulawesi Barat, ID", -2.6776, 118.8861, "Asia/Makassar"),
        CityDef("Kendari", "Sulawesi Tenggara, ID", -3.9985, 122.5129, "Asia/Makassar"),
        // Maluku & Papua (seluruh provinsi)
        CityDef("Ambon", "Maluku, ID", -3.6954, 128.1814, "Asia/Jayapura"),
        CityDef("Sofifi / Ternate", "Maluku Utara, ID", 0.7372, 127.5588, "Asia/Jayapura"),
        CityDef("Sorong", "Papua Barat Daya, ID", -0.8762, 131.2558, "Asia/Jayapura"),
        CityDef("Manokwari", "Papua Barat, ID", -0.8615, 134.0620, "Asia/Jayapura"),
        CityDef("Nabire", "Papua Tengah, ID", -3.3636, 135.5015, "Asia/Jayapura"),
        CityDef("Jayapura", "Papua, ID", -2.5916, 140.6690, "Asia/Jayapura"),
        CityDef("Wamena", "Papua Pegunungan, ID", -4.0987, 138.9479, "Asia/Jayapura"),
        CityDef("Merauke", "Papua Selatan, ID", -8.4932, 140.4018, "Asia/Jayapura"),
    )

    val ATAMI = CityDef(
        name = "Atami",
        region = "Shizuoka, Jepang",
        lat = 35.0964,
        lon = 139.0717,
        tz = "Asia/Tokyo",
    )

    /** Atami (index 0 default) followed by all 47 Japanese prefectures / major cities. */
    val JAPAN_CITIES = listOf(
        ATAMI,
        CityDef("Tokyo", "Tokyo, Jepang", 35.6762, 139.6503, "Asia/Tokyo"),
        CityDef("Sapporo", "Hokkaido, Jepang", 43.0618, 141.3545, "Asia/Tokyo"),
        CityDef("Aomori", "Aomori, Jepang", 40.8221, 140.7474, "Asia/Tokyo"),
        CityDef("Morioka", "Iwate, Jepang", 39.7020, 141.1545, "Asia/Tokyo"),
        CityDef("Sendai", "Miyagi, Jepang", 38.2682, 140.8694, "Asia/Tokyo"),
        CityDef("Akita", "Akita, Jepang", 39.7200, 140.1025, "Asia/Tokyo"),
        CityDef("Yamagata", "Yamagata, Jepang", 38.2554, 140.3396, "Asia/Tokyo"),
        CityDef("Fukushima", "Fukushima, Jepang", 37.7608, 140.4747, "Asia/Tokyo"),
        CityDef("Mito", "Ibaraki, Jepang", 36.3659, 140.4712, "Asia/Tokyo"),
        CityDef("Utsunomiya", "Tochigi, Jepang", 36.5551, 139.8828, "Asia/Tokyo"),
        CityDef("Maebashi", "Gunma, Jepang", 36.3895, 139.0634, "Asia/Tokyo"),
        CityDef("Saitama", "Saitama, Jepang", 35.8617, 139.6455, "Asia/Tokyo"),
        CityDef("Chiba", "Chiba, Jepang", 35.6074, 140.1065, "Asia/Tokyo"),
        CityDef("Yokohama", "Kanagawa, Jepang", 35.4437, 139.6380, "Asia/Tokyo"),
        CityDef("Niigata", "Niigata, Jepang", 37.9162, 139.0364, "Asia/Tokyo"),
        CityDef("Toyama", "Toyama, Jepang", 36.6953, 137.2113, "Asia/Tokyo"),
        CityDef("Kanazawa", "Ishikawa, Jepang", 36.5613, 136.6562, "Asia/Tokyo"),
        CityDef("Fukui", "Fukui, Jepang", 36.0641, 136.2195, "Asia/Tokyo"),
        CityDef("Kofu", "Yamanashi, Jepang", 35.6621, 138.5683, "Asia/Tokyo"),
        CityDef("Nagano", "Nagano, Jepang", 36.6486, 138.1942, "Asia/Tokyo"),
        CityDef("Gifu", "Gifu, Jepang", 35.4233, 136.7607, "Asia/Tokyo"),
        CityDef("Shizuoka", "Shizuoka, Jepang", 34.9756, 138.3828, "Asia/Tokyo"),
        CityDef("Nagoya", "Aichi, Jepang", 35.1815, 136.9066, "Asia/Tokyo"),
        CityDef("Tsu", "Mie, Jepang", 34.7186, 136.5057, "Asia/Tokyo"),
        CityDef("Otsu", "Shiga, Jepang", 35.0179, 135.8549, "Asia/Tokyo"),
        CityDef("Kyoto", "Kyoto, Jepang", 35.0116, 135.7681, "Asia/Tokyo"),
        CityDef("Osaka", "Osaka, Jepang", 34.6937, 135.5023, "Asia/Tokyo"),
        CityDef("Kobe", "Hyogo, Jepang", 34.6901, 135.1955, "Asia/Tokyo"),
        CityDef("Nara", "Nara, Jepang", 34.6851, 135.8048, "Asia/Tokyo"),
        CityDef("Wakayama", "Wakayama, Jepang", 34.2305, 135.1708, "Asia/Tokyo"),
        CityDef("Tottori", "Tottori, Jepang", 35.5011, 134.2351, "Asia/Tokyo"),
        CityDef("Matsue", "Shimane, Jepang", 35.4681, 133.0484, "Asia/Tokyo"),
        CityDef("Okayama", "Okayama, Jepang", 34.6551, 133.9195, "Asia/Tokyo"),
        CityDef("Hiroshima", "Hiroshima, Jepang", 34.3853, 132.4553, "Asia/Tokyo"),
        CityDef("Yamaguchi", "Yamaguchi, Jepang", 34.1785, 131.4737, "Asia/Tokyo"),
        CityDef("Tokushima", "Tokushima, Jepang", 34.0703, 134.5548, "Asia/Tokyo"),
        CityDef("Takamatsu", "Kagawa, Jepang", 34.3428, 134.0466, "Asia/Tokyo"),
        CityDef("Matsuyama", "Ehime, Jepang", 33.8392, 132.7657, "Asia/Tokyo"),
        CityDef("Kochi", "Kochi, Jepang", 33.5597, 133.5311, "Asia/Tokyo"),
        CityDef("Fukuoka", "Fukuoka, Jepang", 33.5902, 130.4017, "Asia/Tokyo"),
        CityDef("Saga", "Saga, Jepang", 33.2635, 130.3009, "Asia/Tokyo"),
        CityDef("Nagasaki", "Nagasaki, Jepang", 32.7503, 129.8777, "Asia/Tokyo"),
        CityDef("Kumamoto", "Kumamoto, Jepang", 32.8031, 130.7079, "Asia/Tokyo"),
        CityDef("Oita", "Oita, Jepang", 33.2396, 131.6093, "Asia/Tokyo"),
        CityDef("Miyazaki", "Miyazaki, Jepang", 31.9077, 131.4202, "Asia/Tokyo"),
        CityDef("Kagoshima", "Kagoshima, Jepang", 31.5966, 130.5571, "Asia/Tokyo"),
        CityDef("Naha", "Okinawa, Jepang", 26.2124, 127.6809, "Asia/Tokyo"),
    )

    const val CACHE_TTL_MS = 5L * 60L * 1000L // Auto-refresh setiap 5 menit

    fun loadCachedSnapshot(ctx: Context, cityIdx: Int, jpCityIdx: Int = 0): DualWeatherSnapshot? {
        val prefs = Prefs.get(ctx)
        val idx = cityIdx.coerceIn(0, INDONESIA_CITIES.lastIndex)
        val jIdx = jpCityIdx.coerceIn(0, JAPAN_CITIES.lastIndex)
        if (prefs.launcherWeatherCacheCity() != idx) return null
        val cachedJp = prefs.launcherWeatherCacheJpCity()
        if (cachedJp != -1 && cachedJp != jIdx) return null
        val raw = prefs.launcherWeatherCacheJson()
        if (raw.isBlank()) return null
        return parseSnapshotJson(
            raw = raw,
            fetchedAtMs = prefs.launcherWeatherCacheMs(),
            fromCache = true,
            indoTz = INDONESIA_CITIES[idx].tz,
            jpTz = JAPAN_CITIES[jIdx].tz,
        )
    }

    fun loadDualWeather(
        ctx: Context,
        cityIdx: Int,
        jpCityIdx: Int = 0,
        forceRefresh: Boolean = false,
    ): DualWeatherSnapshot? {
        val prefs = Prefs.get(ctx)
        val idx = cityIdx.coerceIn(0, INDONESIA_CITIES.lastIndex)
        val jIdx = jpCityIdx.coerceIn(0, JAPAN_CITIES.lastIndex)
        val now = System.currentTimeMillis()
        val cachedAt = prefs.launcherWeatherCacheMs()
        if (!forceRefresh &&
            prefs.launcherWeatherCacheCity() == idx &&
            prefs.launcherWeatherCacheJpCity() == jIdx &&
            now - cachedAt < CACHE_TTL_MS
        ) {
            loadCachedSnapshot(ctx, idx, jIdx)?.let { return it }
        }

        val indoDef = INDONESIA_CITIES[idx]
        val jpDef = JAPAN_CITIES[jIdx]
        val indoFresh = fetchCityWeather(indoDef)
        val jpFresh = fetchCityWeather(jpDef)
        if (indoFresh != null && jpFresh != null) {
            val snap = DualWeatherSnapshot(
                indonesia = indoFresh,
                atami = jpFresh,
                fetchedAtMs = now,
                fromCache = false,
            )
            saveSnapshot(prefs, idx, jIdx, snap)
            return snap
        }

        // Fall back to stale cache if offline
        val cached = loadCachedSnapshot(ctx, idx, jIdx)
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
                setRequestProperty("User-Agent", "WakanaKinme/1.9.53")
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

    private fun saveSnapshot(prefs: Prefs, cityIdx: Int, jpCityIdx: Int, snap: DualWeatherSnapshot) {
        try {
            val root = JSONObject()
            root.put("indo", cityToJson(snap.indonesia))
            root.put("atami", cityToJson(snap.atami))
            prefs.setLauncherWeatherCacheCity(cityIdx)
            prefs.setLauncherWeatherCacheJpCity(jpCityIdx)
            prefs.setLauncherWeatherCacheMs(snap.fetchedAtMs)
            prefs.setLauncherWeatherCacheJson(root.toString())
        } catch (_: Throwable) {
        }
    }

    private fun parseSnapshotJson(
        raw: String,
        fetchedAtMs: Long,
        fromCache: Boolean,
        indoTz: String,
        jpTz: String,
    ): DualWeatherSnapshot? {
        return try {
            val root = JSONObject(raw)
            val indo = jsonToCity(root.getJSONObject("indo"), indoTz)
            val atami = jsonToCity(root.getJSONObject("atami"), jpTz)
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
