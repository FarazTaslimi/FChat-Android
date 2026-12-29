package com.fchat.mobile

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.fchat.mobile.data.AppCache
import com.fchat.mobile.data.SessionTokenStore
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Keeps one WebSocket open while the app is not on screen and shows a local
 * notification for each new message. No Firebase project is needed.
 */
class FChatService : Service() {
    companion object {
        @Volatile var activeChatId: String? = null
        @Volatile var running = false

        fun start(context: Context) {
            if (BuildConfig.FCHAT_API_KEY.isBlank()) return
            runCatching { ContextCompat.startForegroundService(context, Intent(context, FChatService::class.java)) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, FChatService::class.java)) }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()
    private var socket: WebSocket? = null
    private var reconnect = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        NotificationHelper.ensureChannels(this)
        runCatching {
            ServiceCompat.startForeground(
                this, NotificationHelper.SERVICE_ID, NotificationHelper.serviceNotification(this),
                if (android.os.Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
            )
        }
        connect()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        running = false
        reconnect = false
        handler.removeCallbacksAndMessages(null)
        socket?.close(1000, "service stopped")
        socket = null
        super.onDestroy()
    }

    private fun connect() {
        val token = SessionTokenStore(this).token()
        if (token.isNullOrBlank()) { stopSelf(); return }
        val wsUrl = BuildConfig.FCHAT_API_BASE_URL
            .replace("https://", "wss://")
            .replace("http://", "ws://") + "api/ws"
        val builder = Request.Builder().url(wsUrl)
            .header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
            .header("Authorization", "Bearer $token")
        if (BuildConfig.FCHAT_API_KEY.isNotBlank()) builder.header("X-API-Key", BuildConfig.FCHAT_API_KEY)
        socket?.cancel()
        socket = client.newWebSocket(builder.build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { handleEvent(text) }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (code == 4001) { stopSelf(); return }
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (!reconnect) return
        handler.postDelayed({
            if (SessionTokenStore(this).token().isNullOrBlank()) stopSelf() else connect()
        }, 5_000L)
    }

    private fun handleEvent(raw: String) {
        val json = JsonParser.parseString(raw).asJsonObject
        when (json.get("type")?.asString) {
            "message.new" -> {
                val chatId = json.get("chatId")?.asString ?: return
                if (chatId == activeChatId) return
                val message = json.getAsJsonObject("message") ?: return
                if (message.get("senderId")?.asString == AppCache(this).user()?.id) return
                val sender = message.get("senderName")?.asString ?: "FChaT"
                val chatName = AppCache(this).chats().firstOrNull { it.id == chatId }?.name ?: sender
                val kind = message.get("kind")?.asString ?: "text"
                val body = message.get("body")?.asString.orEmpty().ifBlank {
                    when (kind) {
                        "photo" -> "Photo"
                        "voice" -> "Voice message"
                        "video", "video_note" -> "Video"
                        "audio" -> "Audio"
                        "document" -> "Document"
                        "sticker" -> "Sticker"
                        else -> "New message"
                    }
                }
                NotificationHelper.showMessage(this, chatId, chatName, body)
            }
            "mention" -> {
                val chatId = json.get("chatId")?.asString ?: return
                if (chatId == activeChatId) return
                val message = json.getAsJsonObject("message")
                val sender = message?.get("senderName")?.asString ?: "FChaT"
                val chatName = AppCache(this).chats().firstOrNull { it.id == chatId }?.name ?: sender
                val body = message?.get("body")?.asString.orEmpty().ifBlank { "You were mentioned." }
                NotificationHelper.showMessage(this, chatId, chatName, body, mention = true)
            }
            "chat.refresh" -> AppCache(this).chats()
        }
    }
}
