package com.fchat.mobile.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.view.Surface
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.CallInfo
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.ChatLinkPreview
import com.fchat.mobile.data.ChatMedia
import com.fchat.mobile.data.ChatMessage
import com.fchat.mobile.data.ChatPoll
import com.fchat.mobile.data.ChatRecorder
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.RealtimeClient
import com.fchat.mobile.data.bulkDeleteMessages
import com.fchat.mobile.data.createPoll
import com.fchat.mobile.data.setChatMuted
import com.fchat.mobile.data.deleteMessage
import com.fchat.mobile.data.editMessage
import com.fchat.mobile.data.fetchMessages
import com.fchat.mobile.data.fetchPinnedMessages
import com.fchat.mobile.data.forwardMessages
import com.fchat.mobile.data.markChatRead
import com.fchat.mobile.data.parseCallInfo
import com.fchat.mobile.data.parseMessage
import com.fchat.mobile.data.reactMessage
import com.fchat.mobile.data.reportContent
import com.fchat.mobile.data.sendMediaMessage
import com.fchat.mobile.data.sendMessage
import com.fchat.mobile.data.setMessagePinned
import com.fchat.mobile.data.startCall
import com.fchat.mobile.data.joinCall
import com.fchat.mobile.data.leaveCall
import com.fchat.mobile.data.endCall
import com.fchat.mobile.data.uploadMedia
import com.fchat.mobile.data.votePoll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

internal val ConversationReactions = listOf("\uD83D\uDC4D", "\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDE2E", "\uD83D\uDE22", "\uD83D\uDD25", "\uD83D\uDC4E", "\uD83C\uDF89")

private fun messageTime(ms: Long): String =
    SimpleDateFormat("h:mm a", Locale.US).format(Date(ms))

private fun durationText(ms: Long?): String {
    val total = ((ms ?: 0L) / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(total / 60, total % 60)
}

private fun senderColor(id: String): Color {
    val palette = listOf(
        Color(0xFFB58CFF),
        Color(0xFF5DB4FF),
        Color(0xFF4FE0C4),
        Color(0xFFFF8FC7),
        Color(0xFFFFB86B),
        Color(0xFF9EE06A),
    )
    if (id.isEmpty()) return palette[0]
    return palette[abs(id.hashCode()) % palette.size]
}

private fun conversationSubtitle(chat: ChatItem, t: ChatStrings): String {
    return when (chat.kind) {
        "fchat" -> t.officialChat
        "direct" -> {
            val peer = chat.peer
            val username = peer?.username?.takeIf { it.isNotBlank() }
            val lastSeen = peer?.lastSeenAt
            when {
                lastSeen != null && System.currentTimeMillis() - lastSeen < 120000 -> t.online
                username != null -> "@$username"
                else -> ""
            }
        }
        "saved" -> ""
        else -> {
            val count = NumberFormat.getIntegerInstance(Locale.US).format(chat.memberCount)
            "$count ${t.members}"
        }
    }
}

private fun messagePreviewText(message: ChatMessage, t: ChatStrings): String {
    if (message.deletedAt != null) return t.messageDeleted
    val body = message.body.trim()
    if (body.isNotEmpty()) return body
    return when (message.kind) {
        "photo" -> t.previewPhoto
        "voice" -> t.previewVoice
        "video", "video_note" -> t.previewVideo
        "audio" -> t.previewAudio
        "document" -> t.previewDocument
        "sticker" -> t.previewSticker
        "poll" -> t.previewPoll
        else -> ""
    }
}

private data class PickedMedia(
    val bytes: ByteArray,
    val mimeType: String,
    val fileName: String,
    val kind: String,
    val durationMs: Long?,
)

private suspend fun readPickedMedia(context: Context, uri: Uri, requested: String): PickedMedia? =
    withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            var name = "file"
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) cursor.getString(index)?.let { if (it.isNotBlank()) name = it }
                    }
                }
            }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            if (bytes.isEmpty()) return@withContext null
            var kind = when {
                mime.startsWith("image/") -> "photo"
                mime.startsWith("video/") -> "video"
                mime.startsWith("audio/") -> "audio"
                else -> "document"
            }
            if (requested == "photo" && mime.startsWith("image/")) kind = "photo"
            if (requested == "music" && mime.startsWith("audio/")) kind = "audio"
            if (requested == "file" && kind == "photo" && name.contains("gif", true)) kind = "document"
            var duration: Long? = null
            if (kind == "video" || kind == "audio") {
                val tmp = File(context.cacheDir, "pick_${UUID.randomUUID()}.tmp")
                runCatching {
                    tmp.writeBytes(bytes)
                    val retriever = MediaMetadataRetriever()
                    retriever.setDataSource(tmp.absolutePath)
                    val d = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    retriever.release()
                    duration = if (d > 0L) d else if (kind == "video") 1000L else 1L
                }
                tmp.delete()
                if (duration == null) duration = if (kind == "video") 1000L else 1L
            }
            PickedMedia(bytes = bytes, mimeType = mime, fileName = name, kind = kind, durationMs = duration)
        } catch (_: Exception) {
            null
        }
    }

