package com.example.features.calls

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.unwrapFirestoreMessage
import com.example.core.model.AudioRouteOption
import com.example.core.model.CallMediaType
import com.example.core.model.CallStatus
import com.example.core.model.PublicProfile
import com.example.core.model.UserSettings
import com.example.core.model.VoiceCall
import com.example.core.model.WhoCanCall
import com.example.core.model.safeEnum
import com.example.core.util.ImaChatNotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection

enum class CallPhase {
    IDLE,
    OUTGOING_RINGING,
    INCOMING_RINGING,
    CONNECTING,
    CONNECTED,
    ENDED
}

data class ActiveCallState(
    val call: VoiceCall? = null,
    val phase: CallPhase = CallPhase.IDLE,
    val isOutgoing: Boolean = false,
    val statusText: String = "",
    val peerUid: String = "",
    val peerUsername: String = "",
    val peerDisplayName: String = "",
    val peerPhotoUrl: String = "",
    val durationSec: Long = 0L,
    val isMuted: Boolean = false,
    val isVideo: Boolean = false,
    val isCameraOn: Boolean = true,
    val hasRemoteVideo: Boolean = false,
    val currentRoute: AudioRouteOption = AudioRouteOption.EARPIECE,
    val availableRoutes: List<AudioRouteOption> = listOf(AudioRouteOption.EARPIECE, AudioRouteOption.SPEAKER),
    val isMinimized: Boolean = false,
    val endReason: String? = null
)

