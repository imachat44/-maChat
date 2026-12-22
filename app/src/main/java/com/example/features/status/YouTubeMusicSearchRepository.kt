package com.example.features.status

import com.example.core.model.StatusMusicTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class ResolvedAudioStream(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val isHls: Boolean = false
)

object YouTubeMusicSearchRepository {

    val sharedHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(7, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private const val WEB_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val CONSENT_COOKIE = "SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg"

    @Volatile
    private var cachedVisitorData: String? = null

    private val pipedInstances = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.adminforge.de",
        "https://api.piped.private.coffee",
        "https://pipedapi.leptons.xyz"
    )

    private val invidiousInstances = listOf(
        "https://inv.nadeko.net",
        "https://yewtu.be",
        "https://invidious.nerdvpn.de",
        "https://iv.datura.network"
    )

    suspend fun searchAudioTracks(rawQuery: String): Result<List<StatusMusicTrack>> =
        withContext(Dispatchers.IO) {
            val cleanQuery = rawQuery.trim()
            val effectiveQuery = if (cleanQuery.isBlank()) {
                "türkçe pop"
            } else {
                cleanQuery
            }

            try {
                // 1. Primary direct-playable HTTPS catalog search (iTunes TR/US + Deezer + Audius)
                // Every returned track already includes a direct playable HTTPS audioUrl for Media3 ExoPlayer.
                val catalogTracks = searchPlayableCatalogTracks(effectiveQuery)
                if (catalogTracks.isNotEmpty()) {
                    return@withContext Result.success(catalogTracks)
                }

                // 2. Fallback: YouTube search if direct catalog APIs returned nothing
                val innertubeTracks = runCatching {
                    searchViaInnertube(effectiveQuery)
                }.getOrElse { emptyList() }
                    .filter { it.videoId.isNotBlank() }
                    .distinctBy { it.videoId }
                if (innertubeTracks.isNotEmpty()) {
                    return@withContext Result.success(innertubeTracks)
                }

                val htmlTracks = runCatching {
                    searchViaResultsHtml(effectiveQuery)
                }.getOrElse { emptyList() }
                    .filter { it.videoId.isNotBlank() }
                    .distinctBy { it.videoId }
                if (htmlTracks.isNotEmpty()) {
                    return@withContext Result.success(htmlTracks)
                }

                val invidiousTracks = runCatching {
                    searchViaInvidious(effectiveQuery)
                }.getOrElse { emptyList() }
                    .filter { it.videoId.isNotBlank() }
                    .distinctBy { it.videoId }
                if (invidiousTracks.isNotEmpty()) {
                    return@withContext Result.success(invidiousTracks)
                }

                val pipedTracks = searchViaPiped(effectiveQuery)
                    .filter { it.videoId.isNotBlank() }
                    .distinctBy { it.videoId }
                Result.success(pipedTracks)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun searchPlayableCatalogTracks(query: String): List<StatusMusicTrack> {
        val merged = ArrayList<StatusMusicTrack>()
        val seenKeys = HashSet<String>()
        val seenVideoIds = HashSet<String>()

        fun appendTracks(list: List<StatusMusicTrack>) {
            for (item in list) {
                if (item.videoId.isBlank() || item.audioUrl.isBlank()) continue
                if (!seenVideoIds.add(item.videoId)) continue
                val key = "${item.title.lowercase().trim()}|${item.artist.lowercase().trim()}"
                if (seenKeys.add(key)) {
                    merged.add(item)
                }
            }
        }

        // iTunes Search API (TR then US) — permanent HTTPS AAC (.m4a) URLs
        appendTracks(searchItunesTracks(query, country = "TR"))
        if (merged.size < 12) {
            appendTracks(searchItunesTracks(query, country = "US"))
        }
        // Deezer public API — huge Turkish & global MP3 catalog
        if (merged.size < 18) {
            appendTracks(searchDeezerTracks(query))
        }
        // Audius public API — full-length indie/beats/lofi/electronic tracks
        if (merged.size < 22) {
            appendTracks(searchAudiusTracks(query))
        }
        return merged.take(25)
    }

    private fun searchItunesTracks(query: String, country: String): List<StatusMusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return runCatching {
            val req = Request.Builder()
                .url("https://itunes.apple.com/search?term=$encoded&media=music&entity=song&country=$country&limit=15")
                .header("User-Agent", WEB_USER_AGENT)
                .build()
            sharedHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string() ?: return@use emptyList()
                val results = JSONObject(raw).optJSONArray("results") ?: return@use emptyList()
                val out = ArrayList<StatusMusicTrack>()
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val trackId = obj.optLong("trackId", 0L)
                    val title = obj.optString("trackName").trim()
                    val artist = obj.optString("artistName").trim().ifBlank { "Sanatçı" }
                    val previewUrl = obj.optString("previewUrl").trim()
                    if (trackId <= 0L || title.isBlank() || !previewUrl.startsWith("https://")) continue
                    val art = obj.optString("artworkUrl100").trim()
                        .replace("100x100bb", "400x400bb")
                        .ifBlank { obj.optString("artworkUrl60").trim() }
                    out.add(
                        StatusMusicTrack(
                            videoId = "it_$trackId",
                            title = title.take(160),
                            artist = artist.take(100),
                            artworkUrl = art.take(500),
                            audioUrl = previewUrl.take(750),
                            durationSec = 30,
                            startSec = 0
                        )
                    )
                }
                out
            }
        }.getOrElse { emptyList() }
    }

    private fun searchDeezerTracks(query: String): List<StatusMusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return runCatching {
            val req = Request.Builder()
                .url("https://api.deezer.com/search?q=$encoded&limit=15")
                .header("User-Agent", WEB_USER_AGENT)
                .build()
            sharedHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string() ?: return@use emptyList()
                val data = JSONObject(raw).optJSONArray("data") ?: return@use emptyList()
                val out = ArrayList<StatusMusicTrack>()
                for (i in 0 until data.length()) {
                    val obj = data.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", 0L)
                    val title = obj.optString("title").trim()
                    val preview = obj.optString("preview").trim()
                    if (id <= 0L || title.isBlank() || !preview.startsWith("https://")) continue
                    val artist = obj.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
                        .ifBlank { "Sanatçı" }
                    val album = obj.optJSONObject("album")
                    val art = album?.optString("cover_medium").orEmpty()
                        .ifBlank { album?.optString("cover").orEmpty() }
                    out.add(
                        StatusMusicTrack(
                            videoId = "dz_$id",
                            title = title.take(160),
                            artist = artist.take(100),
                            artworkUrl = art.take(500),
                            audioUrl = preview.take(750),
                            durationSec = 30,
                            startSec = 0
                        )
                    )
                }
                out
            }
        }.getOrElse { emptyList() }
    }

    private fun searchAudiusTracks(query: String): List<StatusMusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return runCatching {
            val req = Request.Builder()
                .url("https://discoveryprovider.audius.co/v1/tracks/search?query=$encoded&app_name=ImaChat&limit=12")
                .header("User-Agent", WEB_USER_AGENT)
                .build()
            sharedHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string() ?: return@use emptyList()
                val data = JSONObject(raw).optJSONArray("data") ?: return@use emptyList()
                val out = ArrayList<StatusMusicTrack>()
                for (i in 0 until data.length()) {
                    val obj = data.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val title = obj.optString("title").trim()
                    if (id.isBlank() || title.isBlank()) continue
                    val artist = obj.optJSONObject("user")?.optString("name")?.trim().orEmpty()
                        .ifBlank { "Audius" }
                    val dur = obj.optInt("duration", 60).coerceIn(10, 600)
                    val artObj = obj.optJSONObject("artwork")
                    val art = artObj?.optString("480x480").orEmpty()
                        .ifBlank { artObj?.optString("150x150").orEmpty() }
                    val streamUrl = "https://discoveryprovider.audius.co/v1/tracks/$id/stream?app_name=ImaChat"
                    out.add(
                        StatusMusicTrack(
                            videoId = "au_${id.take(26)}",
                            title = title.take(160),
                            artist = artist.take(100),
                            artworkUrl = art.take(500),
                            audioUrl = streamUrl.take(750),
                            durationSec = dur,
                            startSec = 0
                        )
                    )
                }
                out
            }
        }.getOrElse { emptyList() }
    }

    private fun searchViaInnertube(query: String): List<StatusMusicTrack> {
        val bodyJson = JSONObject().apply {
            put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20250115.00.00")
                        put("hl", "tr")
                        put("gl", "TR")
                    }
                )
            )
            put("query", query)
            put("params", "EgIQAQ%3D%3D")
        }

        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .header("User-Agent", WEB_USER_AGENT)
            .header("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8")
            .header("Cookie", CONSENT_COOKIE)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .build()

        sharedHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string() ?: return emptyList()
            val root = JSONObject(body)
            return extractTracksFromYouTubeJson(root)
        }
    }

    private fun searchViaResultsHtml(query: String): List<StatusMusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val request = Request.Builder()
            .url("https://www.youtube.com/results?search_query=$encoded&sp=EgIQAQ%253D%253D")
            .header("User-Agent", WEB_USER_AGENT)
            .header("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8")
            .header("Cookie", CONSENT_COOKIE)
            .build()

        sharedHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val html = response.body?.string() ?: return emptyList()
            val jsonStr = extractYtInitialDataJson(html) ?: return emptyList()
            return extractTracksFromYouTubeJson(JSONObject(jsonStr))
        }
    }

    private fun searchViaInvidious(query: String): List<StatusMusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (base in invidiousInstances) {
            val result = runCatching {
                val req = Request.Builder()
                    .url("$base/api/v1/search?q=$encoded&type=video")
                    .header("User-Agent", WEB_USER_AGENT)
                    .build()
                sharedHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<StatusMusicTrack>()
                    val raw = resp.body?.string() ?: return@use emptyList<StatusMusicTrack>()
                    val arr = JSONArray(raw)
                    val out = ArrayList<StatusMusicTrack>()
                    val seenIds = HashSet<String>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val vid = obj.optString("videoId").trim()
                        val title = obj.optString("title").trim()
                        val lengthSec = obj.optInt("lengthSeconds", 0)
                        if (vid.isBlank() || title.isBlank() || lengthSec !in 5..1200) continue
                        if (!seenIds.add(vid)) continue
                        val author = obj.optString("author").replace(" - Topic", "").trim()
                            .ifBlank { "YouTube Ses" }
                        out.add(
                            StatusMusicTrack(
                                videoId = vid,
                                title = title.take(160),
                                artist = author.take(100),
                                artworkUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                                durationSec = lengthSec,
                                startSec = 0
                            )
                        )
                    }
                    out.take(25)
                }
            }.getOrElse { emptyList() }
            if (result.isNotEmpty()) return result
        }
        return emptyList()
    }

    private fun searchViaPiped(query: String): List<StatusMusicTrack> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (base in pipedInstances) {
            val result = runCatching {
                val request = Request.Builder()
                    .url("$base/search?q=$encoded&filter=music_songs")
                    .header("User-Agent", WEB_USER_AGENT)
                    .build()
                sharedHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyList<StatusMusicTrack>()
                    val raw = response.body?.string() ?: return@use emptyList<StatusMusicTrack>()
                    val items = JSONObject(raw).optJSONArray("items") ?: return@use emptyList<StatusMusicTrack>()
                    val tracks = ArrayList<StatusMusicTrack>()
                    val seenIds = HashSet<String>()
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        val urlPath = obj.optString("url")
                        val vid = urlPath.substringAfter("v=", "").substringBefore("&").trim()
                        if (vid.isBlank() || !seenIds.add(vid)) continue
                        val duration = obj.optInt("duration", 0)
                        if (duration !in 5..1200) continue
                        val title = obj.optString("title").trim()
                        if (title.isBlank()) continue
                        val artist = obj.optString("uploaderName").replace(" - Topic", "").trim()
                            .ifBlank { "YouTube Ses" }
                        tracks.add(
                            StatusMusicTrack(
                                videoId = vid,
                                title = title.take(160),
                                artist = artist.take(100),
                                artworkUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                                durationSec = duration,
                                startSec = 0
                            )
                        )
                    }
                    tracks.take(25)
                }
            }.getOrElse { emptyList() }
            if (result.isNotEmpty()) return result
        }
        return emptyList()
    }

    private fun extractYtInitialDataJson(html: String): String? {
        val markers = listOf("var ytInitialData = ", "window[\"ytInitialData\"] = ")
        for (marker in markers) {
            val idx = html.indexOf(marker)
            if (idx < 0) continue
            val startBrace = html.indexOf('{', idx + marker.length)
            if (startBrace < 0) continue

            var depth = 0
            var inString = false
            var escaped = false
            for (i in startBrace until html.length) {
                val ch = html[i]
                if (escaped) {
                    escaped = false
                    continue
                }
                if (ch == '\\' && inString) {
                    escaped = true
                    continue
                }
                if (ch == '"') {
                    inString = !inString
                    continue
                }
                if (!inString) {
                    if (ch == '{') depth++
                    else if (ch == '}') {
                        depth--
                        if (depth == 0) {
                            return html.substring(startBrace, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    private fun extractTracksFromYouTubeJson(root: JSONObject): List<StatusMusicTrack> {
        val collected = ArrayList<StatusMusicTrack>()
        val seenIds = HashSet<String>()
        collectVideoRenderers(root, collected, seenIds)
        return collected.take(25)
    }

    private fun collectVideoRenderers(
        node: Any?,
        out: MutableList<StatusMusicTrack>,
        seenIds: MutableSet<String>
    ) {
        if (out.size >= 30 || node == null) return
        when (node) {
            is JSONObject -> {
                val vr = node.optJSONObject("videoRenderer")
                if (vr != null) {
                    parseVideoRenderer(vr)?.let { track ->
                        if (seenIds.add(track.videoId)) {
                            out.add(track)
                        }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "videoRenderer") continue
                    collectVideoRenderers(node.opt(key), out, seenIds)
                }
            }

            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectVideoRenderers(node.opt(i), out, seenIds)
                }
            }
        }
    }

    private fun parseVideoRenderer(vr: JSONObject): StatusMusicTrack? {
        val videoId = vr.optString("videoId").trim()
        if (videoId.isBlank() || videoId.length > 32) return null

        val rawTitle = readRunsOrSimpleText(vr.optJSONObject("title")).trim()
        if (rawTitle.isBlank()) return null

        val durationText = readRunsOrSimpleText(vr.optJSONObject("lengthText")).trim()
        val durationSec = parseDurationToSeconds(durationText)
        if (durationSec !in 5..1200) return null

        val rawArtist = readRunsOrSimpleText(vr.optJSONObject("ownerText"))
            .ifBlank { readRunsOrSimpleText(vr.optJSONObject("longBylineText")) }
            .ifBlank { readRunsOrSimpleText(vr.optJSONObject("shortBylineText")) }
            .replace(" - Topic", "")
            .trim()
            .ifBlank { "YouTube Ses" }

        val artworkUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        return StatusMusicTrack(
            videoId = videoId,
            title = rawTitle.take(160),
            artist = rawArtist.take(100),
            artworkUrl = artworkUrl,
            durationSec = durationSec,
            startSec = 0
        )
    }

    private fun readRunsOrSimpleText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText").trim()
        if (simple.isNotEmpty()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private fun parseDurationToSeconds(text: String): Int {
        if (text.isBlank()) return 0
        val parts = text.split(":").mapNotNull { it.trim().toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }

    private fun getOrFetchVisitorData(): String? {
        cachedVisitorData?.let { return it }
        return runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
                .post(
                    JSONObject().put(
                        "context",
                        JSONObject().put(
                            "client",
                            JSONObject().apply {
                                put("clientName", "WEB")
                                put("clientVersion", "2.20250115.00.00")
                            }
                        )
                    ).toString().toRequestBody(jsonMediaType)
                )
                .header("User-Agent", WEB_USER_AGENT)
                .header("Cookie", CONSENT_COOKIE)
                .build()
            sharedHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string() ?: return@use null
                val v = JSONObject(raw)
                    .optJSONObject("responseContext")
                    ?.optString("visitorData")
                    ?.takeIf { it.isNotBlank() }
                if (v != null) cachedVisitorData = v
                v
            }
        }.getOrNull()
    }

    private data class InnertubeClientSpec(
        val clientName: String,
        val clientIdHeader: String,
        val clientVersion: String,
        val userAgent: String,
        val osName: String,
        val osVersion: String,
        val deviceMake: String = "",
        val deviceModel: String = "",
        val isEmbedded: Boolean = false
    )

    suspend fun resolveDirectAudioStream(videoId: String): ResolvedAudioStream? =
        resolveDirectAudioCandidates(videoId).firstOrNull()

    suspend fun resolveDirectAudioCandidates(videoId: String): List<ResolvedAudioStream> =
        withContext(Dispatchers.IO) {
            if (videoId.isBlank()) return@withContext emptyList()
            val verified = ArrayList<ResolvedAudioStream>()
            val seenUrls = HashSet<String>()

            fun tryAdd(candidate: ResolvedAudioStream) {
                if (verified.size >= 4) return
                if (!seenUrls.add(candidate.url)) return
                if (isUrlReachable(candidate)) {
                    verified.add(candidate)
                }
            }

            // Tier 1A: YouTube Innertube direct clients
            val visitorData = getOrFetchVisitorData()
            val specs = listOf(
                InnertubeClientSpec(
                    clientName = "ANDROID_VR",
                    clientIdHeader = "28",
                    clientVersion = "1.60.19",
                    userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; Quest 3 Build/SQ3A.220605.009.A1) gzip",
                    osName = "Android",
                    osVersion = "12L",
                    deviceMake = "Oculus",
                    deviceModel = "Quest 3"
                ),
                InnertubeClientSpec(
                    clientName = "IOS",
                    clientIdHeader = "5",
                    clientVersion = "20.10.4",
                    userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                    osName = "iPhone",
                    osVersion = "18.3.2.22D82",
                    deviceMake = "Apple",
                    deviceModel = "iPhone16,2"
                ),
                InnertubeClientSpec(
                    clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                    clientIdHeader = "85",
                    clientVersion = "2.0",
                    userAgent = WEB_USER_AGENT,
                    osName = "Android",
                    osVersion = "14",
                    isEmbedded = true
                ),
                InnertubeClientSpec(
                    clientName = "ANDROID",
                    clientIdHeader = "3",
                    clientVersion = "20.10.38",
                    userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
                    osName = "Android",
                    osVersion = "14"
                ),
                InnertubeClientSpec(
                    clientName = "ANDROID_MUSIC",
                    clientIdHeader = "21",
                    clientVersion = "7.02.52",
                    userAgent = "com.google.android.apps.youtube.music/7.02.52 (Linux; U; Android 14) gzip",
                    osName = "Android",
                    osVersion = "14"
                )
            )

            for (spec in specs) {
                if (verified.size >= 2) break
                val candidates = runCatching {
                    fetchDirectAudioFromPlayer(videoId, spec, visitorData)
                }.getOrElse { emptyList() }
                candidates.forEach { tryAdd(it) }
            }

            // Tier 1B: Invidious audio formats + server-proxied stream (bypasses IP-lock on googlevideo)
            if (verified.size < 2) {
                fetchAudioViaInvidious(videoId).forEach { tryAdd(it) }
            }

            // Tier 1C: Piped audio streams
            if (verified.size < 2) {
                fetchAudioViaPiped(videoId).forEach { tryAdd(it) }
            }

            verified
        }

    private fun fetchDirectAudioFromPlayer(
        videoId: String,
        spec: InnertubeClientSpec,
        visitorData: String?
    ): List<ResolvedAudioStream> {
        val clientObj = JSONObject().apply {
            put("clientName", spec.clientName)
            put("clientVersion", spec.clientVersion)
            put("hl", "tr")
            put("gl", "TR")
            put("osName", spec.osName)
            put("osVersion", spec.osVersion)
            if (spec.deviceMake.isNotEmpty()) put("deviceMake", spec.deviceMake)
            if (spec.deviceModel.isNotEmpty()) put("deviceModel", spec.deviceModel)
            if (!visitorData.isNullOrBlank()) put("visitorData", visitorData)
        }
        val contextObj = JSONObject().put("client", clientObj)
        if (spec.isEmbedded) {
            contextObj.put(
                "thirdParty",
                JSONObject().put("embedUrl", "https://www.youtube.com/")
            )
        }
        val bodyJson = JSONObject().apply {
            put("context", contextObj)
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }

        val reqBuilder = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .header("User-Agent", spec.userAgent)
            .header("X-YouTube-Client-Name", spec.clientIdHeader)
            .header("X-YouTube-Client-Version", spec.clientVersion)
            .header("Cookie", CONSENT_COOKIE)
            .header("Content-Type", "application/json")
        if (!visitorData.isNullOrBlank()) {
            reqBuilder.header("X-Goog-Visitor-Id", visitorData)
        }

        val headers = if (spec.isEmbedded) {
            mapOf(
                "User-Agent" to spec.userAgent,
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/"
            )
        } else {
            mapOf("User-Agent" to spec.userAgent)
        }

        sharedHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val raw = response.body?.string() ?: return emptyList()
            val root = JSONObject(raw)
            val status = root.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
            if (status != "OK" && status.isNotEmpty()) return emptyList()

            val streaming = root.optJSONObject("streamingData") ?: return emptyList()
            val adaptive = streaming.optJSONArray("adaptiveFormats")

            var bestAacLcUrl: String? = null
            var bestMp4Url: String? = null
            var bestWebmUrl: String? = null
            if (adaptive != null) {
                for (i in 0 until adaptive.length()) {
                    val fmt = adaptive.optJSONObject(i) ?: continue
                    val mime = fmt.optString("mimeType")
                    val directUrl = fmt.optString("url").trim()
                    if (directUrl.isEmpty() || !mime.startsWith("audio/", ignoreCase = true)) continue
                    when {
                        mime.contains("audio/mp4", ignoreCase = true) -> {
                            if (mime.contains("mp4a.40.2", ignoreCase = true) && bestAacLcUrl == null) {
                                bestAacLcUrl = directUrl
                            } else if (bestMp4Url == null) {
                                bestMp4Url = directUrl
                            }
                        }

                        mime.contains("audio/webm", ignoreCase = true) && bestWebmUrl == null -> {
                            bestWebmUrl = directUrl
                        }
                    }
                }
            }

            val hlsUrl = streaming.optString("hlsManifestUrl").trim().takeIf { it.isNotEmpty() }
            val out = ArrayList<ResolvedAudioStream>()
            listOfNotNull(bestAacLcUrl, bestMp4Url, bestWebmUrl).distinct().forEach { u ->
                out.add(ResolvedAudioStream(url = u, headers = headers, isHls = false))
            }
            if (hlsUrl != null) {
                out.add(ResolvedAudioStream(url = hlsUrl, headers = headers, isHls = true))
            }
            return out
        }
    }

    private fun fetchAudioViaInvidious(videoId: String): List<ResolvedAudioStream> {
        val out = ArrayList<ResolvedAudioStream>()
        for (base in invidiousInstances) {
            runCatching {
                val req = Request.Builder()
                    .url("$base/api/v1/videos/$videoId")
                    .header("User-Agent", WEB_USER_AGENT)
                    .build()
                sharedHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val raw = resp.body?.string() ?: return@use
                    val root = JSONObject(raw)
                    val adaptive = root.optJSONArray("adaptiveFormats")
                    if (adaptive != null) {
                        var mp4Url: String? = null
                        var webmUrl: String? = null
                        for (i in 0 until adaptive.length()) {
                            val fmt = adaptive.optJSONObject(i) ?: continue
                            val type = fmt.optString("type")
                            val rawUrl = fmt.optString("url").trim()
                            if (rawUrl.isEmpty() || !type.startsWith("audio/", ignoreCase = true)) continue
                            val fullUrl = if (rawUrl.startsWith("/")) "$base$rawUrl" else rawUrl
                            if (type.contains("mp4", ignoreCase = true) && mp4Url == null) {
                                mp4Url = fullUrl
                            } else if (webmUrl == null) {
                                webmUrl = fullUrl
                            }
                        }
                        mp4Url?.let { out.add(ResolvedAudioStream(it, mapOf("User-Agent" to WEB_USER_AGENT))) }
                        webmUrl?.let { out.add(ResolvedAudioStream(it, mapOf("User-Agent" to WEB_USER_AGENT))) }
                    }
                    // Also include Invidious proxied audio URL (local=true) so googlevideo IP blocks are bypassed
                    out.add(
                        ResolvedAudioStream(
                            url = "$base/latest_version?id=$videoId&itag=140&local=true",
                            headers = mapOf("User-Agent" to WEB_USER_AGENT)
                        )
                    )
                }
            }
            if (out.isNotEmpty()) break
        }
        return out
    }

    private fun fetchAudioViaPiped(videoId: String): List<ResolvedAudioStream> {
        val out = ArrayList<ResolvedAudioStream>()
        for (base in pipedInstances) {
            runCatching {
                val req = Request.Builder()
                    .url("$base/streams/$videoId")
                    .header("User-Agent", WEB_USER_AGENT)
                    .build()
                sharedHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val raw = resp.body?.string() ?: return@use
                    val audioStreams = JSONObject(raw).optJSONArray("audioStreams") ?: return@use
                    var mp4Url: String? = null
                    var anyAudioUrl: String? = null
                    for (i in 0 until audioStreams.length()) {
                        val s = audioStreams.optJSONObject(i) ?: continue
                        val url = s.optString("url").trim()
                        val mime = s.optString("mimeType")
                        if (url.isEmpty()) continue
                        if ((mime.contains("mp4", ignoreCase = true) || mime.contains("m4a", ignoreCase = true)) && mp4Url == null) {
                            mp4Url = url
                        } else if (anyAudioUrl == null) {
                            anyAudioUrl = url
                        }
                    }
                    mp4Url?.let { out.add(ResolvedAudioStream(it, mapOf("User-Agent" to WEB_USER_AGENT))) }
                    anyAudioUrl?.let { out.add(ResolvedAudioStream(it, mapOf("User-Agent" to WEB_USER_AGENT))) }
                }
            }
            if (out.isNotEmpty()) break
        }
        return out
    }

    private fun isUrlReachable(stream: ResolvedAudioStream): Boolean {
        return runCatching {
            val reqBuilder = Request.Builder().url(stream.url)
            stream.headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            sharedHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val contentType = resp.header("Content-Type").orEmpty()
                resp.code in 200..299 && !contentType.startsWith("text/html", ignoreCase = true)
            }
        }.getOrDefault(false)
    }

    suspend fun resolveMatchedAudioFallback(
        title: String,
        artist: String
    ): ResolvedAudioStream? = resolveMatchedAudioFallbackCandidates(title, artist).firstOrNull()

    suspend fun resolveMatchedAudioFallbackCandidates(
        title: String,
        artist: String
    ): List<ResolvedAudioStream> = withContext(Dispatchers.IO) {
        val queries = buildCleanFallbackQueries(title, artist)
        val out = ArrayList<ResolvedAudioStream>()
        val seen = HashSet<String>()

        fun addIfValid(url: String) {
            if (url.startsWith("https://") && seen.add(url)) {
                val candidate = ResolvedAudioStream(url = url, headers = mapOf("User-Agent" to WEB_USER_AGENT))
                if (isUrlReachable(candidate)) {
                    out.add(candidate)
                }
            }
        }

        for (query in queries) {
            if (out.size >= 3) break
            // 1. Deezer public preview API (direct MP3, huge Turkish & global catalog, no API key)
            searchDeezerPreviews(query).forEach { addIfValid(it) }
            if (out.isNotEmpty()) break

            // 2. iTunes Search API (TR then Global US, direct M4A)
            searchItunesPreviews(query, country = "TR").forEach { addIfValid(it) }
            if (out.isNotEmpty()) break
            searchItunesPreviews(query, country = "US").forEach { addIfValid(it) }
            if (out.isNotEmpty()) break

            // 3. Audius public discovery API (direct MP3, great for beats, lofi, remixes, indie)
            searchAudiusPreviews(query).forEach { addIfValid(it) }
        }
        out
    }

    private fun buildCleanFallbackQueries(title: String, artist: String): List<String> {
        fun cleanNoise(raw: String): String {
            return raw
                .replace(Regex("\\([^)]*\\)|\\[[^]]*]|【[^】]*】"), " ")
                .replace(
                    Regex("(?i)\\b(official|audio|video|music|lyrics?|şarkı|şarkısı|sözleri|klip|müzik|akustik|acoustic|canlı|live|hd|4k|1080p|remastered|remix|cover|topic|vevo|netd|prod|ft|feat|mix|playlist|ses|2023|2024|2025|2026)\\b"),
                    " "
                )
                .replace(Regex("[|#🎵🎶🔥✨•]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        val rawWithoutBrackets = title.replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
        val dashParts = rawWithoutBrackets.split(Regex("\\s+[-–—|]\\s+"), limit = 2)
        val splitArtist = if (dashParts.size == 2) cleanNoise(dashParts[0]) else ""
        val splitSong = if (dashParts.size == 2) cleanNoise(dashParts[1]) else cleanNoise(title)
        val cleanArtist = cleanNoise(artist.replace(" - Topic", ""))
            .takeIf { !it.equals("YouTube Ses", ignoreCase = true) }
            .orEmpty()

        val candidates = LinkedHashSet<String>()

        // Deduplicate words across artist + song
        fun dedupWords(s: String): String {
            val seen = HashSet<String>()
            return s.split(" ")
                .filter { it.isNotBlank() && seen.add(it.lowercase()) }
                .joinToString(" ")
        }

        if (splitArtist.isNotBlank() && splitSong.isNotBlank()) {
            candidates.add(dedupWords("$splitArtist $splitSong"))
        }
        if (splitSong.isNotBlank() && cleanArtist.isNotBlank()) {
            candidates.add(dedupWords("$cleanArtist $splitSong"))
        }
        if (splitSong.isNotBlank()) {
            candidates.add(dedupWords(splitSong))
        }
        val shortWords = dedupWords(splitSong).split(" ").take(3).joinToString(" ")
        if (shortWords.length >= 3) {
            candidates.add(shortWords)
        }
        if (cleanArtist.isNotBlank() && cleanArtist.length >= 3) {
            candidates.add(cleanArtist)
        }
        if (splitArtist.isNotBlank() && splitArtist.length >= 3) {
            candidates.add(splitArtist)
        }
        return candidates.filter { it.length >= 2 }
    }

    private fun searchDeezerPreviews(query: String): List<String> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return runCatching {
            val req = Request.Builder()
                .url("https://api.deezer.com/search?q=$encoded&limit=5")
                .header("User-Agent", WEB_USER_AGENT)
                .build()
            sharedHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string() ?: return@use emptyList()
                val data = JSONObject(raw).optJSONArray("data") ?: return@use emptyList()
                val out = ArrayList<String>()
                for (i in 0 until data.length()) {
                    val preview = data.optJSONObject(i)?.optString("preview")?.trim().orEmpty()
                    if (preview.startsWith("https://")) out.add(preview)
                }
                out
            }
        }.getOrElse { emptyList() }
    }

    private fun searchItunesPreviews(query: String, country: String): List<String> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return runCatching {
            val req = Request.Builder()
                .url("https://itunes.apple.com/search?term=$encoded&media=music&entity=song&country=$country&limit=5")
                .header("User-Agent", WEB_USER_AGENT)
                .build()
            sharedHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string() ?: return@use emptyList()
                val results = JSONObject(raw).optJSONArray("results") ?: return@use emptyList()
                val out = ArrayList<String>()
                for (i in 0 until results.length()) {
                    val preview = results.optJSONObject(i)?.optString("previewUrl")?.trim().orEmpty()
                    if (preview.startsWith("https://")) out.add(preview)
                }
                out
            }
        }.getOrElse { emptyList() }
    }

    private fun searchAudiusPreviews(query: String): List<String> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return runCatching {
            val req = Request.Builder()
                .url("https://discoveryprovider.audius.co/v1/tracks/search?query=$encoded&app_name=ImaChat&limit=4")
                .header("User-Agent", WEB_USER_AGENT)
                .build()
            sharedHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string() ?: return@use emptyList()
                val data = JSONObject(raw).optJSONArray("data") ?: return@use emptyList()
                val out = ArrayList<String>()
                for (i in 0 until data.length()) {
                    val trackId = data.optJSONObject(i)?.optString("id")?.trim().orEmpty()
                    if (trackId.isNotBlank()) {
                        out.add("https://discoveryprovider.audius.co/v1/tracks/$trackId/stream?app_name=ImaChat")
                    }
                }
                out
            }
        }.getOrElse { emptyList() }
    }
}