@Composable
internal fun ConversationScreen(
    token: String,
    lang: String,
    chat: ChatItem,
    chats: List<ChatItem>,
    me: FcUser?,
    t: ChatStrings,
    realtime: RealtimeClient?,
    realtimeEvent: String,
    realtimeSeq: Int,
    onBack: () -> Unit,
    onRead: () -> Unit,
    onToast: (String) -> Unit,
    onSignOut: () -> Unit,
    onChatUpdated: (ChatItem) -> Unit,
    onLeft: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val readOnly = chat.kind == "fchat"
    val font = appFont(lang)
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val recorder = remember { ChatRecorder(context) }

    var messages by remember(chat.id) { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var reads by remember(chat.id) { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var pinned by remember(chat.id) { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var pinnedHidden by remember(chat.id) { mutableStateOf(false) }
    var hasMore by remember(chat.id) { mutableStateOf(false) }
    var loading by remember(chat.id) { mutableStateOf(true) }
    var loadingOlder by remember(chat.id) { mutableStateOf(false) }
    var loadError by remember(chat.id) { mutableStateOf<String?>(null) }
    var draft by remember(chat.id) { mutableStateOf("") }
    var replyTo by remember(chat.id) { mutableStateOf<ChatMessage?>(null) }
    var sending by remember(chat.id) { mutableStateOf(false) }
    var uploading by remember(chat.id) { mutableStateOf(false) }
    var typingUsers by remember(chat.id) { mutableStateOf<Map<String, Pair<String, Long>>>(emptyMap()) }
    var menuMessage by remember(chat.id) { mutableStateOf<ChatMessage?>(null) }
    var menuAnchor by remember(chat.id) { mutableStateOf(Offset.Zero) }
    var dotsAnchor by remember(chat.id) { mutableStateOf(Offset.Zero) }
    var dotsMenuOpen by remember(chat.id) { mutableStateOf(false) }
    var emojiPanel by remember(chat.id) { mutableStateOf(false) }
    var attachPanel by remember(chat.id) { mutableStateOf(false) }
    var searchOpen by remember(chat.id) { mutableStateOf(false) }
    var searchQuery by remember(chat.id) { mutableStateOf("") }
    var infoOpen by remember(chat.id) { mutableStateOf(false) }
    var viewerMessage by remember(chat.id) { mutableStateOf<ChatMessage?>(null) }
    var forwardTargets by remember(chat.id) { mutableStateOf<List<ChatMessage>?>(null) }
    var editingMessage by remember(chat.id) { mutableStateOf<ChatMessage?>(null) }
    var pollOpen by remember(chat.id) { mutableStateOf(false) }
    var contactsOpen by remember(chat.id) { mutableStateOf(false) }
    var dialogBusy by remember { mutableStateOf(false) }
    var selecting by remember(chat.id) { mutableStateOf(false) }
    var selectedIds by remember(chat.id) { mutableStateOf(setOf<String>()) }
    var recModeVideo by remember(chat.id) { mutableStateOf(false) }
    var recState by remember(chat.id) { mutableStateOf(0) }
    var recPaused by remember(chat.id) { mutableStateOf(false) }
    var recElapsed by remember(chat.id) { mutableLongStateOf(0L) }
    var videoSurface by remember(chat.id) { mutableStateOf<Surface?>(null) }
    var callInfo by remember(chat.id) { mutableStateOf<CallInfo?>(null) }
    var incomingCall by remember(chat.id) { mutableStateOf<CallInfo?>(null) }
    var currentChat by remember(chat.id) { mutableStateOf(chat) }
    val typingClock = remember(chat.id) { longArrayOf(0L) }

    fun errText(e: Throwable): String = when {
        e is FcException && e.code == "network" -> t.networkError
        e is FcException -> e.serverMessage.ifBlank { t.genericError }
        else -> t.genericError
    }

    fun handleErr(e: FcException): Boolean {
        if (e.status == 401) {
            onSignOut()
            return true
        }
        onToast(errText(e))
        return false
    }

    suspend fun applyPage(before: String? = null) {
        try {
            val page = FcApi.fetchMessages(token, chat.id, limit = 50, before = before)
            if (before == null) {
                val fresh = page.messages
                val oldestFresh = fresh.firstOrNull()?.createdAt ?: Long.MAX_VALUE
                val older = messages.filter { old ->
                    old.createdAt < oldestFresh && fresh.none { it.id == old.id } && !old.id.startsWith("local-")
                }
                messages = (older + fresh).distinctBy { it.id }.sortedBy { it.createdAt }
                hasMore = page.hasMore
                reads = page.reads.associate { it.userId to it.lastReadAt }
            } else {
                val fresh = page.messages
                messages = (fresh + messages).distinctBy { it.id }.sortedBy { it.createdAt }
                hasMore = page.hasMore
            }
            val pins = runCatching { FcApi.fetchPinnedMessages(token, chat.id) }.getOrNull()
            if (pins != null) pinned = pins
            loadError = null
            if (before == null && chat.unreadCount > 0) {
                runCatching { FcApi.markChatRead(token, chat.id) }
                onRead()
            }
        } catch (e: FcException) {
            if (e.status == 401) {
                onSignOut()
                return
            }
            if (messages.isEmpty()) loadError = errText(e)
        }
    }

    fun replaceMessage(updated: ChatMessage) {
        messages = messages.map { if (it.id == updated.id) updated else it }
    }

    LaunchedEffect(chat.id) {
        loading = true
        loadError = null
        applyPage()
        loading = false
        while (true) {
            delay(15000)
            applyPage()
        }
    }

    LaunchedEffect(messages.lastOrNull()?.id, chat.id) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.size - 1)
        }
    }

    LaunchedEffect(typingUsers) {
        while (typingUsers.isNotEmpty()) {
            delay(1000)
            val now = System.currentTimeMillis()
            val fresh = typingUsers.filter { now - it.value.second < 5000 }
            if (fresh.size != typingUsers.size) typingUsers = fresh
        }
    }

    DisposableEffect(chat.id) {
        onDispose { recorder.cancel() }
    }

    LaunchedEffect(realtimeSeq) {
        if (realtimeEvent.isBlank()) return@LaunchedEffect
        val obj = runCatching { JSONObject(realtimeEvent) }.getOrNull() ?: return@LaunchedEffect
        val type = obj.optString("type")
        val eventChat = obj.optString("chatId")
        when (type) {
            "typing" -> {
                if (eventChat == chat.id) {
                    val userId = obj.optString("userId")
                    val name = obj.optString("displayName").ifBlank { "User" }
                    if (userId.isNotEmpty() && userId != me?.id) {
                        typingUsers = typingUsers + (userId to (name to System.currentTimeMillis()))
                    }
                }
            }
            "message.new" -> {
                if (eventChat == chat.id) {
                    val incoming = obj.optJSONObject("message")?.let { parseMessage(it) }
                    if (incoming != null) {
                        val without = messages.filterNot {
                            it.id == incoming.id || (incoming.clientId != null && it.clientId == incoming.clientId)
                        }
                        messages = (without + incoming).sortedBy { it.createdAt }
                        scope.launch { runCatching { FcApi.markChatRead(token, chat.id) } }
                    }
                }
            }
            "message.updated", "poll.updated" -> {
                if (eventChat == chat.id) {
                    val updated = obj.optJSONObject("message")?.let { parseMessage(it) }
                    if (updated != null) {
                        replaceMessage(updated)
                        if (viewerMessage?.id == updated.id) viewerMessage = updated
                        if (updated.pinnedAt != null) {
                            pinned = (pinned.filterNot { it.id == updated.id } + updated)
                        } else {
                            pinned = pinned.filterNot { it.id == updated.id }
                        }
                    }
                }
            }
            "message.deleted" -> {
                if (eventChat == chat.id) {
                    val messageId = obj.optString("messageId")
                    messages = messages.map {
                        if (it.id == messageId) {
                            it.copy(body = "", deletedAt = System.currentTimeMillis(), replyTo = null, reactions = emptyList(), pinnedAt = null)
                        } else {
                            it
                        }
                    }
                    pinned = pinned.filterNot { it.id == messageId }
                }
            }
            "chat.read" -> {
                if (eventChat == chat.id) {
                    val userId = obj.optString("userId")
                    val lastReadAt = obj.optLong("lastReadAt", 0L)
                    if (userId.isNotEmpty() && lastReadAt > 0L) reads = reads + (userId to lastReadAt)
                }
            }
            "chat.refresh" -> {
                if (eventChat == chat.id || eventChat.isEmpty()) {
                    scope.launch { applyPage() }
                }
            }
            "call.incoming" -> {
                val call = obj.optJSONObject("call")?.let { parseCallInfo(it) }
                if (call != null && call.status == "active" && call.creatorId != me?.id && callInfo == null) {
                    incomingCall = call
                }
            }
            "call.joined", "call.left", "call.state" -> {
                val call = obj.optJSONObject("call")?.let { parseCallInfo(it) }
                if (call != null && callInfo?.id == call.id) callInfo = call
            }
            "call.ended", "call.cancelled" -> {
                val callId = obj.optString("callId")
                if (callInfo != null && (callId.isEmpty() || callInfo?.id == callId)) callInfo = null
                if (incomingCall != null && (callId.isEmpty() || incomingCall?.id == callId)) incomingCall = null
            }
        }
    }

    fun loadOlder() {
        if (loadingOlder || !hasMore) return
        val oldest = messages.firstOrNull { !it.id.startsWith("local-") } ?: return
        loadingOlder = true
        scope.launch {
            applyPage(before = oldest.id)
            loadingOlder = false
        }
    }

    fun postSent(sent: ChatMessage, clientId: String? = null) {
        val withoutTemp = if (clientId != null) {
            messages.filterNot { it.clientId == clientId && it.id.startsWith("local-") }
        } else messages
        messages = (withoutTemp.filterNot { it.id == sent.id } + sent).sortedBy { it.createdAt }
    }

    fun send() {
        val text = draft.trim()
        if (text.isEmpty() || sending || readOnly) return
        val clientId = UUID.randomUUID().toString()
        val replyId = replyTo?.id
        val replyMsg = replyTo
        draft = ""
        replyTo = null
        sending = true
        val temp = ChatMessage(
            id = "local-$clientId",
            chatId = chat.id,
            senderId = me?.id ?: "",
            senderName = me?.displayName?.takeIf { it.isNotBlank() } ?: t.you,
            body = text,
            kind = "text",
            media = null,
            createdAt = System.currentTimeMillis(),
            editedAt = null,
            deletedAt = null,
            replyTo = replyMsg?.let {
                com.fchat.mobile.data.ChatReply(
                    id = it.id,
                    senderName = it.senderName,
                    body = messagePreviewText(it, t),
                    kind = it.kind,
                    deleted = it.deletedAt != null,
                )
            },
            reactions = emptyList(),
            pinnedAt = null,
            clientId = clientId,
            forwardedFromId = null,
            preview = null,
            poll = null,
            pending = true,
        )
        messages = messages + temp
        scope.launch {
            try {
                val sent = FcApi.sendMessage(token, chat.id, text, clientId, replyId)
                postSent(sent, clientId)
            } catch (e: FcException) {
                messages = messages.filterNot { it.clientId == clientId && it.id.startsWith("local-") }
                draft = text
                replyTo = replyMsg
                handleErr(e)
            } finally {
                sending = false
            }
        }
    }

    fun sendBytes(kind: String, bytes: ByteArray, mimeType: String, fileName: String, durationMs: Long?, body: String = "") {
        if (readOnly) return
        val replyId = replyTo?.id
        val clientId = UUID.randomUUID().toString()
        uploading = true
        scope.launch {
            try {
                val mediaId = FcApi.uploadMedia(token, kind, bytes, mimeType, fileName, durationMs)
                val sent = FcApi.sendMediaMessage(token, chat.id, kind, mediaId, body, clientId, replyId)
                postSent(sent)
                replyTo = null
            } catch (e: FcException) {
                handleErr(e)
            } catch (e: Exception) {
                onToast(t.uploadFailed)
            } finally {
                uploading = false
            }
        }
    }

    fun startRecording(): Boolean {
        if (readOnly) return false
        if (recorder.isRecording) return true
        val audioOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!audioOk) return false
        if (recModeVideo) {
            val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (!camOk) return false
            val ok = recorder.startVideoNote(videoSurface)
            if (!ok) onToast(t.cameraError)
            if (ok) {
                recState = 1
                recPaused = false
                recElapsed = 0L
            }
            return ok
        }
        val ok = recorder.startVoice()
        if (!ok) onToast(t.voiceLater)
        if (ok) {
            recState = 1
            recPaused = false
            recElapsed = 0L
        }
        return ok
    }

    fun cancelRecording() {
        recorder.cancel()
        recState = 0
        recPaused = false
        recElapsed = 0L
    }

    fun finishRecording() {
        if (recState == 0) return
        val wasVideo = recModeVideo
        val duration = recorder.elapsedMs().coerceAtLeast(300L)
        recState = 0
        recPaused = false
        recElapsed = 0L
        val bytes = recorder.stop()
        if (bytes == null || bytes.isEmpty()) {
            onToast(t.voiceLater)
            return
        }
        if (wasVideo) {
            sendBytes("video_note", bytes, "video/mp4", "video_note.mp4", duration)
        } else {
            sendBytes("voice", bytes, "audio/mp4", "voice.m4a", duration)
        }
    }

    LaunchedEffect(recState) {
        while (recState != 0) {
            recElapsed = recorder.elapsedMs()
            delay(100)
            if (recState != 0 && recModeVideo && recElapsed >= 60000L) {
                finishRecording()
                break
            }
        }
    }

    val audioPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) onToast(t.micPermission)
    }
    val cameraPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) onToast(t.cameraPermission)
    }

    var pickKind by remember { mutableStateOf("file") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val picked = readPickedMedia(context, uri, pickKind) ?: return@launch
            sendBytes(picked.kind, picked.bytes, picked.mimeType, picked.fileName, picked.durationMs)
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        if (readOnly || message.deletedAt != null || message.id.startsWith("local-")) return
        menuMessage = null
        scope.launch {
            try {
                replaceMessage(FcApi.reactMessage(token, message.id, emoji))
            } catch (e: FcException) {
                if (e.serverMessage.contains("emoji", true) || e.status == 400) {
                    onToast(t.reactionNotSupported)
                } else {
                    handleErr(e)
                }
            }
        }
    }

    fun togglePinMessage(message: ChatMessage) {
        if (readOnly || message.deletedAt != null) return
        menuMessage = null
        val next = message.pinnedAt == null
        scope.launch {
            try {
                val updated = FcApi.setMessagePinned(token, message.id, next)
                replaceMessage(updated)
                if (next) {
                    pinned = (pinned.filterNot { it.id == updated.id } + updated)
                } else {
                    pinned = pinned.filterNot { it.id == updated.id }
                }
                onToast(t.chatUpdated)
            } catch (e: FcException) {
                handleErr(e)
            }
        }
    }

    fun removeMessage(message: ChatMessage) {
        if (readOnly || message.deletedAt != null) return
        menuMessage = null
        scope.launch {
            try {
                FcApi.deleteMessage(token, message.id)
                messages = messages.map {
                    if (it.id == message.id) {
                        it.copy(body = "", deletedAt = System.currentTimeMillis(), replyTo = null, reactions = emptyList(), pinnedAt = null)
                    } else {
                        it
                    }
                }
                pinned = pinned.filterNot { it.id == message.id }
            } catch (e: FcException) {
                handleErr(e)
            }
        }
    }

    fun doForward(targets: List<ChatItem>) {
        val sources = forwardTargets ?: return
        if (sources.isEmpty() || targets.isEmpty() || dialogBusy) return
        dialogBusy = true
        scope.launch {
            try {
                FcApi.forwardMessages(token, sources.map { it.id }, targets.map { it.id })
                onToast(t.forward)
                forwardTargets = null
                selecting = false
                selectedIds = emptySet()
            } catch (e: FcException) {
                handleErr(e)
            } finally {
                dialogBusy = false
            }
        }
    }

    fun deleteSelected() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) return
        scope.launch {
            try {
                FcApi.bulkDeleteMessages(token, ids)
                messages = messages.map {
                    if (ids.contains(it.id)) it.copy(body = "", deletedAt = System.currentTimeMillis(), replyTo = null, reactions = emptyList(), pinnedAt = null) else it
                }
                selectedIds = emptySet()
                selecting = false
            } catch (e: FcException) {
                handleErr(e)
            }
        }
    }

    fun beginCall(kind: String) {
        if (callInfo != null) return
        scope.launch {
            try {
                val started = FcApi.startCall(token, chatId = currentChat.id, kind = kind)
                val joined = runCatching { FcApi.joinCall(token, started.id) }.getOrDefault(started)
                callInfo = joined
            } catch (e: FcException) {
                handleErr(e)
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            menuMessage != null -> menuMessage = null
            dotsMenuOpen -> dotsMenuOpen = false
            viewerMessage != null -> viewerMessage = null
            forwardTargets != null -> if (!dialogBusy) forwardTargets = null
            editingMessage != null -> editingMessage = null
            pollOpen -> pollOpen = false
            contactsOpen -> contactsOpen = false
            infoOpen -> infoOpen = false
            selecting -> { selecting = false; selectedIds = emptySet() }
            searchOpen -> { searchOpen = false; searchQuery = "" }
            recState != 0 -> cancelRecording()
            else -> onBack()
        }
    }

    val visibleMessages = if (searchOpen && searchQuery.isNotBlank()) {
        messages.filter { !it.deletedAtAndBlank() && (it.body.contains(searchQuery, true) || it.senderName.contains(searchQuery, true)) }
    } else messages

    Box(Modifier.fillMaxSize()) {
        ChatBackground(Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
        ) {
            // Header.
            Row(
                modifier = Modifier.fillMaxWidth().height(62.dp).padding(start = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ConversationIconButton(R.drawable.ic_chevron_left, ChatColors.Text, 26.dp, onClick = onBack)
                Box(Modifier.clip(CircleShape).clickable { infoOpen = true }) {
                    ChatAvatar(currentChat, 40.dp)
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { infoOpen = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = currentChat.name.ifBlank { "FChat" },
                            color = ChatColors.Text,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = font,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (currentChat.kind == "fchat") {
                            Spacer(Modifier.width(5.dp))
                            VerifiedBadge()
                        }
                    }
                    val subtitle = conversationSubtitle(currentChat, t)
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            color = ChatColors.Preview,
                            fontSize = 11.sp,
                            fontFamily = font,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (currentChat.kind != "fchat" && currentChat.kind != "saved") {
                    ConversationIconButton(R.drawable.ic_call, ChatColors.Time, 19.dp) { beginCall("voice") }
                    ConversationIconButton(R.drawable.ic_video, ChatColors.Time, 21.dp) { beginCall("video") }
                }
                ConversationIconButton(R.drawable.ic_search, ChatColors.Text, 20.dp) {
                    searchOpen = !searchOpen
                    if (!searchOpen) searchQuery = ""
                }
                Box(
                    modifier = Modifier
                        .onGloballyPositioned { dotsAnchor = it.positionInWindow() + Offset(it.size.width.toFloat(), it.size.height.toFloat()) },
                    contentAlignment = Alignment.Center,
                ) {
                    ConversationIconButton(R.drawable.ic_dots, ChatColors.Text, 21.dp) {
                        menuAnchor = dotsAnchor
                        dotsMenuOpen = true
                    }
                }
            }

            if (searchOpen) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = t.searchHint,
                        modifier = Modifier.weight(1f),
                    )
                    ConversationIconButton(R.drawable.ic_close, ChatColors.Preview, 16.dp) {
                        searchOpen = false
                        searchQuery = ""
                    }
                }
            }

            if (selecting) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ConversationIconButton(R.drawable.ic_close, ChatColors.Text, 17.dp) {
                        selecting = false
                        selectedIds = emptySet()
                    }
                    Text(
                        text = "${selectedIds.size} ${t.selected}",
                        color = ChatColors.Text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = font,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = t.selectAll,
                        color = ChatColors.Accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = font,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            selectedIds = messages.filter { !it.id.startsWith("local-") && it.deletedAt == null }.map { it.id }.toSet()
                        }.padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                    ConversationIconButton(R.drawable.ic_forward, ChatColors.Text, 19.dp) {
                        forwardTargets = messages.filter { selectedIds.contains(it.id) }
                    }
                    ConversationIconButton(R.drawable.ic_trash, ChatColors.Danger, 19.dp) { deleteSelected() }
                }
            }

            // Pinned message banner.
            val topPinned = if (pinnedHidden) null else pinned.firstOrNull { it.deletedAt == null }
            if (topPinned != null) {
                PinnedBanner(
                    message = topPinned,
                    t = t,
                    font = font,
                    onClose = { pinnedHidden = true },
                )
            }

            // Messages.
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && messages.isEmpty() -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ChatSpinner(color = ChatColors.Accent, size = 28.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(t.loading, color = ChatColors.Faint, fontSize = 13.sp, fontFamily = font)
                    }

                    loadError != null && messages.isEmpty() -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = loadError ?: t.loadFailed,
                            color = ChatColors.Faint,
                            fontSize = 13.sp,
                            fontFamily = font,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        GlassButton(
                            text = t.retry,
                            primary = true,
                            enabled = true,
                            busy = false,
                            onClick = { scope.launch { loading = true; applyPage(); loading = false } },
                        )
                    }

                    messages.isEmpty() && typingUsers.isEmpty() -> Text(
                        text = t.noMessagesChat,
                        color = ChatColors.Faint,
                        fontSize = 13.sp,
                        fontFamily = font,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                    )

                    visibleMessages.isEmpty() && searchOpen && searchQuery.isNotBlank() -> Text(
                        text = t.noResults,
                        color = ChatColors.Faint,
                        fontSize = 13.sp,
                        fontFamily = font,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (hasMore && !(searchOpen && searchQuery.isNotBlank())) {
                            item(key = "older") {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (loadingOlder) t.loading else t.loadOlder,
                                        color = ChatColors.Accent,
                                        fontSize = 12.sp,
                                        fontFamily = font,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable(enabled = !loadingOlder) { loadOlder() }
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                        itemsIndexed(visibleMessages, key = { _, item -> item.id }) { index, message ->
                            val mine = message.senderId == me?.id && !message.id.startsWith("local-") ||
                                message.id.startsWith("local-")
                            val prev = visibleMessages.getOrNull(index - 1)
                            val sameSender = prev != null && prev.senderId == message.senderId &&
                                message.createdAt - prev.createdAt < 5 * 60_000
                            val showHeader = !mine && !sameSender
                            val read = when {
                                !mine -> false
                                currentChat.kind == "direct" -> {
                                    val peerId = currentChat.peer?.id
                                    val peerRead = peerId?.let { reads[it] } ?: currentChat.peer?.lastReadAt
                                    peerRead != null && peerRead >= message.createdAt
                                }
                                currentChat.kind == "group" -> reads.any { (id, at) -> id != me?.id && at >= message.createdAt }
                                else -> false
                            }
                            val avatarUrl = if (currentChat.kind == "direct") currentChat.peer?.avatarUrl else null
                            MessageRow(
                                message = message,
                                mine = mine,
                                showHeader = showHeader,
                                showAvatar = !mine,
                                avatarUrl = avatarUrl,
                                read = read,
                                t = t,
                                font = font,
                                selecting = selecting,
                                selected = selectedIds.contains(message.id),
                                onToggleSelect = {
                                    selectedIds = if (selectedIds.contains(message.id)) selectedIds - message.id else selectedIds + message.id
                                },
                                onLongPress = { anchor ->
                                    if (selecting) {
                                        selectedIds = if (selectedIds.contains(message.id)) selectedIds - message.id else selectedIds + message.id
                                    } else {
                                        menuAnchor = anchor
                                        menuMessage = message
                                    }
                                },
                                onOpenMedia = { viewerMessage = message },
                                onVote = { optionIds ->
                                    val pollId = message.poll?.id
                                    if (pollId != null && pollId.isNotBlank()) {
                                        scope.launch {
                                            try {
                                                replaceMessage(FcApi.votePoll(token, pollId, optionIds))
                                            } catch (e: FcException) {
                                                handleErr(e)
                                            }
                                        }
                                    }
                                },
                                onToggleReaction = { emoji -> toggleReaction(message, emoji) },
                            )
                        }
                        if (typingUsers.isNotEmpty()) {
                            item(key = "typing") {
                                TypingIndicator(typingUsers.values.map { it.first }, t, font)
                            }
                        }
                    }
                }
            }

            // Reply preview, panels and composer.
            Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 8.dp)) {
                if (replyTo != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xE61A2040))
                            .border(1.dp, Color(0x338C78FF), RoundedCornerShape(12.dp))
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .width(2.5.dp)
                                .height(26.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(ChatColors.Accent),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${t.replyingTo} ${replyTo?.senderName ?: ""}",
                                color = ChatColors.Accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = font,
                            )
                            Text(
                                text = replyTo?.let { messagePreviewText(it, t) } ?: "",
                                color = ChatColors.Preview,
                                fontSize = 11.5.sp,
                                fontFamily = font,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        ConversationIconButton(R.drawable.ic_close, ChatColors.Preview, 15.dp, onClick = { replyTo = null })
                    }
                }
                if (recModeVideo && recState != 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 6.dp)
                            .size(104.dp)
                            .clip(RoundedCornerShape(52.dp))
                            .background(Color(0xFF0B0F22))
                            .border(2.dp, ChatColors.Accent, RoundedCornerShape(52.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceView(ctx).apply {
                                    holder.addCallback(object : android.view.SurfaceHolder.Callback {
                                        override fun surfaceCreated(holder: android.view.SurfaceHolder) {
                                            videoSurface = holder.surface
                                        }
                                        override fun surfaceChanged(holder: android.view.SurfaceHolder, format: Int, width: Int, height: Int) {}
                                        override fun surfaceDestroyed(holder: android.view.SurfaceHolder) {
                                            videoSurface = null
                                        }
                                    })
                                }
                            },
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    }
                }
                if (recModeVideo && recState == 0) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFF5D7A)),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(text = t.voiceModeVideo, color = ChatColors.Preview, fontSize = 11.sp, fontFamily = font)
                    }
                }
                if (attachPanel && !readOnly) {
                    AttachmentPanel(t = t, font = font, readOnly = readOnly) { key ->
                        attachPanel = false
                        when (key) {
                            "photo" -> { pickKind = "photo"; picker.launch("image/*") }
                            "file" -> { pickKind = "file"; picker.launch("*/*") }
                            "music" -> { pickKind = "music"; picker.launch("audio/*") }
                            "poll" -> pollOpen = true
                            "contact" -> contactsOpen = true
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                if (emojiPanel && !readOnly) {
                    EmojiPickerPanel(
                        title = "Emoji",
                        font = font,
                        height = 230.dp,
                        onClose = { emojiPanel = false },
                        onPick = { emoji -> draft = draft + emoji },
                    )
                    Spacer(Modifier.height(4.dp))
                }
                if (recState != 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .glassSurface(22.dp, borderAlpha = 0.26f)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val blink = rememberInfiniteTransition(label = "recBlink")
                        val dotAlpha by blink.animateFloat(
                            initialValue = 0.3f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
                            label = "recDot",
                        )
                        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF4D6A).copy(alpha = if (recPaused) 0.4f else dotAlpha)))
                        Text(
                            text = durationText(recElapsed),
                            color = ChatColors.Text,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = font,
                        )
                        if (recPaused) {
                            Text(text = t.voicePaused, color = ChatColors.Preview, fontSize = 11.5.sp, fontFamily = font)
                        }
                        Text(
                            text = if (recState == 2) t.voiceLocked else t.voiceHoldHint,
                            color = ChatColors.Preview,
                            fontSize = 11.sp,
                            fontFamily = font,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (recState == 2) {
                            ConversationIconButton(
                                if (recPaused) R.drawable.ic_play else R.drawable.ic_plus,
                                ChatColors.Text,
                                15.dp,
                            ) {
                                if (recPaused) {
                                    recorder.resume()
                                    recPaused = false
                                } else {
                                    recorder.pause()
                                    recPaused = true
                                }
                            }
                            ConversationIconButton(R.drawable.ic_close, ChatColors.Danger, 15.dp) { cancelRecording() }
                            ConversationIconButton(R.drawable.ic_send, ChatColors.Accent, 17.dp) { finishRecording() }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC151A36))
                                .border(1.dp, Color(0x2EFFFFFF), CircleShape)
                                .clickable(enabled = !readOnly) {
                                    attachPanel = !attachPanel
                                    emojiPanel = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_plus),
                                contentDescription = t.attach,
                                modifier = Modifier.size(20.dp),
                                colorFilter = ColorFilter.tint(ChatColors.Text),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .glassSurface(22.dp, borderAlpha = 0.22f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f).padding(start = 14.dp, top = 10.dp, bottom = 10.dp)) {
                                if (draft.isEmpty()) {
                                    Text(
                                        text = if (readOnly) t.chatReadOnly else t.typeMessage,
                                        color = ChatColors.Faint,
                                        fontSize = 13.5.sp,
                                        fontFamily = font,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = draft,
                                    onValueChange = { value ->
                                        draft = value
                                        if (!readOnly && value.isNotBlank()) {
                                            val now = System.currentTimeMillis()
                                            if (now - typingClock[0] > 2500L) {
                                                typingClock[0] = now
                                                realtime?.sendTyping(chat.id)
                                            }
                                        }
                                    },
                                    enabled = !readOnly,
                                    readOnly = readOnly,
                                    textStyle = TextStyle(color = ChatColors.Text, fontSize = 13.5.sp, fontFamily = font),
                                    cursorBrush = SolidColor(ChatColors.Accent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(onSend = { send() }),
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            ConversationIconButton(R.drawable.ic_smile, if (emojiPanel) ChatColors.Accent else ChatColors.Preview, 19.dp) {
                                emojiPanel = !emojiPanel
                                attachPanel = false
                            }
                            ConversationIconButton(R.drawable.ic_paperclip, ChatColors.Preview, 18.dp) {
                                if (readOnly) onToast(t.chatReadOnly) else {
                                    pickKind = "file"
                                    picker.launch("*/*")
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        if (draft.isNotBlank() && !readOnly) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Color(0xFF9A5CFF), Color(0xFF5B6BFF))), CircleShape)
                                    .clickable(enabled = !sending, onClick = { send() }),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (sending) {
                                    ChatSpinner(color = Color.White, size = 18.dp)
                                } else {
                                    Image(
                                        painter = painterResource(R.drawable.ic_send),
                                        contentDescription = t.sendMessage,
                                        modifier = Modifier.size(18.dp),
                                        colorFilter = ColorFilter.tint(Color.White),
                                    )
                                }
                            }
                        } else {
                            val pulse = rememberInfiniteTransition(label = "micPulse")
                            val micScale by pulse.animateFloat(
                                initialValue = 0.92f,
                                targetValue = 1.08f,
                                animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
                                label = "micScale",
                            )
                            Box(
                                modifier = Modifier
                                    .size(if (recState != 0) 46.dp else 42.dp)
                                    .then(
                                        if (recState == 1 || recState == 2) {
                                            Modifier.graphicsLayer { scaleX = micScale; scaleY = micScale }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        if (recState != 0) Brush.linearGradient(listOf(Color(0xFFFF4D6A), Color(0xFFD63F7A)))
                                        else Brush.linearGradient(listOf(Color(0xFF9A5CFF), Color(0xFF5B6BFF))),
                                        CircleShape,
                                    )
                                    .then(
                                        if (readOnly) Modifier else Modifier.pointerInput(chat.id) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val pressAt = System.currentTimeMillis()
                                                if (recorder.isRecording) return@awaitEachGesture
                                                val started = startRecording()
                                                if (!started) {
                                                    // Ask for the missing permission on a tap.
                                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                                        audioPerm.launch(Manifest.permission.RECORD_AUDIO)
                                                    } else if (recModeVideo) {
                                                        cameraPerm.launch(Manifest.permission.CAMERA)
                                                    }
                                                    return@awaitEachGesture
                                                }
                                                var locked = false
                                                var cancelled = false
                                                var moved = false
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                    val dx = change.position.x - down.position.x
                                                    val dy = change.position.y - down.position.y
                                                    if (abs(dx) > 24f || abs(dy) > 24f) moved = true
                                                    if (!locked) {
                                                        if (recState == 1 && dx < -140f) {
                                                            cancelled = true
                                                            cancelRecording()
                                                            break
                                                        }
                                                        if (recState == 1 && dy < -90f) {
                                                            locked = true
                                                            recState = 2
                                                        }
                                                    }
                                                    if (!change.pressed) break
                                                }
                                                if (recState != 0) {
                                                    val quick = !locked && !cancelled && !moved &&
                                                        System.currentTimeMillis() - pressAt < 280
                                                    if (quick) {
                                                        cancelRecording()
                                                        recModeVideo = !recModeVideo
                                                    } else if (!locked) {
                                                        finishRecording()
                                                    }
                                                }
                                            }
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (uploading) {
                                    ChatSpinner(color = Color.White, size = 18.dp)
                                } else {
                                    Image(
                                        painter = painterResource(if (recModeVideo) R.drawable.ic_video else R.drawable.ic_mic),
                                        contentDescription = if (recModeVideo) t.voiceModeVideo else t.voiceModeVoice,
                                        modifier = Modifier.size(19.dp),
                                        colorFilter = ColorFilter.tint(Color.White),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Wide anchored message context menu.
        val selectedMenu = menuMessage
        if (selectedMenu != null) {
            val mine = selectedMenu.senderId == me?.id && !selectedMenu.id.startsWith("local-")
            val canModerate = currentChat.kind == "group" && (currentChat.isOwner || currentChat.role == "admin") ||
                currentChat.kind == "channel" && currentChat.isOwner
            AnchoredPopup(anchor = menuAnchor, onDismiss = { menuMessage = null }) { dismiss ->
                WideMessageMenu(
                    message = selectedMenu,
                    mine = mine,
                    canDelete = !readOnly && !selectedMenu.id.startsWith("local-") &&
                        (mine || canModerate),
                    canPin = !readOnly && selectedMenu.deletedAt == null && !selectedMenu.id.startsWith("local-"),
                    readOnly = readOnly,
                    t = t,
                    font = font,
                    onReact = { emoji -> toggleReaction(selectedMenu, emoji) },
                    onReply = { replyTo = selectedMenu; dismiss() },
                    onCopy = {
                        clipboard.setText(AnnotatedString(selectedMenu.body))
                        dismiss()
                        onToast(t.copied)
                    },
                    onForward = { forwardTargets = listOf(selectedMenu); dismiss() },
                    onPin = { togglePinMessage(selectedMenu) },
                    onEdit = if (mine && selectedMenu.deletedAt == null && !selectedMenu.id.startsWith("local-")) {
                        {
                            menuMessage = null
                            editingMessage = selectedMenu
                        }
                    } else null,
                    onReport = if (!readOnly && !mine && !selectedMenu.id.startsWith("local-")) {
                        {
                            dismiss()
                            scope.launch {
                                try {
                                    FcApi.reportContent(token, "message", selectedMenu.id)
                                    onToast(t.reported)
                                } catch (e: FcException) {
                                    handleErr(e)
                                }
                            }
                        }
                    } else null,
                    onDelete = if (!readOnly && selectedMenu.deletedAt == null && !selectedMenu.id.startsWith("local-") &&
                        (mine || canModerate || selectedMenu.senderId == me?.id)
                    ) {
                        { removeMessage(selectedMenu) }
                    } else null,
                    onSelect = {
                        dismiss()
                        selecting = true
                        selectedIds = setOf(selectedMenu.id)
                    },
                )
            }
        }

        // Top-right dots menu in the same wide style, anchored at the button.
        if (dotsMenuOpen) {
            AnchoredPopup(anchor = menuAnchor, onDismiss = { dotsMenuOpen = false }) { dismiss ->
                WideMenuCard {
                    WideMenuRow(R.drawable.ic_chat_bubble, t.chatInfo, font) {
                        dismiss()
                        infoOpen = true
                    }
                    WideMenuRow(R.drawable.ic_search, t.searchInChat, font) {
                        dismiss()
                        searchOpen = true
                    }
                    if (currentChat.kind != "fchat") {
                        WideMenuRow(if (currentChat.muted) R.drawable.ic_bell else R.drawable.ic_bell_off, if (currentChat.muted) t.unmute else t.mute, font) {
                            dismiss()
                            scope.launch {
                                try {
                                    val updated = FcApi.setChatMuted(token, currentChat.id, !currentChat.muted)
                                    currentChat = updated
                                    onChatUpdated(updated)
                                } catch (e: FcException) {
                                    handleErr(e)
                                }
                            }
                        }
                        WideMenuRow(R.drawable.ic_check_double, t.select, font) {
                            dismiss()
                            selecting = true
                            selectedIds = emptySet()
                        }
                    }
                }
            }
        }
    }

    // Overlays.
    if (infoOpen) {
        ChatInfoPanel(
            token = token,
            chat = currentChat,
            me = me,
            t = t,
            font = font,
            onDismiss = { infoOpen = false },
            onChatUpdated = { updated ->
                currentChat = updated
                onChatUpdated(updated)
            },
            onStartCall = { kind ->
                infoOpen = false
                beginCall(kind)
            },
            onSearch = {
                infoOpen = false
                searchOpen = true
            },
            onToast = onToast,
            onRemoved = {
                infoOpen = false
                onLeft()
            },
        )
    }

    val viewing = viewerMessage
    if (viewing != null) {
        MediaViewer(
            message = viewing,
            mine = viewing.senderId == me?.id,
            chatName = currentChat.name,
            t = t,
            font = font,
            onDismiss = { viewerMessage = null },
            onEditCaption = { value ->
                scope.launch {
                    try {
                        val updated = FcApi.editMessage(token, viewing.id, value)
                        replaceMessage(updated)
                        viewerMessage = updated
                        onToast(t.chatUpdated)
                    } catch (e: FcException) {
                        handleErr(e)
                    }
                }
            },
            onToast = onToast,
        )
    }

    val forwarding = forwardTargets
    if (forwarding != null) {
        ForwardDialog(
            chats = chats,
            t = t,
            font = font,
            busy = dialogBusy,
            onDismiss = { if (!dialogBusy) forwardTargets = null },
            onForward = { targets -> doForward(targets) },
        )
    }

    val editing = editingMessage
    if (editing != null) {
        EditMessageDialog(
            initial = editing.body,
            title = if (editing.kind == "text") t.editMessage else t.editCaption,
            t = t,
            font = font,
            busy = dialogBusy,
            onDismiss = { if (!dialogBusy) editingMessage = null },
            onSave = { value ->
                if (dialogBusy) return@EditMessageDialog
                dialogBusy = true
                scope.launch {
                    try {
                        val updated = FcApi.editMessage(token, editing.id, value)
                        replaceMessage(updated)
                        editingMessage = null
                        onToast(t.chatUpdated)
                    } catch (e: FcException) {
                        handleErr(e)
                    } finally {
                        dialogBusy = false
                    }
                }
            },
        )
    }

    if (pollOpen) {
        PollDialog(
            t = t,
            font = font,
            busy = dialogBusy,
            onDismiss = { if (!dialogBusy) pollOpen = false },
            onCreate = { question, options, anonymous, multiple ->
                if (dialogBusy) return@PollDialog
                dialogBusy = true
                scope.launch {
                    try {
                        val sent = FcApi.createPoll(token, chat.id, question, options, anonymous, multiple)
                        messages = (messages.filterNot { it.id == sent.id } + sent).sortedBy { it.createdAt }
                        pollOpen = false
                    } catch (e: FcException) {
                        handleErr(e)
                    } finally {
                        dialogBusy = false
                    }
                }
            },
        )
    }

    if (contactsOpen) {
        ContactPickerDialog(
            token = token,
            t = t,
            font = font,
            onDismiss = { contactsOpen = false },
            onPick = { name, username ->
                contactsOpen = false
                draft = if (username.isNullOrBlank()) "\uD83D\uDC64 $name" else "\uD83D\uDC64 $name (@$username)"
                send()
            },
        )
    }

    val activeCall = callInfo
    if (activeCall != null) {
        CallOverlay(
            token = token,
            initial = activeCall,
            me = me,
            realtime = realtime,
            t = t,
            font = font,
            chatName = currentChat.name,
            onEnded = { callInfo = null },
            onToast = onToast,
        )
    }

    val ringing = incomingCall
    if (ringing != null && activeCall == null) {
        IncomingCallCard(
            call = ringing,
            t = t,
            font = font,
            onDecline = {
                scope.launch {
                    runCatching { FcApi.leaveCall(token, ringing.id) }
                    incomingCall = null
                }
            },
            onAccept = {
                scope.launch {
                    try {
                        val joined = FcApi.joinCall(token, ringing.id)
                        incomingCall = null
                        callInfo = joined
                    } catch (e: FcException) {
                        handleErr(e)
                    }
                }
            },
        )
    }
}

private fun ChatMessage.deletedAtAndBlank(): Boolean = deletedAt != null && body.isBlank()

@Composable
internal fun ConversationIconButton(
    iconRes: Int,
    tint: Color,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(size),
            colorFilter = ColorFilter.tint(tint),
        )
    }
}

