package com.wakanakinme.aiservise.launcher

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.wakanakinme.aiservise.data.Prefs
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 100% Internet-only Open-Source Music Engine for the Launcher widget.
 * Uses keyless public/open-source APIs:
 *  - Audius Open API (trending, electronic/DJ, search, 320kbps MP3 streams)
 *  - Radio Browser GPL Open API (24/7 DJ/Club mixes, 70s/80s/90s oldies, Top 40, Indo, J-Pop, Lo-fi)
 *  - iTunes Public Search API (instant HTTPS AAC fallback for specific classic/modern songs)
 *
 * Strictly zero local files / MediaStore scanning.
 * When powered OFF, MediaPlayer is released and all network work is cancelled (0% CPU/RAM/network).
 */
object OnlineMusicEngine {

    enum class MusicCategory(
        val label: String,
        val audiusGenre: String?,
        val audiusQuery: String,
        val radioTags: List<String>,
        val radioCountry: String? = null,
        val itunesTerm: String,
    ) {
        ALL(
            label = "Semua",
            audiusGenre = null,
            audiusQuery = "",
            radioTags = listOf("pop", "dance", "top 40"),
            itunesTerm = "top hits 2025",
        ),
        DJ_REMIX(
            label = "DJ & Remix",
            audiusGenre = "Electronic",
            audiusQuery = "dj remix club",
            radioTags = listOf("dj", "edm", "dance", "club"),
            itunesTerm = "dj electronic dance remix",
        ),
        NEW_HITS(
            label = "Lagu Baru",
            audiusGenre = "Pop",
            audiusQuery = "new pop hits",
            radioTags = listOf("top 40", "hits", "pop"),
            itunesTerm = "new pop hits 2025",
        ),
        OLDIES(
            label = "Lagu Lama",
            audiusGenre = null,
            audiusQuery = "80s 90s classic retro",
            radioTags = listOf("oldies", "80s", "90s", "classic hits"),
            itunesTerm = "80s 90s classic hits",
        ),
        INDO(
            label = "Indo Hits",
            audiusGenre = null,
            audiusQuery = "indonesia",
            radioTags = listOf("indonesia", "pop", "dangdut"),
            radioCountry = "Indonesia",
            itunesTerm = "lagu pop indonesia hits",
        ),
        JPOP_ANIME(
            label = "J-Pop",
            audiusGenre = null,
            audiusQuery = "jpop anime",
            radioTags = listOf("jpop", "anime"),
            itunesTerm = "jpop anime ost",
        ),
        LOFI(
            label = "Lo-fi",
            audiusGenre = null,
            audiusQuery = "lofi chill beats",
            radioTags = listOf("lofi", "chillout"),
            itunesTerm = "lofi chill study beats",
        ),
    }

    data class OnlineTrack(
        val id: String,
        val title: String,
        val artist: String,
        val genre: String,
        val source: String, // "Audius", "Radio Browser", "iTunes"
        val streamUrl: String,
        val isLiveStream: Boolean,
        val needsRedirectResolve: Boolean = false,
    )

    data class OnlineMusicState(
        val poweredOn: Boolean = false,
        val loading: Boolean = false,
        val playing: Boolean = false,
        val buffering: Boolean = false,
        val category: MusicCategory = MusicCategory.ALL,
        val searchQuery: String = "",
        val tracks: List<OnlineTrack> = emptyList(),
        val currentIndex: Int = -1,
        val errorMsg: String = "",
        val activeSources: String = "Audius · Radio Browser · iTunes",
    ) {
        val currentTrack: OnlineTrack?
            get() = tracks.getOrNull(currentIndex)
    }

