package com.fchat.mobile.data

import android.os.Handler
import android.os.Looper
import com.fchat.mobile.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** Small WebSocket client. It calls [onEvent] with each server event as JSON text. */
class RealtimeClient(
    private val token: String,
    private val onConnectionChanged: ((Boolean) -> Unit)? = null,
    private val onEvent: (String) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val httpBase = BuildConfig.FCHAT_API_BASE_URL.trimEnd('/')
    private val wsBase = when {
        httpBase.startsWith("https://") -> "wss://" + httpBase.removePrefix("https://")
        httpBase.startsWith("http://") -> "ws://" + httpBase.removePrefix("http://")
        else -> httpBase
    }
    private var socket: WebSocket? = null
    private var closed = false
    private var retry = 0

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            retry = 0
            main.post { if (!closed) onConnectionChanged?.invoke(true) }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            main.post { if (!closed) onEvent(text) }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            main.post { if (!closed) onConnectionChanged?.invoke(false) }
            scheduleReconnect()
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            main.post { if (!closed) onConnectionChanged?.invoke(false) }
            if (code == 4001) {
                main.post { if (!closed) onEvent("") }
                return
            }
            scheduleReconnect()
        }
    }

    fun connect() {
        if (closed) return
        val url = "$wsBase/api/ws?token=" + URLEncoder.encode(token, "UTF-8")
        val request = Request.Builder()
            .url(url)
            .header("X-API-Key", BuildConfig.FCHAT_API_KEY)
            .header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
            .build()
        socket = client.newWebSocket(request, listener)
    }

    /** Sends any JSON text event on the realtime socket. */
    fun sendRaw(payload: String) {
        if (closed) return
        socket?.send(payload)
    }

    /** Relays a call signaling payload to the other call participants. */
    fun sendCallSignal(callId: String, targetUserId: String?, payload: JSONObject) {
        val obj = JSONObject().put("type", "call.signal").put("callId", callId).put("payload", payload)
        if (!targetUserId.isNullOrBlank()) obj.put("targetUserId", targetUserId)
        sendRaw(obj.toString())
    }

    /** Tells the server that this user is typing in [chatId]. */
    fun sendTyping(chatId: String) {
        if (closed) return
        val payload = runCatching {
            JSONObject().put("type", "typing").put("chatId", chatId).toString()
        }.getOrNull() ?: return
        socket?.send(payload)
    }

    private fun scheduleReconnect() {
        if (closed) return
        retry = (retry + 1).coerceAtMost(6)
        main.postDelayed({ connect() }, retry * 2000L)
    }

    fun close() {
        closed = true
        main.removeCallbacksAndMessages(null)
        runCatching { socket?.close(1000, "bye") }
    }
}
