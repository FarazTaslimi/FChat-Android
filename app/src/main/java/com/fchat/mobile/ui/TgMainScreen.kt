package com.fchat.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.fchat.mobile.R
import com.fchat.mobile.data.ChatFolder
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.ChatMember
import com.fchat.mobile.data.DiscoverItem
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.GlobalSearchResult
import com.fchat.mobile.data.StoredAccount
import com.fchat.mobile.data.Story
import com.fchat.mobile.data.createChat
import com.fchat.mobile.data.deleteChat
import com.fchat.mobile.data.discoverPublic
import com.fchat.mobile.data.joinByInvite
import com.fchat.mobile.data.joinPublicChat
import com.fchat.mobile.data.leaveChat
import com.fchat.mobile.data.markChatRead
import com.fchat.mobile.data.markChatUnread
import com.fchat.mobile.data.searchGlobal
import com.fchat.mobile.data.searchPeople
import com.fchat.mobile.data.setChatArchived
import com.fchat.mobile.data.setChatMuted
import com.fchat.mobile.data.setChatNotifyLevel
import com.fchat.mobile.data.setChatPinned
import com.fchat.mobile.data.startDirectChat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppRoute {
    Chats,
    Contacts,
    Calls,
    Feed,
    Productivity,
    BotsStickers,
    Bookmarks,
    Settings,
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TgMainScreen(
    token: String,
    user: FcUser?,
    dark: Boolean,
    connected: Boolean,
    chats: List<ChatItem>,
    stories: List<Story>,
    folders: List<ChatFolder>,
    onlineUsers: Set<String>,
    typingLabels: Map<String, String>,
    accounts: List<StoredAccount>,
    onToggleDark: () -> Unit,
    onRefresh: () -> Unit,
    onOpenChat: (ChatItem) -> Unit,
    onOpenStory: (Story) -> Unit,
    onOpenStoryComposer: () -> Unit,
    onOpenRoute: (AppRoute) -> Unit,
    onAddAccount: () -> Unit,
    onSwitchAccount: (StoredAccount) -> Unit,
    onShowSetPassword: () -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var selectedTab by remember { mutableStateOf("all") }
    var showArchived by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var menuChat by remember { mutableStateOf<ChatItem?>(null) }
    var showComposeSheet by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf<String?>(null) } // "group" | "channel"
    var showInviteDialog by remember { mutableStateOf(false) }
    var showAccountsInDrawer by remember { mutableStateOf(false) }

    BackHandler(enabled = drawerState.isOpen || searchOpen || showArchived) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            searchOpen -> { searchOpen = false; searchQuery = "" }
            showArchived -> showArchived = false
        }
    }

    val archivedChats = remember(chats) { chats.filter { it.archived } }
    val activeChats = remember(chats, showArchived) {
        val base = if (showArchived) archivedChats else chats.filter { !it.archived }
        base.sortedWith(
            compareByDescending<ChatItem> { it.pinned }
                .thenByDescending { it.pinnedAt ?: 0L }
                .thenByDescending { it.lastMessageAt ?: it.updatedAt },
        )
    }

    val filteredChats = remember(activeChats, selectedTab, folders) {
        when (selectedTab) {
            "all" -> activeChats
            "unread" -> activeChats.filter { it.unreadCount > 0 }
            "direct" -> activeChats.filter { it.kind == "direct" || it.kind == "saved" }
            "group" -> activeChats.filter { it.kind == "group" }
            "channel" -> activeChats.filter { it.kind == "channel" }
            else -> {
                val f = folders.firstOrNull { it.id == selectedTab }
                if (f?.includeRule == null) activeChats
                else activeChats.filter { c ->
                    val r = f.includeRule
                    val kindOk = r.kind == null || c.kind == r.kind
                    val unreadOk = r.unread != true || c.unreadCount > 0
                    val mutedOk = r.muted == null || c.muted == r.muted
                    kindOk && unreadOk && mutedOk
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = tg.surface,
                modifier = Modifier.width(300.dp),
            ) {
                Column(modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState())) {
                    // Iconic Telegram Drawer Header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tg.drawerHeaderBg)
                            .statusBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            TgAvatar(
                                seed = user?.id ?: "me",
                                name = user?.displayName ?: "FChat",
                                avatarUrl = user?.avatarUrl,
                                size = 64.dp,
                                modifier = Modifier.clickable {
                                    scope.launch { drawerState.close() }
                                    onOpenRoute(AppRoute.Settings)
                                },
                            )
                            IconButton(onClick = onToggleDark) {
                                Image(
                                    painter = painterResource(if (dark) R.drawable.ic_sun else R.drawable.ic_moon),
                                    contentDescription = "Theme",
                                    colorFilter = ColorFilter.tint(Color.White),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAccountsInDrawer = !showAccountsInDrawer },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = listOfNotNull(user?.displayName ?: "FChat User", user?.emojiStatus).joinToString(" "),
                                    color = Color.White,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = font,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = user?.username?.let { "@$it" } ?: (user?.email ?: ""),
                                    color = Color(0xFFD0E2F2),
                                    fontSize = 13.sp,
                                    fontFamily = font,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Image(
                                painter = painterResource(R.drawable.ic_caret_down),
                                contentDescription = "Accounts",
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAccountsInDrawer, enter = expandVertically(), exit = shrinkVertically()) {
                        Column(modifier = Modifier.fillMaxWidth().background(tg.bg)) {
                            accounts.forEach { acc ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            scope.launch { drawerState.close() }
                                            onSwitchAccount(acc)
                                        }
                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    TgAvatar(seed = acc.email, name = acc.displayName ?: acc.email, avatarUrl = null, size = 34.dp)
                                    Text(
                                        text = acc.displayName ?: acc.email,
                                        color = tg.text,
                                        fontSize = 14.5.sp,
                                        fontFamily = font,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (acc.token == token) {
                                        Image(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = "Active",
                                            colorFilter = ColorFilter.tint(tg.accent),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            TgRowItem(
                                icon = R.drawable.ic_plus,
                                title = "Add Account",
                                iconTint = tg.accent,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    onAddAccount()
                                },
                            )
                            HorizontalDivider(color = tg.divider, thickness = 1.dp)
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    TgRowItem(R.drawable.ic_user, "My Profile") {
                        scope.launch { drawerState.close() }
                        onOpenRoute(AppRoute.Settings)
                    }
                    HorizontalDivider(color = tg.divider, thickness = 0.7.dp)
                    TgRowItem(R.drawable.ic_folder_group, "New Group") {
                        scope.launch { drawerState.close() }
                        showCreateGroupDialog = "group"
                    }
                    TgRowItem(R.drawable.ic_folder_channel, "New Channel") {
                        scope.launch { drawerState.close() }
                        showCreateGroupDialog = "channel"
                    }
                    TgRowItem(R.drawable.ic_folder_user, "Contacts") {
                        scope.launch { drawerState.close() }
                        onOpenRoute(AppRoute.Contacts)
                    }
                    TgRowItem(R.drawable.ic_call, "Calls") {
                        scope.launch { drawerState.close() }
                        onOpenRoute(AppRoute.Calls)
                    }
                    TgRowItem(R.drawable.ic_bookmark, "Saved Messages") {
                        scope.launch { drawerState.close() }
                        val saved = chats.firstOrNull { it.kind == "saved" }
                        if (saved != null) onOpenChat(saved) else onToast("Saved Messages not ready yet")
                    }
                    HorizontalDivider(color = tg.divider, thickness = 0.7.dp)
                    TgRowItem(R.drawable.ic_compass, "Social Feed") {
                        scope.launch { drawerState.close() }
                        onOpenRoute(AppRoute.Feed)
                    }
                    TgRowItem(R.drawable.ic_work, "Notes, Tasks & Business") {
                        scope.launch { drawerState.close() }
                        onOpenRoute(AppRoute.Productivity)
                    }
                    TgRowItem(R.drawable.ic_bot, "Bots & Sticker Packs") {
                        scope.launch { drawerState.close() }
                        onOpenRoute(AppRoute.BotsStickers)
                    }
                    TgRowItem(R.drawable.ic_star, "Bookmarks & Quick Replies") {
                        scope.launch { drawerState.close() }
                        onOpenRoute(AppRoute.Bookmarks)
                    }
                    HorizontalDivider(color = tg.divider, thickness = 0.7.dp)
                    TgRowItem(R.drawable.ic_settings, "Settings") {
                        scope.launch { drawerState.close() }
                        onOpenRoute(AppRoute.Settings)
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        },
    ) {
        Box(modifier = Modifier.fillMaxSize().background(tg.bg)) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                TgTopBar(
                    title = when {
                        showArchived -> "Archived Chats"
                        !connected -> "Connecting..."
                        else -> "FChat"
                    },
                    navIcon = if (showArchived) R.drawable.ic_chevron_left else R.drawable.ic_menu,
                    onNavClick = {
                        if (showArchived) showArchived = false else scope.launch { drawerState.open() }
                    },
                    actions = {
                        IconButton(onClick = onOpenStoryComposer) {
                            Image(
                                painter = painterResource(R.drawable.ic_camera),
                                contentDescription = "Add story",
                                colorFilter = ColorFilter.tint(tg.headerIcon),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(
                            onClick = { searchOpen = true },
                            modifier = Modifier.testTag("global_search_btn"),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_search),
                                contentDescription = "Search",
                                colorFilter = ColorFilter.tint(tg.headerIcon),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    },
                )

                // Stories Strip (modern Telegram style)
                if (!showArchived && (user?.hasPassword == true)) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tg.headerBg.copy(alpha = if (tg.dark) 0.92f else 1f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "my_story") {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(62.dp).clickable { onOpenStoryComposer() },
                            ) {
                                Box(modifier = Modifier.size(54.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .border(2.dp, Color(0x80FFFFFF), CircleShape)
                                            .padding(3.dp),
                                    ) {
                                        TgAvatar(
                                            seed = user.id,
                                            name = user.displayName ?: "Me",
                                            avatarUrl = user.avatarUrl,
                                            size = 48.dp,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(tg.accent)
                                            .border(1.5.dp, tg.headerBg, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            painter = painterResource(R.drawable.ic_plus),
                                            contentDescription = "New story",
                                            colorFilter = ColorFilter.tint(Color.White),
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "My Story",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontFamily = font,
                                )
                            }
                        }
                        items(stories, key = { it.id }) { story ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(62.dp).clickable { onOpenStory(story) },
                            ) {
                                val ringBrush = if (story.viewed) {
                                    Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x44FFFFFF)))
                                } else {
                                    Brush.linearGradient(listOf(Color(0xFF4ADE80), Color(0xFF22D3EE), Color(0xFF3B82F6)))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .border(2.4.dp, ringBrush, CircleShape)
                                        .padding(3.dp),
                                ) {
                                    TgAvatar(
                                        seed = story.userId,
                                        name = story.displayName ?: "User",
                                        avatarUrl = story.avatarUrl,
                                        size = 48.dp,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (story.mine) "You" else (story.displayName ?: "User").substringBefore(" "),
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontFamily = font,
                                )
                            }
                        }
                    }
                }

                // Folder Tabs Bar
                if (!showArchived) {
                    val tabs = remember(folders) {
                        val builtins = listOf(
                            "all" to "All",
                            "unread" to "Unread",
                            "direct" to "Personal",
                            "group" to "Groups",
                            "channel" to "Channels",
                        )
                        builtins + folders.map { it.id to it.name }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tg.headerBg)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tabs.forEach { (id, label) ->
                            val selected = selectedTab == id
                            val unread = when (id) {
                                "all" -> chats.count { !it.archived && it.unreadCount > 0 }
                                "unread" -> chats.count { !it.archived && it.unreadCount > 0 }
                                "direct" -> chats.count { !it.archived && (it.kind == "direct") && it.unreadCount > 0 }
                                "group" -> chats.count { !it.archived && it.kind == "group" && it.unreadCount > 0 }
                                "channel" -> chats.count { !it.archived && it.kind == "channel" && it.unreadCount > 0 }
                                else -> 0
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { selectedTab = id }
                                    .padding(horizontal = 12.dp),
                            ) {
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else Color(0xCCDAE8F5),
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        fontFamily = font,
                                    )
                                    if (unread > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (selected) Color.White else Color(0x55FFFFFF))
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                        ) {
                                            Text(
                                                text = unread.toString(),
                                                color = if (selected) tg.headerBg else Color.White,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = font,
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(9.dp))
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 36.dp else 0.dp)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                        .background(if (selected) tg.tabIndicator else Color.Transparent),
                                )
                            }
                        }
                    }
                }

                // Password unlock banner if account has no password yet
                if (user != null && !user.hasPassword) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tg.accentSoft)
                            .clickable { onShowSetPassword() }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_lock),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(tg.accent),
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Create a password to unlock all chats", color = tg.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                            Text("Right now only FChat notices are visible.", color = tg.textSecondary, fontSize = 12.sp, fontFamily = font)
                        }
                        Text("Set", color = tg.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, fontFamily = font)
                    }
                }

                // Chat List
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
                ) {
                    if (!showArchived && archivedChats.isNotEmpty() && selectedTab == "all") {
                        item(key = "archived_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showArchived = true }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(tg.badgeMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_archive),
                                        contentDescription = "Archived",
                                        colorFilter = ColorFilter.tint(Color.White),
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Archived Chats", color = tg.text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                    Text(
                                        text = archivedChats.joinToString(", ") { it.name },
                                        color = tg.textSecondary,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontFamily = font,
                                    )
                                }
                                val archUnread = archivedChats.sumOf { it.unreadCount }
                                if (archUnread > 0) TgUnreadBadge(archUnread, muted = true)
                            }
                            HorizontalDivider(color = tg.divider, thickness = 0.7.dp, modifier = Modifier.padding(start = 80.dp))
                        }
                    }

                    if (filteredChats.isEmpty()) {
                        item(key = "empty_chats") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 80.dp, horizontal = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier.size(72.dp).clip(CircleShape).background(tg.accentSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_chat_bubble),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(tg.accent),
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text("No chats here yet", color = tg.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Tap the compose button to message a friend, create a group, or discover public channels.",
                                    color = tg.textSecondary,
                                    fontSize = 13.5.sp,
                                    fontFamily = font,
                                )
                            }
                        }
                    }

                    items(filteredChats, key = { it.id }) { chat ->
                        val peerOnline = chat.peer?.id?.let { onlineUsers.contains(it) } == true
                        val typing = typingLabels[chat.id]
                        TgChatRow(
                            chat = chat,
                            online = peerOnline,
                            typingLabel = typing,
                            onClick = { onOpenChat(chat) },
                            onLongClick = { menuChat = chat },
                        )
                        HorizontalDivider(color = tg.divider, thickness = 0.6.dp, modifier = Modifier.padding(start = 80.dp))
                    }
                    item { Spacer(Modifier.height(84.dp)) }
                }
            }

            // Iconic Telegram FAB
            FloatingActionButton(
                onClick = {
                    if (user?.hasPassword == false) onShowSetPassword() else showComposeSheet = true
                },
                containerColor = tg.fabBg,
                contentColor = tg.fabIcon,
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(18.dp)
                    .size(56.dp)
                    .testTag("new_chat_fab"),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = "New message",
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.size(24.dp),
                )
            }

            // Global Search Overlay
            AnimatedVisibility(
                visible = searchOpen,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                TgGlobalSearchOverlay(
                    token = token,
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onClose = { searchOpen = false; searchQuery = "" },
                    onOpenChat = {
                        searchOpen = false
                        searchQuery = ""
                        onOpenChat(it)
                    },
                    onChatJoined = {
                        searchOpen = false
                        searchQuery = ""
                        onRefresh()
                        onOpenChat(it)
                    },
                    onToast = onToast,
                )
            }
        }
    }

    // Chat context menu dialog
    menuChat?.let { chat ->
        Dialog(onDismissRequest = { menuChat = null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = tg.surface) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(
                        text = chat.name,
                        color = tg.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = font,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                    HorizontalDivider(color = tg.divider)
                    TgRowItem(R.drawable.ic_pin, if (chat.pinned) "Unpin" else "Pin to top") {
                        menuChat = null
                        scope.launch {
                            runCatching { FcApi.setChatPinned(token, chat.id, !chat.pinned) }.onSuccess { onRefresh() }.onFailure { onToast(it.message ?: "Failed") }
                        }
                    }
                    TgRowItem(if (chat.muted) R.drawable.ic_bell else R.drawable.ic_bell_off, if (chat.muted) "Unmute notifications" else "Mute notifications") {
                        menuChat = null
                        scope.launch {
                            runCatching {
                                FcApi.setChatMuted(token, chat.id, !chat.muted)
                                FcApi.setChatNotifyLevel(token, chat.id, if (chat.muted) "all" else "none")
                            }.onSuccess { onRefresh() }.onFailure { onToast(it.message ?: "Failed") }
                        }
                    }
                    TgRowItem(R.drawable.ic_archive, if (chat.archived) "Unarchive" else "Archive") {
                        menuChat = null
                        scope.launch {
                            runCatching { FcApi.setChatArchived(token, chat.id, !chat.archived) }.onSuccess { onRefresh() }.onFailure { onToast(it.message ?: "Failed") }
                        }
                    }
                    TgRowItem(R.drawable.ic_check_double, if (chat.unreadCount > 0) "Mark as read" else "Mark as unread") {
                        menuChat = null
                        scope.launch {
                            runCatching {
                                if (chat.unreadCount > 0) FcApi.markChatRead(token, chat.id) else FcApi.markChatUnread(token, chat.id)
                            }.onSuccess { onRefresh() }.onFailure { onToast(it.message ?: "Failed") }
                        }
                    }
                    if (chat.kind == "group" || chat.kind == "channel") {
                        TgRowItem(R.drawable.ic_trash, if (chat.isOwner) "Delete chat" else "Leave chat", iconTint = tg.danger) {
                            menuChat = null
                            scope.launch {
                                runCatching {
                                    if (chat.isOwner) FcApi.deleteChat(token, chat.id) else FcApi.leaveChat(token, chat.id)
                                }.onSuccess { onRefresh() }.onFailure { onToast(it.message ?: "Failed") }
                            }
                        }
                    }
                }
            }
        }
    }

    // Compose / New sheet
    if (showComposeSheet) {
        Dialog(onDismissRequest = { showComposeSheet = false }) {
            Surface(shape = RoundedCornerShape(16.dp), color = tg.surface) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("New Message", color = tg.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFamily = font, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                    HorizontalDivider(color = tg.divider)
                    TgRowItem(R.drawable.ic_folder_group, "New Group") {
                        showComposeSheet = false; showCreateGroupDialog = "group"
                    }
                    TgRowItem(R.drawable.ic_folder_channel, "New Channel") {
                        showComposeSheet = false; showCreateGroupDialog = "channel"
                    }
                    TgRowItem(R.drawable.ic_folder_user, "Contacts & People") {
                        showComposeSheet = false; onOpenRoute(AppRoute.Contacts)
                    }
                    TgRowItem(R.drawable.ic_search, "Discover Public Chats") {
                        showComposeSheet = false; searchOpen = true
                    }
                    TgRowItem(R.drawable.ic_external, "Join by Invite Code") {
                        showComposeSheet = false; showInviteDialog = true
                    }
                }
            }
        }
    }

    // Create Group / Channel dialog
    showCreateGroupDialog?.let { kind ->
        var title by remember { mutableStateOf("") }
        var isPublic by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!busy) showCreateGroupDialog = null },
            containerColor = tg.surface,
            title = { Text(if (kind == "group") "New Group" else "New Channel", color = tg.text, fontFamily = font, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TgOutlinedField(value = title, onValueChange = { title = it }, label = "Name", placeholder = if (kind == "group") "Weekend Trip" else "Tech Updates")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { isPublic = !isPublic }.padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(if (isPublic) tg.accent else tg.chipBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isPublic) Image(painter = painterResource(R.drawable.ic_check), contentDescription = null, colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(14.dp))
                        }
                        Text("Public ${kind}", color = tg.text, fontSize = 14.sp, fontFamily = font)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = title.trim().isNotEmpty() && !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            val created = FcApi.createChat(token, kind, title.trim(), if (isPublic) "public" else "private")
                            showCreateGroupDialog = null
                            onRefresh()
                            onOpenChat(created)
                        } catch (e: FcException) {
                            onToast(e.serverMessage)
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("Create", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateGroupDialog = null }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) }
            },
        )
    }

    // Join by Invite Code dialog
    if (showInviteDialog) {
        var code by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!busy) showInviteDialog = false },
            containerColor = tg.surface,
            title = { Text("Join by Invite Code", color = tg.text, fontFamily = font) },
            text = { TgOutlinedField(value = code, onValueChange = { code = it }, label = "Invite code", placeholder = "Paste code...") },
            confirmButton = {
                TextButton(enabled = code.trim().isNotEmpty() && !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            val (joined, chat) = FcApi.joinByInvite(token, code.trim())
                            showInviteDialog = false
                            if (joined && chat != null) {
                                onRefresh()
                                onOpenChat(chat)
                            } else {
                                onToast("Join request sent for approval")
                            }
                        } catch (e: FcException) {
                            onToast(e.serverMessage)
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("Join", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showInviteDialog = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TgChatRow(
    chat: ChatItem,
    online: Boolean,
    typingLabel: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val preview = when {
        !typingLabel.isNullOrBlank() -> typingLabel
        !chat.lastMessage.isNullOrBlank() -> chat.lastMessage
        chat.lastMessageKind == "photo" -> "Photo"
        chat.lastMessageKind == "voice" -> "Voice message"
        chat.lastMessageKind == "video_note" -> "Video message"
        chat.lastMessageKind == "video" -> "Video"
        chat.lastMessageKind == "audio" -> "Audio"
        chat.lastMessageKind == "document" -> "File"
        chat.lastMessageKind == "poll" -> "Poll"
        else -> if (chat.kind == "channel") "Channel created" else "No messages yet"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tg.bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TgAvatar(
            seed = chat.id,
            name = chat.name,
            avatarUrl = chat.avatarUrl ?: chat.peer?.avatarUrl,
            kind = chat.kind,
            online = online,
            size = 54.dp,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (chat.kind == "group" || chat.kind == "channel") {
                    Image(
                        painter = painterResource(if (chat.kind == "channel") R.drawable.ic_folder_channel else R.drawable.ic_folder_group),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(tg.textSecondary),
                        modifier = Modifier.size(15.dp).padding(end = 2.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Text(
                    text = chat.name,
                    color = tg.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = font,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (chat.kind == "fchat") {
                    Spacer(Modifier.width(4.dp))
                    Image(painter = painterResource(R.drawable.ic_verified), contentDescription = "Verified", modifier = Modifier.size(16.dp))
                }
                if (chat.muted) {
                    Spacer(Modifier.width(4.dp))
                    Image(
                        painter = painterResource(R.drawable.ic_bell_off),
                        contentDescription = "Muted",
                        colorFilter = ColorFilter.tint(tg.textHint),
                        modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatTgTime(chat.lastMessageAt ?: chat.updatedAt),
                    color = if (chat.unreadCount > 0) tg.accent else tg.textHint,
                    fontSize = 12.sp,
                    fontFamily = font,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = preview,
                    color = if (!typingLabel.isNullOrBlank()) tg.accent else tg.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = if (!typingLabel.isNullOrBlank()) FontWeight.Medium else FontWeight.Normal,
                    fontFamily = font,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                if (chat.unreadCount > 0) {
                    TgUnreadBadge(chat.unreadCount, muted = chat.muted)
                } else if (chat.pinned) {
                    Image(
                        painter = painterResource(R.drawable.ic_pin),
                        contentDescription = "Pinned",
                        colorFilter = ColorFilter.tint(tg.textHint),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TgGlobalSearchOverlay(
    token: String,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onOpenChat: (ChatItem) -> Unit,
    onChatJoined: (ChatItem) -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val scope = rememberCoroutineScope()
    var results by remember { mutableStateOf<GlobalSearchResult?>(null) }
    var people by remember { mutableStateOf<List<ChatMember>>(emptyList()) }
    var publicItems by remember { mutableStateOf<List<DiscoverItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        delay(280)
        loading = true
        try {
            if (query.isBlank()) {
                results = null
                people = emptyList()
                publicItems = FcApi.discoverPublic(token, "")
            } else {
                results = runCatching { FcApi.searchGlobal(token, query) }.getOrNull()
                people = runCatching { FcApi.searchPeople(token, query) }.getOrDefault(emptyList())
                publicItems = runCatching { FcApi.discoverPublic(token, query) }.getOrDefault(emptyList())
            }
        } finally {
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(tg.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(tg.headerBg)
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Image(
                    painter = painterResource(R.drawable.ic_chevron_left),
                    contentDescription = "Back",
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.size(24.dp),
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search chats, @people, channels...", color = Color(0xB3FFFFFF), fontSize = 16.sp, fontFamily = font)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp, fontFamily = font),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Image(painter = painterResource(R.drawable.ic_close), contentDescription = "Clear", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(20.dp))
                }
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tg.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
        }

        LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding()) {
            val foundChats = results?.chats.orEmpty()
            if (foundChats.isNotEmpty()) {
                item { SectionHeader("Chats") }
                items(foundChats, key = { "c_${it.id}" }) { chat ->
                    TgChatRow(chat, false, null, onClick = { onOpenChat(chat) }, onLongClick = {})
                }
            }
            if (people.isNotEmpty()) {
                item { SectionHeader("Global People") }
                items(people, key = { "p_${it.id}" }) { person ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    runCatching { FcApi.startDirectChat(token, person.id) }
                                        .onSuccess(onChatJoined)
                                        .onFailure { onToast(it.message ?: "Cannot message user") }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TgAvatar(person.id, person.displayName, person.avatarUrl, size = 44.dp)
                        Column {
                            Text(person.displayName, color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                            Text(person.username?.let { "@$it" } ?: "", color = tg.accent, fontSize = 13.sp, fontFamily = font)
                        }
                    }
                }
            }
            if (publicItems.isNotEmpty()) {
                item { SectionHeader("Public Groups & Channels") }
                items(publicItems, key = { "d_${it.id}" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    runCatching { FcApi.joinPublicChat(token, item.id) }
                                        .onSuccess(onChatJoined)
                                        .onFailure { onToast(it.message ?: "Could not join") }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TgAvatar(item.id, item.name, item.avatarUrl, kind = item.kind, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                            Text("${item.kind.replaceFirstChar { it.uppercase() }} • ${item.memberCount} members", color = tg.textSecondary, fontSize = 12.5.sp, fontFamily = font)
                        }
                        Text(
                            text = if (item.joined) "Open" else "Join",
                            color = tg.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            fontFamily = font,
                        )
                    }
                }
            }
            val foundMsgs = results?.messages.orEmpty()
            if (foundMsgs.isNotEmpty()) {
                item { SectionHeader("Messages") }
                items(foundMsgs, key = { "m_${it.id}" }) { msg ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Row {
                            Text(msg.chatName, color = tg.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font, modifier = Modifier.weight(1f))
                            Text(formatTgTime(msg.createdAt), color = tg.textHint, fontSize = 11.5.sp, fontFamily = font)
                        }
                        Text("${msg.senderName}: ${msg.body}", color = tg.textSecondary, fontSize = 13.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontFamily = font)
                    }
                    HorizontalDivider(color = tg.divider, thickness = 0.6.dp, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    Text(
        text = title,
        color = tg.accent,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = font,
        modifier = Modifier
            .fillMaxWidth()
            .background(tg.bgGrouped)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
