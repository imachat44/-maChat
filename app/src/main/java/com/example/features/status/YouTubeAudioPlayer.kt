package com.example.features.status

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.delay

/**
 * Audio-only playback engine for YouTube tracks used in Status composer & viewer.
 * Never renders a visible video player:
 * 1) Plays verified direct audio stream candidates (Innertube / Invidious / Piped) in Jetpack Media3 ExoPlayer
 * 2) Falls back to a touch-transparent 220dp hidden WebView (with third-party cookies & referrer)
 * 3) Falls back to matched Deezer/iTunes/Audius direct audio streams played via Media3 ExoPlayer
 */
@OptIn(UnstableApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HiddenYouTubeAudioEngine(
    videoId: String?,
    directAudioUrl: String = "",
    trackTitle: String = "",
    trackArtist: String = "",
    startSec: Int,
    isPlaying: Boolean,
    isMuted: Boolean,
    modifier: Modifier = Modifier,
    onBufferingChange: (Boolean) -> Unit = {},
    onPlaybackError: (String?) -> Unit = {}
) {
    val cleanId = videoId?.trim().orEmpty()
    val cleanDirectUrl = directAudioUrl.trim()
    if (cleanId.isEmpty() && cleanDirectUrl.isEmpty()) return

    val trackKey = "$cleanId|$cleanDirectUrl"
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext ?: context }
    val lifecycleOwner = LocalLifecycleOwner.current
    var lifecycleActive by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> lifecycleActive = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> lifecycleActive = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val effectivePlaying = isPlaying && lifecycleActive

    var candidateStreams by remember(trackKey) { mutableStateOf<List<ResolvedAudioStream>>(emptyList()) }
    var candidateIndex by remember(trackKey) { mutableIntStateOf(0) }
    var useWebFallback by remember(trackKey) { mutableStateOf(false) }
    var streamLookupDone by remember(trackKey) { mutableStateOf(false) }
    var fallbackSearchTriggered by remember(trackKey) { mutableStateOf(false) }
    var inMatchedFallbackMode by remember(trackKey) { mutableStateOf(false) }

    val latestStartSec by rememberUpdatedState(startSec.coerceAtLeast(0))
    val latestIsPlaying by rememberUpdatedState(effectivePlaying)
    val latestIsMuted by rememberUpdatedState(isMuted)
    val latestOnBufferingChange by rememberUpdatedState(onBufferingChange)
    val latestOnPlaybackError by rememberUpdatedState(onPlaybackError)

    LaunchedEffect(trackKey, trackTitle, trackArtist) {
        candidateStreams = emptyList()
        candidateIndex = 0
        useWebFallback = false
        streamLookupDone = false
        fallbackSearchTriggered = false
        inMatchedFallbackMode = false
        latestOnBufferingChange(true)
        latestOnPlaybackError(null)

        if (cleanDirectUrl.startsWith("https://") || cleanDirectUrl.startsWith("http://")) {
            candidateStreams = listOf(ResolvedAudioStream(url = cleanDirectUrl))
            candidateIndex = 0
            streamLookupDone = true
            return@LaunchedEffect
        }

        val isSyntheticId = cleanId.startsWith("it_") || cleanId.startsWith("dz_") || cleanId.startsWith("au_")
        val direct = if (isSyntheticId || cleanId.isBlank()) {
            emptyList()
        } else {
            YouTubeMusicSearchRepository.resolveDirectAudioCandidates(cleanId)
        }
        if (direct.isNotEmpty()) {
            candidateStreams = direct
            candidateIndex = 0
            streamLookupDone = true
        } else {
            // Try matched iTunes/Deezer/Audius stream before spinning up WebView
            val matched = if (trackTitle.isNotBlank() || trackArtist.isNotBlank()) {
                YouTubeMusicSearchRepository.resolveMatchedAudioFallbackCandidates(
                    title = trackTitle,
                    artist = trackArtist
                )
            } else {
                emptyList()
            }
            if (matched.isNotEmpty()) {
                inMatchedFallbackMode = true
                candidateStreams = matched
                candidateIndex = 0
                streamLookupDone = true
            } else if (!isSyntheticId && cleanId.isNotBlank()) {
                streamLookupDone = true
                useWebFallback = true
            } else {
                streamLookupDone = true
                latestOnBufferingChange(false)
                latestOnPlaybackError("Bu ses şu anda oynatılamıyor. Farklı bir ses seçebilirsiniz.")
            }
        }
    }

    // Trigger matched audio fallback if direct stream expired or WebView embed fails/times out
    LaunchedEffect(trackKey, fallbackSearchTriggered) {
        if (!fallbackSearchTriggered) return@LaunchedEffect
        val matched = YouTubeMusicSearchRepository.resolveMatchedAudioFallbackCandidates(
            title = trackTitle,
            artist = trackArtist
        )
        if (matched.isNotEmpty()) {
            inMatchedFallbackMode = true
            useWebFallback = false
            candidateStreams = matched
            candidateIndex = 0
            latestOnPlaybackError(null)
        } else {
            latestOnBufferingChange(false)
            latestOnPlaybackError("Bu ses şu anda oynatılamıyor. Farklı bir ses seçebilirsiniz.")
        }
    }

    val activeStream = candidateStreams.getOrNull(candidateIndex)
    var exoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var exoReady by remember(trackKey, activeStream) { mutableStateOf(false) }

    // 1. Jetpack Media3 ExoPlayer with OkHttp DataSource (supports M4A/AAC, MP3, WebM/Opus, HLS)
    DisposableEffect(trackKey, activeStream, useWebFallback) {
        val stream = activeStream
        if (stream != null && !useWebFallback) {
            var isDisposed = false
            val playerResult = runCatching {
                val httpFactory = OkHttpDataSource.Factory(YouTubeMusicSearchRepository.sharedHttpClient)
                    .setDefaultRequestProperties(stream.headers)

                val mediaSourceFactory = DefaultMediaSourceFactory(appContext)
                    .setDataSourceFactory(httpFactory)

                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build()

                ExoPlayer.Builder(appContext)
                    .setMediaSourceFactory(mediaSourceFactory)
                    .setAudioAttributes(audioAttributes, true)
                    .build().apply {
                        repeatMode = Player.REPEAT_MODE_ONE
                        volume = if (latestIsMuted) 0f else 1f
                        playWhenReady = latestIsPlaying
                    }
            }
            val player = playerResult.getOrNull()
            if (player == null) {
                latestOnBufferingChange(false)
                latestOnPlaybackError("Ses oynatıcı başlatılamadı.")
                return@DisposableEffect onDispose { isDisposed = true }
            }

            fun resolveSafeSeekMs(dur: Long, sec: Int): Long {
                val rawMs = sec.coerceAtLeast(0) * 1000L
                return if (dur != C.TIME_UNSET && dur > 0L) {
                    if (rawMs >= dur) rawMs % dur else rawMs
                } else {
                    rawMs
                }
            }

            var initialSeekApplied = false
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (isDisposed) return
                    when (playbackState) {
                        Player.STATE_BUFFERING -> latestOnBufferingChange(true)
                        Player.STATE_READY -> {
                            exoReady = true
                            latestOnBufferingChange(false)
                            latestOnPlaybackError(null)
                            if (!initialSeekApplied) {
                                initialSeekApplied = true
                                val safeSeek = resolveSafeSeekMs(player.duration, latestStartSec)
                                if (safeSeek > 0L) {
                                    runCatching { player.seekTo(safeSeek) }
                                }
                            }
                        }

                        Player.STATE_ENDED -> {
                            val safeSeek = resolveSafeSeekMs(player.duration, latestStartSec)
                            runCatching {
                                player.seekTo(safeSeek)
                                if (latestIsPlaying) player.play()
                            }
                        }

                        else -> Unit
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (isDisposed) return
                    exoReady = false
                    val nextIdx = candidateIndex + 1
                    if (nextIdx < candidateStreams.size) {
                        candidateIndex = nextIdx
                    } else if (!inMatchedFallbackMode && !fallbackSearchTriggered && (trackTitle.isNotBlank() || trackArtist.isNotBlank())) {
                        fallbackSearchTriggered = true
                    } else if (!cleanId.startsWith("it_") && !cleanId.startsWith("dz_") && !cleanId.startsWith("au_") && cleanId.isNotBlank() && !useWebFallback) {
                        useWebFallback = true
                    } else {
                        latestOnBufferingChange(false)
                        latestOnPlaybackError("Bu ses şu anda oynatılamıyor. Farklı bir ses seçebilirsiniz.")
                    }
                }
            }

            runCatching {
                player.addListener(listener)
                val mediaItemBuilder = MediaItem.Builder().setUri(stream.url)
                if (stream.isHls || stream.url.contains(".m3u8", ignoreCase = true)) {
                    mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                }
                player.setMediaItem(mediaItemBuilder.build())
                player.prepare()
                exoPlayer = player
                exoReady = false
            }.onFailure {
                runCatching { player.release() }
                latestOnBufferingChange(false)
                latestOnPlaybackError("Bu ses yüklenemedi.")
            }

            onDispose {
                isDisposed = true
                runCatching {
                    player.removeListener(listener)
                    player.stop()
                    player.release()
                }
                if (exoPlayer === player) exoPlayer = null
                exoReady = false
            }
        } else {
            onDispose { }
        }
    }

    LaunchedEffect(exoPlayer, effectivePlaying) {
        val player = exoPlayer ?: return@LaunchedEffect
        runCatching {
            player.playWhenReady = effectivePlaying
            if (effectivePlaying) {
                player.play()
            } else {
                player.pause()
            }
        }
    }

    LaunchedEffect(exoPlayer, isMuted) {
        val player = exoPlayer ?: return@LaunchedEffect
        runCatching {
            player.volume = if (isMuted) 0f else 1f
        }
    }

    LaunchedEffect(exoPlayer, exoReady, startSec) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (!exoReady) return@LaunchedEffect
        runCatching {
            val targetMs = startSec.coerceAtLeast(0) * 1000L
            val dur = player.duration
            val safeSeek = if (dur != C.TIME_UNSET && dur > 0L && targetMs >= dur) {
                targetMs % dur
            } else {
                targetMs
            }
            player.seekTo(safeSeek)
            if (latestIsPlaying) {
                player.play()
            }
        }
    }

    // 2. Hidden Touch-Transparent 220dp Audio-Only YouTube IFrame WebView (last-resort fallback only)
    if (streamLookupDone && useWebFallback && cleanId.isNotBlank() &&
        !cleanId.startsWith("it_") && !cleanId.startsWith("dz_") && !cleanId.startsWith("au_")
    ) {
        key(cleanId) {
            var webViewRef by remember { mutableStateOf<WebView?>(null) }
            var playerReady by remember { mutableStateOf(false) }
            var webDisposed by remember { mutableStateOf(false) }

            LaunchedEffect(cleanId, playerReady) {
                if (!playerReady) {
                    delay(3500L)
                    if (!playerReady && !fallbackSearchTriggered) {
                        fallbackSearchTriggered = true
                    }
                }
            }

            val mainHandler = remember { Handler(Looper.getMainLooper()) }
            val bridge: ImaAudioJsBridge = remember(cleanId) {
                ImaAudioJsBridge(
                    mainHandler = mainHandler,
                    isDisposed = { webDisposed },
                    onReadyCallback = {
                        playerReady = true
                        latestOnBufferingChange(false)
                        latestOnPlaybackError(null)
                    },
                    onErrorCallback = {
                        if (!fallbackSearchTriggered) {
                            fallbackSearchTriggered = true
                        } else {
                            latestOnBufferingChange(false)
                            latestOnPlaybackError("Bu ses şu anda oynatılamıyor. Farklı bir ses seçebilirsiniz.")
                        }
                    }
                )
            }

            Box(modifier = modifier.size(220.dp).alpha(0.01f)) {
                AndroidView<View>(
                    modifier = Modifier.size(220.dp),
                    factory = { viewContext ->
                        runCatching {
                            PassThroughAudioWebView(viewContext).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                isClickable = false
                                isFocusable = false
                                isFocusableInTouchMode = false
                                runCatching {
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                }
                                runCatching {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    settings.userAgentString = settings.userAgentString
                                        .replace("; wv)", ")")
                                        .replace("Version/4.0 ", "")
                                }
                                webChromeClient = WebChromeClient()
                                webViewClient = WebViewClient()
                                attachImaAudioBridge(this, bridge)
                                val html = buildYouTubeAudioIFrameHtml(
                                    videoId = cleanId,
                                    startSec = startSec.coerceAtLeast(0),
                                    autoplay = effectivePlaying,
                                    muted = isMuted
                                )
                                loadDataWithBaseURL(
                                    "https://www.youtube-nocookie.com",
                                    html,
                                    "text/html",
                                    "utf-8",
                                    null
                                )
                                webViewRef = this
                            }
                        }.getOrElse {
                            mainHandler.post {
                                if (!webDisposed) {
                                    if (!fallbackSearchTriggered) {
                                        fallbackSearchTriggered = true
                                    } else {
                                        latestOnBufferingChange(false)
                                        latestOnPlaybackError("Bu ses şu anda oynatılamıyor.")
                                    }
                                }
                            }
                            View(viewContext)
                        }
                    },
                    update = { view ->
                        if (view is WebView) {
                            webViewRef = view
                        }
                    },
                    onRelease = { view ->
                        webDisposed = true
                        webViewRef = null
                        playerReady = false
                        if (view is WebView) {
                            runCatching {
                                view.stopLoading()
                                view.loadUrl("about:blank")
                                view.removeJavascriptInterface("ImaAudioBridge")
                                (view.parent as? ViewGroup)?.removeView(view)
                            }
                            mainHandler.post {
                                runCatching { view.destroy() }
                            }
                        }
                    }
                )
            }

            LaunchedEffect(webViewRef, playerReady, cleanId, startSec) {
                val wv = webViewRef ?: return@LaunchedEffect
                if (!playerReady) return@LaunchedEffect
                val safeId = cleanId.replace("'", "")
                runCatching {
                    wv.evaluateJavascript(
                        "window.imaLoadOrSeek && window.imaLoadOrSeek('$safeId', ${startSec.coerceAtLeast(0)});",
                        null
                    )
                }
            }

            LaunchedEffect(webViewRef, playerReady, effectivePlaying) {
                val wv = webViewRef ?: return@LaunchedEffect
                if (!playerReady) return@LaunchedEffect
                runCatching {
                    wv.evaluateJavascript(
                        if (effectivePlaying) "window.imaPlay && window.imaPlay();"
                        else "window.imaPause && window.imaPause();",
                        null
                    )
                }
            }

            LaunchedEffect(webViewRef, playerReady, isMuted) {
                val wv = webViewRef ?: return@LaunchedEffect
                if (!playerReady) return@LaunchedEffect
                runCatching {
                    wv.evaluateJavascript(
                        "window.imaSetMuted && window.imaSetMuted(${if (isMuted) "true" else "false"});",
                        null
                    )
                }
            }
        }
    }
}

