package com.fchat.mobile.ui

import com.fchat.mobile.data.deleteStory
import com.fchat.mobile.data.endCall
import com.fchat.mobile.data.leaveCall
import com.fchat.mobile.data.joinCall
import com.fchat.mobile.data.startCall
import com.fchat.mobile.data.parseCallInfo
import com.fchat.mobile.data.CallInfo
import org.json.JSONObject
import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.ChatFolder
import com.fchat.mobile.data.ApiCache
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.Prefs
import com.fchat.mobile.data.RealtimeClient
import com.fchat.mobile.data.Story
import com.fchat.mobile.data.StorySlideItem
import com.fchat.mobile.data.StoredAccount
import com.fchat.mobile.data.createChat
import com.fchat.mobile.data.createFolder
import com.fchat.mobile.data.deleteChat
import com.fchat.mobile.data.deleteFolder
import com.fchat.mobile.data.fetchChats
import com.fchat.mobile.data.fetchFolders
import com.fchat.mobile.data.fetchStories
import com.fchat.mobile.data.leaveChat
import com.fchat.mobile.data.markChatRead
import com.fchat.mobile.data.markChatUnread
import com.fchat.mobile.data.reactStory
import com.fchat.mobile.data.replyStory
import com.fchat.mobile.data.setChatArchived
import com.fchat.mobile.data.setChatMuted
import com.fchat.mobile.data.setChatPinned
import com.fchat.mobile.data.updateFolder
import com.fchat.mobile.data.viewStory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.min

internal enum class ConnState { Offline, Updating, Connected }

internal const val StoryDurationMs = 4500L
internal const val ChatWideBreakpointDp = 760f
internal const val ChatDesignWidthDp = 390f

internal object ChatColors {
    val Text = Color(0xFFF5F3FF)
    val Preview = Color(0xFFB3B1D2)
    val Time = Color(0xFFCBC9E4)
    val Faint = Color(0xFF9293B5)
    val Accent = Color(0xFF9B7BFF)
    val Danger = Color(0xFFFF7A90)
    val NavText = Color(0xFF9394B6)
    val Green = Color(0xFF2FE36C)
}

internal val FolderIconKeys = listOf(
    "user", "group", "channel", "unread", "folder", "star",
    "heart", "music", "game", "work", "chat", "bell",
)

internal data class StoryGroup(
    val userId: String,
    val name: String,
    val avatarUrl: String?,
    val stories: List<Story>,
    val isMine: Boolean,
)

internal data class ViewerSlide(val story: Story, val item: StorySlideItem?)

internal data class NotifEntry(
    val id: String,
    val name: String,
    val action: String,
    val sub: String,
    val timeText: String,
    val sortKey: Long,
    val iconRes: Int,
    val gradient: List<Color>,
    val chat: ChatItem?,
    val story: Story?,
)

internal data class SheetAction(
    val title: String,
    val iconRes: Int,
    val danger: Boolean = false,
    val onClick: () -> Unit,
)

internal sealed interface ChatsDialog {
    data class NewChat(val kind: String) : ChatsDialog
    data class EditFolder(val folder: ChatFolder?) : ChatsDialog
    data class DeleteChat(val chat: ChatItem) : ChatsDialog
    data class LeaveChat(val chat: ChatItem) : ChatsDialog
    data class DeleteFolder(val folder: ChatFolder) : ChatsDialog
}

internal fun folderIconRes(icon: String?): Int = when (icon?.trim()?.lowercase()) {
    "user", "personal" -> R.drawable.ic_folder_user
    "group", "groups" -> R.drawable.ic_folder_group
    "channel", "channels" -> R.drawable.ic_folder_channel
    "unread" -> R.drawable.ic_folder_unread
    "star" -> R.drawable.ic_star
    "heart" -> R.drawable.ic_heart
    "music" -> R.drawable.ic_music
    "game" -> R.drawable.ic_gamepad
    "work" -> R.drawable.ic_work
    "chat" -> R.drawable.ic_chat_bubble
    "bell" -> R.drawable.ic_bell
    else -> R.drawable.ic_folder
}

internal fun folderRuleKey(folder: ChatFolder?): String {
    val rule = folder?.includeRule ?: return "direct"
    if (rule.unread == true) return "unread"
    return when (rule.kind) {
        "group" -> "group"
        "channel" -> "channel"
        else -> "direct"
    }
}

internal fun folderRuleLabel(folder: ChatFolder, t: ChatStrings): String = when (folderRuleKey(folder)) {
    "group" -> t.ruleGroups
    "channel" -> t.ruleChannels
    "unread" -> t.ruleUnread
    else -> t.ruleDirect
}

internal fun folderDisplayName(folder: ChatFolder, t: ChatStrings): String {
    val key = folderRuleKey(folder)
    val default = when (key) {
        "group" -> "Groups"
        "channel" -> "Channels"
        "unread" -> "Unread"
        else -> "Personal"
    }
    if (folder.name == default) {
        return when (key) {
            "group" -> t.groups
            "channel" -> t.channels
            "unread" -> t.unread
            else -> t.personal
        }
    }
    return folder.name
}

internal fun sortChats(list: List<ChatItem>): List<ChatItem> = list.sortedWith(
    compareByDescending<ChatItem> { it.pinned }
        .thenByDescending { it.lastMessageAt ?: it.updatedAt },
)

internal fun applyFolder(list: List<ChatItem>, folder: ChatFolder?): List<ChatItem> {
    if (folder == null) return sortChats(list)
    val rule = folder.includeRule ?: return emptyList()
    val filtered = list.filter { chat ->
        var ok = true
        if (rule.kind != null) ok = ok && chat.kind == rule.kind
        if (rule.unread == true) ok = ok && chat.unreadCount > 0
        if (rule.muted != null) ok = ok && chat.muted == rule.muted
        ok
    }
    return sortChats(filtered)
}

internal fun initials(name: String?): String {
    val clean = name?.trim().orEmpty()
    if (clean.isEmpty()) return "FC"
    val parts = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val letters = parts.take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
    return letters.ifEmpty { "FC" }
}

internal fun chatGradient(chat: ChatItem): List<Color> = when (chat.kind) {
    "group" -> listOf(Color(0xFF4C9CFF), Color(0xFF425DFF), Color(0xFF6939FF))
    "channel" -> listOf(Color(0xFFFF55D6), Color(0xFF894DFF))
    "saved" -> listOf(Color(0xFF2F8BFF), Color(0xFF5B45FF))
    "fchat" -> listOf(Color(0xFF8F5BFF), Color(0xFF5545FF))
    else -> listOf(Color(0xFF8B5CF6), Color(0xFF5B45FF))
}