    private const val UA = "WakanaKinme/1.9.7"
    private val RADIO_MIRRORS = listOf(
        "https://de1.api.radio-browser.info",
        "https://fr1.api.radio-browser.info",
        "https://at1.api.radio-browser.info",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(OnlineMusicState())
    val state: StateFlow<OnlineMusicState> = _state.asStateFlow()

    private var player: MediaPlayer? = null
    private var fetchJob: Job? = null
    private var playJob: Job? = null
    private var consecutiveErrors = 0

    fun setPoweredOn(ctx: Context, on: Boolean, autoPlay: Boolean = true) {
        val prefs = Prefs.get(ctx)
        prefs.setLauncherOnlineMusicPowerOn(on)
        if (!on) {
            fetchJob?.cancel()
            playJob?.cancel()
            releasePlayer()
            val cat = MusicCategory.entries.getOrElse(prefs.launcherOnlineMusicCategory()) {
                MusicCategory.ALL
            }
            _state.value = OnlineMusicState(
                poweredOn = false,
                category = cat,
            )
            return
        }

        val savedCat = MusicCategory.entries.getOrElse(prefs.launcherOnlineMusicCategory()) {
            _state.value.category
        }
        _state.value = _state.value.copy(
            poweredOn = true,
            category = savedCat,
            errorMsg = "",
        )
        loadAndMaybePlay(
            ctx = ctx.applicationContext,
            category = savedCat,
            query = _state.value.searchQuery,
            autoPlayFirst = autoPlay,
        )
    }

    fun selectCategory(ctx: Context, category: MusicCategory) {
        Prefs.get(ctx).setLauncherOnlineMusicCategory(category.ordinal)
        if (!_state.value.poweredOn) {
            _state.value = _state.value.copy(category = category, searchQuery = "")
            return
        }
        _state.value = _state.value.copy(category = category, searchQuery = "", errorMsg = "")
        loadAndMaybePlay(
            ctx = ctx.applicationContext,
            category = category,
            query = "",
            autoPlayFirst = true,
        )
    }

    fun searchInternet(ctx: Context, query: String) {
        val clean = query.trim()
        if (!_state.value.poweredOn) {
            setPoweredOn(ctx, true, autoPlay = false)
        }
        _state.value = _state.value.copy(searchQuery = clean, errorMsg = "")
        loadAndMaybePlay(
            ctx = ctx.applicationContext,
            category = _state.value.category,
            query = clean,
            autoPlayFirst = true,
        )
    }

    fun refresh(ctx: Context) {
        if (!_state.value.poweredOn) return
        loadAndMaybePlay(
            ctx = ctx.applicationContext,
            category = _state.value.category,
            query = _state.value.searchQuery,
            autoPlayFirst = true,
        )
    }

    fun togglePlayPause(ctx: Context) {
        val cur = _state.value
        if (!cur.poweredOn) {
            setPoweredOn(ctx, true, autoPlay = true)
            return
        }
        val mp = player
        if (mp != null) {
            try {
                if (mp.isPlaying) {
                    mp.pause()
                    _state.value = _state.value.copy(playing = false, buffering = false)
                    return
                } else if (cur.currentTrack != null && !cur.buffering) {
                    mp.start()
                    _state.value = _state.value.copy(playing = true)
                    return
                }
            } catch (_: Throwable) {
            }
        }
        if (cur.tracks.isNotEmpty()) {
            playTrack(ctx, cur.currentIndex.coerceIn(0, cur.tracks.lastIndex))
        } else {
            refresh(ctx)
        }
    }

    fun playTrack(ctx: Context, index: Int) {
        val cur = _state.value
        if (!cur.poweredOn || index !in cur.tracks.indices) return
        val track = cur.tracks[index]
        playJob?.cancel()
        releasePlayer()

        _state.value = _state.value.copy(
            currentIndex = index,
            playing = false,
            buffering = true,
            errorMsg = "",
        )

        playJob = scope.launch {
            val resolvedUrl = if (track.needsRedirectResolve) {
                withContext(Dispatchers.IO) { resolveHttpsRedirect(track.streamUrl) }
            } else {
                track.streamUrl
            }
            if (!_state.value.poweredOn) return@launch
            if (resolvedUrl.isNullOrBlank() || !resolvedUrl.startsWith("https://", ignoreCase = true)) {
                handleTrackFailure(ctx, "Tautan audio bukan HTTPS")
                return@launch
            }
            startMediaPlayer(ctx.applicationContext, resolvedUrl)
        }
    }

    fun next(ctx: Context) {
        val cur = _state.value
        if (!cur.poweredOn || cur.tracks.isEmpty()) return
        val nextIdx = if (cur.currentIndex + 1 < cur.tracks.size) cur.currentIndex + 1 else 0
        playTrack(ctx, nextIdx)
    }

    fun prev(ctx: Context) {
        val cur = _state.value
        if (!cur.poweredOn || cur.tracks.isEmpty()) return
        val prevIdx = if (cur.currentIndex - 1 >= 0) cur.currentIndex - 1 else cur.tracks.lastIndex
        playTrack(ctx, prevIdx)
    }

    private fun loadAndMaybePlay(
        ctx: Context,
        category: MusicCategory,
        query: String,
        autoPlayFirst: Boolean,
    ) {
        fetchJob?.cancel()
        _state.value = _state.value.copy(loading = true, errorMsg = "")
        fetchJob = scope.launch {
            val fetched = withContext(Dispatchers.IO) {
                fetchFromAllOpenApis(category, query)
            }
            if (!_state.value.poweredOn) return@launch
            if (fetched.isEmpty()) {
                _state.value = _state.value.copy(
                    loading = false,
                    playing = false,
                    buffering = false,
                    tracks = emptyList(),
                    currentIndex = -1,
                    errorMsg = "Gagal memuat dari internet. Periksa koneksi lalu coba lagi.",
                )
            } else {
                val sourcesUsed = fetched.map { it.source }.distinct().joinToString(" · ")
                _state.value = _state.value.copy(
                    loading = false,
                    tracks = fetched,
                    currentIndex = 0,
                    errorMsg = "",
                    activeSources = sourcesUsed,
                )
                if (autoPlayFirst) {
                    consecutiveErrors = 0
                    playTrack(ctx, 0)
                }
            }
        }
    }

    private fun startMediaPlayer(ctx: Context, url: String) {
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(url)
                setOnPreparedListener { readyMp ->
                    if (!_state.value.poweredOn || player !== readyMp) {
                        try {
                            readyMp.release()
                        } catch (_: Throwable) {
                        }
                        return@setOnPreparedListener
                    }
                    consecutiveErrors = 0
                    readyMp.start()
                    _state.value = _state.value.copy(
                        playing = true,
                        buffering = false,
                        errorMsg = "",
                    )
                }
                setOnCompletionListener {
                    if (_state.value.poweredOn) {
                        next(ctx)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    if (_state.value.poweredOn) {
                        handleTrackFailure(ctx, "Stream gagal dimuat")
                    }
                    true
                }
                prepareAsync()
            }
            player = mp
        } catch (_: Throwable) {
            handleTrackFailure(ctx, "Pemutar internet tidak dapat membuka stream")
        }
    }