class CallsViewModel(
    appContext: Context,
    private val repository: CallsRepository,
    val currentUserId: String
) : ViewModel() {

    @SuppressLint("StaticFieldLeak")
    private val context = appContext.applicationContext

    val callHistory: StateFlow<List<VoiceCall>> = repository.observeCallHistory(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeCall = MutableStateFlow(ActiveCallState())
    val activeCall: StateFlow<ActiveCallState> = _activeCall.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private var currentSettings: UserSettings = UserSettings(uid = currentUserId)
    private var blockedUids: Set<String> = emptySet()
    private var myFollowingUids: Set<String> = emptySet()
    private var myFollowerUids: Set<String> = emptySet()

    private var callDocJob: Job? = null
    private var candidatesJob: Job? = null
    private var timerJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private var autoCloseJob: Job? = null

    private var remoteAnswerApplied = false
    private var offerHandledForCallId: String? = null
    private val processedCandidateIds = mutableSetOf<String>()
    private val ignoredIncomingCallIds = mutableSetOf<String>()

    private val webRtcEngine = WebRtcAudioEngine(
        context = context,
        onLocalIceCandidate = { candidate ->
            val callId = _activeCall.value.call?.id ?: return@WebRtcAudioEngine
            viewModelScope.launch {
                repository.addIceCandidate(
                    callId = callId,
                    sdpMid = candidate.sdpMid,
                    sdpMLineIndex = candidate.sdpMLineIndex,
                    candidate = candidate.sdp
                )
            }
        },
        onConnectionStateChanged = { iceState ->
            handleIceConnectionState(iceState)
        },
        onAvailableRoutesChanged = { routes, selected ->
            _activeCall.update {
                it.copy(
                    availableRoutes = routes,
                    currentRoute = selected
                )
            }
        }
    )

    init {
        webRtcEngine.setRemoteVideoTrackListener { track ->
            _activeCall.update { it.copy(hasRemoteVideo = track != null) }
        }
        webRtcEngine.setCameraStartFailedListener { msg ->
            _activeCall.update { it.copy(isCameraOn = false) }
            _feedback.value = msg
        }
        viewModelScope.launch {
            callHistory.collect { history ->
                inspectIncomingCalls(history)
            }
        }
    }

    fun syncUserContext(
        settings: UserSettings,
        blocked: Set<String>,
        following: Set<String>,
        followers: Set<String>
    ) {
        currentSettings = settings
        blockedUids = blocked
        myFollowingUids = following
        myFollowerUids = followers
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun canCallUser(target: PublicProfile): Boolean {
        if (target.uid == currentUserId || target.uid in blockedUids) return false
        return repository.canCallUser(
            target = target,
            isFollowingTarget = target.uid in myFollowingUids,
            isTargetFollowingMe = target.uid in myFollowerUids
        )
    }

    fun callBlockedReason(target: PublicProfile): String? {
        if (target.uid == currentUserId) return "Kendinizi arayamazsınız."
        if (target.uid in blockedUids) return "Engellenen kullanıcılar aranamaz."
        if (target.accountFrozen) return "Bu hesap şu anda kullanılamıyor."
        return when (safeEnum(target.whoCanCall, WhoCanCall.EVERYONE)) {
            WhoCanCall.EVERYONE -> null
            WhoCanCall.FOLLOWERS -> if (target.uid in myFollowingUids || target.uid in myFollowerUids) {
                null
            } else {
                "@${target.username} yalnızca takipçilerinden gelen aramaları kabul ediyor."
            }
            WhoCanCall.NOBODY -> "@${target.username} sesli aramaları kapattı."
        }
    }

    private fun inspectIncomingCalls(history: List<VoiceCall>) {
        val nowMs = System.currentTimeMillis()
        val incoming = history.firstOrNull { call ->
            if (call.id.isBlank() || call.id in ignoredIncomingCallIds) return@firstOrNull false
            if (call.calleeUid != currentUserId || call.status != CallStatus.RINGING.name) return@firstOrNull false
            val createdMs = call.createdAt?.toDate()?.time ?: nowMs
            (nowMs - createdMs) in -10_000L..65_000L
        } ?: return

        val cur = _activeCall.value
        if (cur.phase != CallPhase.IDLE && cur.phase != CallPhase.ENDED) {
            if (cur.call?.id != incoming.id) {
                ignoredIncomingCallIds.add(incoming.id)
                viewModelScope.launch {
                    repository.updateCallStatus(
                        callId = incoming.id,
                        status = CallStatus.BUSY,
                        callerUid = incoming.callerUid,
                        calleeUid = incoming.calleeUid
                    )
                }
            }
            return
        }

        // Enforce callee's own call privacy rules
        val blocked = incoming.callerUid in blockedUids
        val allowedByPrivacy = when (safeEnum(currentSettings.whoCanCall, WhoCanCall.EVERYONE)) {
            WhoCanCall.EVERYONE -> true
            WhoCanCall.FOLLOWERS -> incoming.callerUid in myFollowerUids || incoming.callerUid in myFollowingUids
            WhoCanCall.NOBODY -> false
        }
        if (blocked || !allowedByPrivacy || !currentSettings.callNotifications) {
            ignoredIncomingCallIds.add(incoming.id)
            viewModelScope.launch {
                repository.updateCallStatus(
                    callId = incoming.id,
                    status = CallStatus.REJECTED,
                    callerUid = incoming.callerUid,
                    calleeUid = incoming.calleeUid
                )
            }
            return
        }

        autoCloseJob?.cancel()
        ignoredIncomingCallIds.add(incoming.id)
        remoteAnswerApplied = false
        offerHandledForCallId = null
        processedCandidateIds.clear()

        val isVideo = incoming.mediaType.equals(CallMediaType.VIDEO.name, ignoreCase = true)
        _activeCall.value = ActiveCallState(
            call = incoming,
            phase = CallPhase.INCOMING_RINGING,
            isOutgoing = false,
            statusText = if (isVideo) "Gelen görüntülü arama..." else "Gelen sesli arama...",
            peerUid = incoming.callerUid,
            peerUsername = incoming.callerUsername,
            peerDisplayName = incoming.callerDisplayName.ifBlank { incoming.callerUsername },
            peerPhotoUrl = incoming.callerPhotoUrl,
            isVideo = isVideo,
            isCameraOn = isVideo,
            availableRoutes = webRtcEngine.queryAvailableAudioRoutes(),
            currentRoute = if (isVideo || currentSettings.callSpeakerDefault) AudioRouteOption.SPEAKER else AudioRouteOption.EARPIECE,
            isMinimized = false
        )

        webRtcEngine.startIncomingRingFeedback(
            playSound = currentSettings.soundEnabled,
            vibrate = currentSettings.callVibrate && currentSettings.vibrateEnabled
        )
        val sortedPair = listOf(incoming.callerUid, incoming.calleeUid).sorted()
        ImaChatNotificationHelper.showIncomingCallNotification(
            context = context,
            callId = incoming.id,
            callerName = incoming.callerDisplayName,
            callerUsername = incoming.callerUsername,
            soundEnabled = currentSettings.soundEnabled,
            vibrateEnabled = currentSettings.callVibrate && currentSettings.vibrateEnabled,
            chatId = "dm_${sortedPair[0]}_${sortedPair[1]}",
            deduplicate = true,
            isVideo = isVideo
        )
        observeActiveCall(incoming.id)
        startRingTimeout(incoming.id, isCaller = false)
    }

    fun startVoiceCall(me: PublicProfile, target: PublicProfile) {
        startCall(me, target, CallMediaType.AUDIO)
    }

    fun startVideoCall(me: PublicProfile, target: PublicProfile) {
        startCall(me, target, CallMediaType.VIDEO)
    }

    private fun startCall(me: PublicProfile, target: PublicProfile, mediaType: CallMediaType) {
        val reason = callBlockedReason(target)
        if (reason != null) {
            _feedback.value = reason
            return
        }
        if (_activeCall.value.phase != CallPhase.IDLE && _activeCall.value.phase != CallPhase.ENDED) {
            _feedback.value = "Zaten devam eden bir aramanız var."
            return
        }

        autoCloseJob?.cancel()
        remoteAnswerApplied = false
        offerHandledForCallId = null
        processedCandidateIds.clear()

        val isVideo = mediaType == CallMediaType.VIDEO
        // Video calls default to speaker so the user can hear while looking at the screen
        val defaultSpeaker = isVideo || currentSettings.callSpeakerDefault

        _activeCall.value = ActiveCallState(
            call = null,
            phase = CallPhase.OUTGOING_RINGING,
            isOutgoing = true,
            statusText = if (isVideo) "Görüntülü arama..." else "Aranıyor...",
            peerUid = target.uid,
            peerUsername = target.username,
            peerDisplayName = target.displayName.ifBlank { target.username },
            peerPhotoUrl = target.photoUrl,
            isMuted = false,
            isVideo = isVideo,
            isCameraOn = isVideo,
            availableRoutes = webRtcEngine.queryAvailableAudioRoutes(),
            currentRoute = if (defaultSpeaker) AudioRouteOption.SPEAKER else AudioRouteOption.EARPIECE,
            isMinimized = false
        )

        viewModelScope.launch {
            val created = repository.createCall(caller = me, callee = target, mediaType = mediaType)
            created.onSuccess { callId ->
                val placeholder = VoiceCall(
                    id = callId,
                    callerUid = me.uid,
                    calleeUid = target.uid,
                    participantUids = listOf(me.uid, target.uid),
                    callerUsername = me.username,
                    callerDisplayName = me.displayName,
                    callerPhotoUrl = me.photoUrl,
                    calleeUsername = target.username,
                    calleeDisplayName = target.displayName,
                    calleePhotoUrl = target.photoUrl,
                    mediaType = mediaType.name,
                    status = CallStatus.RINGING.name
                )
                _activeCall.update { it.copy(call = placeholder, statusText = if (isVideo) "Görüntülü çalıyor..." else "Çalıyor...") }
                try {
                    webRtcEngine.prepareAudioSession(defaultSpeaker = defaultSpeaker)
                    webRtcEngine.initializePeerConnection(
                        enableNoiseSuppression = currentSettings.callNoiseSuppression,
                        enableVideo = isVideo
                    )
                    webRtcEngine.startOutgoingRingbackTone(playSound = currentSettings.soundEnabled)
                    webRtcEngine.createOffer(
                        onOfferCreated = { offerSdp ->
                            viewModelScope.launch {
                                repository.updateOfferSdp(callId, offerSdp)
                            }
                        },
                        onError = { err ->
                            Log.e("CallsViewModel", "Offer failed: $err")
                            endCurrentCall(CallStatus.ENDED, "Bağlantı kurulamadı")
                        }
                    )
                    observeActiveCall(callId)
                    startRingTimeout(callId, isCaller = true)
                } catch (e: Throwable) {
                    Log.e("CallsViewModel", "Start call failed: ${e.message}", e)
                    repository.updateCallStatus(
                        callId = callId,
                        status = CallStatus.ENDED,
                        callerUid = me.uid,
                        calleeUid = target.uid
                    )
                    finishUi(if (isVideo) "Görüntülü arama başlatılamadı" else "Ses motoru başlatılamadı")
                }
            }.onFailure { err ->
                finishUi(unwrapFirestoreMessage(err, "Arama başlatılamadı."))
            }
        }
    }

    fun acceptIncomingCall() {
        val state = _activeCall.value
        val call = state.call ?: return
        if (state.phase != CallPhase.INCOMING_RINGING) return

        webRtcEngine.stopRingFeedback()
        ImaChatNotificationHelper.cancelCallNotification(context, call.id)
        ringTimeoutJob?.cancel()
        val isVideo = call.mediaType.equals(CallMediaType.VIDEO.name, ignoreCase = true)
        val defaultSpeaker = isVideo || currentSettings.callSpeakerDefault
        _activeCall.update {
            it.copy(
                phase = CallPhase.CONNECTING,
                statusText = "Bağlanıyor...",
                isVideo = isVideo,
                isCameraOn = isVideo
            )
        }

        try {
            webRtcEngine.prepareAudioSession(defaultSpeaker = defaultSpeaker)
            webRtcEngine.initializePeerConnection(
                enableNoiseSuppression = currentSettings.callNoiseSuppression,
                enableVideo = isVideo
            )
            if (call.offerSdp.isNotBlank()) {
                respondToOffer(call.id, call.offerSdp)
            }
        } catch (e: Throwable) {
            Log.e("CallsViewModel", "Accept call failed: ${e.message}", e)
            endCurrentCall(CallStatus.ENDED, "Bağlantı kurulamadı")
        }
    }

    private fun respondToOffer(callId: String, offerSdp: String) {
        if (offerHandledForCallId == callId) return
        offerHandledForCallId = callId
        val active = _activeCall.value.call
        webRtcEngine.handleOfferAndCreateAnswer(
            offerSdp = offerSdp,
            onAnswerCreated = { answerSdp ->
                viewModelScope.launch {
                    repository.acceptCallWithAnswer(
                        callId = callId,
                        answerSdp = answerSdp,
                        callerUid = active?.callerUid.orEmpty(),
                        calleeUid = active?.calleeUid.orEmpty()
                    ).onFailure {
                        endCurrentCall(CallStatus.ENDED, "Arama yanıtlanamadı")
                    }
                }
            },
            onError = { err ->
                Log.e("CallsViewModel", "Answer failed: $err")
                endCurrentCall(CallStatus.ENDED, "Bağlantı kurulamadı")
            }
        )
    }

    fun rejectIncomingCall() {
        val call = _activeCall.value.call
        webRtcEngine.release()
        cancelCallJobs()
        if (call != null) {
            ImaChatNotificationHelper.cancelCallNotification(context, call.id)
            viewModelScope.launch {
                repository.updateCallStatus(
                    callId = call.id,
                    status = CallStatus.REJECTED,
                    callerUid = call.callerUid,
                    calleeUid = call.calleeUid
                )
            }
        }
        finishUi("Arama reddedildi")
    }

    fun endCurrentCall(
        explicitStatus: CallStatus? = null,
        reasonText: String? = null
    ) {
        val state = _activeCall.value
        val call = state.call
        val elapsed = state.durationSec
        val targetStatus = explicitStatus ?: when {
            state.phase == CallPhase.OUTGOING_RINGING -> CallStatus.CANCELLED
            state.phase == CallPhase.INCOMING_RINGING -> CallStatus.REJECTED
            else -> CallStatus.ENDED
        }

        webRtcEngine.release()
        cancelCallJobs()

        if (call != null) {
            ImaChatNotificationHelper.cancelCallNotification(context, call.id)
            viewModelScope.launch {
                repository.updateCallStatus(
                    callId = call.id,
                    status = targetStatus,
                    durationSec = elapsed,
                    callerUid = call.callerUid,
                    calleeUid = call.calleeUid
                )
            }
        }

        val label = reasonText ?: when (targetStatus) {
            CallStatus.CANCELLED -> "Arama iptal edildi"
            CallStatus.REJECTED -> "Arama reddedildi"
            CallStatus.MISSED -> "Cevap yok"
            CallStatus.BUSY -> "Kullanıcı meşgul"
            else -> if (elapsed > 0L) "Arama sonlandırıldı • ${formatCallDuration(elapsed)}" else "Arama sonlandırıldı"
        }
        finishUi(label)
    }

    /**
     * Releases the 1-to-1 WebRTC session cleanly so the user can seamlessly continue
     * inside a multi-party group call (audio or video) without camera/mic contention.
     */
    fun releaseForGroupUpgrade(): ActiveCallState {
        val snapshot = _activeCall.value
        val call = snapshot.call
        val elapsed = snapshot.durationSec
        webRtcEngine.release()
        cancelCallJobs()
        autoCloseJob?.cancel()
        if (call != null) {
            ImaChatNotificationHelper.cancelCallNotification(context, call.id)
            viewModelScope.launch {
                repository.updateCallStatus(
                    callId = call.id,
                    status = CallStatus.ENDED,
                    durationSec = elapsed,
                    callerUid = call.callerUid,
                    calleeUid = call.calleeUid
                )
            }
        }
        _activeCall.value = ActiveCallState()
        return snapshot
    }

    fun toggleMute() {
        val next = !_activeCall.value.isMuted
        webRtcEngine.setMuted(next)
        _activeCall.update { it.copy(isMuted = next) }
    }

    fun toggleCamera() {
        if (!_activeCall.value.isVideo) return
        val next = !_activeCall.value.isCameraOn
        webRtcEngine.setCameraEnabled(next)
        _activeCall.update { it.copy(isCameraOn = next) }
    }

    fun switchCamera() {
        if (!_activeCall.value.isVideo) return
        webRtcEngine.switchCamera()
    }

    fun attachLocalVideoRenderer(renderer: org.webrtc.SurfaceViewRenderer) {
        webRtcEngine.attachLocalRenderer(renderer)
    }

    fun attachRemoteVideoRenderer(renderer: org.webrtc.SurfaceViewRenderer) {
        webRtcEngine.attachRemoteRenderer(renderer)
    }

    fun detachLocalVideoRenderer(renderer: org.webrtc.SurfaceViewRenderer) {
        webRtcEngine.detachLocalRenderer(renderer)
    }

    fun detachRemoteVideoRenderer(renderer: org.webrtc.SurfaceViewRenderer) {
        webRtcEngine.detachRemoteRenderer(renderer)
    }

    fun detachVideoRenderers() {
        webRtcEngine.detachRenderers()
    }

    fun toggleSpeakerQuick() {
        val cur = _activeCall.value
        val target = if (cur.currentRoute == AudioRouteOption.SPEAKER) {
            when {
                AudioRouteOption.BLUETOOTH in cur.availableRoutes -> AudioRouteOption.BLUETOOTH
                AudioRouteOption.WIRED_HEADSET in cur.availableRoutes -> AudioRouteOption.WIRED_HEADSET
                else -> AudioRouteOption.EARPIECE
            }
        } else {
            AudioRouteOption.SPEAKER
        }
        selectAudioRoute(target)
    }

    fun selectAudioRoute(route: AudioRouteOption) {
        webRtcEngine.selectAudioRoute(route)
        _activeCall.update { it.copy(currentRoute = route) }
    }

    fun setMinimized(minimized: Boolean) {
        _activeCall.update { it.copy(isMinimized = minimized) }
    }

    fun hideCallFromHistory(callId: String) {
        viewModelScope.launch {
            repository.hideCallFromHistory(callId)
                .onSuccess { _feedback.value = "Arama kaydı silindi." }
                .onFailure { _feedback.value = "Kayıt silinemedi." }
        }
    }

    private fun observeActiveCall(callId: String) {
        callDocJob?.cancel()
        candidatesJob?.cancel()

        callDocJob = viewModelScope.launch {
            repository.observeCallById(callId)
                .catch { emit(null) }
                .collect { updated ->
                    if (updated == null) return@collect
                    _activeCall.update { it.copy(call = updated) }
                    val cur = _activeCall.value

                    when (updated.status) {
                        CallStatus.ACCEPTED.name -> {
                            ringTimeoutJob?.cancel()
                            webRtcEngine.stopRingFeedback()
                            if (cur.isOutgoing && updated.answerSdp.isNotBlank() && !remoteAnswerApplied) {
                                remoteAnswerApplied = true
                                _activeCall.update { it.copy(phase = CallPhase.CONNECTING, statusText = "Bağlanıyor...") }
                                webRtcEngine.setRemoteAnswer(
                                    answerSdp = updated.answerSdp,
                                    onError = { err ->
                                        Log.e("CallsViewModel", "Remote answer error: $err")
                                    }
                                )
                            } else if (!cur.isOutgoing && cur.phase == CallPhase.CONNECTING) {
                                startCallTimerIfNeeded()
                            }
                        }
                        CallStatus.REJECTED.name -> {
                            ImaChatNotificationHelper.cancelCallNotification(context, updated.id)
                            webRtcEngine.release()
                            cancelCallJobs()
                            finishUi("Arama reddedildi")
                        }
                        CallStatus.BUSY.name -> {
                            ImaChatNotificationHelper.cancelCallNotification(context, updated.id)
                            webRtcEngine.release()
                            cancelCallJobs()
                            finishUi("Kullanıcı başka bir görüşmede")
                        }
                        CallStatus.CANCELLED.name -> {
                            ImaChatNotificationHelper.cancelCallNotification(context, updated.id)
                            webRtcEngine.release()
                            cancelCallJobs()
                            finishUi("Arama iptal edildi")
                        }
                        CallStatus.MISSED.name -> {
                            ImaChatNotificationHelper.cancelCallNotification(context, updated.id)
                            webRtcEngine.release()
                            cancelCallJobs()
                            finishUi("Cevap yok")
                        }
                        CallStatus.ENDED.name -> {
                            ImaChatNotificationHelper.cancelCallNotification(context, updated.id)
                            val elapsed = maxOf(cur.durationSec, updated.durationSec)
                            webRtcEngine.release()
                            cancelCallJobs()
                            finishUi(
                                if (elapsed > 0L) "Arama sonlandırıldı • ${formatCallDuration(elapsed)}"
                                else "Arama sonlandırıldı"
                            )
                        }
                        CallStatus.RINGING.name -> {
                            if (!cur.isOutgoing && cur.phase == CallPhase.CONNECTING && updated.offerSdp.isNotBlank()) {
                                respondToOffer(updated.id, updated.offerSdp)
                            }
                        }
                    }
                }
        }

        candidatesJob = viewModelScope.launch {
            repository.observeIceCandidates(callId)
                .catch { emit(emptyList()) }
                .collect { candidates ->
                    candidates.forEach { cand ->
                        if (cand.senderUid == currentUserId) return@forEach
                        val dedupKey = cand.id.ifBlank { "${cand.sdpMid}_${cand.sdpMLineIndex}_${cand.candidate}" }
                        if (processedCandidateIds.add(dedupKey)) {
                            webRtcEngine.addRemoteIceCandidate(
                                IceCandidate(cand.sdpMid, cand.sdpMLineIndex, cand.candidate)
                            )
                        }
                    }
                }
        }
    }

    private fun handleIceConnectionState(iceState: PeerConnection.IceConnectionState) {
        when (iceState) {
            PeerConnection.IceConnectionState.CONNECTED,
            PeerConnection.IceConnectionState.COMPLETED -> {
                webRtcEngine.stopRingFeedback()
                ringTimeoutJob?.cancel()
                _activeCall.update { it.copy(phase = CallPhase.CONNECTED, statusText = "Bağlandı") }
                startCallTimerIfNeeded()
            }
            PeerConnection.IceConnectionState.DISCONNECTED -> {
                if (_activeCall.value.phase == CallPhase.CONNECTED) {
                    _activeCall.update { it.copy(statusText = "Yeniden bağlanıyor...") }
                }
            }
            PeerConnection.IceConnectionState.FAILED -> {
                endCurrentCall(CallStatus.ENDED, "Bağlantı koptu")
            }
            else -> {}
        }
    }

    private fun startRingTimeout(callId: String, isCaller: Boolean) {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = viewModelScope.launch {
            delay(45_000L)
            val phase = _activeCall.value.phase
            if (phase == CallPhase.OUTGOING_RINGING || phase == CallPhase.INCOMING_RINGING) {
                val curCall = _activeCall.value.call
                ImaChatNotificationHelper.cancelCallNotification(context, callId)
                webRtcEngine.release()
                cancelCallJobs()
                if (isCaller) {
                    repository.updateCallStatus(
                        callId = callId,
                        status = CallStatus.MISSED,
                        callerUid = curCall?.callerUid.orEmpty(),
                        calleeUid = curCall?.calleeUid.orEmpty()
                    )
                }
                finishUi(if (isCaller) "Cevap yok" else "Cevapsız arama")
            }
        }
    }

    private fun startCallTimerIfNeeded() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _activeCall.update { st ->
                    if (st.phase == CallPhase.CONNECTED || st.phase == CallPhase.CONNECTING) {
                        st.copy(durationSec = st.durationSec + 1L)
                    } else st
                }
            }
        }
    }

    private fun finishUi(message: String) {
        _activeCall.update {
            it.copy(
                phase = CallPhase.ENDED,
                statusText = message,
                endReason = message,
                hasRemoteVideo = false,
                isMinimized = false
            )
        }
        autoCloseJob?.cancel()
        autoCloseJob = viewModelScope.launch {
            delay(1800L)
            if (_activeCall.value.phase == CallPhase.ENDED) {
                _activeCall.value = ActiveCallState()
            }
        }
    }

    private fun cancelCallJobs() {
        callDocJob?.cancel()
        candidatesJob?.cancel()
        timerJob?.cancel()
        ringTimeoutJob?.cancel()
        callDocJob = null
        candidatesJob = null
        timerJob = null
        ringTimeoutJob = null
    }

    override fun onCleared() {
        cancelCallJobs()
        autoCloseJob?.cancel()
        webRtcEngine.destroy()
        super.onCleared()
    }
}

fun formatCallDuration(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
