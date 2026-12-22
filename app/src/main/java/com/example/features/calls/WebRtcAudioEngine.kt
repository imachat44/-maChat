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
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import android.view.ViewGroup
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCapturer
import org.webrtc.VideoSink
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.RtpSender
import java.util.Collections
import java.util.WeakHashMap


internal object WebRtcRuntime {
    @Volatile
    private var isFactoryInitialized = false

    @Synchronized
    fun ensureFactoryInitialized(context: Context) {
        if (!isFactoryInitialized) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            isFactoryInitialized = true
        }
    }
}

class WebRtcAudioEngine(
    private val context: Context,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onConnectionStateChanged: (PeerConnection.IceConnectionState) -> Unit,
    private val onAvailableRoutesChanged: (List<AudioRouteOption>, AudioRouteOption) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var savedAudioMode: Int = AudioManager.MODE_NORMAL
    private var savedSpeakerOn: Boolean = false
    private var savedMicMuted: Boolean = false
    private var audioModeActive: Boolean = false

    private var ringtone: Ringtone? = null
    private var ringbackTone: ToneGenerator? = null
    private var currentRoute: AudioRouteOption = AudioRouteOption.EARPIECE
    private var isMuted: Boolean = false
    private var remoteDescriptionSet: Boolean = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()

    private var eglBase: EglBase? = null
    private var videoCapturer: VideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var localVideoSender: RtpSender? = null
    private var isVideoEnabled: Boolean = false
    private var isCameraFront: Boolean = true
    private var isCameraEnabled: Boolean = true
    private val mainHandler = Handler(Looper.getMainLooper())
    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var onRemoteVideoTrack: ((VideoTrack?) -> Unit)? = null
    private var onCameraStartFailed: ((String) -> Unit)? = null
    private val initializedRenderers: MutableSet<SurfaceViewRenderer> =
        Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap()))
    private val eglLock = Any()
    @Volatile
    private var isReleasing: Boolean = false

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer()
    )

    companion object {
        private const val TAG = "WebRtcAudioEngine"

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
            ringbackTone = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 55).apply {
                startTone(ToneGenerator.TONE_SUP_RINGTONE)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Ringback tone unavailable: ${e.message}")
        }
    }

    fun stopRingFeedback() {
        try {
            ringtone?.stop()
        } catch (_: Exception) {
        }
        ringtone = null

        try {
            ringbackTone?.stopTone()
            ringbackTone?.release()
        } catch (_: Exception) {
        }
        ringbackTone = null

        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.cancel()
        } catch (_: Exception) {
        }
    }

    fun prepareAudioSession(defaultSpeaker: Boolean) {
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
    }

    fun queryAvailableAudioRoutes(): List<AudioRouteOption> {
        val routes = mutableListOf<AudioRouteOption>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val devices = try {
                audioManager.availableCommunicationDevices
            } catch (_: Exception) {
                emptyList()
            }
            if (devices.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }) {
                routes.add(AudioRouteOption.EARPIECE)
            }
            if (devices.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }) {
                routes.add(AudioRouteOption.SPEAKER)
            }
            if (devices.any {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
            ) {
                routes.add(AudioRouteOption.WIRED_HEADSET)
            }
            if (devices.any {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
            ) {
                routes.add(AudioRouteOption.BLUETOOTH)
            }
        } else {
            routes.add(AudioRouteOption.EARPIECE)
            routes.add(AudioRouteOption.SPEAKER)
            @Suppress("DEPRECATION")
            if (audioManager.isWiredHeadsetOn) {
                routes.add(AudioRouteOption.WIRED_HEADSET)
            }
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
        try {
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
                if (targetDevice != null) {
                    audioManager.setCommunicationDevice(targetDevice)
                }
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
        } catch (e: Exception) {
            Log.w(TAG, "Audio route switch failed ($route): ${e.message}")
        }
        onAvailableRoutesChanged(queryAvailableAudioRoutes(), currentRoute)
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        try {
            localAudioTrack?.setEnabled(!muted)
            audioManager.isMicrophoneMute = muted
        } catch (e: Exception) {
            Log.w(TAG, "Mute toggle failed: ${e.message}")
        }
    }

    fun setRemoteVideoTrackListener(listener: ((VideoTrack?) -> Unit)?) {
        onRemoteVideoTrack = listener
    }

    fun setCameraStartFailedListener(listener: ((String) -> Unit)?) {
        onCameraStartFailed = listener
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
                Log.w(TAG, "EglBase.create attempt failed: ${e.message}")
            }
        }
        return null
    }

    private fun createCameraEventsHandler(): CameraVideoCapturer.CameraEventsHandler =
        object : CameraVideoCapturer.CameraEventsHandler {
            override fun onCameraError(errorDescription: String?) {
                Log.e(TAG, "Camera error: $errorDescription")
                isCameraEnabled = false
                mainHandler.post {
                    onCameraStartFailed?.invoke("Kamera hatası oluştu; sesli görüşme devam ediyor.")
                }
            }

            override fun onCameraDisconnected() {
                Log.w(TAG, "Camera disconnected")
            }

            override fun onCameraFreezed(errorDescription: String?) {
                Log.w(TAG, "Camera frozen: $errorDescription")
            }

            override fun onCameraOpening(cameraName: String?) {
                Log.d(TAG, "Camera opening: $cameraName")
            }

            override fun onFirstFrameAvailable() {}

            override fun onCameraClosed() {}
        }

    fun initializePeerConnection(
        enableNoiseSuppression: Boolean,
        enableVideo: Boolean = false
    ) {
        isReleasing = false
        closePeerConnectionOnly()
        ensureFactoryInitialized(appContext)
        remoteDescriptionSet = false
        pendingRemoteCandidates.clear()

        val activeEgl = if (enableVideo) getOrCreateEglBase() else eglBase
        val effectiveVideo = enableVideo && activeEgl != null
        isVideoEnabled = effectiveVideo
        isCameraEnabled = effectiveVideo && hasCameraPermission()
        isCameraFront = true

        val hwAecAvailable = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)
        val hwNsAvailable = runCatching { NoiseSuppressor.isAvailable() }.getOrDefault(false)
        val adm = JavaAudioDeviceModule.builder(appContext)
            .setUseHardwareAcousticEchoCanceler(hwAecAvailable)
            .setUseHardwareNoiseSuppressor(enableNoiseSuppression && hwNsAvailable)
            .createAudioDeviceModule()

        val encoderFactory = if (effectiveVideo) {
            runCatching {
                DefaultVideoEncoderFactory(activeEgl.eglBaseContext, true, false)
            }.onFailure {
                Log.w(TAG, "DefaultVideoEncoderFactory failed: ${it.message}")
            }.getOrNull()
        } else null
        val decoderFactory = if (effectiveVideo) {
            runCatching {
                DefaultVideoDecoderFactory(activeEgl.eglBaseContext)
            }.onFailure {
                Log.w(TAG, "DefaultVideoDecoderFactory failed: ${it.message}")
            }.getOrNull()
        } else null

        val builder = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
        if (encoderFactory != null && decoderFactory != null) {
            builder.setVideoEncoderFactory(encoderFactory)
            builder.setVideoDecoderFactory(decoderFactory)
        }
        val createdFactory = builder.createPeerConnectionFactory()
        runCatching { adm.release() }
        factory = createdFactory

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = createdFactory.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onSignalingChange(state: PeerConnection.SignalingState?) {}

                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    if (state != null) onConnectionStateChanged(state)
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}

                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null) onLocalIceCandidate(candidate)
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
                        bindRemoteVideoTrack(videoTrack)
                    }
                }
            }
        ) ?: throw IllegalStateException("WebRTC bağlantısı başlatılamadı.")

        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", enableNoiseSuppression.toString()))
        }

        val source = createdFactory.createAudioSource(audioConstraints)
        val track = createdFactory.createAudioTrack("IMACHAT_AUDIO_0", source).apply {
            setEnabled(!isMuted)
        }
        pc.addTrack(track, listOf("IMACHAT_STREAM_0"))

        audioSource = source
        localAudioTrack = track
        peerConnection = pc

        if (effectiveVideo) {
            if (!hasCameraPermission()) {
                isCameraEnabled = false
                mainHandler.post {
                    onCameraStartFailed?.invoke("Kamera izni verilmedi; sesli görüşme devam ediyor.")
                }
            } else {
                try {
                    startLocalVideoCapture(createdFactory, pc)
                } catch (e: Throwable) {
                    Log.e(TAG, "Local video start failed: ${e.message}", e)
                    isCameraEnabled = false
                    mainHandler.post {
                        onCameraStartFailed?.invoke("Kamera başlatılamadı; sesli görüşme devam ediyor.")
                    }
                }
            }
        }
    }

    private fun bindRemoteVideoTrack(videoTrack: VideoTrack) {
        if (isReleasing) return
        runCatching { videoTrack.setEnabled(true) }
        remoteVideoTrack = videoTrack
        mainHandler.post {
            if (isReleasing || remoteVideoTrack !== videoTrack) return@post
            val renderer = remoteRenderer
            if (renderer != null && renderer in initializedRenderers) {
                runCatching { videoTrack.removeSink(renderer) }
                runCatching { videoTrack.addSink(renderer) }
            }
        }
        onRemoteVideoTrack?.invoke(videoTrack)
    }

    private fun attachRemoteTrackIfPresent(pc: PeerConnection) {
        runCatching {
            pc.receivers.forEach { receiver ->
                val track = receiver.track()
                if (track != null && track.kind() == "video") {
                    val videoTrack = track as? VideoTrack ?: return@forEach
                    if (remoteVideoTrack !== videoTrack) {
                        bindRemoteVideoTrack(videoTrack)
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
        val enumerator: CameraEnumerator = if (useCamera2 && Camera2Enumerator.isSupported(appContext)) {
            Camera2Enumerator(appContext)
        } else {
            Camera1Enumerator(false)
        }
        val preferred = pickPreferredCameraName(enumerator) ?: return null
        val capturer = enumerator.createCapturer(preferred, createCameraEventsHandler()) ?: return null
        val size = pickCaptureSize(enumerator, preferred, targetW, targetH)
        return capturer to size
    }

    private fun startLocalVideoCapture(createdFactory: PeerConnectionFactory, pc: PeerConnection) {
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
                candidateHelper = SurfaceTextureHelper.create("ImaChatCapture", egl.eglBaseContext)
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
                Log.w(TAG, "Camera attempt (cam2=$useCam2 ${reqW}x$reqH) failed: ${e.message}")
                runCatching { candidateCapturer?.stopCapture() }
                runCatching { candidateCapturer?.dispose() }
                runCatching { candidateSource?.dispose() }
                runCatching { candidateHelper?.dispose() }
            }
        }

        val capturer = startedCapturer ?: throw (lastError ?: IllegalStateException("Kamera bulunamadı."))
        val helper = startedHelper!!
        val source = startedSource!!

        val vTrack = createdFactory.createVideoTrack("IMACHAT_VIDEO_0", source).apply {
            setEnabled(true)
        }
        localVideoSender = pc.addTrack(vTrack, listOf("IMACHAT_STREAM_0"))
        videoCapturer = capturer
        surfaceTextureHelper = helper
        videoSource = source
        localVideoTrack = vTrack
        isCameraEnabled = true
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

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        if (localRenderer === renderer && renderer in initializedRenderers) {
            localVideoTrack?.let { track ->
                if (!isReleasing) {
                    runCatching { track.removeSink(renderer) }
                    runCatching { track.addSink(renderer) }
                }
            }
            return
        }
        localRenderer?.let { old ->
            if (!isReleasing) {
                runCatching { localVideoTrack?.removeSink(old) }
            }
        }
        localRenderer = renderer
        try {
            val egl = getOrCreateEglBase() ?: return
            if (renderer !in initializedRenderers) {
                runCatching { renderer.setZOrderMediaOverlay(true) }
                renderer.init(egl.eglBaseContext, null)
                initializedRenderers.add(renderer)
            }
            runCatching { renderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL) }
            runCatching { renderer.setMirror(isCameraFront) }
            runCatching { renderer.setEnableHardwareScaler(true) }
            applyRoundedCorners(renderer, 16f)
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

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        if (remoteRenderer === renderer && renderer in initializedRenderers) {
            remoteVideoTrack?.let { track ->
                if (!isReleasing) {
                    runCatching { track.removeSink(renderer) }
                    runCatching { track.addSink(renderer) }
                }
            }
            return
        }
        remoteRenderer?.let { old ->
            if (!isReleasing) {
                runCatching { remoteVideoTrack?.removeSink(old) }
            }
        }
        remoteRenderer = renderer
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
                remoteVideoTrack?.let { track ->
                    runCatching { track.removeSink(renderer) }
                    runCatching { track.addSink(renderer) }
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "attachRemoteRenderer failed: ${e.message}")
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

    fun detachLocalRenderer(renderer: SurfaceViewRenderer) {
        if (!isReleasing) {
            runCatching { localVideoTrack?.removeSink(renderer) }
        }
        safeReleaseRenderer(renderer)
        if (localRenderer === renderer) {
            localRenderer = null
        }
    }

    fun detachRemoteRenderer(renderer: SurfaceViewRenderer) {
        if (!isReleasing) {
            runCatching { remoteVideoTrack?.removeSink(renderer) }
        }
        safeReleaseRenderer(renderer)
        if (remoteRenderer === renderer) {
            remoteRenderer = null
        }
    }

    fun detachRenderers() {
        localRenderer?.let { detachLocalRenderer(it) }
        remoteRenderer?.let { detachRemoteRenderer(it) }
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
                    Log.w(TAG, "Camera switch error: $error")
                }
            })
        } catch (e: Throwable) {
            Log.w(TAG, "switchCamera failed: ${e.message}")
        }
    }

    fun setCameraEnabled(enabled: Boolean) {
        isCameraEnabled = enabled
        try {
            localVideoTrack?.setEnabled(enabled)
        } catch (e: Exception) {
            Log.w(TAG, "setCameraEnabled failed: ${e.message}")
        }
    }

    fun isVideoCall(): Boolean = isVideoEnabled


    fun createOffer(onOfferCreated: (String) -> Unit, onError: (String) -> Unit) {
        val pc = peerConnection ?: return onError("Arama motoru hazır değil.")
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoEnabled) "true" else "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null) {
                    onError("Arama daveti oluşturulamadı.")
                    return
                }
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        onOfferCreated(desc.description)
                    }

                    override fun onSetFailure(error: String?) {
                        onError(error ?: "Yerel oturum ayarlanamadı.")
                    }
                }, desc)
            }

            override fun onCreateFailure(error: String?) {
                onError(error ?: "Arama daveti oluşturulamadı.")
            }
        }, constraints)
    }

    fun handleOfferAndCreateAnswer(
        offerSdp: String,
        onAnswerCreated: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val pc = peerConnection ?: return onError("Arama motoru hazır değil.")
        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingRemoteCandidates()
                attachRemoteTrackIfPresent(pc)
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoEnabled) "true" else "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null) {
                            onError("Arama yanıtı oluşturulamadı.")
                            return
                        }
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                onAnswerCreated(desc.description)
                            }

                            override fun onSetFailure(error: String?) {
                                onError(error ?: "Yanıt oturumu ayarlanamadı.")
                            }
                        }, desc)
                    }

                    override fun onCreateFailure(error: String?) {
                        onError(error ?: "Arama yanıtı oluşturulamadı.")
                    }
                }, constraints)
            }

            override fun onSetFailure(error: String?) {
                onError(error ?: "Gelen arama oturumu okunamadı.")
            }
        }, remoteDesc)
    }

    fun setRemoteAnswer(answerSdp: String, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) {
        val pc = peerConnection ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingRemoteCandidates()
                attachRemoteTrackIfPresent(pc)
                onDone()
            }

            override fun onSetFailure(error: String?) {
                onError(error ?: "Uzak oturum yanıtı uygulanamadı.")
            }
        }, remoteDesc)
    }

    fun addRemoteIceCandidate(candidate: IceCandidate) {
        if (!remoteDescriptionSet || peerConnection == null) {
            pendingRemoteCandidates.add(candidate)
            return
        }
        try {
            peerConnection?.addIceCandidate(candidate)
        } catch (e: Exception) {
            Log.w(TAG, "addIceCandidate failed: ${e.message}")
        }
    }

    private fun flushPendingRemoteCandidates() {
        val pc = peerConnection ?: return
        val copy = pendingRemoteCandidates.toList()
        pendingRemoteCandidates.clear()
        copy.forEach { cand ->
            try {
                pc.addIceCandidate(cand)
            } catch (e: Exception) {
                Log.w(TAG, "flush candidate failed: ${e.message}")
            }
        }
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
            try {
                audioManager.requestAudioFocus(req)
            } catch (_: Exception) {
            }
        } else {
            @Suppress("DEPRECATION")
            try {
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            } catch (_: Exception) {
            }
        }
    }

    private fun restoreAudioSession() {
        if (!audioModeActive) return
        audioModeActive = false
        try {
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
        } catch (e: Exception) {
            Log.w(TAG, "Failed to restore audio mode: ${e.message}")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let {
                try {
                    audioManager.abandonAudioFocusRequest(it)
                } catch (_: Exception) {
                }
            }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            try {
                audioManager.abandonAudioFocus(null)
            } catch (_: Exception) {
            }
        }
    }

    private fun closePeerConnectionOnly() {
        isReleasing = true
        remoteDescriptionSet = false
        pendingRemoteCandidates.clear()

        // 1. Detach sinks from tracks WITHOUT releasing SurfaceViewRenderers while Compose still holds them
        localRenderer?.let { r -> runCatching { localVideoTrack?.removeSink(r) } }
        remoteRenderer?.let { r -> runCatching { remoteVideoTrack?.removeSink(r) } }

        // 2. Stop and dispose camera capturer first
        val capturerToClose = videoCapturer
        videoCapturer = null
        if (capturerToClose != null) {
            runCatching { capturerToClose.stopCapture() }
            runCatching { capturerToClose.dispose() }
        }

        // 3. Close and dispose PeerConnection BEFORE disposing local tracks/sources
        val pcToClose = peerConnection
        peerConnection = null
        localVideoSender = null
        remoteVideoTrack = null
        if (pcToClose != null) {
            runCatching { pcToClose.close() }
            runCatching { pcToClose.dispose() }
        }

        // 4. Now safely dispose local tracks and sources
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

        // 5. Dispose factory last
        val factoryToClose = factory
        factory = null
        if (factoryToClose != null) {
            runCatching { factoryToClose.dispose() }
        }

        isVideoEnabled = false
        isCameraEnabled = true
    }

    fun release() {
        stopRingFeedback()
        closePeerConnectionOnly()
        restoreAudioSession()
        isMuted = false
        // Keep eglBase & ViewModel listeners alive so active renderers finish releasing cleanly
        // and subsequent calls work without losing callbacks.
    }

    fun destroy() {
        release()
        detachRenderers()
        val egl = synchronized(eglLock) {
            val current = eglBase
            eglBase = null
            current
        }
        if (egl != null) {
            runCatching { egl.release() }
        }
        onRemoteVideoTrack = null
        onCameraStartFailed = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