private class PassThroughAudioWebView(context: Context) : WebView(context) {
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean = false
    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?): Boolean = false
}

private fun buildYouTubeAudioIFrameHtml(
    videoId: String,
    startSec: Int,
    autoplay: Boolean,
    muted: Boolean
): String {
    val safeId = videoId.replace("'", "")
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width,initial-scale=1">
          <meta name="referrer" content="no-referrer-when-downgrade">
        </head>
        <body style="margin:0;padding:0;background:transparent;overflow:hidden;">
          <div id="player" style="width:220px;height:220px;"></div>
          <script>
            var tag = document.createElement('script');
            tag.src = "https://www.youtube.com/iframe_api";
            document.head.appendChild(tag);

            var player = null;
            var currentId = '$safeId';
            var desiredPlaying = ${if (autoplay) "true" else "false"};
            var desiredMuted = ${if (muted) "true" else "false"};
            var desiredStart = $startSec;

            function onYouTubeIframeAPIReady() {
              player = new YT.Player('player', {
                height: '220',
                width: '220',
                host: 'https://www.youtube-nocookie.com',
                videoId: currentId,
                playerVars: {
                  'autoplay': desiredPlaying ? 1 : 0,
                  'controls': 0,
                  'playsinline': 1,
                  'start': desiredStart,
                  'enablejsapi': 1,
                  'rel': 0,
                  'origin': 'https://www.youtube-nocookie.com'
                },
                events: {
                  'onReady': function(event) {
                    if (desiredMuted) { event.target.mute(); } else { event.target.unMute(); }
                    if (desiredStart > 0) { event.target.seekTo(desiredStart, true); }
                    if (desiredPlaying) { event.target.playVideo(); }
                    if (window.ImaAudioBridge) { window.ImaAudioBridge.onReady(); }
                  },
                  'onStateChange': function(event) {
                    if (event.data === YT.PlayerState.ENDED && desiredPlaying) {
                      player.seekTo(desiredStart, true);
                      player.playVideo();
                    }
                  },
                  'onError': function(event) {
                    if (window.ImaAudioBridge) { window.ImaAudioBridge.onError(event.data || -1); }
                  }
                }
              });
            }

            window.imaLoadOrSeek = function(vid, sec) {
              desiredStart = sec || 0;
              if (!player || !player.loadVideoById) return;
              if (vid !== currentId) {
                currentId = vid;
                player.loadVideoById({ videoId: vid, startSeconds: desiredStart });
                if (!desiredPlaying && player.pauseVideo) { player.pauseVideo(); }
              } else if (player.seekTo) {
                player.seekTo(desiredStart, true);
                if (desiredPlaying && player.playVideo) { player.playVideo(); }
              }
            };

            window.imaPlay = function() {
              desiredPlaying = true;
              if (player && player.playVideo) { player.playVideo(); }
            };

            window.imaPause = function() {
              desiredPlaying = false;
              if (player && player.pauseVideo) { player.pauseVideo(); }
            };

            window.imaSetMuted = function(muted) {
              desiredMuted = !!muted;
              if (!player) return;
              if (desiredMuted && player.mute) player.mute();
              else if (!desiredMuted && player.unMute) player.unMute();
            };
          </script>
        </body>
        </html>
    """.trimIndent()
}

@Suppress("UNUSED_PARAMETER")
private class ImaAudioJsBridge(
    private val mainHandler: Handler,
    private val isDisposed: () -> Boolean,
    private val onReadyCallback: () -> Unit,
    private val onErrorCallback: () -> Unit
) {
    @JavascriptInterface
    fun onReady() {
        mainHandler.post {
            if (!isDisposed()) {
                onReadyCallback()
            }
        }
    }

    @JavascriptInterface
    fun onError(code: Int) {
        mainHandler.post {
            if (!isDisposed()) {
                onErrorCallback()
            }
        }
    }
}

private fun attachImaAudioBridge(webView: WebView, bridge: ImaAudioJsBridge) {
    webView.addJavascriptInterface(bridge, "ImaAudioBridge")
}