internal fun chatKindIcon(kind: String): Int = when (kind) {
    "group" -> R.drawable.ic_folder_group
    "channel" -> R.drawable.ic_folder_channel
    "saved" -> R.drawable.ic_archive
    "fchat" -> R.drawable.ic_chat_fill
    else -> R.drawable.ic_chat_bubble
}

internal fun notifIcon(kind: String): Int = when (kind) {
    "group" -> R.drawable.ic_folder_group
    "channel" -> R.drawable.ic_folder_channel
    "saved" -> R.drawable.ic_archive
    "fchat" -> R.drawable.ic_chat_fill
    else -> R.drawable.ic_chat_bubble
}

internal fun previewFor(chat: ChatItem, t: ChatStrings): String {
    val body = chat.lastMessage?.trim().orEmpty()
    if (body.isNotEmpty()) return body
    return when (chat.lastMessageKind) {
        "photo" -> t.previewPhoto
        "voice" -> t.previewVoice
        "video", "video_note" -> t.previewVideo
        "audio" -> t.previewAudio
        "document" -> t.previewDocument
        "sticker" -> t.previewSticker
        "poll" -> t.previewPoll
        else -> if (chat.lastMessageAt == null) t.noMessages else t.previewPhoto
    }
}

internal fun formatChatTime(ms: Long?, t: ChatStrings): String {
    if (ms == null) return ""
    val cal = Calendar.getInstance().apply { timeInMillis = ms }
    val now = Calendar.getInstance()
    val sameYear = cal.get(Calendar.YEAR) == now.get(Calendar.YEAR)
    val dayDiff = now.get(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> SimpleDateFormat("h:mm a", Locale.US).format(Date(ms))
        sameYear && dayDiff == 1 -> t.yesterday
        sameYear && dayDiff in 2..6 -> SimpleDateFormat("EEE", Locale.US).format(Date(ms))
        sameYear -> SimpleDateFormat("MMM d", Locale.US).format(Date(ms))
        else -> SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(ms))
    }
}

internal fun formatStoryAge(ms: Long?): String {
    if (ms == null) return ""
    val diff = System.currentTimeMillis() - ms
    val minutes = diff / 60000L
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        minutes < 1440 -> "${minutes / 60}h"
        else -> "${minutes / 1440}d"
    }
}

internal fun buildStoryGroups(
    stories: List<Story>,
    me: FcUser?,
    displayName: String?,
    t: ChatStrings,
): Pair<StoryGroup?, List<StoryGroup>> {
    val mine = stories.filter { it.mine }.sortedByDescending { it.createdAt }
    val own = if (mine.isNotEmpty()) {
        StoryGroup(
            userId = me?.id ?: mine.first().userId,
            name = (me?.displayName ?: displayName)?.takeIf { it.isNotBlank() } ?: t.you,
            avatarUrl = me?.avatarUrl ?: mine.first().avatarUrl,
            stories = mine,
            isMine = true,
        )
    } else null
    val grouped = LinkedHashMap<String, MutableList<Story>>()
    stories.filter { !it.mine }.forEach { story ->
        grouped.getOrPut(story.userId) { mutableListOf() }.add(story)
    }
    val others = grouped.map { (userId, items) ->
        val sorted = items.sortedByDescending { it.createdAt }
        StoryGroup(
            userId = userId,
            name = sorted.first().displayName?.takeIf { it.isNotBlank() } ?: "User",
            avatarUrl = sorted.first().avatarUrl,
            stories = sorted,
            isMine = false,
        )
    }
    return own to others
}

internal fun buildSlides(group: StoryGroup): List<ViewerSlide> {
    val slides = mutableListOf<ViewerSlide>()
    group.stories.forEach { story ->
        if (story.items.isEmpty()) {
            slides.add(ViewerSlide(story, null))
        } else {
            story.items.forEach { item -> slides.add(ViewerSlide(story, item)) }
        }
    }
    return slides
}

internal fun buildNotifEntries(chats: List<ChatItem>, stories: List<Story>, t: ChatStrings): List<NotifEntry> {
    val entries = mutableListOf<NotifEntry>()
    chats.filter { it.unreadCount > 0 }.forEach { chat ->
        val gradient = when (chat.kind) {
            "group" -> listOf(Color(0xFF4C9CFF), Color(0xFF5B4DFF))
            "channel" -> listOf(Color(0xFFFF5ED8), Color(0xFF8F4DFF))
            else -> listOf(Color(0xFF8F5BFF), Color(0xFF5545FF))
        }
        entries.add(
            NotifEntry(
                id = "chat-${chat.id}",
                name = chat.name,
                action = "${chat.unreadCount} ${t.newMessages}",
                sub = previewFor(chat, t),
                timeText = formatChatTime(chat.lastMessageAt, t),
                sortKey = chat.lastMessageAt ?: chat.updatedAt,
                iconRes = notifIcon(chat.kind),
                gradient = gradient,
                chat = chat,
                story = null,
            ),
        )
    }
    stories.filter { !it.mine && !it.viewed }.forEach { story ->
        entries.add(
            NotifEntry(
                id = "story-${story.id}",
                name = story.displayName?.takeIf { it.isNotBlank() } ?: "User",
                action = t.addedAStory,
                sub = story.caption.takeIf { it.isNotBlank() } ?: t.tapToView,
                timeText = formatChatTime(story.createdAt, t),
                sortKey = story.createdAt,
                iconRes = R.drawable.ic_heart_fill,
                gradient = listOf(Color(0xFFFF5B9D), Color(0xFFC541FF)),
                chat = null,
                story = story,
            ),
        )
    }
    return entries.sortedByDescending { it.sortKey }
}

internal fun Modifier.glassSurface(radius: Dp, borderAlpha: Float = 0.26f): Modifier = this
    .shadow(elevation = 28.dp, shape = RoundedCornerShape(radius), clip = false, ambientColor = Color(0xCC000000), spotColor = Color(0xCC000000))
    .clip(RoundedCornerShape(radius))
    .background(
        Brush.linearGradient(
            listOf(Color(0xF0252B52), Color(0xF0141830), Color(0xF00E1226)),
        ),
    )
    .background(Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color(0x00FFFFFF))))
    .border(
        width = 1.dp,
        brush = Brush.linearGradient(
            listOf(
                Color(0xFFB0A0FF).copy(alpha = borderAlpha),
                Color(0xFFB0A0FF).copy(alpha = borderAlpha * 0.35f),
            ),
        ),
        shape = RoundedCornerShape(radius),
    )

