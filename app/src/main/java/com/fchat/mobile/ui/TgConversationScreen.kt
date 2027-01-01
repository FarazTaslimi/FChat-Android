package com.fchat.mobile.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.CallInfo
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.ChatMessage
import com.fchat.mobile.data.ChatRecorder
import com.fchat.mobile.data.EditHistoryItem
import com.fchat.mobile.data.FChatImageLoader
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.ForumTopic
import com.fchat.mobile.data.MediaDownloader
import com.fchat.mobile.data.QuickReplyItem
import com.fchat.mobile.data.RealtimeClient
import com.fchat.mobile.data.aiSmartReplies
import com.fchat.mobile.data.aiSummarize
import com.fchat.mobile.data.aiTranslate
import com.fchat.mobile.data.bulkDeleteMessages
import com.fchat.mobile.data.closePoll
import com.fchat.mobile.data.createPoll
import com.fchat.mobile.data.createTopic
import com.fchat.mobile.data.deleteMessage
import com.fchat.mobile.data.editMessage
import com.fchat.mobile.data.exportChatText
import com.fchat.mobile.data.fetchDraft
import com.fchat.mobile.data.fetchEditHistory
import com.fchat.mobile.data.fetchMessageComments
import com.fchat.mobile.data.fetchMessages
import com.fchat.mobile.data.fetchPinnedMessages
import com.fchat.mobile.data.fetchQuickReplies
import com.fchat.mobile.data.fetchTopics
import com.fchat.mobile.data.forwardMessages
import com.fchat.mobile.data.markChatRead
import com.fchat.mobile.data.postMessageComment
import com.fchat.mobile.data.reactMessage
import com.fchat.mobile.data.reportContent
import com.fchat.mobile.data.saveDraft
import com.fchat.mobile.data.scheduleMessage
import com.fchat.mobile.data.sendBotCallback
import com.fchat.mobile.data.sendMediaMessage
import com.fchat.mobile.data.sendMessage
import com.fchat.mobile.data.setChatMuted
import com.fchat.mobile.data.setMessagePinned
import com.fchat.mobile.data.startCall
import com.fchat.mobile.data.toggleBookmark
import com.fchat.mobile.data.uploadMedia
import com.fchat.mobile.data.votePoll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private val AllowedReactions = listOf("👍", "❤️", "😂", "😮", "😢", "🔥", "👎", "🎉")
private val QuickEmojis = listOf("😀", "😂", "😍", "🥰", "😎", "🤔", "😭", "🔥", "👍", "❤️", "🎉", "🙏", "👏", "🤝", "💯", "✨")

