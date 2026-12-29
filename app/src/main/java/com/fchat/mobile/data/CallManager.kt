package com.fchat.mobile.data

import android.content.Context
import com.google.gson.JsonObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

/**
 * WebRTC voice and video for FChat calls. FChat only relays the small JSON
 * signals; audio and video go directly between the devices with DTLS-SRTP.
 */
class CallManager(
    context: Context,
    private val onSignal: (JsonObject) -> Unit,
    private val onConnected: () -> Unit
) {
    private val appContext = context.applicationContext
    private var factory: PeerConnectionFactory? = null
    private var pc: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var videoTrack: VideoTrack? = null
    private var capturer: CameraVideoCapturer? = null
    private var captureHelper: SurfaceTextureHelper? = null
    private var eglBase: EglBase? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var remoteVideoTrack: VideoTrack? = null
    private val pendingCandidates = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet = false
    private var closed = false
    private var muted = false
    var videoEnabled = false
        private set

    companion object {
        @Volatile private var initialized = false

        @Synchronized
        private fun initOnce(context: Context) {
            if (initialized) return
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions()
            )
            initialized = true
        }
    }

    private open class SimpleSdp : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }

    fun start(kind: String, initiator: Boolean, pendingOffer: JsonObject? = null) {
        initOnce(appContext)
        closed = false
        remoteDescriptionSet = false
        pendingCandidates.clear()
        val f = PeerConnectionFactory.builder().createPeerConnectionFactory()
        factory = f
        val egl = EglBase.create()
        eglBase = egl
        val source = f.createAudioSource(MediaConstraints())
        audioSource = source
        val track = f.createAudioTrack("fchat-audio", source)
        audioTrack = track
        if (kind == "video") setupVideo(f, egl)
        val config = PeerConnection.RTCConfiguration(
            listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        ).apply { sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN }
        val connection = f.createPeerConnection(config, observer)
        pc = connection
        connection?.addTrack(track, listOf("fchat"))
        videoTrack?.let { connection?.addTrack(it, listOf("fchat")) }
        if (pendingOffer != null) {
            handleSignal(pendingOffer)
        } else if (initiator) {
            createOffer()
        }
    }

    private fun setupVideo(f: PeerConnectionFactory, egl: EglBase) {
        runCatching {
            if (!Camera2Enumerator.isSupported(appContext)) return
            val enumerator = Camera2Enumerator(appContext)
            val names = enumerator.deviceNames
            val name = names.firstOrNull { enumerator.isFrontFacing(it) } ?: names.firstOrNull() ?: return
            val cam = enumerator.createCapturer(name, null)
            capturer = cam
            val helper = SurfaceTextureHelper.create("FChatCapture", egl.eglBaseContext)
            captureHelper = helper
            val source = f.createVideoSource(cam.isScreencast)
            videoSource = source
            cam.initialize(helper, appContext, source.capturerObserver)
            cam.startCapture(640, 480, 24)
            val track = f.createVideoTrack("fchat-video", source)
            videoTrack = track
            videoEnabled = true
        }
    }

    private val observer = object : PeerConnection.Observer {
        override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
            if (state == PeerConnection.IceConnectionState.CONNECTED || state == PeerConnection.IceConnectionState.COMPLETED) {
                onConnected()
            }
        }
        override fun onIceConnectionReceivingChange(receiving: Boolean) {}
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
        override fun onIceCandidate(candidate: IceCandidate?) {
            if (candidate == null) return
            sendCandidate(candidate)
        }
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
        override fun onAddStream(stream: MediaStream?) {}
        override fun onRemoveStream(stream: MediaStream?) {}
        override fun onDataChannel(channel: DataChannel?) {}
        override fun onRenegotiationNeeded() {}
        override fun onTrack(transceiver: RtpTransceiver?) {
            val remote = transceiver?.receiver?.track()
            if (remote is VideoTrack) attachRemoteVideo(remote)
        }
    }

    fun startOffer() {
        createOffer()
    }

    private fun createOffer() {
        val connection = pc ?: return
        connection.createOffer(object : SimpleSdp() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null) return
                connection.setLocalDescription(SimpleSdp(), desc)
                sendSdp("offer", desc.description)
            }
        }, MediaConstraints())
    }

    private fun createAnswer() {
        val connection = pc ?: return
        connection.createAnswer(object : SimpleSdp() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null) return
                connection.setLocalDescription(SimpleSdp(), desc)
                sendSdp("answer", desc.description)
            }
        }, MediaConstraints())
    }

    private fun sendSdp(kind: String, sdp: String) {
        if (closed) return
        onSignal(JsonObject().apply {
            addProperty("kind", kind)
            addProperty("sdp", sdp)
        })
    }

    private fun sendCandidate(candidate: IceCandidate) {
        if (closed) return
        onSignal(JsonObject().apply {
            addProperty("kind", "candidate")
            addProperty("sdpMid", candidate.sdpMid)
            addProperty("sdpMLineIndex", candidate.sdpMLineIndex)
            addProperty("candidate", candidate.sdp)
        })
    }

    /** Handles a signal from the other participant. */
    fun handleSignal(payload: JsonObject) {
        val connection = pc ?: return
        when (payload.get("kind")?.asString) {
            "offer" -> {
                val sdp = payload.get("sdp")?.asString ?: return
                connection.setRemoteDescription(object : SimpleSdp() {
                    override fun onSetSuccess() {
                        remoteDescriptionSet = true
                        flushCandidates()
                        createAnswer()
                    }
                }, SessionDescription(SessionDescription.Type.OFFER, sdp))
            }
            "answer" -> {
                val sdp = payload.get("sdp")?.asString ?: return
                connection.setRemoteDescription(object : SimpleSdp() {
                    override fun onSetSuccess() {
                        remoteDescriptionSet = true
                        flushCandidates()
                    }
                }, SessionDescription(SessionDescription.Type.ANSWER, sdp))
            }
            "candidate" -> {
                val candidate = IceCandidate(
                    payload.get("sdpMid")?.asString,
                    payload.get("sdpMLineIndex")?.asInt ?: 0,
                    payload.get("candidate")?.asString ?: return
                )
                if (remoteDescriptionSet) connection.addIceCandidate(candidate) else pendingCandidates.add(candidate)
            }
        }
    }

    private fun flushCandidates() {
        val connection = pc ?: return
        pendingCandidates.forEach { connection.addIceCandidate(it) }
        pendingCandidates.clear()
    }

    fun attachRenderer(renderer: SurfaceViewRenderer) {
        if (remoteRenderer === renderer) return
        remoteRenderer = renderer
        runCatching {
            renderer.init(eglBase?.eglBaseContext, null)
            renderer.setEnableHardwareScaler(true)
            renderer.setMirror(false)
        }
        remoteVideoTrack?.let { track -> runCatching { track.addSink(renderer) } }
    }

    fun detachRenderer() {
        val renderer = remoteRenderer ?: return
        remoteVideoTrack?.let { track -> runCatching { track.removeSink(renderer) } }
        runCatching { renderer.release() }
        remoteRenderer = null
    }

    private fun attachRemoteVideo(track: VideoTrack) {
        remoteVideoTrack = track
        val renderer = remoteRenderer ?: return
        runCatching { track.addSink(renderer) }
    }

    fun setMuted(value: Boolean) {
        muted = value
        audioTrack?.setEnabled(!muted)
    }

    fun close() {
        if (closed) return
        closed = true
        detachRenderer()
        runCatching { capturer?.stopCapture() }
        runCatching { capturer?.dispose() }
        capturer = null
        runCatching { captureHelper?.dispose() }
        captureHelper = null
        runCatching { videoTrack?.dispose() }
        videoTrack = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { audioTrack?.dispose() }
        audioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { pc?.close() }
        runCatching { pc?.dispose() }
        pc = null
        runCatching { factory?.dispose() }
        factory = null
        runCatching { eglBase?.release() }
        eglBase = null
        remoteVideoTrack = null
    }
}
