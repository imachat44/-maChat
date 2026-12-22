package com.example.features.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import androidx.core.content.ContextCompat
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.graphics.Outline
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.View
import android.view.ViewOutlineProvider
import com.example.core.model.AudioRouteOption
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RendererCommon
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap

class GroupWebRtcAudioEngine(
    context: Context,
    private val onLocalIceCandidate: (remoteUid: String, candidate: IceCandidate) -> Unit,
    private val onPeerConnectionStateChanged: (remoteUid: String, state: PeerConnection.IceConnectionState) -> Unit,
    private val onAvailableRoutesChanged: (List<AudioRouteOption>, AudioRouteOption) -> Unit,
    private val onRemoteVideoTrackChanged: (remoteUid: String, hasTrack: Boolean) -> Unit = { _, _ -> },
    private val onCameraStartFailed: (String) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var factory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var eglBase: EglBase? = null
    private var videoCapturer: VideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null

    private var isVideoEnabled: Boolean = false
    private var isCameraFront: Boolean = true
    private var isCameraEnabled: Boolean = true
    private var localRenderer: SurfaceViewRenderer? = null

    private val peerConnections = ConcurrentHashMap<String, PeerConnection>()
    private val remoteDescSet = ConcurrentHashMap<String, Boolean>()
    private val pendingCandidates = ConcurrentHashMap<String, MutableList<IceCandidate>>()
    private val remoteVideoTracks = ConcurrentHashMap<String, VideoTrack>()
    private val remoteRenderers = ConcurrentHashMap<String, SurfaceViewRenderer>()
    private val initializedRenderers: MutableSet<SurfaceViewRenderer> =
        Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap()))
    private val eglLock = Any()
    @Volatile
    private var isReleasing: Boolean = false

    private var audioFocusRequest: AudioFocusRequest? = null
    private var savedAudioMode: Int = AudioManager.MODE_NORMAL
    private var savedSpeakerOn: Boolean = false
    private var savedMicMuted: Boolean = false
    private var audioModeActive: Boolean = false

    private var ringtone: Ringtone? = null
    private var ringbackTone: ToneGenerator? = null
    private var currentRoute: AudioRouteOption = AudioRouteOption.SPEAKER
    private var isMuted: Boolean = false
    private var noiseSuppressionEnabled: Boolean = true

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer()
    )

    companion object {
        private const val TAG = "GroupWebRtcEngine"

        private fun ensureFactoryInitialized(context: Context) {
            WebRtcRuntime.ensureFactoryInitialized(context)
        }
    }

    fun startIncomingRingFeedback(playSound: Boolean, vibrate: Boolean) {
        stopRingFeedback()
        if (playSound) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ringtone = RingtoneManager.getRingtone(appContext, uri)?.apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        isLooping = true
                    }
                    play()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Ringtone unavailable: ${e.message}")
            }
        }
        if (vibrate) {
            try {
                val pattern = longArrayOf(0L, 600L, 900L, 600L, 900L)
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(pattern, 0)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Vibrator unavailable: ${e.message}")
            }
        }
    }

    fun startOutgoingRingbackTone(playSound: Boolean) {
        stopRingFeedback()
        if (!playSound) return
        try {
            ringbackTone = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 50).apply {
                startTone(ToneGenerator.TONE_SUP_RINGTONE)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Ringback unavailable: ${e.message}")
        }
    }

    fun stopRingFeedback() {
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching {
            ringbackTone?.stopTone()
            ringbackTone?.release()
        }
        ringbackTone = null
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.cancel()
        }
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun getOrCreateEglBase(): EglBase? = synchronized(eglLock) {
        eglBase?.let { return it }
        val candidates = listOf(
            { EglBase.create() },
            { EglBase.create(null, EglBase.CONFIG_PIXEL_BUFFER) },
            { EglBase.create(null, EglBase.CONFIG_PLAIN) }
        )
        for (factoryFn in candidates) {
            try {
                val created = factoryFn()
                eglBase = created
                return created
            } catch (e: Throwable) {
                Log.w(TAG, "Group EglBase.create attempt failed: ${e.message}")
            }
        }
        return null
    }

    private fun createCameraEventsHandler(): CameraVideoCapturer.CameraEventsHandler =
        object : CameraVideoCapturer.CameraEventsHandler {
            override fun onCameraError(errorDescription: String?) {
                Log.e(TAG, "Group camera error: $errorDescription")
                isCameraEnabled = false
                mainHandler.post {
                    onCameraStartFailed("Kamera hatası oluştu; sesli görüşme devam ediyor.")
                }
            }

            override fun onCameraDisconnected() {
                Log.w(TAG, "Group camera disconnected")
            }

            override fun onCameraFreezed(errorDescription: String?) {
                Log.w(TAG, "Group camera frozen: $errorDescription")
            }

            override fun onCameraOpening(cameraName: String?) {}
            override fun onFirstFrameAvailable() {}
            override fun onCameraClosed() {}
        }

    fun prepareSession(
        defaultSpeaker: Boolean,
        enableNoiseSuppression: Boolean,
        enableVideo: Boolean = false
    ) {
        isReleasing = false
        noiseSuppressionEnabled = enableNoiseSuppression
        val activeEgl = if (enableVideo) getOrCreateEglBase() else eglBase
        val effectiveVideo = enableVideo && activeEgl != null
        isVideoEnabled = effectiveVideo
        isCameraEnabled = effectiveVideo && hasCameraPermission()
        isCameraFront = true

        if (!audioModeActive) {
            savedAudioMode = audioManager.mode
            @Suppress("DEPRECATION")
            savedSpeakerOn = audioManager.isSpeakerphoneOn
            savedMicMuted = audioManager.isMicrophoneMute
            audioModeActive = true
        }
        requestCallAudioFocus()
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isMicrophoneMute = false

        val routes = queryAvailableAudioRoutes()
        val initialRoute = when {
            AudioRouteOption.BLUETOOTH in routes -> AudioRouteOption.BLUETOOTH
            AudioRouteOption.WIRED_HEADSET in routes -> AudioRouteOption.WIRED_HEADSET
            defaultSpeaker && AudioRouteOption.SPEAKER in routes -> AudioRouteOption.SPEAKER
            else -> routes.firstOrNull() ?: AudioRouteOption.SPEAKER
        }
        selectAudioRoute(initialRoute)

        ensureFactoryInitialized(appContext)

        if (factory == null) {
            val hwAecAvailable = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)
            val hwNsAvailable = runCatching { NoiseSuppressor.isAvailable() }.getOrDefault(false)
            val adm = JavaAudioDeviceModule.builder(appContext)
                .setUseHardwareAcousticEchoCanceler(hwAecAvailable)
                .setUseHardwareNoiseSuppressor(enableNoiseSuppression && hwNsAvailable)
                .createAudioDeviceModule()

            val builder = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
            if (effectiveVideo) {
                val enc = runCatching { DefaultVideoEncoderFactory(activeEgl.eglBaseContext, true, false) }.getOrNull()
                val dec = runCatching { DefaultVideoDecoderFactory(activeEgl.eglBaseContext) }.getOrNull()
                if (enc != null && dec != null) {
                    builder.setVideoEncoderFactory(enc)
                    builder.setVideoDecoderFactory(dec)
                }
            }
            factory = builder.createPeerConnectionFactory()
            runCatching { adm.release() }
        }

        if (localAudioTrack == null && factory != null) {
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", noiseSuppressionEnabled.toString()))
            }
            audioSource = factory!!.createAudioSource(constraints)
            localAudioTrack = factory!!.createAudioTrack("IMACHAT_GRP_AUDIO_0", audioSource).apply {
                setEnabled(!isMuted)
            }
        }

        if (effectiveVideo && localVideoTrack == null && factory != null) {
            if (!hasCameraPermission()) {
                isCameraEnabled = false
                mainHandler.post {
                    onCameraStartFailed("Kamera izni verilmedi; sesli görüşme devam ediyor.")
                }
            } else {
                try {
                    startLocalVideoCapture(factory!!)
                } catch (e: Throwable) {
                    Log.e(TAG, "Group video start failed: ${e.message}", e)
                    isCameraEnabled = false
                    mainHandler.post {
                        onCameraStartFailed("Kamera başlatılamadı. Kamera iznini kontrol edip tekrar deneyin.")
                    }
                }
            }
        }
    }

    private fun pickPreferredCameraName(enumerator: CameraEnumerator): String? {
        val names = enumerator.deviceNames ?: return null
        return if (isCameraFront) {
            names.firstOrNull { enumerator.isFrontFacing(it) }
                ?: names.firstOrNull { enumerator.isBackFacing(it) }
        } else {
            names.firstOrNull { enumerator.isBackFacing(it) }
                ?: names.firstOrNull { enumerator.isFrontFacing(it) }
        }
    }

    private fun pickCaptureSize(enumerator: CameraEnumerator, deviceName: String, targetW: Int, targetH: Int): Triple<Int, Int, Int> {
        val formats = runCatching { enumerator.getSupportedFormats(deviceName) }.getOrNull()
        if (formats.isNullOrEmpty()) {
            return Triple(targetW, targetH, if (targetH >= 720) 30 else 24)
        }
        val best = formats.minByOrNull { fmt ->
            kotlin.math.abs(fmt.width - targetW) + kotlin.math.abs(fmt.height - targetH)
        } ?: return Triple(targetW, targetH, 24)
        val maxFps = (best.framerate.max / 1000).coerceIn(15, 30)
        return Triple(best.width, best.height, maxFps)
    }

    private fun createCameraCapturerAndFormat(useCamera2: Boolean, targetW: Int, targetH: Int): Pair<VideoCapturer, Triple<Int, Int, Int>>? {
        val enumerator: CameraEnumerator = if (useCamera2 && runCatching { Camera2Enumerator.isSupported(appContext) }.getOrDefault(false)) {
            Camera2Enumerator(appContext)
        } else {
            Camera1Enumerator(false)
        }
        val preferred = pickPreferredCameraName(enumerator) ?: return null
        val capturer = enumerator.createCapturer(preferred, createCameraEventsHandler()) ?: return null
        val size = pickCaptureSize(enumerator, preferred, targetW, targetH)
        return capturer to size
    }

    private fun startLocalVideoCapture(createdFactory: PeerConnectionFactory) {
        val egl = getOrCreateEglBase() ?: throw IllegalStateException("EGL context oluşturulamadı.")
        val attempts = listOf(
            Triple(true, 640, 480),
            Triple(true, 480, 360),
            Triple(false, 640, 480),
            Triple(false, 320, 240)
        )
        var lastError: Throwable? = null
        var startedCapturer: VideoCapturer? = null
        var startedHelper: SurfaceTextureHelper? = null
        var startedSource: VideoSource? = null

        for ((useCam2, reqW, reqH) in attempts) {
            if (useCam2 && !runCatching { Camera2Enumerator.isSupported(appContext) }.getOrDefault(false)) continue
            var candidateCapturer: VideoCapturer? = null
            var candidateHelper: SurfaceTextureHelper? = null
            var candidateSource: VideoSource? = null
            try {
                val (capturer, fmt) = createCameraCapturerAndFormat(useCam2, reqW, reqH) ?: continue
                candidateCapturer = capturer
                candidateHelper = SurfaceTextureHelper.create("ImaChatGroupCapture", egl.eglBaseContext)
                    ?: throw IllegalStateException("SurfaceTextureHelper oluşturulamadı.")
                candidateSource = createdFactory.createVideoSource(candidateCapturer.isScreencast)
                candidateCapturer.initialize(candidateHelper, appContext, candidateSource.capturerObserver)
                candidateCapturer.startCapture(fmt.first, fmt.second, fmt.third)
                startedCapturer = candidateCapturer
                startedHelper = candidateHelper
                startedSource = candidateSource
                break
            } catch (e: Throwable) {
                lastError = e
                Log.w(TAG, "Group camera attempt (cam2=$useCam2 ${reqW}x$reqH) failed: ${e.message}")
                runCatching { candidateCapturer?.stopCapture() }
                runCatching { candidateCapturer?.dispose() }
                runCatching { candidateSource?.dispose() }
                runCatching { candidateHelper?.dispose() }
            }
        }

        val capturer = startedCapturer ?: throw (lastError ?: IllegalStateException("Kamera bulunamadı."))
        val helper = startedHelper!!
        val source = startedSource!!
        val vTrack = createdFactory.createVideoTrack("IMACHAT_GRP_VIDEO_0", source).apply {
            setEnabled(isCameraEnabled)
        }
        videoCapturer = capturer
        surfaceTextureHelper = helper
        videoSource = source
        localVideoTrack = vTrack
        mainHandler.post {
            if (isReleasing || localVideoTrack !== vTrack) return@post
            val renderer = localRenderer
            if (renderer != null && renderer in initializedRenderers) {
                runCatching { vTrack.removeSink(renderer) }
                runCatching { vTrack.addSink(renderer) }
            }
        }
    }

    private fun applyRoundedCorners(view: View, cornerRadiusDp: Float) {
        runCatching {
            val radiusPx = cornerRadiusDp * view.resources.displayMetrics.density
            view.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(target: View, outline: Outline) {
                    if (target.width > 0 && target.height > 0) {
                        outline.setRoundRect(0, 0, target.width, target.height, radiusPx)
                    }
                }
            }
            view.clipToOutline = true
        }
    }

    private fun bindRemoteVideoTrack(remoteUid: String, videoTrack: VideoTrack) {
        if (isReleasing) return
        runCatching { videoTrack.setEnabled(true) }
        remoteVideoTracks[remoteUid] = videoTrack
        mainHandler.post {
            if (isReleasing || remoteVideoTracks[remoteUid] !== videoTrack) return@post
            val renderer = remoteRenderers[remoteUid]
            if (renderer != null && renderer in initializedRenderers) {
                runCatching { videoTrack.removeSink(renderer) }
                runCatching { videoTrack.addSink(renderer) }
            }
        }
        onRemoteVideoTrackChanged(remoteUid, true)
    }

    private fun attachRemoteTrackIfPresent(remoteUid: String, pc: PeerConnection) {
        runCatching {
            pc.receivers?.forEach { receiver ->
                val track = receiver?.track()
                if (track != null && track.kind() == "video" && track is VideoTrack) {
                    if (remoteVideoTracks[remoteUid] !== track) {
                        bindRemoteVideoTrack(remoteUid, track)
                    }
                }
            }
        }
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer, isPip: Boolean = false) {
        if (localRenderer === renderer && renderer in initializedRenderers) {
            if (!isReleasing) {
                localVideoTrack?.let { track ->
                    runCatching { track.removeSink(renderer) }
                    runCatching { track.addSink(renderer) }
                }
            }
            return
        }
        if (!isReleasing) {
            localRenderer?.let { runCatching { localVideoTrack?.removeSink(it) } }
        }
        localRenderer = renderer
        try {
            val egl = getOrCreateEglBase() ?: return
            if (renderer !in initializedRenderers) {
                runCatching { renderer.setZOrderMediaOverlay(isPip) }
                renderer.init(egl.eglBaseContext, null)
                initializedRenderers.add(renderer)
            }
            runCatching { renderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL) }
            runCatching { renderer.setMirror(isCameraFront) }
            runCatching { renderer.setEnableHardwareScaler(true) }
            if (isPip) {
                applyRoundedCorners(renderer, 16f)
            }
            if (!isReleasing) {
                localVideoTrack?.let { track ->
                    runCatching { track.removeSink(renderer) }
                    runCatching { track.addSink(renderer) }
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "attachLocalRenderer failed: ${e.message}")
        }
    }

    private fun safeReleaseRenderer(renderer: SurfaceViewRenderer) {
        if (initializedRenderers.remove(renderer)) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                runCatching { renderer.release() }
            } else {
                mainHandler.post { runCatching { renderer.release() } }
            }
        }
    }

    fun detachLocalRenderer(renderer: SurfaceViewRenderer? = null) {
        val target = renderer ?: localRenderer ?: return
        if (!isReleasing) {
            runCatching { localVideoTrack?.removeSink(target) }
        }
        safeReleaseRenderer(target)
        if (localRenderer === target) localRenderer = null
    }

    fun attachRemoteRenderer(remoteUid: String, renderer: SurfaceViewRenderer) {
        val existing = remoteRenderers[remoteUid]
        if (existing === renderer && renderer in initializedRenderers) {
            if (!isReleasing) {
                remoteVideoTracks[remoteUid]?.let { track ->
                    runCatching { track.removeSink(renderer) }
                    runCatching { track.addSink(renderer) }
                }
            }
            return
        }
        if (existing != null && !isReleasing) {
            runCatching { remoteVideoTracks[remoteUid]?.removeSink(existing) }
        }
        remoteRenderers[remoteUid] = renderer
        try {
            val egl = getOrCreateEglBase() ?: return
            if (renderer !in initializedRenderers) {
                runCatching { renderer.setZOrderMediaOverlay(false) }
                renderer.init(egl.eglBaseContext, null)
                initializedRenderers.add(renderer)
            }
            runCatching { renderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL) }
            runCatching { renderer.setMirror(false) }
            runCatching { renderer.setEnableHardwareScaler(true) }
            if (!isReleasing) {
                remoteVideoTracks[remoteUid]?.let { track ->
                    runCatching { track.removeSink(renderer) }
                    runCatching { track.addSink(renderer) }
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "attachRemoteRenderer($remoteUid) failed: ${e.message}")
        }
    }

    fun detachRemoteRenderer(remoteUid: String, renderer: SurfaceViewRenderer? = null) {
        val target = renderer ?: remoteRenderers[remoteUid] ?: return
        if (!isReleasing) {
            runCatching { remoteVideoTracks[remoteUid]?.removeSink(target) }
        }
        safeReleaseRenderer(target)
        if (remoteRenderers[remoteUid] === target) {
            remoteRenderers.remove(remoteUid)
        }
    }

    fun switchCamera() {
        val capturer = videoCapturer as? CameraVideoCapturer ?: return
        try {
            capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFront: Boolean) {
                    isCameraFront = isFront
                    mainHandler.post {
                        val r = localRenderer
                        if (r != null && r in initializedRenderers) {
                            runCatching { r.setMirror(isFront) }
                        }
                    }
                }

                override fun onCameraSwitchError(error: String?) {
                    Log.w(TAG, "Group camera switch error: $error")
                }
            })
        } catch (e: Throwable) {
            Log.w(TAG, "switchCamera failed: ${e.message}")
        }
    }

    fun setCameraEnabled(enabled: Boolean) {
        isCameraEnabled = enabled
        runCatching { localVideoTrack?.setEnabled(enabled) }
    }

    fun getOrCreatePeerConnection(remoteUid: String): PeerConnection? {
        peerConnections[remoteUid]?.let { return it }
        val f = factory ?: return null
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        val pc = f.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    if (state != null) onPeerConnectionStateChanged(remoteUid, state)
                }
                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null) onLocalIceCandidate(remoteUid, candidate)
                }
                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
                override fun onAddStream(stream: MediaStream?) {}
                override fun onRemoveStream(stream: MediaStream?) {}
                override fun onDataChannel(channel: DataChannel?) {}
                override fun onRenegotiationNeeded() {}
                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                    val track = receiver?.track() ?: return
                    track.setEnabled(true)
                    if (track.kind() == "video") {
                        val videoTrack = track as? VideoTrack ?: return
                        bindRemoteVideoTrack(remoteUid, videoTrack)
                    }
                }
            }
        ) ?: return null

        localAudioTrack?.let { pc.addTrack(it, listOf("IMACHAT_GRP_STREAM_0")) }
        if (isVideoEnabled) {
            localVideoTrack?.let { pc.addTrack(it, listOf("IMACHAT_GRP_STREAM_0")) }
        }
        peerConnections[remoteUid] = pc
        return pc
    }

    fun hasPeerConnection(remoteUid: String): Boolean = peerConnections.containsKey(remoteUid)

    fun createOfferForPeer(
        remoteUid: String,
        onOfferCreated: (String) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val pc = getOrCreatePeerConnection(remoteUid) ?: return onError("Peer bağlantısı oluşturulamadı.")
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoEnabled) "true" else "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null) return onError("Offer oluşturulamadı.")
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() = onOfferCreated(desc.description)
                    override fun onSetFailure(error: String?) = onError(error ?: "Yerel SDP hatası.")
                }, desc)
            }

            override fun onCreateFailure(error: String?) = onError(error ?: "Offer hatası.")
        }, constraints)
    }

    fun handleOfferAndCreateAnswer(
        remoteUid: String,
        offerSdp: String,
        onAnswerCreated: (String) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val pc = getOrCreatePeerConnection(remoteUid) ?: return onError("Peer bağlantısı oluşturulamadı.")
        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescSet[remoteUid] = true
                flushCandidates(remoteUid)
                attachRemoteTrackIfPresent(remoteUid, pc)
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoEnabled) "true" else "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null) return onError("Answer oluşturulamadı.")
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() = onAnswerCreated(desc.description)
                            override fun onSetFailure(error: String?) = onError(error ?: "Yerel SDP hatası.")
                        }, desc)
                    }

                    override fun onCreateFailure(error: String?) = onError(error ?: "Answer hatası.")
                }, constraints)
            }

            override fun onSetFailure(error: String?) = onError(error ?: "Offer okunamadı.")
        }, remoteDesc)
    }

    fun applyRemoteAnswer(
        remoteUid: String,
        answerSdp: String,
        onError: (String) -> Unit = {}
    ) {
        val pc = peerConnections[remoteUid] ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescSet[remoteUid] = true
                flushCandidates(remoteUid)
                attachRemoteTrackIfPresent(remoteUid, pc)
            }

            override fun onSetFailure(error: String?) = onError(error ?: "Answer uygulanamadı.")
        }, remoteDesc)
    }

    fun addRemoteIceCandidate(remoteUid: String, candidate: IceCandidate) {
        val pc = peerConnections[remoteUid]
        if (pc == null || remoteDescSet[remoteUid] != true) {
            pendingCandidates.getOrPut(remoteUid) { mutableListOf() }.add(candidate)
            return
        }
        runCatching { pc.addIceCandidate(candidate) }
    }

    private fun flushCandidates(remoteUid: String) {
        val pc = peerConnections[remoteUid] ?: return
        val queued = pendingCandidates.remove(remoteUid)?.toList() ?: return
        queued.forEach { runCatching { pc.addIceCandidate(it) } }
    }

    fun removePeer(remoteUid: String) {
        remoteDescSet.remove(remoteUid)
        pendingCandidates.remove(remoteUid)
        val renderer = remoteRenderers[remoteUid]
        val track = remoteVideoTracks.remove(remoteUid)
        if (renderer != null && track != null) {
            runCatching { track.removeSink(renderer) }
        }
        onRemoteVideoTrackChanged(remoteUid, false)
        peerConnections.remove(remoteUid)?.let { pc ->
            runCatching { pc.close() }
            runCatching { pc.dispose() }
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        runCatching { localAudioTrack?.setEnabled(!muted) }
        runCatching { audioManager.isMicrophoneMute = muted }
    }

    fun queryAvailableAudioRoutes(): List<AudioRouteOption> {
        val routes = mutableListOf<AudioRouteOption>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val devices = runCatching { audioManager.availableCommunicationDevices }.getOrDefault(emptyList())
            if (devices.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }) routes.add(AudioRouteOption.EARPIECE)
            if (devices.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }) routes.add(AudioRouteOption.SPEAKER)
            if (devices.any {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
            ) routes.add(AudioRouteOption.WIRED_HEADSET)
            if (devices.any {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
            ) routes.add(AudioRouteOption.BLUETOOTH)
        } else {
            routes.add(AudioRouteOption.EARPIECE)
            routes.add(AudioRouteOption.SPEAKER)
            @Suppress("DEPRECATION")
            if (audioManager.isWiredHeadsetOn) routes.add(AudioRouteOption.WIRED_HEADSET)
            @Suppress("DEPRECATION")
            if (audioManager.isBluetoothScoAvailableOffCall || audioManager.isBluetoothA2dpOn) {
                routes.add(AudioRouteOption.BLUETOOTH)
            }
        }
        if (routes.isEmpty()) {
            routes.add(AudioRouteOption.EARPIECE)
            routes.add(AudioRouteOption.SPEAKER)
        }
        return routes.distinct()
    }

    fun selectAudioRoute(route: AudioRouteOption) {
        currentRoute = route
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = audioManager.availableCommunicationDevices
                val targetDevice = when (route) {
                    AudioRouteOption.EARPIECE -> devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                    AudioRouteOption.SPEAKER -> devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    AudioRouteOption.WIRED_HEADSET -> devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                    }
                    AudioRouteOption.BLUETOOTH -> devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                }
                if (targetDevice != null) audioManager.setCommunicationDevice(targetDevice)
            } else {
                @Suppress("DEPRECATION")
                when (route) {
                    AudioRouteOption.SPEAKER -> {
                        if (audioManager.isBluetoothScoOn) audioManager.stopBluetoothSco()
                        audioManager.isBluetoothScoOn = false
                        audioManager.isSpeakerphoneOn = true
                    }
                    AudioRouteOption.EARPIECE, AudioRouteOption.WIRED_HEADSET -> {
                        if (audioManager.isBluetoothScoOn) audioManager.stopBluetoothSco()
                        audioManager.isBluetoothScoOn = false
                        audioManager.isSpeakerphoneOn = false
                    }
                    AudioRouteOption.BLUETOOTH -> {
                        audioManager.isSpeakerphoneOn = false
                        audioManager.startBluetoothSco()
                        audioManager.isBluetoothScoOn = true
                    }
                }
            }
        }
        onAvailableRoutesChanged(queryAvailableAudioRoutes(), currentRoute)
    }

    private fun requestCallAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setWillPauseWhenDucked(false)
                .build()
            audioFocusRequest = req
            runCatching { audioManager.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        }
    }

    private fun restoreAudioSession() {
        if (!audioModeActive) return
        audioModeActive = false
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                if (audioManager.isBluetoothScoOn) audioManager.stopBluetoothSco()
                @Suppress("DEPRECATION")
                audioManager.isBluetoothScoOn = false
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = savedSpeakerOn
            }
            audioManager.isMicrophoneMute = savedMicMuted
            audioManager.mode = savedAudioMode
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { req -> runCatching { audioManager.abandonAudioFocusRequest(req) } }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { audioManager.abandonAudioFocus(null) }
        }
    }

    fun release() {
        isReleasing = true
        stopRingFeedback()

        // 1. Detach sinks from tracks WITHOUT releasing views that Compose still holds
        localRenderer?.let { r -> runCatching { localVideoTrack?.removeSink(r) } }
        remoteRenderers.forEach { (uid, r) ->
            remoteVideoTracks[uid]?.let { t -> runCatching { t.removeSink(r) } }
        }
        remoteVideoTracks.clear()
        remoteDescSet.clear()
        pendingCandidates.clear()

        // 2. Stop & dispose camera capturer
        val capturerToClose = videoCapturer
        videoCapturer = null
        if (capturerToClose != null) {
            runCatching { capturerToClose.stopCapture() }
            runCatching { capturerToClose.dispose() }
        }

        // 3. Close & dispose all PeerConnections BEFORE disposing local tracks/sources
        val pcs = peerConnections.values.toList()
        peerConnections.clear()
        pcs.forEach { pc ->
            runCatching { pc.close() }
            runCatching { pc.dispose() }
        }

        // 4. Dispose local tracks, sources, helper
        val vTrackToClose = localVideoTrack
        localVideoTrack = null
        if (vTrackToClose != null) {
            runCatching { vTrackToClose.setEnabled(false) }
            runCatching { vTrackToClose.dispose() }
        }
        val vSourceToClose = videoSource
        videoSource = null
        if (vSourceToClose != null) {
            runCatching { vSourceToClose.dispose() }
        }
        val helperToClose = surfaceTextureHelper
        surfaceTextureHelper = null
        if (helperToClose != null) {
            runCatching { helperToClose.dispose() }
        }

        val aTrackToClose = localAudioTrack
        localAudioTrack = null
        if (aTrackToClose != null) {
            runCatching { aTrackToClose.setEnabled(false) }
            runCatching { aTrackToClose.dispose() }
        }
        val aSourceToClose = audioSource
        audioSource = null
        if (aSourceToClose != null) {
            runCatching { aSourceToClose.dispose() }
        }

        // 5. Dispose factory (keep eglBase alive until destroy())
        val factoryToClose = factory
        factory = null
        if (factoryToClose != null) {
            runCatching { factoryToClose.dispose() }
        }

        restoreAudioSession()
        isMuted = false
        isVideoEnabled = false
        isCameraEnabled = true
    }

    fun destroy() {
        release()
        detachLocalRenderer()
        remoteRenderers.toMap().forEach { (uid, renderer) ->
            detachRemoteRenderer(uid, renderer)
        }
        remoteRenderers.clear()
        val egl = synchronized(eglLock) {
            val current = eglBase
            eglBase = null
            current
        }
        if (egl != null) {
            runCatching { egl.release() }
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