@Composable
fun FChatChatsScreen(
    token: String,
    lang: String,
    displayName: String?,
    email: String?,
    prefs: Prefs,
    accounts: List<StoredAccount>,
    onSignOut: () -> Unit,
    onAddAccount: () -> Unit,
    onSwitchAccount: (StoredAccount) -> Unit,
) {
    val t = remember(lang) { chatStrings(lang) }
    val uiFont = remember(lang) { appFont(lang) }
    val scope = rememberCoroutineScope()

    var chats by remember { mutableStateOf<List<ChatItem>>(emptyList()) }
    var stories by remember { mutableStateOf<List<Story>>(emptyList()) }
    var folders by remember { mutableStateOf<List<ChatFolder>>(emptyList()) }
    var me by remember { mutableStateOf<FcUser?>(null) }
    var loading by remember { mutableStateOf(true) }
    var connState by remember { mutableStateOf(if (ApiCache.isOnline()) ConnState.Updating else ConnState.Offline) }
    var error by remember { mutableStateOf<String?>(null) }
    var activeFolderId by remember { mutableStateOf<String?>(null) }
    var archivedOnly by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var accountMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    var notifOpen by remember { mutableStateOf(false) }
    var activeChat by remember { mutableStateOf<ChatItem?>(null) }
    var realtimeRef by remember { mutableStateOf<RealtimeClient?>(null) }
    var lastRealtimeEvent by remember { mutableStateOf("") }
    var realtimeSeq by remember { mutableIntStateOf(0) }
    var viewerVisible by remember { mutableStateOf(false) }
    var viewerGroup by remember { mutableStateOf<StoryGroup?>(null) }
    var likedStoryIds by remember { mutableStateOf(setOf<String>()) }
    var sheetOpen by remember { mutableStateOf(false) }
    var chatMenu by remember { mutableStateOf<ChatItem?>(null) }
    var chatMenuAnchor by remember { mutableStateOf(Offset.Zero) }
    var infoChat by remember { mutableStateOf<ChatItem?>(null) }
    var storyEditorOpen by remember { mutableStateOf(false) }
    var callInfo by remember { mutableStateOf<CallInfo?>(null) }
    var incomingCall by remember { mutableStateOf<CallInfo?>(null) }
    var sheetChat by remember { mutableStateOf<ChatItem?>(null) }
    var sheetFolder by remember { mutableStateOf<ChatFolder?>(null) }
    var dialog by remember { mutableStateOf<ChatsDialog?>(null) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var dialogBusy by remember { mutableStateOf(false) }
    var toastText by remember { mutableStateOf("") }
    var toastVisible by remember { mutableStateOf(false) }
    var toastSeq by remember { mutableIntStateOf(0) }
    var passwordDialogOpen by remember { mutableStateOf(false) }
    var passwordWarnDismissed by remember { mutableStateOf(false) }

    fun showToast(message: String) {
        toastText = message
        toastVisible = true
        toastSeq += 1
    }

    fun errText(e: Throwable): String = when {
        e is FcException && e.code == "network" -> t.networkError
        e is FcException -> e.serverMessage.ifBlank { t.genericError }
        else -> t.genericError
    }

    fun handleActionError(e: FcException) {
        if (e.status == 401) {
            showToast(t.sessionExpired)
            onSignOut()
        } else {
            showToast(errText(e))
        }
    }

    fun replaceChat(updated: ChatItem) {
        chats = chats.map { if (it.id == updated.id) updated else it }
        if (activeChat?.id == updated.id) activeChat = updated
    }

    fun closeSheet() {
        sheetOpen = false
    }

    fun openChatSheet(chat: ChatItem, anchor: Offset = Offset.Zero) {
        accountMenuOpen = false
        moreMenuOpen = false
        sheetChat = null
        sheetFolder = null
        sheetOpen = false
        chatMenu = chat
        chatMenuAnchor = anchor
    }

    fun openFolderSheet(folder: ChatFolder) {
        accountMenuOpen = false
        moreMenuOpen = false
        sheetFolder = folder
        sheetChat = null
        sheetOpen = true
    }

    fun openDialog(next: ChatsDialog) {
        dialogError = null
        dialogBusy = false
        dialog = next
    }

    fun openStory(group: StoryGroup) {
        accountMenuOpen = false
        moreMenuOpen = false
        notifOpen = false
        searching = false
        viewerGroup = group
        viewerVisible = true
    }

    fun togglePin(chat: ChatItem) {
        scope.launch {
            try {
                val updated = FcApi.setChatPinned(token, chat.id, !chat.pinned)
                replaceChat(updated)
                showToast(t.chatUpdated)
            } catch (e: FcException) {
                handleActionError(e)
            }
        }
    }

    fun toggleMute(chat: ChatItem) {
        scope.launch {
            try {
                val updated = FcApi.setChatMuted(token, chat.id, !chat.muted)
                replaceChat(updated)
                showToast(t.chatUpdated)
            } catch (e: FcException) {
                handleActionError(e)
            }
        }
    }

    fun toggleRead(chat: ChatItem) {
        scope.launch {
            try {
                if (chat.unreadCount > 0) {
                    FcApi.markChatRead(token, chat.id)
                    chats = chats.map { if (it.id == chat.id) it.copy(unreadCount = 0) else it }
                    showToast(t.markedRead)
                } else {
                    val updated = FcApi.markChatUnread(token, chat.id)
                    replaceChat(updated)
                    showToast(t.chatUpdated)
                }
            } catch (e: FcException) {
                handleActionError(e)
            }
        }
    }

    fun toggleArchive(chat: ChatItem) {
        scope.launch {
            try {
                val updated = FcApi.setChatArchived(token, chat.id, !chat.archived)
                replaceChat(updated)
                showToast(t.chatUpdated)
            } catch (e: FcException) {
                handleActionError(e)
            }
        }
    }

    fun performDeleteChat(chat: ChatItem) {
        scope.launch {
            try {
                FcApi.deleteChat(token, chat.id)
                chats = chats.filter { it.id != chat.id }
                dialog = null
                showToast(t.chatDeleted)
            } catch (e: FcException) {
                if (e.status == 401) {
                    dialog = null
                    handleActionError(e)
                } else {
                    dialogError = errText(e)
                }
            }
        }
    }

    fun performLeaveChat(chat: ChatItem) {
        scope.launch {
            try {
                FcApi.leaveChat(token, chat.id)
                chats = chats.filter { it.id != chat.id }
                dialog = null
                showToast(t.leftChat)
            } catch (e: FcException) {
                if (e.status == 401) {
                    dialog = null
                    handleActionError(e)
                } else {
                    dialogError = errText(e)
                }
            }
        }
    }

    fun createNewChat(kind: String, name: String, visibility: String) {
        if (dialogBusy) return
        dialogBusy = true
        dialogError = null
        scope.launch {
            try {
                val created = FcApi.createChat(token, kind, name, visibility)
                chats = chats + created
                activeFolderId = null
                archivedOnly = false
                query = ""
                dialog = null
                showToast(if (kind == "group") t.groupCreated else t.channelCreated)
            } catch (e: FcException) {
                if (e.status == 401) {
                    dialog = null
                    handleActionError(e)
                } else {
                    dialogError = errText(e)
                }
            } finally {
                dialogBusy = false
            }
        }
    }

    fun saveFolder(folder: ChatFolder?, name: String, icon: String, rule: String) {
        if (dialogBusy) return
        dialogBusy = true
        dialogError = null
        scope.launch {
            try {
                if (folder == null) {
                    val created = FcApi.createFolder(token, name, icon, rule)
                    folders = folders + created
                    activeFolderId = created.id
                    showToast(t.folderCreated)
                } else {
                    val updated = FcApi.updateFolder(token, folder.id, name, icon, rule)
                    folders = folders.map { if (it.id == updated.id) updated else it }
                    showToast(t.folderUpdated)
                }
                dialog = null
            } catch (e: FcException) {
                if (e.status == 401) {
                    dialog = null
                    handleActionError(e)
                } else {
                    dialogError = errText(e)
                }
            } finally {
                dialogBusy = false
            }
        }
    }

    fun performDeleteFolder(folder: ChatFolder) {
        if (dialogBusy) return
        dialogBusy = true
        dialogError = null
        scope.launch {
            try {
                FcApi.deleteFolder(token, folder.id)
                folders = folders.filter { it.id != folder.id }
                if (activeFolderId == folder.id) activeFolderId = null
                dialog = null
                showToast(t.folderDeleted)
            } catch (e: FcException) {
                if (e.status == 401) {
                    dialog = null
                    handleActionError(e)
                } else {
                    dialogError = errText(e)
                }
            } finally {
                dialogBusy = false
            }
        }
    }

    fun markStoryViewed(storyId: String) {
        val story = stories.firstOrNull { it.id == storyId } ?: return
        if (story.viewed) return
        scope.launch {
            runCatching { FcApi.viewStory(token, storyId) }
            stories = stories.map { if (it.id == storyId) it.copy(viewed = true) else it }
        }
    }

    fun likeStory(storyId: String) {
        val liked = likedStoryIds.contains(storyId)
        scope.launch {
            try {
                FcApi.reactStory(token, storyId, "\u2764\uFE0F")
                likedStoryIds = if (liked) likedStoryIds - storyId else likedStoryIds + storyId
            } catch (e: FcException) {
                handleActionError(e)
            }
        }
    }

    val replyToStory: suspend (String, String) -> Boolean = { storyId, text ->
        try {
            FcApi.replyStory(token, storyId, text)
            true
        } catch (e: FcException) {
            if (e.status == 401) onSignOut()
            false
        }
    }

    fun clearAllNotifications() {
        scope.launch {
            val unreadChats = chats.filter { it.unreadCount > 0 }
            val unviewedStories = stories.filter { !it.mine && !it.viewed }
            unreadChats.forEach { chat -> runCatching { FcApi.markChatRead(token, chat.id) } }
            unviewedStories.forEach { story -> runCatching { FcApi.viewStory(token, story.id) } }
            chats = chats.map { if (it.unreadCount > 0) it.copy(unreadCount = 0) else it }
            stories = stories.map { if (!it.mine) it.copy(viewed = true) else it }
            showToast(t.notificationsCleared)
        }
    }

    suspend fun seedFolders(): List<ChatFolder> {
        val defaults = listOf(
            Triple("Personal", "user", "direct"),
            Triple("Groups", "group", "group"),
            Triple("Channels", "channel", "channel"),
            Triple("Unread", "unread", "unread"),
        )
        val created = mutableListOf<ChatFolder>()
        for (item in defaults) {
            val folder = runCatching { FcApi.createFolder(token, item.first, item.second, item.third) }.getOrNull()
            if (folder != null) created.add(folder)
        }
        return created
    }

    suspend fun loadData(showSpinner: Boolean) {
        val online = ApiCache.isOnline()
        ApiCache.beginFetch()
        connState = if (online) ConnState.Updating else ConnState.Offline
        if (showSpinner) {
            loading = true
            error = null
        }
        try {
            val user = FcApi.me(token)
            me = user
            val freshChats = FcApi.fetchChats(token)
            chats = freshChats
            val open = activeChat
            if (open != null) activeChat = freshChats.firstOrNull { it.id == open.id }
            var freshFolders = runCatching { FcApi.fetchFolders(token) }.getOrElse { emptyList() }
            if (freshFolders.isEmpty() && !prefs.foldersSeeded && ApiCache.isOnline()) {
                freshFolders = seedFolders()
                if (freshFolders.isEmpty()) {
                    freshFolders = runCatching { FcApi.fetchFolders(token) }.getOrElse { emptyList() }
                }
                prefs.foldersSeeded = true
            }
            folders = freshFolders
            val active = activeFolderId
            if (active != null && freshFolders.none { it.id == active }) activeFolderId = null
            stories = runCatching { FcApi.fetchStories(token) }.getOrElse { emptyList() }
            error = null
        } catch (e: FcException) {
            if (e.status == 401) {
                showToast(t.sessionExpired)
                onSignOut()
                return
            }
            if (chats.isEmpty()) error = errText(e)
        } catch (e: Exception) {
            if (chats.isEmpty()) error = t.loadFailed
        } finally {
            connState = if (ApiCache.isOnline() && !ApiCache.usedCache) ConnState.Connected else ConnState.Offline
            loading = false
        }
    }

    LaunchedEffect(token) {
        chats = emptyList()
        stories = emptyList()
        folders = emptyList()
        me = null
        activeChat = null
        activeFolderId = null
        archivedOnly = false
        query = ""
        error = null
        loading = true
        loadData(true)
        while (true) {
            delay(if (connState == ConnState.Offline) 4000 else 25000)
            loadData(false)
        }
    }

    DisposableEffect(token) {
        val realtime = RealtimeClient(token) { raw ->
            lastRealtimeEvent = raw
            realtimeSeq += 1
            if (raw.isNotBlank()) {
                val evt = runCatching { JSONObject(raw) }.getOrNull()
                val type = evt?.optString("type") ?: ""
                if (type == "call.incoming") {
                    val c = evt?.optJSONObject("call")?.let { parseCallInfo(it) }
                    if (c != null && c.status == "active" && c.creatorId != me?.id && callInfo == null) incomingCall = c
                } else if (type == "call.ended" || type == "call.cancelled") {
                    val cid = evt?.optString("callId") ?: ""
                    if (callInfo != null && (cid.isBlank() || callInfo?.id == cid)) callInfo = null
                    if (incomingCall != null && (cid.isBlank() || incomingCall?.id == cid)) incomingCall = null
                }
            }
            if (raw.isNotBlank() && !raw.contains("\"typing\"")) {
                scope.launch { loadData(false) }
            }
        }
        realtimeRef = realtime
        realtime.connect()
        onDispose {
            realtimeRef = null
            realtime.close()
        }
    }

    LaunchedEffect(toastSeq) {
        if (toastVisible) {
            delay(2400)
            toastVisible = false
        }
    }

    LaunchedEffect(sheetOpen) {
        if (!sheetOpen) {
            delay(240)
            sheetChat = null
            sheetFolder = null
        }
    }

    LaunchedEffect(viewerVisible) {
        if (!viewerVisible) {
            delay(340)
            if (!viewerVisible) viewerGroup = null
        }
    }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }

    val unreadTotal = chats.filter { !it.archived }.sumOf { it.unreadCount }
    val archivedCount = chats.count { it.archived }
    val activeFolder = folders.firstOrNull { it.id == activeFolderId }
    val baseChats = chats.filter { if (archivedOnly) it.archived else !it.archived }
    val folderChats = applyFolder(baseChats, activeFolder)
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    val visibleChats = if (normalizedQuery.isEmpty()) {
        folderChats
    } else {
        folderChats.filter { chat ->
            chat.name.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                previewFor(chat, t).lowercase(Locale.ROOT).contains(normalizedQuery)
        }
    }
    val storyPair = buildStoryGroups(stories, me, displayName, t)
    val ownStoryGroup = storyPair.first
    val otherStoryGroups = storyPair.second
    val notifEntries = buildNotifEntries(chats, stories, t)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF13162C), Color(0xFF070A14), Color(0xFF04060E)),
                    radius = 1400f,
                ),
            ),
    ) {
        val wide = maxWidth.value >= ChatWideBreakpointDp
        val scale = if (wide) {
            min(maxWidth.value / 820f, maxHeight.value / 700f).coerceIn(1f, 1.35f)
        } else {
            maxWidth.value / ChatDesignWidthDp
        }
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(baseDensity.density * scale, baseDensity.fontScale),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val frame = if (wide) {
                    Modifier
                        .width(ChatDesignWidthDp.dp)
                        .fillMaxHeight()
                        .padding(vertical = 12.dp)
                        .shadow(30.dp, RoundedCornerShape(34.dp), clip = false, ambientColor = Color(0xCC000000), spotColor = Color(0xCC000000))
                        .clip(RoundedCornerShape(34.dp))
                        .border(1.dp, Color(0x24A09CE6), RoundedCornerShape(34.dp))
                } else {
                    Modifier
                        .width(ChatDesignWidthDp.dp)
                        .fillMaxHeight()
                }
                Box(modifier = frame) {
                    ChatBackground(Modifier.fillMaxSize())
                    val openChat = activeChat
                    if (openChat != null) {
                        ConversationScreen(
                            token = token,
                            lang = lang,
                            chat = openChat,
                            chats = chats,
                            me = me,
                            t = t,
                            realtime = realtimeRef,
                            realtimeEvent = lastRealtimeEvent,
                            realtimeSeq = realtimeSeq,
                            onBack = { activeChat = null },
                            onRead = {
                                chats = chats.map { if (it.id == openChat.id) it.copy(unreadCount = 0) else it }
                                if (activeChat?.id == openChat.id) activeChat = openChat.copy(unreadCount = 0)
                            },
                            onToast = { message -> showToast(message) },
                            onSignOut = onSignOut,
                            onChatUpdated = { updated -> replaceChat(updated) },
                            onLeft = {
                                activeChat = null
                                scope.launch { loadData(false) }
                            },
                        )
                    } else {
                    Column(Modifier.fillMaxSize().systemBarsPadding()) {
                        Spacer(Modifier.height(6.dp))
                        TopBar(
                            modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 17.dp),
                            searching = searching,
                            query = query,
                            accountMenuOpen = accountMenuOpen,
                            hasNotifDot = notifEntries.isNotEmpty(),
                            connState = connState,
                            t = t,
                            onQueryChange = { query = it },
                            onOpenSearch = {
                                accountMenuOpen = false
                                moreMenuOpen = false
                                searching = true
                                query = ""
                            },
                            onCloseSearch = {
                                searching = false
                                query = ""
                            },
                            onBrandClick = {
                                moreMenuOpen = false
                                accountMenuOpen = !accountMenuOpen
                            },
                            onNotifClick = {
                                accountMenuOpen = false
                                moreMenuOpen = false
                                searching = false
                                notifOpen = true
                            },
                            onMoreClick = {
                                accountMenuOpen = false
                                moreMenuOpen = !moreMenuOpen
                            },
                        )
                        Spacer(Modifier.height(14.dp))
                        StoryStrip(
                            ownGroup = ownStoryGroup,
                            groups = otherStoryGroups,
                            t = t,
                            onOpen = { group -> openStory(group) },
                            onAdd = { storyEditorOpen = true },
                        )
                        Spacer(Modifier.height(12.dp))
                        FilterStrip(
                            folders = folders,
                            activeFolderId = activeFolderId,
                            unreadTotal = unreadTotal,
                            t = t,
                            onSelect = { id ->
                                activeFolderId = id
                                archivedOnly = false
                            },
                            onFolderLongPress = { folder -> openFolderSheet(folder) },
                        )
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when {
                                loading && chats.isEmpty() -> Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    ChatSpinner(color = ChatColors.Accent, size = 28.dp)
                                    Spacer(Modifier.height(10.dp))
                                    Text(t.loading, color = ChatColors.Faint, fontSize = 13.sp)
                                }

                                error != null && chats.isEmpty() -> Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = error ?: t.loadFailed,
                                        color = ChatColors.Faint,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp),
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    GlassButton(
                                        text = t.retry,
                                        primary = true,
                                        enabled = true,
                                        busy = false,
                                        onClick = { scope.launch { loadData(true) } },
                                    )
                                }

                                visibleChats.isEmpty() -> Text(
                                    text = t.noChats,
                                    color = ChatColors.Faint,
                                    fontSize = 13.sp,
                                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 44.dp),
                                )

                                else -> LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(visibleChats, key = { _, chat -> chat.id }) { index, chat ->
                                        ChatCard(
                                            chat = chat,
                                            selected = index == 0 && normalizedQuery.isEmpty(),
                                            t = t,
                                            onClick = { activeChat = chat },
                                            onLongClick = { anchor -> openChatSheet(chat, anchor) },
                                        )
                                    }
                                }
                            }
                        }
                        BottomNav(
                            unreadTotal = unreadTotal,
                            t = t,
                            onSoon = { message -> showToast(message) },
                        )
                    }
                    }

                    // Account menu
                    val accountTransition = updateTransition(accountMenuOpen, label = "accountMenu")
                    val accountAlpha by accountTransition.animateFloat(
                        transitionSpec = { tween(180) },
                        label = "accountAlpha",
                    ) { if (it) 1f else 0f }
                    val accountScale by accountTransition.animateFloat(
                        transitionSpec = {
                            tween(240, easing = CubicBezierEasing(0.2f, 0.85f, 0.3f, 1.08f))
                        },
                        label = "accountScale",
                    ) { if (it) 1f else 0.92f }
                    val accountOffset by accountTransition.animateFloat(
                        transitionSpec = { tween(220) },
                        label = "accountOffset",
                    ) { if (it) 0f else -8f }
                    if (accountMenuOpen || accountAlpha > 0.01f) {
                        Box(Modifier.fillMaxSize()) {
                            if (accountMenuOpen) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .pointerInput(Unit) {
                                            detectTapGestures { accountMenuOpen = false }
                                        },
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .statusBarsPadding()
                                    .padding(top = 64.dp, start = 16.dp)
                                    .graphicsLayer {
                                        alpha = accountAlpha
                                        scaleX = accountScale
                                        scaleY = accountScale
                                        translationY = accountOffset
                                        transformOrigin = TransformOrigin(0f, 0f)
                                    },
                            ) {
                                AccountMenuCard(
                                    me = me,
                                    displayName = displayName,
                                    email = email,
                                    accounts = accounts,
                                    t = t,
                                    onCurrent = {
                                        accountMenuOpen = false
                                    },
                                    onAddAccount = {
                                        accountMenuOpen = false
                                        onAddAccount()
                                    },
                                    onSwitchAccount = { account ->
                                        accountMenuOpen = false
                                        onSwitchAccount(account)
                                    },
                                )
                            }
                        }
                    }

                    // Three-dot menu
                    val moreTransition = updateTransition(moreMenuOpen, label = "moreMenu")
                    val moreAlpha by moreTransition.animateFloat(
                        transitionSpec = { tween(180) },
                        label = "moreAlpha",
                    ) { if (it) 1f else 0f }
                    val moreScale by moreTransition.animateFloat(
                        transitionSpec = {
                            tween(240, easing = CubicBezierEasing(0.2f, 0.85f, 0.3f, 1.08f))
                        },
                        label = "moreScale",
                    ) { if (it) 1f else 0.88f }
                    val moreOffset by moreTransition.animateFloat(
                        transitionSpec = { tween(220) },
                        label = "moreOffset",
                    ) { if (it) 0f else -8f }
                    if (moreMenuOpen || moreAlpha > 0.01f) {
                        Box(Modifier.fillMaxSize()) {
                            if (moreMenuOpen) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .pointerInput(Unit) {
                                            detectTapGestures { moreMenuOpen = false }
                                        },
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(top = 64.dp, end = 14.dp)
                                    .graphicsLayer {
                                        alpha = moreAlpha
                                        scaleX = moreScale
                                        scaleY = moreScale
                                        translationY = moreOffset
                                        transformOrigin = TransformOrigin(1f, 0f)
                                    },
                            ) {
                                MoreMenuCard(
                                    archivedOnly = archivedOnly,
                                    archivedCount = archivedCount,
                                    t = t,
                                    onNewGroup = {
                                        moreMenuOpen = false
                                        openDialog(ChatsDialog.NewChat("group"))
                                    },
                                    onNewChannel = {
                                        moreMenuOpen = false
                                        openDialog(ChatsDialog.NewChat("channel"))
                                    },
                                    onNewFolder = {
                                        moreMenuOpen = false
                                        openDialog(ChatsDialog.EditFolder(null))
                                    },
                                    onArchived = {
                                        moreMenuOpen = false
                                        archivedOnly = !archivedOnly
                                        activeFolderId = null
                                        query = ""
                                    },
                                    onMarkAllRead = {
                                        moreMenuOpen = false
                                        clearAllNotifications()
                                    },
                                    onRefresh = {
                                        moreMenuOpen = false
                                        scope.launch { loadData(true) }
                                    },
                                    onSignOut = {
                                        moreMenuOpen = false
                                        onSignOut()
                                    },
                                )
                            }
                        }
                    }

                    // Long press sheet for a chat or a folder
                    val sheetTransition = updateTransition(sheetOpen, label = "sheet")
                    val sheetAlpha by sheetTransition.animateFloat(
                        transitionSpec = { tween(180) },
                        label = "sheetAlpha",
                    ) { if (it) 1f else 0f }
                    val sheetScale by sheetTransition.animateFloat(
                        transitionSpec = {
                            tween(220, easing = CubicBezierEasing(0.2f, 0.85f, 0.3f, 1.04f))
                        },
                        label = "sheetScale",
                    ) { if (it) 1f else 0.94f }
                    val sheetOffset by sheetTransition.animateFloat(
                        transitionSpec = { tween(220) },
                        label = "sheetOffset",
                    ) { if (it) 0f else 18f }
                    if (sheetOpen || sheetAlpha > 0.01f) {
                        Box(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = sheetAlpha }
                                    .background(Color(0x80000000))
                                    .then(
                                        if (sheetOpen) {
                                            Modifier.pointerInput(Unit) {
                                                detectTapGestures { sheetOpen = false }
                                            }
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 18.dp)
                                    .graphicsLayer {
                                        alpha = sheetAlpha
                                        scaleX = sheetScale
                                        scaleY = sheetScale
                                        translationY = sheetOffset
                                        transformOrigin = TransformOrigin(0.5f, 1f)
                                    },
                            ) {
                                val currentChat = sheetChat
                                val currentFolder = sheetFolder
                                if (currentChat != null) {
                                    val actions = mutableListOf<SheetAction>()
                                    actions.add(
                                        SheetAction(
                                            title = if (currentChat.pinned) t.unpin else t.pin,
                                            iconRes = R.drawable.ic_pin,
                                            onClick = {
                                                closeSheet()
                                                togglePin(currentChat)
                                            },
                                        ),
                                    )
                                    actions.add(
                                        SheetAction(
                                            title = if (currentChat.muted) t.unmute else t.mute,
                                            iconRes = if (currentChat.muted) R.drawable.ic_bell else R.drawable.ic_bell_off,
                                            onClick = {
                                                closeSheet()
                                                toggleMute(currentChat)
                                            },
                                        ),
                                    )
                                    actions.add(
                                        SheetAction(
                                            title = if (currentChat.unreadCount > 0) t.markRead else t.markUnread,
                                            iconRes = R.drawable.ic_check_double,
                                            onClick = {
                                                closeSheet()
                                                toggleRead(currentChat)
                                            },
                                        ),
                                    )
                                    actions.add(
                                        SheetAction(
                                            title = if (currentChat.archived) t.unarchive else t.archive,
                                            iconRes = R.drawable.ic_archive,
                                            onClick = {
                                                closeSheet()
                                                toggleArchive(currentChat)
                                            },
                                        ),
                                    )
                                    if (currentChat.kind == "group" || currentChat.kind == "channel") {
                                        if (currentChat.isOwner) {
                                            actions.add(
                                                SheetAction(
                                                    title = t.deleteChat,
                                                    iconRes = R.drawable.ic_trash,
                                                    danger = true,
                                                    onClick = {
                                                        closeSheet()
                                                        openDialog(ChatsDialog.DeleteChat(currentChat))
                                                    },
                                                ),
                                            )
                                        } else {
                                            actions.add(
                                                SheetAction(
                                                    title = t.leaveChat,
                                                    iconRes = R.drawable.ic_logout,
                                                    danger = true,
                                                    onClick = {
                                                        closeSheet()
                                                        openDialog(ChatsDialog.LeaveChat(currentChat))
                                                    },
                                                ),
                                            )
                                        }
                                    }
                                    GlassSheetCard(
                                        header = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                ChatAvatar(currentChat, 40.dp)
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = currentChat.name,
                                                        color = ChatColors.Text,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = previewFor(currentChat, t),
                                                        color = ChatColors.Preview,
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        },
                                        actions = actions,
                                    )
                                } else if (currentFolder != null) {
                                    val count = applyFolder(chats.filter { !it.archived }, currentFolder).size
                                    val actions = listOf(
                                        SheetAction(
                                            title = t.renameFolder,
                                            iconRes = R.drawable.ic_edit,
                                            onClick = {
                                                closeSheet()
                                                openDialog(ChatsDialog.EditFolder(currentFolder))
                                            },
                                        ),
                                        SheetAction(
                                            title = t.deleteFolder,
                                            iconRes = R.drawable.ic_trash,
                                            danger = true,
                                            onClick = {
                                                closeSheet()
                                                openDialog(ChatsDialog.DeleteFolder(currentFolder))
                                            },
                                        ),
                                    )
                                    GlassSheetCard(
                                        header = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                FolderIconTile(currentFolder.icon, 40.dp)
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = folderDisplayName(currentFolder, t),
                                                        color = ChatColors.Text,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${folderRuleLabel(currentFolder, t)} \u00B7 $count ${t.navChats}",
                                                        color = ChatColors.Preview,
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        },
                                        actions = actions,
                                    )
                                }
                            }
                        }
                    }

                    // Toast
                    AnimatedVisibility(
                        visible = toastVisible,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180)),
                        exit = fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(start = 24.dp, end = 24.dp, bottom = 104.dp),
                    ) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color(0xF511142A))
                                .border(1.dp, Color(0x479280E6), RoundedCornerShape(13.dp))
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = toastText,
                                color = Color(0xFFECEBFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    // Notifications panel
                    AnimatedVisibility(
                        visible = notifOpen,
                        enter = fadeIn(tween(200)) + scaleIn(
                            initialScale = 0.12f,
                            transformOrigin = TransformOrigin(0.78f, 0.08f),
                            animationSpec = tween(420, easing = CubicBezierEasing(0.2f, 0.82f, 0.28f, 1.04f)),
                        ),
                        exit = fadeOut(tween(160)) + scaleOut(
                            targetScale = 0.12f,
                            transformOrigin = TransformOrigin(0.78f, 0.08f),
                            animationSpec = tween(280),
                        ),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        NotificationsPanel(
                            entries = notifEntries,
                            t = t,
                            onBack = { notifOpen = false },
                            onMarkAllRead = { clearAllNotifications() },
                            onEntryClick = { entry ->
                                val chat = entry.chat
                                val story = entry.story
                                if (story != null) {
                                    val group = otherStoryGroups.firstOrNull { it.userId == story.userId }
                                    if (group != null) {
                                        notifOpen = false
                                        openStory(group)
                                    } else {
                                        markStoryViewed(story.id)
                                    }
                                } else if (chat != null) {
                                    scope.launch {
                                        runCatching { FcApi.markChatRead(token, chat.id) }
                                        chats = chats.map { if (it.id == chat.id) it.copy(unreadCount = 0) else it }
                                        showToast(t.markedRead)
                                    }
                                }
                            },
                        )
                    }

                    // Story viewer
                    AnimatedVisibility(
                        visible = viewerVisible,
                        enter = fadeIn(tween(200)) + scaleIn(
                            initialScale = 1.08f,
                            animationSpec = tween(300, easing = CubicBezierEasing(0.2f, 0.85f, 0.3f, 1.02f)),
                        ),
                        exit = fadeOut(tween(180)) + scaleOut(
                            targetScale = 1.04f,
                            animationSpec = tween(220),
                        ),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val group = viewerGroup
                        if (group != null) {
                            StoryViewer(
                                group = group,
                                likedIds = likedStoryIds,
                                t = t,
                                onClose = { viewerVisible = false },
                                onView = { storyId -> markStoryViewed(storyId) },
                                onLike = { storyId -> likeStory(storyId) },
                                onReply = replyToStory,
                                onDelete = { storyId ->
                                    scope.launch {
                                        try {
                                            FcApi.deleteStory(token, storyId)
                                            showToast(t.storyDeleted)
                                            viewerVisible = false
                                            runCatching { FcApi.fetchStories(token) }.getOrNull()?.let { stories = it }
                                        } catch (e: FcException) {
                                            handleActionError(e)
                                        }
                                    }
                                },
                                onToast = { message -> showToast(message) },
                            )
                        }
                    }

                    // Wide anchored chat context menu.
                    val menuChat = chatMenu
                    if (menuChat != null) {
                        AnchoredPopup(anchor = chatMenuAnchor, onDismiss = { chatMenu = null }) { dismiss ->
                            WideChatMenu(
                                chat = menuChat,
                                t = t,
                                font = uiFont,
                                onDismiss = { chatMenu = null },
                                onOpen = { dismiss(); activeChat = menuChat },
                                onInfo = { dismiss(); infoChat = menuChat },
                                onPin = { dismiss(); togglePin(menuChat) },
                                onMute = { dismiss(); toggleMute(menuChat) },
                                onRead = { dismiss(); toggleRead(menuChat) },
                                onArchive = { dismiss(); toggleArchive(menuChat) },
                                onLeaveOrDelete = {
                                    dismiss()
                                    openDialog(if (menuChat.isOwner) ChatsDialog.DeleteChat(menuChat) else ChatsDialog.LeaveChat(menuChat))
                                },
                                canDelete = menuChat.isOwner,
                            )
                        }
                    }

                    // Story editor.
                    if (storyEditorOpen) {
                        StoryEditorScreen(
                            token = token,
                            t = t,
                            font = uiFont,
                            onDismiss = { storyEditorOpen = false },
                            onPosted = { _ ->
                                storyEditorOpen = false
                                scope.launch {
                                    runCatching { FcApi.fetchStories(token) }.getOrNull()?.let { stories = it }
                                }
                            },
                            onToast = { message -> showToast(message) },
                        )
                    }

                    // Chat info.
                    val infoTarget = infoChat
                    if (infoTarget != null) {
                        ChatInfoPanel(
                            token = token,
                            chat = chats.firstOrNull { it.id == infoTarget.id } ?: infoTarget,
                            me = me,
                            t = t,
                            font = uiFont,
                            onDismiss = { infoChat = null },
                            onChatUpdated = { updated -> replaceChat(updated) },
                            onStartCall = { kind ->
                                infoChat = null
                                scope.launch {
                                    try {
                                        val started = FcApi.startCall(token, chatId = infoTarget.id, kind = kind)
                                        callInfo = runCatching { FcApi.joinCall(token, started.id) }.getOrDefault(started)
                                    } catch (e: FcException) {
                                        handleActionError(e)
                                    }
                                }
                            },
                            onSearch = {
                                infoChat = null
                                activeChat = infoTarget
                            },
                            onToast = { message -> showToast(message) },
                            onRemoved = {
                                infoChat = null
                                if (activeChat?.id == infoTarget.id) activeChat = null
                                scope.launch { loadData(false) }
                            },
                        )
                    }

                    // Active call page.
                    val liveCall = callInfo
                    if (liveCall != null) {
                        CallOverlay(
                            token = token,
                            initial = liveCall,
                            me = me,
                            realtime = realtimeRef,
                            t = t,
                            font = uiFont,
                            chatName = liveCall.title ?: chats.firstOrNull { it.id == liveCall.chatId }?.name ?: t.navCalls,
                            onEnded = { callInfo = null },
                            onToast = { message -> showToast(message) },
                        )
                    }

                    // Incoming call card while on the chat list.
                    val ring = incomingCall
                    if (ring != null && callInfo == null && activeChat == null && !storyEditorOpen) {
                        IncomingCallCard(
                            call = ring,
                            t = t,
                            font = uiFont,
                            onDecline = {
                                scope.launch {
                                    runCatching { FcApi.leaveCall(token, ring.id) }
                                    incomingCall = null
                                }
                            },
                            onAccept = {
                                scope.launch {
                                    try {
                                        val joined = FcApi.joinCall(token, ring.id)
                                        incomingCall = null
                                        callInfo = joined
                                    } catch (e: FcException) {
                                        handleActionError(e)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    val openDialogValue = dialog
    if (openDialogValue != null) {
        when (openDialogValue) {
            is ChatsDialog.NewChat -> NewChatDialog(
                kind = openDialogValue.kind,
                t = t,
                busy = dialogBusy,
                error = dialogError,
                onDismiss = { if (!dialogBusy) dialog = null },
                onCreate = { name, visibility -> createNewChat(openDialogValue.kind, name, visibility) },
            )

            is ChatsDialog.EditFolder -> FolderDialog(
                folder = openDialogValue.folder,
                t = t,
                busy = dialogBusy,
                error = dialogError,
                onDismiss = { if (!dialogBusy) dialog = null },
                onSave = { name, icon, rule -> saveFolder(openDialogValue.folder, name, icon, rule) },
            )

            is ChatsDialog.DeleteChat -> ConfirmDialog(
                title = t.deleteChat,
                message = t.deleteChatConfirm,
                confirmText = t.delete,
                t = t,
                busy = dialogBusy,
                error = dialogError,
                onDismiss = { if (!dialogBusy) dialog = null },
                onConfirm = { performDeleteChat(openDialogValue.chat) },
            )

            is ChatsDialog.LeaveChat -> ConfirmDialog(
                title = t.leaveChat,
                message = t.leaveChatConfirm,
                confirmText = t.leaveChat,
                t = t,
                busy = dialogBusy,
                error = dialogError,
                onDismiss = { if (!dialogBusy) dialog = null },
                onConfirm = { performLeaveChat(openDialogValue.chat) },
            )

            is ChatsDialog.DeleteFolder -> ConfirmDialog(
                title = t.deleteFolder,
                message = t.deleteFolderConfirm,
                confirmText = t.delete,
                t = t,
                busy = dialogBusy,
                error = dialogError,
                onDismiss = { if (!dialogBusy) dialog = null },
                onConfirm = { performDeleteFolder(openDialogValue.folder) },
            )
        }
    }

    if (passwordDialogOpen) {
        CreatePasswordDialog(
            token = token,
            t = t,
            font = uiFont,
            onDismiss = { passwordDialogOpen = false },
            onCreated = { user ->
                me = user
                passwordDialogOpen = false
                passwordWarnDismissed = true
                showToast(t.passwordCreated)
            },
        )
    }

    val needPasswordWarn = me != null && !me!!.hasPassword && !passwordWarnDismissed && !passwordDialogOpen
    if (needPasswordWarn) {
        PasswordWarningDialog(
            t = t,
            font = uiFont,
            onDismiss = { passwordWarnDismissed = true },
            onCreate = {
                passwordWarnDismissed = true
                passwordDialogOpen = true
            },
        )
    }
}