@Composable
private fun VerifiedBadge() {
    Box(
        modifier = Modifier.size(15.dp).clip(CircleShape).background(Color(0xFF3D9CFF)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            modifier = Modifier.size(9.dp),
            colorFilter = ColorFilter.tint(Color.White),
        )
    }
}

@Composable
private fun PinnedBanner(
    message: ChatMessage,
    t: ChatStrings,
    font: FontFamily,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ChatColorsVertical())
            .border(1.dp, Color(0x338C78FF), RoundedCornerShape(14.dp))
            .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF9B7BFF)),
        )
        Spacer(Modifier.width(9.dp))
        Image(
            painter = painterResource(R.drawable.ic_pin),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            colorFilter = ColorFilter.tint(ChatColors.Accent),
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = t.pinnedMessage,
                color = ChatColors.Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = font,
            )
            Text(
                text = messagePreviewText(message, t),
                color = ChatColors.Text,
                fontSize = 12.5.sp,
                fontFamily = font,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ConversationIconButton(R.drawable.ic_close, ChatColors.Preview, 16.dp, onClick = onClose)
    }
}

private fun ChatColorsVertical(): Brush = Brush.verticalGradient(
    listOf(Color(0xF7252B54), Color(0xF7171B3A)),
)

@Composable
private fun MessageAvatar(name: String, avatarUrl: String?, size: androidx.compose.ui.unit.Dp, font: FontFamily) {
    val grad = listOf(Color(0xFF8F5BFF), Color(0xFF5A45FF))
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(grad)),
        contentAlignment = Alignment.Center,
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = initials(name),
                color = Color.White,
                fontSize = (size.value * 0.32f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = font,
            )
        }
    }
}

