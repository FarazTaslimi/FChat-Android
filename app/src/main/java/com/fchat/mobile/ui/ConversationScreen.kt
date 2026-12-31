package com.fchat.mobile.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.ChatLinkPreview
import com.fchat.mobile.data.ChatMedia
import com.fchat.mobile.data.ChatMessage
import com.fchat.mobile.data.ChatPoll
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.RealtimeClient
import com.fchat.mobile.data.deleteMessage
import com.fchat.mobile.data.fetchMessages
import com.fchat.mobile.data.fetchPinnedMessages
import com.fchat.mobile.data.markChatRead
import com.fchat.mobile.data.parseMessage
import com.fchat.mobile.data.reactMessage
import com.fchat.mobile.data.sendMessage
import com.fchat.mobile.data.setMessagePinned
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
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

@Composable
internal fun ConversationScreen(
    token: String,
    lang: String,
    chat: ChatItem,
    me: FcUser?,
    t: ChatStrings,
    realtime: RealtimeClient?,
    realtimeEvent: String,
    realtimeSeq: Int,
    onBack: () -> Unit,
    onMore: () -> Unit,
    onRead: () -> Unit,
    onToast: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val readOnly = chat.kind == "fchat"
    val font = appFont(lang)
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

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
    var typingUsers by remember(chat.id) { mutableStateOf<Map<String, Pair<String, Long>>>(emptyMap()) }
    var menuMessage by remember(chat.id) { mutableStateOf<ChatMessage?>(null) }
    var emojiPanel by remember(chat.id) { mutableStateOf(false) }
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
                val withoutTemp = messages.filterNot { it.clientId == clientId && it.id.startsWith("local-") }
                messages = (withoutTemp.filterNot { it.id == sent.id } + sent).sortedBy { it.createdAt }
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

    fun toggleReaction(message: ChatMessage, emoji: String) {
        if (readOnly || message.deletedAt != null || message.id.startsWith("local-")) return
        menuMessage = null
        scope.launch {
            try {
                replaceMessage(FcApi.reactMessage(token, message.id, emoji))
            } catch (e: FcException) {
                handleErr(e)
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

    BackHandler(enabled = true) { onBack() }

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
                modifier = Modifier.fillMaxWidth().height(62.dp).padding(start = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ConversationIconButton(R.drawable.ic_chevron_left, ChatColors.Text, 26.dp, onClick = onBack)
                Spacer(Modifier.width(2.dp))
                ChatAvatar(chat, 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = chat.name.ifBlank { "FChat" },
                            color = ChatColors.Text,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = font,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (chat.kind == "fchat") {
                            Spacer(Modifier.width(5.dp))
                            VerifiedBadge()
                        }
                    }
                    val subtitle = conversationSubtitle(chat, t)
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            color = ChatColors.Preview,
                            fontSize = 11.5.sp,
                            fontFamily = font,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                ConversationIconButton(R.drawable.ic_video, ChatColors.Time, 23.dp) { onToast(t.videoCallLater) }
                ConversationIconButton(R.drawable.ic_search, ChatColors.Text, 22.dp) { onToast(t.chatSearchLater) }
                ConversationIconButton(R.drawable.ic_dots, ChatColors.Text, 22.dp, onClick = onMore)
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

                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (hasMore) {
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
                        itemsIndexed(messages, key = { _, item -> item.id }) { index, message ->
                            val mine = message.senderId == me?.id && !message.id.startsWith("local-") ||
                                message.id.startsWith("local-")
                            val prev = messages.getOrNull(index - 1)
                            val sameSender = prev != null && prev.senderId == message.senderId &&
                                message.createdAt - prev.createdAt < 5 * 60_000
                            val showHeader = !mine && !sameSender
                            val read = when {
                                !mine -> false
                                chat.kind == "direct" -> {
                                    val peerId = chat.peer?.id
                                    val peerRead = peerId?.let { reads[it] } ?: chat.peer?.lastReadAt
                                    peerRead != null && peerRead >= message.createdAt
                                }
                                chat.kind == "group" -> reads.any { (id, at) -> id != me?.id && at >= message.createdAt }
                                else -> false
                            }
                            val avatarUrl = if (chat.kind == "direct") chat.peer?.avatarUrl else null
                            MessageRow(
                                message = message,
                                mine = mine,
                                showHeader = showHeader,
                                showAvatar = !mine,
                                avatarUrl = avatarUrl,
                                read = read,
                                t = t,
                                font = font,
                                onLongPress = { menuMessage = message },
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

            // Composer.
            Composer(
                chat = chat,
                draft = draft,
                onDraftChange = { value ->
                    draft = value
                    if (!readOnly && value.isNotBlank()) {
                        val now = System.currentTimeMillis()
                        if (now - typingClock[0] > 2500L) {
                            typingClock[0] = now
                            realtime?.sendTyping(chat.id)
                        }
                    }
                },
                replyTo = replyTo,
                onCancelReply = { replyTo = null },
                emojiPanel = emojiPanel,
                onToggleEmoji = { emojiPanel = !emojiPanel },
                onPickEmoji = { emoji ->
                    if (!readOnly) draft = draft + emoji
                },
                readOnly = readOnly,
                sending = sending,
                t = t,
                font = font,
                onSend = { send() },
                onPlus = { onToast(t.composerLater) },
                onAttach = { onToast(if (readOnly) t.chatReadOnly else t.attachmentsLater) },
                onMic = { onToast(if (readOnly) t.chatReadOnly else t.voiceLater) },
            )
        }

        // Message action sheet.
        val selected = menuMessage
        if (selected != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .pointerInput(Unit) { detectTapGestures { menuMessage = null } },
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = 18.dp)
                    .fillMaxWidth()
                    .glassSurface(22.dp)
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ConversationReactions.forEach { emoji ->
                        val active = selected.reactions.firstOrNull { it.emoji == emoji }?.mine == true
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (active) Color(0x668B5CF6) else Color(0x331A2040))
                                .clickable(enabled = !readOnly && selected.deletedAt == null) {
                                    toggleReaction(selected, emoji)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (!readOnly && selected.deletedAt == null) {
                    MessageMenuAction(R.drawable.ic_reply, t.reply, font) {
                        replyTo = selected
                        menuMessage = null
                    }
                    MessageMenuAction(R.drawable.ic_pin, if (selected.pinnedAt != null) t.unpin else t.pin, font) {
                        togglePinMessage(selected)
                    }
                    if (selected.body.isNotBlank()) {
                        MessageMenuAction(R.drawable.ic_copy, t.copy, font) {
                            clipboard.setText(AnnotatedString(selected.body))
                            menuMessage = null
                            onToast(t.copied)
                        }
                    }
                    if (selected.senderId == me?.id) {
                        MessageMenuAction(R.drawable.ic_trash, t.deleteMessage, font, danger = true) {
                            removeMessage(selected)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationIconButton(
    iconRes: Int,
    tint: Color,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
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
    font: androidx.compose.ui.text.font.FontFamily,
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
private fun MessageAvatar(name: String, avatarUrl: String?, size: androidx.compose.ui.unit.Dp, font: androidx.compose.ui.text.font.FontFamily) {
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
    font: androidx.compose.ui.text.font.FontFamily,
    onLongPress: () -> Unit,
    onToggleReaction: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!mine) {
            if (showAvatar) {
                MessageAvatar(message.senderName, avatarUrl, 34.dp, font)
            } else {
                Spacer(Modifier.width(34.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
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
                onLongPress = onLongPress,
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
                                .border(
                                    1.dp,
                                    if (reaction.mine) Color(0x889B7BFF) else Color(0x26FFFFFF),
                                    RoundedCornerShape(999.dp),
                                )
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
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x99151A36))
                            .border(1.dp, Color(0x26FFFFFF), CircleShape)
                            .clickable { onLongPress() }
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(text = "+", color = ChatColors.Preview, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
    font: androidx.compose.ui.text.font.FontFamily,
    onLongPress: () -> Unit,
) {
    val deleted = message.deletedAt != null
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
            .pointerInput(message.id, message.deletedAt ?: 0L) {
                detectTapGestures(onLongPress = { onLongPress() })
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
                            color = if (mine) Color(0xE6FFFFFF) else ChatColors.Preview,
                            fontSize = 11.5.sp,
                            fontFamily = font,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            MessageContent(message = message, mine = mine, t = t, font = font)
        }
        Row(
            modifier = Modifier
                .align(Alignment.End)
                .padding(top = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (!deleted && message.editedAt != null) {
                Text(
                    text = "edited",
                    color = if (mine) Color(0xCCFFFFFF) else ChatColors.Faint,
                    fontSize = 9.5.sp,
                    fontFamily = font,
                )
            }
            Text(
                text = messageTime(message.createdAt),
                color = if (mine) Color(0xD9FFFFFF) else Color(0xFFA9A8CC),
                fontSize = 10.sp,
                fontFamily = font,
            )
            if (mine && !deleted) {
                Image(
                    painter = painterResource(R.drawable.ic_check_double),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    colorFilter = ColorFilter.tint(
                        when {
                            message.pending -> Color(0x80FFFFFF)
                            read -> Color(0xFFBFE0FF)
                            else -> Color(0x99FFFFFF)
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun MessageContent(
    message: ChatMessage,
    mine: Boolean,
    t: ChatStrings,
    font: androidx.compose.ui.text.font.FontFamily,
) {
    val media = message.media
    when (message.kind) {
        "photo" -> MediaPhoto(media, t, font)
        "video", "video_note" -> MediaVideo(media, t, font)
        "voice", "audio" -> MediaAudio(media, message.kind, t, font)
        "document" -> MediaDocument(media, t, font)
        "sticker" -> MediaPhoto(media, t, font, maxWidth = 150.dp, maxHeight = 150.dp)
        "poll" -> PollContent(message.poll, t, font)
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
private fun MediaPhoto(media: ChatMedia?, t: ChatStrings, font: androidx.compose.ui.text.font.FontFamily, maxWidth: androidx.compose.ui.unit.Dp = 230.dp, maxHeight: androidx.compose.ui.unit.Dp = 190.dp) {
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
        model = url,
        contentDescription = null,
        modifier = Modifier
            .width(maxWidth)
            .height(maxHeight)
            .clip(RoundedCornerShape(12.dp)),
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun MediaVideo(media: ChatMedia?, t: ChatStrings, font: androidx.compose.ui.text.font.FontFamily) {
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
                model = media.url,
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
private fun MediaAudio(media: ChatMedia?, kind: String, t: ChatStrings, font: androidx.compose.ui.text.font.FontFamily) {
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
private fun MediaDocument(media: ChatMedia?, t: ChatStrings, font: androidx.compose.ui.text.font.FontFamily) {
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
private fun PollContent(poll: ChatPoll?, t: ChatStrings, font: androidx.compose.ui.text.font.FontFamily) {
    if (poll == null) return
    Column {
        Text(
            text = poll.question,
            color = Color(0xFFF5F3FF),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = font,
        )
        poll.options.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 5.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (option.voted) Color(0x556F52E8) else Color(0x33101328))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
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
    }
}

@Composable
private fun LinkPreviewCard(preview: ChatLinkPreview, font: androidx.compose.ui.text.font.FontFamily) {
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
private fun TypingIndicator(names: List<String>, t: ChatStrings, font: androidx.compose.ui.text.font.FontFamily) {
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

@Composable
private fun Composer(
    chat: ChatItem,
    draft: String,
    onDraftChange: (String) -> Unit,
    replyTo: ChatMessage?,
    onCancelReply: () -> Unit,
    emojiPanel: Boolean,
    onToggleEmoji: () -> Unit,
    onPickEmoji: (String) -> Unit,
    readOnly: Boolean,
    sending: Boolean,
    t: ChatStrings,
    font: androidx.compose.ui.text.font.FontFamily,
    onSend: () -> Unit,
    onPlus: () -> Unit,
    onAttach: () -> Unit,
    onMic: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 8.dp),
    ) {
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
                        text = "${t.replyingTo} ${replyTo.senderName}",
                        color = ChatColors.Accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = font,
                    )
                    Text(
                        text = messagePreviewText(replyTo, t),
                        color = ChatColors.Preview,
                        fontSize = 11.5.sp,
                        fontFamily = font,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ConversationIconButton(R.drawable.ic_close, ChatColors.Preview, 15.dp, onClick = onCancelReply)
            }
        }
        if (emojiPanel && !readOnly) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xD9151A36))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ConversationReactions.forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { onPickEmoji(emoji) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = emoji, fontSize = 20.sp)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC151A36))
                    .border(1.dp, Color(0x2EFFFFFF), CircleShape)
                    .clickable(onClick = onPlus),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_plus),
                    contentDescription = null,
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
                Box(
                    modifier = Modifier.weight(1f).padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                ) {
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
                        onValueChange = onDraftChange,
                        enabled = !readOnly,
                        readOnly = readOnly,
                        textStyle = TextStyle(
                            color = ChatColors.Text,
                            fontSize = 13.5.sp,
                            fontFamily = font,
                        ),
                        cursorBrush = SolidColor(ChatColors.Accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSend() }),
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ConversationIconButton(R.drawable.ic_smile, ChatColors.Preview, 19.dp, onClick = onToggleEmoji)
                ConversationIconButton(R.drawable.ic_paperclip, ChatColors.Preview, 18.dp, onClick = onAttach)
            }
            Spacer(Modifier.width(8.dp))
            if (draft.isNotBlank() && !readOnly) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF9A5CFF), Color(0xFF5B6BFF))),
                            CircleShape,
                        )
                        .clickable(enabled = !sending, onClick = onSend),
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
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF9A5CFF), Color(0xFF5B6BFF))),
                            CircleShape,
                        )
                        .clickable(onClick = onMic),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_mic),
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        colorFilter = ColorFilter.tint(Color.White),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageMenuAction(iconRes: Int, label: String, font: androidx.compose.ui.text.font.FontFamily, danger: Boolean = false, onClick: () -> Unit) {
    val color = if (danger) ChatColors.Danger else ChatColors.Text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            colorFilter = ColorFilter.tint(color),
        )
        Text(text = label, color = color, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, fontFamily = font)
    }
}