@Composable
fun TgConversationScreen(
    token: String,
    initialChat: ChatItem,
    me: FcUser?,
    allChats: List<ChatItem>,
    onlineUsers: Set<String>,
    typingLabel: String?,
    activeCall: CallInfo?,
    realtime: RealtimeClient?,
    messageEventSignal: Pair<Long, String>?,
    onBack: () -> Unit,
    onOpenInfo: (ChatItem) -> Unit,
    onStartCall: (CallInfo) -> Unit,
    onChatsChanged: () -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val imageLoader = remember { FChatImageLoader.get(context) }

    var chat by remember(initialChat.id) { mutableStateOf(initialChat) }
    var messages by remember(initialChat.id) { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var pinnedMessages by remember(initialChat.id) { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var pinnedIndex by remember(initialChat.id) { mutableIntStateOf(0) }
    var peerLastReadAt by remember(initialChat.id) { mutableLongStateOf(initialChat.peer?.lastReadAt ?: 0L) }
    var hasMore by remember(initialChat.id) { mutableStateOf(false) }
    var loading by remember(initialChat.id) { mutableStateOf(true) }
    var scrollToBottomPending by remember(initialChat.id) { mutableStateOf(true) }

    // Forum topics
    var topics by remember(initialChat.id) { mutableStateOf<List<ForumTopic>>(emptyList()) }
    var activeTopicId by remember(initialChat.id) { mutableStateOf<String?>(null) }
    var showNewTopicDialog by remember { mutableStateOf(false) }

    // Composer
    var draft by remember(initialChat.id) { mutableStateOf("") }
    var replyTarget by remember(initialChat.id) { mutableStateOf<ChatMessage?>(null) }
    var editTarget by remember(initialChat.id) { mutableStateOf<ChatMessage?>(null) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showQuickRepliesDialog by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var lastTypingSent by remember { mutableLongStateOf(0L) }
    var uploading by remember { mutableStateOf(false) }
    var smartReplies by remember { mutableStateOf<List<String>>(emptyList()) }

    // Voice recording
    val recorder = remember { ChatRecorder(context) }
    var recording by remember { mutableStateOf(false) }
    var recordElapsed by remember { mutableLongStateOf(0L) }

    // Voice playback
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    // Action menus & modals
    var actionMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var forwardTargets by remember { mutableStateOf<List<String>?>(null) }
    var viewerPhotoUrl by remember { mutableStateOf<String?>(null) }
    var infoModalTitle by remember { mutableStateOf<String?>(null) }
    var infoModalBody by remember { mutableStateOf<String?>(null) }
    var commentsForMsg by remember { mutableStateOf<ChatMessage?>(null) }

    val canWrite = when (chat.kind) {
        "fchat" -> false
        "channel" -> chat.isOwner
        else -> true
    }

    val recordPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (recorder.startVoice()) {
                recording = true
                recordElapsed = 0L
            } else {
                onToast("Could not start microphone")
            }
        } else {
            onToast("Microphone permission required")
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                uploading = true
                try {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val name = queryFileName(context, uri) ?: "photo.jpg"
                    val mediaId = FcApi.uploadMedia(token, "photo", bytes, mime, name)
                    val cid = UUID.randomUUID().toString()
                    val msg = FcApi.sendMediaMessage(token, chat.id, "photo", mediaId, draft.trim(), cid, replyTarget?.id)
                    messages = messages + msg
                    draft = ""
                    replyTarget = null
                    onChatsChanged()
                } catch (e: FcException) {
                    onToast(e.serverMessage)
                } finally {
                    uploading = false
                }
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                uploading = true
                try {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    val name = queryFileName(context, uri) ?: "document.bin"
                    val mediaId = FcApi.uploadMedia(token, "document", bytes, mime, name)
                    val cid = UUID.randomUUID().toString()
                    val msg = FcApi.sendMediaMessage(token, chat.id, "document", mediaId, draft.trim(), cid, replyTarget?.id)
                    messages = messages + msg
                    draft = ""
                    replyTarget = null
                    onChatsChanged()
                } catch (e: FcException) {
                    onToast(e.serverMessage)
                } finally {
                    uploading = false
                }
            }
        }
    }

    fun stopPlayback() {
        runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
        mediaPlayer = null
        playingMessageId = null
    }

    fun toggleVoicePlay(msg: ChatMessage) {
        val url = msg.media?.url ?: return
        if (playingMessageId == msg.id) {
            stopPlayback()
            return
        }
        stopPlayback()
        scope.launch {
            val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { MediaDownloader.fetch(url) }
            if (bytes == null) { onToast("Could not load voice message"); return@launch }
            val temp = java.io.File(context.cacheDir, "play_${msg.id}.m4a")
            runCatching {
                temp.writeBytes(bytes)
                val mp = MediaPlayer().apply {
                    setDataSource(temp.absolutePath)
                    prepare()
                    setOnCompletionListener { stopPlayback(); temp.delete() }
                    start()
                }
                mediaPlayer = mp
                playingMessageId = msg.id
            }.onFailure {
                onToast("Playback failed")
            }
        }
    }

    suspend fun reloadMessages() {
        try {
            val page = FcApi.fetchMessages(token, chat.id, limit = 50, topicId = activeTopicId)
            chat = page.chat
            messages = page.messages
            hasMore = page.hasMore
            val peerId = page.chat.peer?.id
            if (peerId != null) {
                page.reads.firstOrNull { it.userId == peerId }?.let { peerLastReadAt = it.lastReadAt }
            }
            loading = false
            if (chat.kind == "fchat" || me?.hasPassword == true) {
                scope.launch { runCatching { FcApi.markChatRead(token, chat.id) } }
            }
        } catch (e: FcException) {
            onToast(e.serverMessage)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(initialChat.id, activeTopicId) {
        loading = true
        scrollToBottomPending = true
        reloadMessages()
        if (me?.hasPassword == true && chat.kind != "fchat") {
            runCatching { pinnedMessages = FcApi.fetchPinnedMessages(token, chat.id) }
            if (chat.isForum) runCatching { topics = FcApi.fetchTopics(token, chat.id) }
            runCatching {
                val d = FcApi.fetchDraft(token, chat.id)
                if (d != null && draft.isEmpty()) draft = d.body
            }
        }
    }

    LaunchedEffect(loading, messages.size, activeTopicId) {
        if (!loading && scrollToBottomPending && messages.isNotEmpty()) {
            scrollToBottomPending = false
            val targetIdx = (if (hasMore) 1 else 0) + 1 + messages.lastIndex
            runCatching { listState.scrollToItem(targetIdx) }
        }
    }

    // Refresh when websocket notifies about this chat
    var handledSignal by remember(initialChat.id) { mutableLongStateOf(messageEventSignal?.first ?: 0L) }
    LaunchedEffect(messageEventSignal) {
        val sig = messageEventSignal ?: return@LaunchedEffect
        if (sig.first <= handledSignal) return@LaunchedEffect
        handledSignal = sig.first
        if (sig.second == chat.id || sig.second.isEmpty()) {
            reloadMessages()
            if (me?.hasPassword == true && chat.kind != "fchat") {
                runCatching { pinnedMessages = FcApi.fetchPinnedMessages(token, chat.id) }
            }
        }
    }

    // Live voice recording timer
    LaunchedEffect(recording) {
        while (recording) {
            recordElapsed = recorder.elapsedMs()
            delay(200)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
            recorder.cancel()
        }
    }

    BackHandler {
        when {
            selectedIds.isNotEmpty() -> selectedIds = emptySet()
            viewerPhotoUrl != null -> viewerPhotoUrl = null
            showEmojiBar -> showEmojiBar = false
            else -> {
                if (canWrite && editTarget == null) {
                    scope.launch { FcApi.saveDraft(token, chat.id, draft.trim(), replyTarget?.id) }
                }
                onBack()
            }
        }
    }

    fun sendText(textOverride: String? = null) {
        val text = (textOverride ?: draft).trim()
        if (text.isEmpty()) return
        val editing = editTarget
        if (editing != null) {
            draft = ""
            editTarget = null
            scope.launch {
                runCatching { FcApi.editMessage(token, editing.id, text) }
                    .onSuccess { updated ->
                        messages = messages.map { if (it.id == updated.id) updated else it }
                    }
                    .onFailure { onToast(it.message ?: "Edit failed") }
            }
            return
        }
        val cid = UUID.randomUUID().toString()
        val optimistic = ChatMessage(
            id = cid,
            chatId = chat.id,
            senderId = me?.id ?: "me",
            senderName = me?.displayName ?: "You",
            body = text,
            kind = "text",
            media = null,
            createdAt = System.currentTimeMillis(),
            editedAt = null,
            deletedAt = null,
            replyTo = replyTarget?.let { com.fchat.mobile.data.ChatReply(it.id, it.senderName, it.body, it.kind, false) },
            reactions = emptyList(),
            pinnedAt = null,
            clientId = cid,
            forwardedFromId = null,
            preview = null,
            poll = null,
            pending = true,
            topicId = activeTopicId,
        )
        val rId = replyTarget?.id
        messages = messages + optimistic
        if (textOverride == null) draft = ""
        replyTarget = null
        smartReplies = emptyList()
        scope.launch {
            val targetIdx = (if (hasMore) 1 else 0) + 1 + messages.lastIndex
            launch { runCatching { listState.animateScrollToItem(targetIdx) } }
            runCatching {
                FcApi.sendMessage(token, chat.id, text, cid, rId, topicId = activeTopicId)
            }.onSuccess { real ->
                messages = messages.map { if (it.clientId == cid || it.id == real.id) real else it }
                launch { FcApi.saveDraft(token, chat.id, "") }
                onChatsChanged()
            }.onFailure {
                onToast(it.message ?: "Failed to send")
                messages = messages.filterNot { m -> m.clientId == cid && m.pending }
            }
        }
    }

    fun sendRecordedVoice() {
        val dur = recorder.elapsedMs().coerceAtLeast(1000L)
        val bytes = recorder.stop()
        recording = false
        if (bytes == null || bytes.isEmpty()) return
        scope.launch {
            uploading = true
            try {
                val mediaId = FcApi.uploadMedia(token, "voice", bytes, recorder.mimeType, "voice.m4a", durationMs = dur)
                val cid = UUID.randomUUID().toString()
                val msg = FcApi.sendMediaMessage(token, chat.id, "voice", mediaId, "", cid, replyTarget?.id)
                messages = messages + msg
                replyTarget = null
                onChatsChanged()
            } catch (e: FcException) {
                onToast(e.serverMessage)
            } finally {
                uploading = false
            }
        }
    }

    val peerOnline = chat.peer?.id?.let { onlineUsers.contains(it) } == true
    val subtitle = when {
        !typingLabel.isNullOrBlank() -> typingLabel
        chat.kind == "fchat" -> "service notifications"
        chat.kind == "saved" -> "private cloud storage"
        chat.kind == "channel" -> "${chat.memberCount} subscribers"
        chat.kind == "group" -> "${chat.memberCount} members"
        else -> tgLastSeenLabel(chat.peer?.lastSeenAt, peerOnline)
    }

    Column(modifier = Modifier.fillMaxSize().background(tg.bg).imePadding()) {
        // Header (switches to multi-select bar when messages selected)
        if (selectedIds.isNotEmpty()) {
            TgTopBar(
                title = "${selectedIds.size} selected",
                navIcon = R.drawable.ic_close,
                onNavClick = { selectedIds = emptySet() },
                actions = {
                    IconButton(onClick = { forwardTargets = selectedIds.toList() }) {
                        Image(painter = painterResource(R.drawable.ic_forward), contentDescription = "Forward", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(22.dp))
                    }
                    IconButton(onClick = {
                        val ids = selectedIds.toList()
                        selectedIds = emptySet()
                        scope.launch {
                            runCatching { FcApi.bulkDeleteMessages(token, ids) }
                                .onSuccess { reloadMessages() }
                                .onFailure { onToast(it.message ?: "Delete failed") }
                        }
                    }) {
                        Image(painter = painterResource(R.drawable.ic_trash), contentDescription = "Delete", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(22.dp))
                    }
                },
            )
        } else {
            TgTopBar(
                title = chat.name,
                navIcon = R.drawable.ic_chevron_left,
                onNavClick = {
                    if (canWrite && editTarget == null) scope.launch { FcApi.saveDraft(token, chat.id, draft.trim(), replyTarget?.id) }
                    onBack()
                },
                titleContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().clickable { if (chat.kind != "fchat") onOpenInfo(chat) },
                    ) {
                        TgAvatar(chat.id, chat.name, chat.avatarUrl ?: chat.peer?.avatarUrl, size = 40.dp, kind = chat.kind, online = peerOnline)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(chat.name, color = tg.headerText, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (chat.kind == "fchat") {
                                    Image(painter = painterResource(R.drawable.ic_verified), contentDescription = "Official", modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(subtitle, color = if (!typingLabel.isNullOrBlank()) Color(0xFFB3E5FC) else tg.headerSub, fontSize = 12.5.sp, fontFamily = font, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                },
                actions = {
                    if (chat.kind != "fchat" && chat.kind != "saved" && me?.hasPassword == true) {
                        IconButton(onClick = {
                            scope.launch {
                                runCatching { FcApi.startCall(token, chatId = chat.id, kind = "voice") }
                                    .onSuccess(onStartCall)
                                    .onFailure { onToast(it.message ?: "Call failed") }
                            }
                        }) {
                            Image(painter = painterResource(R.drawable.ic_call), contentDescription = "Voice call", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(21.dp))
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflow = true }) {
                            Image(painter = painterResource(R.drawable.ic_dots), contentDescription = "More", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(22.dp))
                        }
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }, containerColor = tg.surface) {
                            if (chat.kind != "fchat") {
                                DropdownMenuItem(text = { Text("Chat info & media", color = tg.text, fontFamily = font) }, onClick = { showOverflow = false; onOpenInfo(chat) })
                                DropdownMenuItem(text = { Text("Video call", color = tg.text, fontFamily = font) }, onClick = {
                                    showOverflow = false
                                    scope.launch {
                                        runCatching { FcApi.startCall(token, chatId = chat.id, kind = "video") }.onSuccess(onStartCall).onFailure { onToast(it.message ?: "Failed") }
                                    }
                                })
                                DropdownMenuItem(text = { Text(if (chat.muted) "Unmute" else "Mute", color = tg.text, fontFamily = font) }, onClick = {
                                    showOverflow = false
                                    scope.launch {
                                        runCatching { chat = FcApi.setChatMuted(token, chat.id, !chat.muted); onChatsChanged() }
                                    }
                                })
                                DropdownMenuItem(text = { Text("AI Summarize chat", color = tg.text, fontFamily = font) }, onClick = {
                                    showOverflow = false
                                    scope.launch {
                                        runCatching { FcApi.aiSummarize(token, chat.id) }
                                            .onSuccess { infoModalTitle = "AI Summary"; infoModalBody = it }
                                            .onFailure { onToast("AI unavailable on server") }
                                    }
                                })
                                DropdownMenuItem(text = { Text("AI Smart replies", color = tg.text, fontFamily = font) }, onClick = {
                                    showOverflow = false
                                    scope.launch {
                                        runCatching { FcApi.aiSmartReplies(token, chat.id) }
                                            .onSuccess { smartReplies = it }
                                            .onFailure { onToast("AI unavailable on server") }
                                    }
                                })
                                DropdownMenuItem(text = { Text("Export chat text", color = tg.text, fontFamily = font) }, onClick = {
                                    showOverflow = false
                                    scope.launch {
                                        runCatching { FcApi.exportChatText(token, chat.id) }
                                            .onSuccess { infoModalTitle = "Chat Export"; infoModalBody = it.ifBlank { "No messages to export." } }
                                            .onFailure { onToast(it.message ?: "Export failed") }
                                    }
                                })
                            }
                        }
                    }
                },
            )
        }

        // Forum Topics Strip
        if (chat.isForum && topics.isNotEmpty() || (chat.isForum && (chat.isOwner || chat.role == "admin"))) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tg.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopicChip("General", activeTopicId == null) { activeTopicId = null }
                topics.forEach { topic ->
                    TopicChip(topic.name, activeTopicId == topic.id) { activeTopicId = topic.id }
                }
                if (chat.isOwner || chat.role == "admin") {
                    Text(
                        text = "+ Topic",
                        color = tg.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = font,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showNewTopicDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
        }

        // Active Call Banner
        if (activeCall != null && activeCall.chatId == chat.id) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF43A047))
                    .clickable { onStartCall(activeCall) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painter = painterResource(R.drawable.ic_call), contentDescription = null, colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${if (activeCall.kind == "video") "Video" else "Voice"} call active • ${activeCall.participants.count { it.state == "joined" }} joined",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = font,
                    modifier = Modifier.weight(1f),
                )
                Text("JOIN", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = font)
            }
        }

        // Pinned Message Bar
        if (pinnedMessages.isNotEmpty()) {
            val pin = pinnedMessages[pinnedIndex % pinnedMessages.size]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tg.surface)
                    .clickable {
                        pinnedIndex = (pinnedIndex + 1) % pinnedMessages.size
                        val idx = messages.indexOfFirst { it.id == pin.id }
                        if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.width(3.dp).height(32.dp).clip(RoundedCornerShape(2.dp)).background(tg.accent))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (pinnedMessages.size > 1) "Pinned Message #${(pinnedIndex % pinnedMessages.size) + 1}" else "Pinned Message",
                        color = tg.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = font,
                    )
                    Text(
                        text = pin.body.ifBlank { pin.kind },
                        color = tg.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontFamily = font,
                    )
                }
                if (chat.isOwner || chat.role == "admin" || chat.kind == "direct" || chat.kind == "saved") {
                    IconButton(onClick = {
                        scope.launch {
                            runCatching { FcApi.setMessagePinned(token, pin.id, false) }
                                .onSuccess { pinnedMessages = pinnedMessages.filterNot { it.id == pin.id } }
                        }
                    }) {
                        Image(painter = painterResource(R.drawable.ic_close), contentDescription = "Unpin", colorFilter = ColorFilter.tint(tg.textHint), modifier = Modifier.size(18.dp))
                    }
                }
            }
            HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
        }

        // Messages area with iconic Telegram Doodle Wallpaper
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            TgDoodleWallpaper()

            if (loading) {
                CircularProgressIndicator(color = tg.accent, modifier = Modifier.align(Alignment.Center))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (hasMore) {
                        item(key = "load_older") {
                            Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Load earlier messages",
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = font,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(tg.datePillBg)
                                        .clickable {
                                            val oldest = messages.firstOrNull()?.id ?: return@clickable
                                            scope.launch {
                                                runCatching { FcApi.fetchMessages(token, chat.id, before = oldest, topicId = activeTopicId) }
                                                    .onSuccess { p ->
                                                        messages = p.messages + messages
                                                        hasMore = p.hasMore
                                                    }
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    item { Spacer(Modifier.height(6.dp)) }

                    itemsIndexed(messages, key = { _, m -> m.id }) { idx, msg ->
                        val prev = messages.getOrNull(idx - 1)
                        val showDate = prev == null || formatTgDatePill(prev.createdAt) != formatTgDatePill(msg.createdAt)
                        if (showDate) {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = formatTgDatePill(msg.createdAt),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = font,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(tg.datePillBg)
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                        }

                        val mine = msg.senderId == me?.id
                        val isRead = mine && chat.kind == "direct" && peerLastReadAt >= msg.createdAt && !msg.pending
                        val selected = selectedIds.contains(msg.id)
                        val showSender = !mine && chat.kind == "group" && (prev == null || prev.senderId != msg.senderId || showDate)

                        TgMessageBubble(
                            msg = msg,
                            mine = mine,
                            showSender = showSender,
                            isRead = isRead,
                            selected = selected,
                            isPlaying = playingMessageId == msg.id,
                            hasChannelComments = chat.kind == "channel" && !msg.discussionMessageId.isNullOrBlank(),
                            imageLoader = imageLoader,
                            onTap = {
                                if (selectedIds.isNotEmpty()) {
                                    selectedIds = if (selected) selectedIds - msg.id else selectedIds + msg.id
                                } else if (msg.deletedAt == null && chat.kind != "fchat") {
                                    actionMsg = msg
                                }
                            },
                            onLongPress = {
                                if (msg.deletedAt == null && chat.kind != "fchat") {
                                    selectedIds = selectedIds + msg.id
                                }
                            },
                            onPhotoClick = { url -> viewerPhotoUrl = url },
                            onVoiceToggle = { toggleVoicePlay(msg) },
                            onDownload = { m ->
                                val url = m.media?.url ?: return@TgMessageBubble
                                scope.launch {
                                    val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { MediaDownloader.fetch(url) }
                                    if (bytes != null) {
                                        val saved = MediaDownloader.save(context, bytes, m.media.fileName ?: "file", m.media.mimeType ?: "application/octet-stream")
                                        onToast(if (saved != null) "Saved to Downloads/FChat/$saved" else "Save failed")
                                    } else {
                                        onToast("Download failed")
                                    }
                                }
                            },
                            onVotePoll = { pollId, optId ->
                                scope.launch {
                                    runCatching { FcApi.votePoll(token, pollId, listOf(optId)) }
                                        .onSuccess { updated -> messages = messages.map { if (it.id == updated.id) updated else it } }
                                        .onFailure { onToast(it.message ?: "Vote failed") }
                                }
                            },
                            onReact = { emoji ->
                                scope.launch {
                                    runCatching { FcApi.reactMessage(token, msg.id, emoji) }
                                        .onSuccess { updated -> messages = messages.map { if (it.id == updated.id) updated else it } }
                                }
                            },
                            onBotButton = { data ->
                                scope.launch {
                                    runCatching { FcApi.sendBotCallback(token, msg.id, data) }
                                        .onSuccess { onToast("Action sent to bot") }
                                        .onFailure { onToast(it.message ?: "Failed") }
                                }
                            },
                            onCommentsClick = { commentsForMsg = msg },
                        )
                    }

                    item { Spacer(Modifier.height(10.dp)) }
                }
            }

            if (uploading) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(tg.surface)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(color = tg.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Text("Uploading media...", color = tg.text, fontSize = 13.sp, fontFamily = font)
                }
            }
        }

        // Composer / Read-only footer
        if (!canWrite) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tg.composerBg)
                    .navigationBarsPadding()
                    .height(52.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (chat.kind == "fchat") "FChat notices are read-only" else "Only channel admins can post",
                    color = tg.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = font,
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth().background(tg.composerBg).navigationBarsPadding()) {
                // AI Smart Replies strip
                AnimatedVisibility(visible = smartReplies.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        smartReplies.forEach { reply ->
                            Text(
                                text = reply,
                                color = tg.accent,
                                fontSize = 13.sp,
                                fontFamily = font,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(tg.accentSoft)
                                    .clickable { sendText(reply) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }

                // Reply or Edit bar
                val bannerTarget = editTarget ?: replyTarget
                if (bannerTarget != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(if (editTarget != null) R.drawable.ic_edit else R.drawable.ic_reply),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(tg.accent),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(modifier = Modifier.width(2.5.dp).height(30.dp).background(tg.accent))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editTarget != null) "Edit message" else "Reply to ${bannerTarget.senderName}",
                                color = tg.accent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = font,
                            )
                            Text(bannerTarget.body.ifBlank { bannerTarget.kind }, color = tg.textSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = font)
                        }
                        IconButton(onClick = { replyTarget = null; editTarget = null }) {
                            Image(painter = painterResource(R.drawable.ic_close), contentDescription = "Cancel", colorFilter = ColorFilter.tint(tg.textHint), modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
                }

                // Quick Emoji Strip
                AnimatedVisibility(visible = showEmojiBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        QuickEmojis.forEach { emoji ->
                            Text(
                                text = emoji,
                                fontSize = 24.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { draft += emoji }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                // Composer Row
                if (recording) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(tg.danger))
                        Spacer(Modifier.width(8.dp))
                        Text(formatTgDuration(recordElapsed), color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "Cancel",
                            color = tg.danger,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = font,
                            modifier = Modifier.clickable { recorder.cancel(); recording = false }.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.size(42.dp).clip(CircleShape).background(tg.accent).clickable { sendRecordedVoice() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(painter = painterResource(R.drawable.ic_send), contentDescription = "Send voice", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(20.dp))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        IconButton(onClick = { showEmojiBar = !showEmojiBar }) {
                            Image(painter = painterResource(R.drawable.ic_smile), contentDescription = "Emoji", colorFilter = ColorFilter.tint(tg.textSecondary), modifier = Modifier.size(24.dp))
                        }
                        Box(
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp, max = 120.dp).padding(vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (draft.isEmpty()) {
                                Text("Message", color = tg.textHint, fontSize = 16.sp, fontFamily = font)
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { next ->
                                    draft = next
                                    val now = System.currentTimeMillis()
                                    if (now - lastTypingSent > 3200L && chat.kind != "saved") {
                                        lastTypingSent = now
                                        realtime?.sendTyping(chat.id)
                                    }
                                },
                                textStyle = TextStyle(color = tg.text, fontSize = 16.sp, fontFamily = font),
                                cursorBrush = SolidColor(tg.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        IconButton(onClick = { showAttachSheet = true }) {
                            Image(painter = painterResource(R.drawable.ic_paperclip), contentDescription = "Attach", colorFilter = ColorFilter.tint(tg.textSecondary), modifier = Modifier.size(22.dp))
                        }
                        if (draft.isNotBlank() || editTarget != null) {
                            IconButton(onClick = { sendText() }) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(CircleShape).background(tg.accent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(painter = painterResource(R.drawable.ic_send), contentDescription = "Send", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(19.dp))
                                }
                            }
                        } else {
                            IconButton(onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    if (recorder.startVoice()) { recording = true; recordElapsed = 0L }
                                } else {
                                    recordPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }) {
                                Image(painter = painterResource(R.drawable.ic_mic), contentDescription = "Record voice", colorFilter = ColorFilter.tint(tg.textSecondary), modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Action Dialog
    actionMsg?.let { msg ->
        Dialog(onDismissRequest = { actionMsg = null }) {
            Surface(shape = RoundedCornerShape(18.dp), color = tg.surface) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    // Quick emoji reactions bar
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AllowedReactions.forEach { emoji ->
                            Text(
                                text = emoji,
                                fontSize = 24.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        actionMsg = null
                                        scope.launch {
                                            runCatching { FcApi.reactMessage(token, msg.id, emoji) }
                                                .onSuccess { updated -> messages = messages.map { if (it.id == updated.id) updated else it } }
                                        }
                                    }
                                    .padding(6.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = tg.divider)
                    if (canWrite) {
                        TgRowItem(R.drawable.ic_reply, "Reply") { replyTarget = msg; editTarget = null; actionMsg = null }
                    }
                    if (msg.body.isNotBlank()) {
                        TgRowItem(R.drawable.ic_copy, "Copy") {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("FChat", msg.body))
                            onToast("Copied")
                            actionMsg = null
                        }
                    }
                    TgRowItem(R.drawable.ic_forward, "Forward") { forwardTargets = listOf(msg.id); actionMsg = null }
                    if (msg.senderId == me?.id && msg.kind == "text") {
                        TgRowItem(R.drawable.ic_edit, "Edit") { editTarget = msg; replyTarget = null; draft = msg.body; actionMsg = null }
                    }
                    if (chat.isOwner || chat.role == "admin" || chat.kind == "direct" || chat.kind == "saved") {
                        TgRowItem(R.drawable.ic_pin, if (msg.pinnedAt != null) "Unpin" else "Pin") {
                            actionMsg = null
                            scope.launch {
                                runCatching { FcApi.setMessagePinned(token, msg.id, msg.pinnedAt == null) }
                                    .onSuccess { updated ->
                                        messages = messages.map { if (it.id == updated.id) updated else it }
                                        pinnedMessages = FcApi.fetchPinnedMessages(token, chat.id)
                                    }
                            }
                        }
                    }
                    TgRowItem(R.drawable.ic_bookmark, "Bookmark") {
                        actionMsg = null
                        scope.launch {
                            runCatching { FcApi.toggleBookmark(token, msg.id, true) }
                                .onSuccess { onToast("Saved to Bookmarks") }
                        }
                    }
                    if (msg.editsCount > 0) {
                        TgRowItem(R.drawable.ic_clock, "Edit history (${msg.editsCount})") {
                            actionMsg = null
                            scope.launch {
                                runCatching { FcApi.fetchEditHistory(token, msg.id) }
                                    .onSuccess { list ->
                                        infoModalTitle = "Edit History"
                                        infoModalBody = list.joinToString("\n\n") { "[${formatTgClock(it.editedAt)}] ${it.body}" }.ifBlank { "No edits recorded." }
                                    }
                            }
                        }
                    }
                    if (msg.body.isNotBlank()) {
                        TgRowItem(R.drawable.ic_sparkles, "AI Translate") {
                            actionMsg = null
                            scope.launch {
                                runCatching { FcApi.aiTranslate(token, msg.id, if (me?.email != null) "en" else "fa") }
                                    .onSuccess { infoModalTitle = "Translation"; infoModalBody = it }
                                    .onFailure { onToast("AI unavailable on server") }
                            }
                        }
                    }
                    TgRowItem(R.drawable.ic_check, "Select multiple") { selectedIds = setOf(msg.id); actionMsg = null }
                    if (msg.senderId != me?.id) {
                        TgRowItem(R.drawable.ic_report, "Report") {
                            actionMsg = null
                            scope.launch { runCatching { FcApi.reportContent(token, "message", msg.id) }.onSuccess { onToast("Reported") } }
                        }
                    }
                    if (msg.senderId == me?.id || chat.isOwner || chat.role == "admin") {
                        TgRowItem(R.drawable.ic_trash, "Delete", iconTint = tg.danger) {
                            actionMsg = null
                            scope.launch {
                                runCatching { FcApi.deleteMessage(token, msg.id) }
                                    .onSuccess { reloadMessages() }
                                    .onFailure { onToast(it.message ?: "Delete failed") }
                            }
                        }
                    }
                }
            }
        }
    }

    // Attach Sheet
    if (showAttachSheet) {
        Dialog(onDismissRequest = { showAttachSheet = false }) {
            Surface(shape = RoundedCornerShape(16.dp), color = tg.surface) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("Attach", color = tg.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFamily = font, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                    HorizontalDivider(color = tg.divider)
                    TgRowItem(R.drawable.ic_camera, "Photo from Gallery") {
                        showAttachSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    TgRowItem(R.drawable.ic_document, "Document / File") {
                        showAttachSheet = false
                        docPicker.launch(arrayOf("*/*"))
                    }
                    TgRowItem(R.drawable.ic_poll, "Create Poll") {
                        showAttachSheet = false
                        showPollDialog = true
                    }
                    TgRowItem(R.drawable.ic_calendar, "Schedule Message") {
                        showAttachSheet = false
                        showScheduleDialog = true
                    }
                    TgRowItem(R.drawable.ic_sparkles, "Quick Replies") {
                        showAttachSheet = false
                        showQuickRepliesDialog = true
                    }
                }
            }
        }
    }

    // Forward Dialog
    forwardTargets?.let { msgIds ->
        Dialog(onDismissRequest = { forwardTargets = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = tg.surface) {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    Text("Forward to...", color = tg.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFamily = font, modifier = Modifier.padding(18.dp))
                    HorizontalDivider(color = tg.divider)
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        val targets = allChats.filter { it.kind != "fchat" && (it.kind != "channel" || it.isOwner) }
                        itemsIndexed(targets) { _, target ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        forwardTargets = null
                                        selectedIds = emptySet()
                                        scope.launch {
                                            runCatching { FcApi.forwardMessages(token, msgIds, listOf(target.id)) }
                                                .onSuccess { onToast("Forwarded to ${target.name}"); onChatsChanged() }
                                                .onFailure { onToast(it.message ?: "Forward failed") }
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TgAvatar(target.id, target.name, target.avatarUrl, size = 40.dp, kind = target.kind)
                                Text(target.name, color = tg.text, fontSize = 15.sp, fontFamily = font)
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Poll Dialog
    if (showPollDialog) {
        var q by remember { mutableStateOf("") }
        var o1 by remember { mutableStateOf("") }
        var o2 by remember { mutableStateOf("") }
        var o3 by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPollDialog = false },
            containerColor = tg.surface,
            title = { Text("New Poll", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TgOutlinedField(q, { q = it }, "Question", "Where should we meet?")
                    TgOutlinedField(o1, { o1 = it }, "Option 1", "Cafe")
                    TgOutlinedField(o2, { o2 = it }, "Option 2", "Park")
                    TgOutlinedField(o3, { o3 = it }, "Option 3 (optional)", "Online")
                }
            },
            confirmButton = {
                TextButton(enabled = q.isNotBlank() && o1.isNotBlank() && o2.isNotBlank(), onClick = {
                    val opts = listOf(o1, o2, o3).map { it.trim() }.filter { it.isNotEmpty() }
                    showPollDialog = false
                    scope.launch {
                        runCatching { FcApi.createPoll(token, chat.id, q.trim(), opts, anonymous = true) }
                            .onSuccess { messages = messages + it; onChatsChanged() }
                            .onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Create", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showPollDialog = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    // Schedule Message Dialog
    if (showScheduleDialog) {
        var sText by remember { mutableStateOf(draft) }
        var mins by remember { mutableStateOf("10") }
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            containerColor = tg.surface,
            title = { Text("Schedule Message", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TgOutlinedField(sText, { sText = it }, "Message", "Hello later!")
                    TgOutlinedField(mins, { mins = it.filter { c -> c.isDigit() } }, "Send in (minutes)", "10")
                }
            },
            confirmButton = {
                TextButton(enabled = sText.isNotBlank() && (mins.toLongOrNull() ?: 0L) > 0L, onClick = {
                    val whenMs = System.currentTimeMillis() + (mins.toLongOrNull() ?: 10L) * 60_000L
                    showScheduleDialog = false
                    scope.launch {
                        runCatching { FcApi.scheduleMessage(token, chat.id, sText.trim(), whenMs) }
                            .onSuccess { draft = ""; onToast("Scheduled in $mins min") }
                            .onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Schedule", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    // Quick Replies Picker
    if (showQuickRepliesDialog) {
        var qrs by remember { mutableStateOf<List<QuickReplyItem>>(emptyList()) }
        LaunchedEffect(Unit) { runCatching { qrs = FcApi.fetchQuickReplies(token) } }
        AlertDialog(
            onDismissRequest = { showQuickRepliesDialog = false },
            containerColor = tg.surface,
            title = { Text("Quick Replies", color = tg.text, fontFamily = font) },
            text = {
                if (qrs.isEmpty()) Text("No quick replies saved. Add them from the Drawer menu.", color = tg.textSecondary, fontFamily = font)
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    qrs.forEach { qr ->
                        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { showQuickRepliesDialog = false; sendText(qr.body) }.padding(8.dp)) {
                            Text(qr.title, color = tg.accent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, fontFamily = font)
                            Text(qr.body, color = tg.textSecondary, maxLines = 2, fontSize = 13.sp, fontFamily = font)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQuickRepliesDialog = false }) { Text("Close", color = tg.accent, fontFamily = font) } },
        )
    }

    // Create Forum Topic Dialog
    if (showNewTopicDialog) {
        var tName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewTopicDialog = false },
            containerColor = tg.surface,
            title = { Text("New Forum Topic", color = tg.text, fontFamily = font) },
            text = { TgOutlinedField(tName, { tName = it }, "Topic name", "Announcements") },
            confirmButton = {
                TextButton(enabled = tName.isNotBlank(), onClick = {
                    showNewTopicDialog = false
                    scope.launch {
                        runCatching { FcApi.createTopic(token, chat.id, tName.trim()) }
                            .onSuccess { topics = topics + it; activeTopicId = it.id }
                            .onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Create", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showNewTopicDialog = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    // Channel Comments Sheet
    commentsForMsg?.let { postMsg ->
        var comments by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
        var joined by remember { mutableStateOf(true) }
        var cText by remember { mutableStateOf("") }
        LaunchedEffect(postMsg.id) {
            runCatching { FcApi.fetchMessageComments(token, postMsg.id) }
                .onSuccess { (j, list) -> joined = j; comments = list }
        }
        AlertDialog(
            onDismissRequest = { commentsForMsg = null },
            containerColor = tg.surface,
            title = { Text("Comments", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!joined) Text("Join the discussion group to view and post comments.", color = tg.textSecondary, fontFamily = font)
                    else {
                        comments.takeLast(12).forEach { c ->
                            Column {
                                Text(c.senderName, color = tg.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                Text(c.body, color = tg.text, fontSize = 13.5.sp, fontFamily = font)
                            }
                        }
                        TgOutlinedField(cText, { cText = it }, "Add comment", "Write a comment...")
                    }
                }
            },
            confirmButton = {
                if (joined) TextButton(enabled = cText.isNotBlank(), onClick = {
                    val txt = cText.trim()
                    cText = ""
                    scope.launch {
                        runCatching { FcApi.postMessageComment(token, postMsg.id, txt) }
                            .onSuccess { comments = comments + it }
                            .onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Send", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { commentsForMsg = null }) { Text("Close", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    // Fullscreen Photo Viewer
    viewerPhotoUrl?.let { url ->
        Dialog(onDismissRequest = { viewerPhotoUrl = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black).clickable { viewerPhotoUrl = null }) {
                AsyncImage(
                    model = MediaDownloader.absolute(url),
                    imageLoader = imageLoader,
                    contentDescription = "Photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                IconButton(onClick = { viewerPhotoUrl = null }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                    Image(painter = painterResource(R.drawable.ic_close), contentDescription = "Close", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(26.dp))
                }
            }
        }
    }

    // Info / AI / Export modal
    if (infoModalTitle != null) {
        AlertDialog(
            onDismissRequest = { infoModalTitle = null; infoModalBody = null },
            containerColor = tg.surface,
            title = { Text(infoModalTitle.orEmpty(), color = tg.text, fontFamily = font, fontWeight = FontWeight.SemiBold) },
            text = { Text(infoModalBody.orEmpty(), color = tg.text, fontSize = 14.sp, fontFamily = font, modifier = Modifier.heightIn(max = 360.dp)) },
            confirmButton = { TextButton(onClick = { infoModalTitle = null; infoModalBody = null }) { Text("OK", color = tg.accent, fontFamily = font) } },
        )
    }
}

@Composable
private fun TopicChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    Text(
        text = "# $label",
        color = if (selected) Color.White else tg.text,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        fontFamily = font,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) tg.accent else tg.chipBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TgMessageBubble(
    msg: ChatMessage,
    mine: Boolean,
    showSender: Boolean,
    isRead: Boolean,
    selected: Boolean,
    isPlaying: Boolean,
    hasChannelComments: Boolean,
    imageLoader: coil.ImageLoader,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onPhotoClick: (String) -> Unit,
    onVoiceToggle: () -> Unit,
    onDownload: (ChatMessage) -> Unit,
    onVotePoll: (pollId: String, optionId: String) -> Unit,
    onReact: (String) -> Unit,
    onBotButton: (String) -> Unit,
    onCommentsClick: () -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val bubbleShape = if (mine) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
    }
    val bubbleColor = if (mine) tg.bubbleOut else tg.bubbleIn
    val textColor = if (mine) tg.bubbleOutText else tg.bubbleInText
    val metaColor = if (mine) tg.bubbleOutMeta else tg.bubbleInMeta
    val replyBarColor = if (mine) tg.bubbleOutReplyBar else tg.bubbleInReplyBar

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) tg.selectedRow else Color.Transparent)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(vertical = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .align(if (mine) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = 310.dp),
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
        ) {
            Box(
                modifier = Modifier
                    .shadow(elevation = if (tg.dark) 0.dp else 1.dp, shape = bubbleShape)
                    .clip(bubbleShape)
                    .background(bubbleColor)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (showSender && msg.deletedAt == null) {
                        Text(
                            text = msg.senderName,
                            color = tgSenderColor(msg.senderId),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = font,
                        )
                    }
                    if (!msg.forwardedFromId.isNullOrBlank() && msg.deletedAt == null) {
                        Text(
                            text = "Forwarded message",
                            color = replyBarColor,
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            fontFamily = font,
                        )
                    }
                    msg.replyTo?.let { reply ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(replyBarColor.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.width(2.5.dp).height(28.dp).background(replyBarColor))
                            Spacer(Modifier.width(7.dp))
                            Column {
                                Text(reply.senderName.ifBlank { "Deleted" }, color = replyBarColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = font, maxLines = 1)
                                Text(reply.body.ifBlank { reply.kind }, color = textColor.copy(alpha = 0.8f), fontSize = 12.sp, fontFamily = font, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    if (msg.deletedAt != null) {
                        Text("This message was deleted.", color = metaColor, fontSize = 14.sp, fontStyle = FontStyle.Italic, fontFamily = font)
                    } else {
                        // Media content
                        when (msg.kind) {
                            "photo" -> {
                                val url = msg.media?.url
                                if (url != null && !msg.media.expired) {
                                    AsyncImage(
                                        model = MediaDownloader.absolute(url),
                                        imageLoader = imageLoader,
                                        contentDescription = "Photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1.2f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onPhotoClick(url) },
                                    )
                                } else {
                                    Text("[Photo expired]", color = metaColor, fontSize = 13.sp, fontStyle = FontStyle.Italic, fontFamily = font)
                                }
                            }
                            "voice" -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(vertical = 2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(replyBarColor)
                                            .clickable { onVoiceToggle() },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                                            contentDescription = "Play voice",
                                            colorFilter = ColorFilter.tint(Color.White),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Column {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                            listOf(8, 14, 20, 12, 18, 24, 15, 10, 22, 16, 12, 19, 11, 7).forEachIndexed { i, h ->
                                                Box(
                                                    modifier = Modifier
                                                        .width(3.dp)
                                                        .height(h.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(if (isPlaying && i % 2 == 0) replyBarColor else replyBarColor.copy(alpha = 0.45f)),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(formatTgDuration(msg.media?.durationMs), color = metaColor, fontSize = 11.5.sp, fontFamily = font)
                                    }
                                }
                            }
                            "video_note" -> {
                                Box(
                                    modifier = Modifier.size(160.dp).clip(CircleShape).background(Color(0x33000000)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(painter = painterResource(R.drawable.ic_video), contentDescription = "Video note", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(36.dp))
                                    Text(formatTgDuration(msg.media?.durationMs), color = Color.White, fontSize = 12.sp, fontFamily = font, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
                                }
                            }
                            "document", "audio", "video" -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.clickable { onDownload(msg) }.padding(vertical = 2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.size(40.dp).clip(CircleShape).background(replyBarColor),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            painter = painterResource(if (msg.kind == "audio") R.drawable.ic_music else if (msg.kind == "video") R.drawable.ic_video else R.drawable.ic_document),
                                            contentDescription = msg.kind,
                                            colorFilter = ColorFilter.tint(Color.White),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Column {
                                        Text(msg.media?.fileName ?: msg.kind.replaceFirstChar { it.uppercase() }, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = font, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (msg.media?.expired == true) "File expired" else "Tap to download", color = metaColor, fontSize = 12.sp, fontFamily = font)
                                    }
                                }
                            }
                            "poll" -> {
                                msg.poll?.let { poll ->
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.widthIn(min = 210.dp)) {
                                        Text(poll.question, color = textColor, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                        Text(if (poll.closed) "Poll closed" else if (poll.anonymous) "Anonymous poll" else "Public poll", color = metaColor, fontSize = 11.5.sp, fontFamily = font)
                                        poll.options.forEach { opt ->
                                            val pct = if (poll.totalVotes > 0) opt.votes.toFloat() / poll.totalVotes.toFloat() else 0f
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(replyBarColor.copy(alpha = 0.08f))
                                                    .clickable(enabled = !poll.closed) { onVotePoll(poll.id, opt.id) }
                                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    if (opt.voted) {
                                                        Image(painter = painterResource(R.drawable.ic_check), contentDescription = "Voted", colorFilter = ColorFilter.tint(replyBarColor), modifier = Modifier.size(14.dp).padding(end = 3.dp))
                                                    }
                                                    Text(opt.text, color = textColor, fontSize = 13.5.sp, fontFamily = font, modifier = Modifier.weight(1f))
                                                    Text("${(pct * 100).toInt()}%", color = metaColor, fontSize = 12.sp, fontFamily = font)
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(metaColor.copy(alpha = 0.2f))) {
                                                    Box(modifier = Modifier.fillMaxWidth(pct).height(4.dp).clip(RoundedCornerShape(2.dp)).background(replyBarColor))
                                                }
                                            }
                                        }
                                        Text("${poll.totalVotes} votes", color = metaColor, fontSize = 11.5.sp, fontFamily = font)
                                    }
                                }
                            }
                        }

                        // Body text
                        if (msg.body.isNotBlank()) {
                            Text(text = msg.body, color = textColor, fontSize = 15.sp, lineHeight = 20.sp, fontFamily = font)
                        } else if (msg.isEncrypted) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Image(painter = painterResource(R.drawable.ic_lock), contentDescription = "Encrypted", colorFilter = ColorFilter.tint(metaColor), modifier = Modifier.size(14.dp))
                                Text("Encrypted message", color = metaColor, fontSize = 13.5.sp, fontStyle = FontStyle.Italic, fontFamily = font)
                            }
                        }

                        // Link preview card
                        msg.preview?.let { preview ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(replyBarColor.copy(alpha = 0.1f))
                                    .padding(7.dp),
                            ) {
                                Box(modifier = Modifier.width(2.5.dp).height(34.dp).background(replyBarColor))
                                Spacer(Modifier.width(7.dp))
                                Column {
                                    Text(preview.siteName ?: preview.url, color = replyBarColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = font, maxLines = 1)
                                    preview.title?.let { Text(it, color = textColor, fontSize = 12.5.sp, fontFamily = font, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                }
                            }
                        }
                    }

                    // Meta line (time + edited + checkmarks)
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (msg.editedAt != null) {
                            Text("edited", color = metaColor, fontSize = 10.5.sp, fontStyle = FontStyle.Italic, fontFamily = font)
                        }
                        if (msg.isEncrypted) {
                            Image(painter = painterResource(R.drawable.ic_lock), contentDescription = "E2EE", colorFilter = ColorFilter.tint(metaColor), modifier = Modifier.size(11.dp))
                        }
                        Text(formatTgClock(msg.createdAt), color = metaColor, fontSize = 11.sp, fontFamily = font)
                        if (mine) {
                            Image(
                                painter = painterResource(
                                    when {
                                        msg.pending -> R.drawable.ic_clock
                                        isRead -> R.drawable.ic_check_double
                                        else -> R.drawable.ic_check
                                    },
                                ),
                                contentDescription = if (isRead) "Read" else "Sent",
                                colorFilter = ColorFilter.tint(if (isRead) tg.bubbleOutCheck else metaColor),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    // Channel discussion comments link
                    if (hasChannelComments) {
                        HorizontalDivider(color = metaColor.copy(alpha = 0.25f), thickness = 0.6.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onCommentsClick() }.padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Leave a comment", color = replyBarColor, fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = font)
                            Image(painter = painterResource(R.drawable.ic_arrow_right), contentDescription = null, colorFilter = ColorFilter.tint(replyBarColor), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Bot inline keyboard buttons
            if (msg.inlineButtons.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    msg.inlineButtons.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            row.forEach { btn ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(tg.datePillBg)
                                        .clickable { btn.callbackData?.let(onBotButton) }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                ) {
                                    Text(btn.text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = font)
                                }
                            }
                        }
                    }
                }
            }

            // Reactions pills
            if (msg.reactions.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 3.dp),
                ) {
                    msg.reactions.forEach { r ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (r.mine) tg.accent else bubbleColor)
                                .clickable { onReact(r.emoji) }
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(r.emoji, fontSize = 12.sp)
                            Text(r.count.toString(), color = if (r.mine) Color.White else textColor, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                        }
                    }
                }
            }
        }
    }
}

private fun queryFileName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()