@Composable
private fun MessageRow(
    message: ChatMessage,
    mine: Boolean,
    showHeader: Boolean,
    showAvatar: Boolean,
    avatarUrl: String?,
    read: Boolean,
    t: ChatStrings,
    font: FontFamily,
    selecting: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onLongPress: (Offset) -> Unit,
    onOpenMedia: () -> Unit,
    onVote: (List<String>) -> Unit,
    onToggleReaction: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine && !selecting) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (selecting) {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, end = 6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) ChatColors.Accent else Color(0x331A2040))
                    .border(1.dp, Color(0x55FFFFFF), CircleShape)
                    .clickable(onClick = onToggleSelect),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Image(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        colorFilter = ColorFilter.tint(Color.White),
                    )
                }
            }
            Spacer(Modifier.width(2.dp))
        }
        if (!mine) {
            if (showAvatar) {
                MessageAvatar(message.senderName, avatarUrl, 34.dp, font)
            } else {
                Spacer(Modifier.width(34.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (mine && !selecting) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 284.dp),
        ) {
            if (!mine && showHeader) {
                Text(
                    text = message.senderName,
                    color = senderColor(message.senderId),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = font,
                    modifier = Modifier.padding(start = 6.dp, bottom = 3.dp),
                )
            }
            MessageBubble(
                message = message,
                mine = mine,
                read = read,
                t = t,
                font = font,
                selecting = selecting,
                onToggleSelect = onToggleSelect,
                onLongPress = onLongPress,
                onOpenMedia = onOpenMedia,
                onVote = onVote,
            )
            if (message.reactions.isNotEmpty() && message.deletedAt == null) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    message.reactions.forEach { reaction ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xD9151A36))
                                .border(1.dp, if (reaction.mine) Color(0x889B7BFF) else Color(0x26FFFFFF), RoundedCornerShape(999.dp))
                                .clickable { onToggleReaction(reaction.emoji) }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(text = reaction.emoji, fontSize = 13.sp)
                            Text(
                                text = reaction.count.toString(),
                                color = if (reaction.mine) ChatColors.Accent else ChatColors.Text,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = font,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    mine: Boolean,
    read: Boolean,
    t: ChatStrings,
    font: FontFamily,
    selecting: Boolean,
    onToggleSelect: () -> Unit,
    onLongPress: (Offset) -> Unit,
    onOpenMedia: () -> Unit,
    onVote: (List<String>) -> Unit,
) {
    val deleted = message.deletedAt != null
    var bubblePos by remember(message.id) { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomEnd = if (mine) 6.dp else 18.dp,
        bottomStart = if (mine) 18.dp else 6.dp,
    )
    val bgModifier = when {
        deleted -> Modifier.background(Color(0xB3151A36), shape).border(1.dp, Color(0x22FFFFFF), shape)
        mine -> Modifier.background(
            Brush.linearGradient(listOf(Color(0xFF8452FF), Color(0xFF5F5DFF), Color(0xFF3F7DFF))),
            shape,
        )
        message.kind == "sticker" -> Modifier
        else -> Modifier.background(Color(0xE61A2040), shape).border(1.dp, Color(0x26FFFFFF), shape)
    }
    Column(
        modifier = Modifier
            .clip(shape)
            .then(bgModifier)
            .onGloballyPositioned { bubblePos = it.positionInWindow() }
            .pointerInput(message.id, message.deletedAt ?: 0L, selecting) {
                detectTapGestures(
                    onTap = {
                        if (selecting) onToggleSelect()
                        else if (message.kind == "photo" || message.kind == "video" || message.kind == "video_note" ||
                            message.kind == "voice" || message.kind == "audio" || message.kind == "document" || message.kind == "sticker"
                        ) onOpenMedia()
                    },
                    onLongPress = { local -> onLongPress(bubblePos + local) },
                )
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (deleted) {
            Text(
                text = t.messageDeleted,
                color = ChatColors.Faint,
                fontSize = 13.sp,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                fontFamily = font,
            )
        } else {
            val reply = message.replyTo
            if (reply != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (mine) Color(0x33FFFFFF) else Color(0x33101328))
                        .padding(vertical = 5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(start = 4.dp, end = 7.dp)
                            .width(2.5.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (mine) Color(0xCCFFFFFF) else ChatColors.Accent),
                    )
                    Column(Modifier.padding(end = 8.dp)) {
                        Text(
                            text = reply.senderName.ifBlank { t.you },
                            color = if (mine) Color(0xFFE6DEFF) else ChatColors.Accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = font,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = reply.body.ifBlank { t.messageDeleted },
                            color = ChatColors.Preview,
                            fontSize = 11.5.sp,
                            fontFamily = font,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            MessageContent(message = message, mine = mine, t = t, font = font, onVote = onVote)
            Row(
                modifier = Modifier.align(Alignment.End).padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (message.forwardedFromId != null) {
                    Text(text = "\u27A1", color = ChatColors.Preview, fontSize = 10.sp)
                }
                if (!mine && message.senderName.isNotBlank() && message.kind != "text") {
                    // Sender name already shown above the bubble.
                }
                if (message.editedAt != null) {
                    Text(
                        text = t.edited,
                        color = if (mine) Color(0xCCE6DEFF) else ChatColors.Faint,
                        fontSize = 10.sp,
                        fontFamily = font,
                    )
                }
                Text(
                    text = messageTime(message.createdAt),
                    color = if (mine) Color(0xCCE6DEFF) else ChatColors.Faint,
                    fontSize = 10.sp,
                    fontFamily = font,
                )
                if (mine) {
                    if (message.pending) {
                        ChatSpinner(color = Color(0xCCFFFFFF), size = 10.dp)
                    } else {
                        Image(
                            painter = painterResource(if (read) R.drawable.ic_check_double else R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(width = 16.dp, height = 11.dp),
                            colorFilter = ColorFilter.tint(if (read) Color(0xFF9BE0FF) else Color(0xCCFFFFFF)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageContent(
    message: ChatMessage,
    mine: Boolean,
    t: ChatStrings,
    font: FontFamily,
    onVote: (List<String>) -> Unit,
) {
    val media = message.media
    when (message.kind) {
        "photo" -> MediaPhoto(media, t, font)
        "video", "video_note" -> MediaVideo(media, t, font)
        "voice", "audio" -> MediaAudio(media, message.kind, t, font)
        "document" -> MediaDocument(media, t, font)
        "sticker" -> MediaPhoto(media, t, font, maxWidth = 150.dp, maxHeight = 150.dp)
        "poll" -> PollContent(message.poll, t, font, onVote = onVote)
        else -> Unit
    }
    if (message.kind != "text" && message.kind != "poll" && message.body.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(
            text = message.body,
            color = Color(0xFFF5F3FF),
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontFamily = font,
        )
    }
    if (message.kind == "text" && message.body.isNotBlank()) {
        Text(
            text = message.body,
            color = Color(0xFFF5F3FF),
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
            fontFamily = font,
        )
    }
    val preview = message.preview
    if (preview != null && message.kind == "text") {
        Spacer(Modifier.height(7.dp))
        LinkPreviewCard(preview, font)
    }
}

@Composable
private fun MediaPhoto(
    media: ChatMedia?,
    t: ChatStrings,
    font: FontFamily,
    maxWidth: androidx.compose.ui.unit.Dp = 230.dp,
    maxHeight: androidx.compose.ui.unit.Dp = 190.dp,
) {
    val url = media?.url
    if (media == null || media.expired || url.isNullOrBlank()) {
        Box(
            modifier = Modifier
                .size(maxWidth, 90.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x6610142A)),
            contentAlignment = Alignment.Center,
        ) {
            Text(t.fileExpired, color = ChatColors.Faint, fontSize = 12.sp, fontFamily = font)
        }
        return
    }
    AsyncImage(
        model = com.fchat.mobile.data.MediaDownloader.absolute(url),
        contentDescription = null,
        modifier = Modifier
            .width(maxWidth)
            .height(maxHeight)
            .clip(RoundedCornerShape(12.dp)),
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun MediaVideo(media: ChatMedia?, t: ChatStrings, font: FontFamily) {
    Box(
        modifier = Modifier
            .width(230.dp)
            .height(128.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF3B2A78), Color(0xFF6952C9), Color(0xFFE08C6B), Color(0xFF34407A)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (media?.url != null && !media.expired) {
            AsyncImage(
                model = com.fchat.mobile.data.MediaDownloader.absolute(media.url),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.45f,
            )
        }
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Color(0x66FFFFFF))
                .border(1.dp, Color(0x55FFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(Color.White),
            )
        }
        Text(
            text = if (media?.expired == true) t.fileExpired else durationText(media?.durationMs),
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = font,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(7.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0x99101328))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun MediaAudio(media: ChatMedia?, kind: String, t: ChatStrings, font: FontFamily) {
    Row(
        modifier = Modifier.widthIn(max = 220.dp).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF9B6BFF), Color(0xFF5B6BFF)))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(if (kind == "audio") R.drawable.ic_music else R.drawable.ic_mic),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(Color.White),
            )
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val heights = listOf(7, 13, 9, 17, 11, 15, 8, 14, 10, 16, 9, 12, 7, 13)
            heights.forEach { h ->
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(h.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x88FFFFFF)),
                )
            }
        }
        Text(
            text = if (media?.expired == true) t.fileExpired else durationText(media?.durationMs),
            color = Color(0xFFE9E7FF),
            fontSize = 11.sp,
            fontFamily = font,
        )
    }
}

@Composable
private fun MediaDocument(media: ChatMedia?, t: ChatStrings, font: FontFamily) {
    Row(
        modifier = Modifier
            .widthIn(max = 220.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0x33FFFFFF))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF6F52E8)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_document),
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                colorFilter = ColorFilter.tint(Color.White),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = media?.fileName?.takeIf { it.isNotBlank() } ?: t.previewDocument,
                color = Color(0xFFF5F3FF),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = font,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (media?.expired == true) {
                Text(t.fileExpired, color = ChatColors.Faint, fontSize = 10.5.sp, fontFamily = font)
            }
        }
    }
}

@Composable
private fun PollContent(poll: ChatPoll?, t: ChatStrings, font: FontFamily, onVote: (List<String>) -> Unit) {
    if (poll == null) return
    var chosen by remember(poll.id, poll.options) { mutableStateOf(poll.options.filter { it.voted }.map { it.id }.toSet()) }
    val canVote = !poll.closed && poll.id.isNotBlank()
    Column {
        Text(
            text = poll.question,
            color = Color(0xFFF5F3FF),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = font,
        )
        poll.options.forEach { option ->
            val selected = chosen.contains(option.id)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 5.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) Color(0x556F52E8) else Color(0x33101328))
                    .clickable(enabled = canVote) {
                        if (poll.multipleChoice) {
                            chosen = if (selected) chosen - option.id else chosen + option.id
                        } else {
                            chosen = setOf(option.id)
                            onVote(listOf(option.id))
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = option.text,
                    color = Color(0xFFECEBFF),
                    fontSize = 12.5.sp,
                    fontFamily = font,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = option.votes.toString(),
                    color = ChatColors.Preview,
                    fontSize = 11.sp,
                    fontFamily = font,
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (poll.multipleChoice && canVote) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(ChatColors.Accent)
                        .clickable(enabled = chosen.isNotEmpty()) { onVote(chosen.toList()) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(text = t.pollCreate.replace("poll", "Vote").ifBlank { "Vote" }, color = Color.White, fontSize = 11.sp, fontFamily = font)
                }
            }
            Text(
                text = if (poll.closed) t.pollClosed else "${poll.totalVotes} ${t.pollVotes}",
                color = ChatColors.Faint,
                fontSize = 10.5.sp,
                fontFamily = font,
            )
        }
    }
}

@Composable
private fun LinkPreviewCard(preview: ChatLinkPreview, font: FontFamily) {
    val host = runCatching { android.net.Uri.parse(preview.url).host }.getOrNull()?.removePrefix("www.")
    Row(
        modifier = Modifier
            .widthIn(max = 270.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x66101328))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(12.dp))
            .padding(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (!preview.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = preview.imageUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(9.dp)),
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = preview.title?.takeIf { it.isNotBlank() } ?: host ?: preview.url,
                color = Color(0xFFF5F3FF),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = font,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!preview.description.isNullOrBlank()) {
                Text(
                    text = preview.description,
                    color = ChatColors.Preview,
                    fontSize = 11.sp,
                    fontFamily = font,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = preview.siteName?.takeIf { it.isNotBlank() } ?: host ?: "",
                    color = ChatColors.Faint,
                    fontSize = 10.5.sp,
                    fontFamily = font,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Image(
                    painter = painterResource(R.drawable.ic_external),
                    contentDescription = null,
                    modifier = Modifier.size(11.dp),
                    colorFilter = ColorFilter.tint(ChatColors.Faint),
                )
            }
        }
    }
}

@Composable
private fun TypingIndicator(names: List<String>, t: ChatStrings, font: FontFamily) {
    val label = names.firstOrNull() ?: "User"
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MessageAvatar(label, null, 30.dp, font)
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xCC151A36))
                .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            TypingDots()
            Spacer(Modifier.width(3.dp))
            Text(
                text = "$label ${t.isTyping}",
                color = ChatColors.Preview,
                fontSize = 12.sp,
                fontFamily = font,
            )
        }
    }
}

@Composable
private fun TypingDots() {
    val transition = rememberInfiniteTransition(label = "typingDots")
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (index in 0 until 3) {
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 520),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * 150),
                ),
                label = "typingDot$index",
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFB9A8FF).copy(alpha = alpha)),
            )
        }
    }
}