    private fun handleTrackFailure(ctx: Context, reason: String) {
        releasePlayer()
        val cur = _state.value
        consecutiveErrors++
        if (cur.poweredOn && cur.tracks.size > 1 && consecutiveErrors < minOf(5, cur.tracks.size)) {
            next(ctx)
        } else {
            _state.value = cur.copy(
                playing = false,
                buffering = false,
                errorMsg = reason,
            )
        }
    }

    private fun releasePlayer() {
        val old = player
        player = null
        if (old != null) {
            try {
                old.setOnPreparedListener(null)
                old.setOnCompletionListener(null)
                old.setOnErrorListener(null)
                if (old.isPlaying) old.stop()
            } catch (_: Throwable) {
            }
            try {
                old.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun fetchFromAllOpenApis(
        category: MusicCategory,
        query: String,
    ): List<OnlineTrack> {
        val audius = fetchAudiusTracks(category, query)
        val radio = fetchRadioBrowserStations(category, query)
        val itunes = fetchItunesTracks(category, query)

        // Interleave open-source streams so user immediately gets variety (full songs, live DJ radio, hits)
        val combined = ArrayList<OnlineTrack>(36)
        val maxLen = maxOf(audius.size, radio.size, itunes.size)
        for (i in 0 until maxLen) {
            if (i < audius.size) combined.add(audius[i])
            if (i < radio.size) combined.add(radio[i])
            if (i < itunes.size) combined.add(itunes[i])
        }
        return combined.distinctBy { it.streamUrl }.take(30)
    }

    private fun fetchAudiusTracks(category: MusicCategory, query: String): List<OnlineTrack> {
        val urlStr = when {
            query.isNotEmpty() -> {
                "https://api.audius.co/v1/tracks/search?query=${enc(query)}&limit=10"
            }
            category == MusicCategory.ALL || category == MusicCategory.NEW_HITS -> {
                val genreParam = category.audiusGenre?.let { "&genre=${enc(it)}" }.orEmpty()
                "https://api.audius.co/v1/tracks/trending?time=week&limit=10$genreParam"
            }
            category == MusicCategory.DJ_REMIX -> {
                "https://api.audius.co/v1/tracks/trending?time=week&genre=Electronic&limit=10"
            }
            else -> {
                "https://api.audius.co/v1/tracks/search?query=${enc(category.audiusQuery)}&limit=10"
            }
        }
        val body = httpGetText(urlStr) ?: return emptyList()
        return try {
            val data = JSONObject(body).optJSONArray("data") ?: return emptyList()
            val out = ArrayList<OnlineTrack>(data.length())
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val title = obj.optString("title", "").trim()
                val userObj = obj.optJSONObject("user")
                val artist = userObj?.optString("name", "")?.trim().orEmpty().ifEmpty { "Audius Artist" }
                val genre = obj.optString("genre", "").trim().ifEmpty { category.label }
                val streamable = obj.optBoolean("is_streamable", true)
                if (id.isNotEmpty() && title.isNotEmpty() && streamable) {
                    out.add(
                        OnlineTrack(
                            id = "audius_$id",
                            title = title,
                            artist = artist,
                            genre = genre,
                            source = "Audius",
                            streamUrl = "https://api.audius.co/v1/tracks/$id/stream",
                            isLiveStream = false,
                            needsRedirectResolve = true,
                        ),
                    )
                }
            }
            out
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun fetchRadioBrowserStations(category: MusicCategory, query: String): List<OnlineTrack> {
        val qs = buildString {
            append("limit=14&hidebroken=true&order=clickcount&reverse=true")
            if (query.isNotEmpty()) {
                append("&name=").append(enc(query))
            } else {
                val tag = category.radioTags.firstOrNull().orEmpty()
                if (tag.isNotEmpty()) append("&tag=").append(enc(tag))
                category.radioCountry?.let { append("&country=").append(enc(it)) }
            }
        }
        var body: String? = null
        for (host in RADIO_MIRRORS) {
            body = httpGetText("$host/json/stations/search?$qs")
            if (!body.isNullOrBlank()) break
        }
        if (body.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(body)
            val out = ArrayList<OnlineTrack>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val ok = obj.optInt("lastcheckok", 0) == 1
                val url = obj.optString("url_resolved", "").trim()
                val name = obj.optString("name", "").trim()
                val country = obj.optString("country", "").trim()
                val tags = obj.optString("tags", "").trim()
                val bitrate = obj.optInt("bitrate", 0)
                val codec = obj.optString("codec", "").uppercase()
                val validHttps = url.startsWith("https://", ignoreCase = true)
                val isPlaylistFile = url.endsWith(".m3u", true) ||
                    url.endsWith(".pls", true) ||
                    url.endsWith(".m3u8", true)
                val validCodec = codec.isEmpty() || codec == "MP3" || codec == "AAC" || codec == "AAC+"
                if (ok && name.isNotEmpty() && validHttps && !isPlaylistFile && validCodec) {
                    val sub = buildList {
                        if (country.isNotEmpty()) add(country)
                        if (bitrate > 0) add("${bitrate}kbps")
                        add("Live 24/7")
                    }.joinToString(" · ")
                    out.add(
                        OnlineTrack(
                            id = "rb_${obj.optString("stationuuid", i.toString())}",
                            title = name,
                            artist = sub,
                            genre = tags.substringBefore(",").ifEmpty { category.label },
                            source = "Radio Browser",
                            streamUrl = url,
                            isLiveStream = true,
                            needsRedirectResolve = false,
                        ),
                    )
                }
            }
            out
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun fetchItunesTracks(category: MusicCategory, query: String): List<OnlineTrack> {
        val term = query.ifEmpty { category.itunesTerm }
        val urlStr = "https://itunes.apple.com/search?term=${enc(term)}&media=music&entity=song&limit=10"
        val body = httpGetText(urlStr) ?: return emptyList()
        return try {
            val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
            val out = ArrayList<OnlineTrack>(results.length())
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val trackName = obj.optString("trackName", "").trim()
                val artistName = obj.optString("artistName", "").trim()
                val genre = obj.optString("primaryGenreName", "").trim()
                val previewUrl = obj.optString("previewUrl", "").trim()
                val trackId = obj.optLong("trackId", i.toLong())
                if (trackName.isNotEmpty() && previewUrl.startsWith("https://", ignoreCase = true)) {
                    out.add(
                        OnlineTrack(
                            id = "itunes_$trackId",
                            title = trackName,
                            artist = artistName.ifEmpty { "Internet Hit" },
                            genre = genre.ifEmpty { category.label },
                            source = "iTunes",
                            streamUrl = previewUrl,
                            isLiveStream = false,
                            needsRedirectResolve = false,
                        ),
                    )
                }
            }
            out
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun resolveHttpsRedirect(startUrl: String): String? {
        var current = startUrl
        repeat(4) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("User-Agent", UA)
                    setRequestProperty("Range", "bytes=0-0")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")?.trim()
                    if (!loc.isNullOrEmpty()) {
                        current = if (loc.startsWith("http://", ignoreCase = true)) {
                            "https://" + loc.substring(7)
                        } else if (loc.startsWith("https://", ignoreCase = true)) {
                            loc
                        } else {
                            URL(URL(current), loc).toString()
                        }
                    } else {
                        return current
                    }
                } else if (code in 200..299) {
                    return current
                } else {
                    return null
                }
            } catch (_: Throwable) {
                return null
            } finally {
                try {
                    conn?.disconnect()
                } catch (_: Throwable) {
                }
            }
        }
        return current
    }

    private fun httpGetText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6500
                readTimeout = 6500
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", UA)
            }
            if (conn.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")
}
