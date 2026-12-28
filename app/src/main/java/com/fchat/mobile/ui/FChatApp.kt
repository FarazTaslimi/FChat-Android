package com.fchat.mobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.data.Chat
import com.fchat.mobile.data.Contact
import com.fchat.mobile.data.Message
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun FChatApp(vm: FChatViewModel) {
    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackdrop()
        when (vm.screen) {
            FChatViewModel.Screen.EMAIL -> EmailScreen(vm)
            FChatViewModel.Screen.CODE -> CodeScreen(vm)
            FChatViewModel.Screen.DISPLAY_NAME -> DisplayNameScreen(vm)
            FChatViewModel.Screen.CHAT -> ConversationScreen(vm)
            else -> MainShell(vm)
        }
        vm.activeStory?.let { story ->
            StoryViewerDialog(
                story = story,
                onDismiss = { vm.closeStory() },
                onReact = { emoji -> vm.reactToStory(story, emoji) },
                onReply = { text -> vm.replyToStory(story, text) }
            )
        }
        AnimatedVisibility(
            visible = vm.error != null || vm.notice != null,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val message = vm.error ?: vm.notice ?: ""
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xF2221D36))
                    .border(1.dp, FChatColors.Border, RoundedCornerShape(18.dp))
                    .clickable { vm.clearNotice() }
                    .padding(horizontal = 15.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (vm.error != null) Icons.Outlined.Info else Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = if (vm.error != null) Color(0xFFFF9DAE) else FChatColors.PurpleBright
                )
                Spacer(Modifier.width(10.dp))
                Text(message, color = FChatColors.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = FChatColors.Muted, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun AmbientBackdrop() {
    Box(modifier = Modifier.fillMaxSize().background(FChatColors.Background)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x443F267F), Color(0x003F267F)),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.94f, size.height * 0.06f),
                    radius = size.width * 0.72f
                ),
                radius = size.width * 0.72f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.94f, size.height * 0.06f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x222C4B9D), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.02f, size.height * 0.64f),
                    radius = size.width * 0.68f
                ),
                radius = size.width * 0.68f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.02f, size.height * 0.64f)
            )
        }
    }
}

@Composable
private fun EmailScreen(vm: FChatViewModel) {
    var email by remember { mutableStateOf(vm.email) }
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.7f))
        BrandMark(size = 82.dp)
        Spacer(Modifier.height(24.dp))
        Text("FChaT", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = FChatColors.Text)
        Text("Your world, in one place.", color = FChatColors.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(48.dp))
        Column(Modifier.fillMaxWidth()) {
            Text("Welcome back", fontSize = 25.sp, fontWeight = FontWeight.SemiBold, color = FChatColors.Text)
            Spacer(Modifier.height(7.dp))
            Text("Sign in or create your account with your email.", color = FChatColors.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(22.dp))
            FChatTextField(
                value = email,
                onValueChange = { email = it; vm.setEmail(it) },
                hint = "Email address",
                leading = { Icon(Icons.Outlined.MailOutline, null, tint = FChatColors.Muted) },
                keyboardType = KeyboardType.Email
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Continue", vm.isLoading, Modifier.fillMaxWidth()) { vm.setEmail(email); vm.startLogin() }
            Spacer(Modifier.height(18.dp))
            Text("We'll send you a secure 6-digit sign-in code.", color = FChatColors.Faint, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        Spacer(Modifier.weight(1f))
        Text("PRIVATE CONVERSATIONS · YOUR PEOPLE · YOUR SPACE", color = FChatColors.Faint, fontSize = 9.sp, letterSpacing = 1.1.sp)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun CodeScreen(vm: FChatViewModel) {
    var code by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.backToEmail() }) { Icon(Icons.Outlined.ArrowBack, "Back", tint = FChatColors.Text) }
            Text("Verify email", color = FChatColors.Text, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.weight(0.45f))
        BrandMark(size = 68.dp)
        Spacer(Modifier.height(25.dp))
        Text("Check your inbox", fontSize = 27.sp, color = FChatColors.Text, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Enter the 6-digit code sent to", color = FChatColors.Muted, fontSize = 13.sp)
        Text(vm.email, color = FChatColors.Lavender, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(30.dp))
        FChatTextField(
            value = code,
            onValueChange = { code = it.filter(Char::isDigit).take(6); vm.setCode(code) },
            hint = "6-digit code",
            leading = { Icon(Icons.Outlined.Lock, null, tint = FChatColors.Muted) },
            keyboardType = KeyboardType.Number
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Verify and continue", vm.isLoading, Modifier.fillMaxWidth()) { vm.setCode(code); vm.verifyCode() }
        TextButton(onClick = { vm.resendCode() }, modifier = Modifier.padding(top = 8.dp)) {
            Text("Resend code", color = FChatColors.PurpleBright)
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun DisplayNameScreen(vm: FChatViewModel) {
    var name by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.65f))
        BrandMark(size = 76.dp)
        Spacer(Modifier.height(24.dp))
        Text("Make it yours", fontSize = 29.sp, fontWeight = FontWeight.Bold, color = FChatColors.Text)
        Spacer(Modifier.height(8.dp))
        Text("Choose the name people will see on FChaT.", color = FChatColors.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))
        FChatTextField(name, { name = it }, "Display name", leading = { Icon(Icons.Outlined.PersonOutline, null, tint = FChatColors.Muted) })
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Continue", vm.isLoading, Modifier.fillMaxWidth()) { vm.submitDisplayName(name) }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun MainShell(vm: FChatViewModel) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (vm.screen) {
                FChatViewModel.Screen.CALLS -> CallsScreen(vm)
                FChatViewModel.Screen.PEOPLE -> PeopleScreen(vm)
                FChatViewModel.Screen.SETTINGS -> SettingsScreen(vm)
                FChatViewModel.Screen.FEATURES -> FeatureHubScreen(vm)
                FChatViewModel.Screen.FEATURE_MODULE -> FeatureModuleScreen(vm)
                else -> ChatsScreen(vm)
            }
        }
        BottomNavigationBar(vm)
    }
}

@Composable
private fun ChatsScreen(vm: FChatViewModel) {
    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("All") }
    var showNewMenu by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createKind by remember { mutableStateOf("group") }
    var createName by remember { mutableStateOf("") }
    var createVisibility by remember { mutableStateOf("private") }
    val filters = listOf("All", "Unread", "Groups", "Channels")
    val filtered = vm.chats.filter { chat ->
        val matchesQuery = query.isBlank() || chat.name.contains(query, true) || (chat.lastMessage ?: "").contains(query, true)
        val matchesFilter = when (activeFilter) {
            "Unread" -> chat.unreadCount > 0
            "Groups" -> chat.kind == "group"
            "Channels" -> chat.kind == "channel"
            else -> true
        }
        matchesQuery && matchesFilter && !chat.archived
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark(size = 43.dp)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("FChaT", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = FChatColors.Text, letterSpacing = (-0.5).sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (vm.isConnected || vm.isPreview) FChatColors.Green else FChatColors.Faint))
                    Spacer(Modifier.width(6.dp))
                    Text(if (vm.isPreview) "YOUR SPACE, YOUR PEOPLE" else if (vm.isConnected) "CONNECTED" else "SYNCING…", color = FChatColors.Faint, fontSize = 8.sp, letterSpacing = 1.1.sp)
                }
            }
            IconButton(onClick = { vm.showNotice("Search is ready for the next feature pass.") }) {
                Icon(Icons.Outlined.Search, "Search", tint = FChatColors.Text)
            }
            Box {
                IconButton(onClick = { showNewMenu = true }) {
                    Icon(Icons.Outlined.AddCircleOutline, "New chat or community", tint = FChatColors.PurpleBright)
                }
                DropdownMenu(expanded = showNewMenu, onDismissRequest = { showNewMenu = false }, modifier = Modifier.background(Color(0xFF211D35))) {
                    DropdownMenuItem(text = { Text("New direct chat", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.PersonAddAlt1, null, tint = FChatColors.PurpleBright) }, onClick = { showNewMenu = false; vm.openTab(FChatViewModel.MainTab.PEOPLE) })
                    DropdownMenuItem(text = { Text("New group", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Groups, null, tint = FChatColors.PurpleBright) }, onClick = { showNewMenu = false; createKind = "group"; showCreateDialog = true })
                    DropdownMenuItem(text = { Text("New channel", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Campaign, null, tint = FChatColors.PurpleBright) }, onClick = { showNewMenu = false; createKind = "channel"; showCreateDialog = true })
                }
            }
        }
        StoriesTray(vm)
        Row(Modifier.padding(horizontal = 22.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Messages", color = FChatColors.Text, fontSize = 29.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${vm.chats.size} chats", color = FChatColors.Faint, fontSize = 11.sp)
        }
        GlassSearchField(query, { query = it }) { vm.searchAll(query) }
        if (vm.globalSearchChats.isNotEmpty() || vm.globalSearchMessages.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF211D35)).border(1.dp, FChatColors.Border, RoundedCornerShape(18.dp)).padding(11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SEARCH RESULTS", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.searchAll("") }) { Text("Clear", color = FChatColors.Muted, fontSize = 9.sp) }
                }
                vm.globalSearchChats.take(3).forEach { result ->
                    Row(Modifier.fillMaxWidth().clickable { vm.openChat(result) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Forum, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(result.name, color = FChatColors.Text, fontSize = 10.sp, modifier = Modifier.weight(1f))
                        Text("Chat", color = FChatColors.Faint, fontSize = 8.sp)
                    }
                }
                vm.globalSearchMessages.take(4).forEach { result ->
                    Column(Modifier.fillMaxWidth().clickable { vm.openSearchResult(result) }.padding(vertical = 5.dp)) {
                        Text("${result.chatName} · ${result.senderName}", color = FChatColors.Text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        Text(result.body.ifBlank { result.kind }, color = FChatColors.Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            filters.forEach { filter ->
                FilterChip(filter, selected = filter == activeFilter) { activeFilter = filter }
            }
        }
        Row(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("RECENT", color = FChatColors.Faint, fontSize = 9.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("See all", color = FChatColors.PurpleBright, fontSize = 11.sp, modifier = Modifier.clickable { activeFilter = "All" })
        }
        if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(if (vm.chats.isEmpty()) "Your chats will appear here." else "No chats match this filter.", color = FChatColors.Muted, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 15.dp, end = 15.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(filtered, key = { it.id }) { chat ->
                    ChatListItem(
                        chat = chat,
                        onClick = { vm.openChat(chat) },
                        onArchive = { vm.toggleChatArchive(chat) },
                        onPin = { vm.toggleChatPin(chat) },
                        onMute = { vm.toggleChatMute(chat) }
                    )
                }
            }
        }
    }
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false; createName = "" },
            containerColor = Color(0xFF211D35),
            title = { Text(if (createKind == "group") "Create a group" else "Create a channel", color = FChatColors.Text) },
            text = {
                Column {
                    FChatTextField(createName, { createName = it.take(60) }, if (createKind == "group") "Group name" else "Channel name")
                    Spacer(Modifier.height(12.dp))
                    Text("Visibility", color = FChatColors.Muted, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        FilterChip("Private", createVisibility == "private") { createVisibility = "private" }
                        FilterChip("Public", createVisibility == "public") { createVisibility = "public" }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.createGroupOrChannel(createName, createKind, createVisibility); showCreateDialog = false; createName = "" }) {
                    Text("Create", color = FChatColors.PurpleBright)
                }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
}

@Composable
private fun ChatListItem(chat: Chat, onClick: () -> Unit, onArchive: () -> Unit, onPin: () -> Unit, onMute: () -> Unit) {
    var menuOpen by remember(chat.id) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp)).clickable(onClick = onClick)
            .background(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.055f), Color.White.copy(alpha = 0.025f))))
            .border(1.dp, Color.White.copy(alpha = 0.045f), RoundedCornerShape(21.dp))
            .padding(horizontal = 13.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(chat.name, size = 53.dp, online = chat.peer?.lastSeenAt?.let { System.currentTimeMillis() - it < 120_000 } == true, imageUrl = chat.peer?.avatarUrl ?: chat.avatarUrl)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(chat.name, color = FChatColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (chat.pinned) { Spacer(Modifier.width(5.dp)); Icon(Icons.Outlined.PushPin, null, tint = FChatColors.Faint, modifier = Modifier.size(12.dp)) }
                Spacer(Modifier.width(7.dp))
                Text(formatTime(chat.lastMessageAt), color = FChatColors.Faint, fontSize = 9.sp)
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (chat.kind == "fchat") {
                    Icon(Icons.Outlined.Verified, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    chat.lastMessage?.ifBlank { kindLabel(chat.lastMessageKind) } ?: kindLabel(chat.lastMessageKind),
                    color = FChatColors.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (chat.muted) { Icon(Icons.Outlined.NotificationsOff, null, tint = FChatColors.Faint, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(6.dp)) }
                if (chat.unreadCount > 0) {
                    Box(Modifier.defaultMinSize(minWidth = 19.dp).height(19.dp).clip(CircleShape).background(Brush.linearGradient(listOf(FChatColors.Purple, Color(0xFF7044D9)))), contentAlignment = Alignment.Center) {
                        Text(if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(31.dp)) {
                Icon(Icons.Outlined.MoreVert, "Chat options", tint = FChatColors.Faint, modifier = Modifier.size(17.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, modifier = Modifier.background(Color(0xFF211D35))) {
                DropdownMenuItem(text = { Text(if (chat.pinned) "Unpin chat" else "Pin chat", color = FChatColors.Text) }, onClick = { menuOpen = false; onPin() })
                DropdownMenuItem(text = { Text(if (chat.muted) "Unmute" else "Mute", color = FChatColors.Text) }, onClick = { menuOpen = false; onMute() })
                DropdownMenuItem(text = { Text(if (chat.archived) "Unarchive" else "Archive", color = FChatColors.Text) }, onClick = { menuOpen = false; onArchive() })
            }
        }
    }
}

@Composable
private fun ConversationScreen(vm: FChatViewModel) {
    val chat = vm.selectedChat ?: return
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    var showAttachMenu by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<Message?>(null) }
    var showPollDialog by remember { mutableStateOf(false) }
    var pollQuestion by remember { mutableStateOf("") }
    var pollOptions by remember { mutableStateOf("Option one\nOption two") }
    var pollAnonymous by remember { mutableStateOf(true) }
    var pollMultipleChoice by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadPickedFile(uri, "photo")
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadPickedFile(uri, "document")
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadPickedFile(uri, "video")
    }
    val videoNoteCapture = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) vm.uploadPickedFile(uri, "video_note")
    }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startVoiceRecording() else vm.showNotice("Microphone permission is required to record voice messages.")
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 13.dp, top = 7.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.backToChats() }) { Icon(Icons.Outlined.ArrowBack, "Back", tint = FChatColors.Text) }
            Avatar(chat.name, 43.dp, online = vm.isPeerOnline, imageUrl = chat.peer?.avatarUrl ?: chat.avatarUrl)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(chat.name, fontSize = 15.sp, color = FChatColors.Text, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        vm.typingLabel != null -> "${vm.typingLabel} is typing…"
                        chat.kind == "fchat" -> "Official FChaT messages"
                        chat.kind == "group" -> "Group · ${chat.role ?: "Member"}"
                        chat.kind == "channel" -> "Channel · ${if (chat.isOwner) "You own this" else "Following"}"
                        chat.peer?.lastSeenAt != null && System.currentTimeMillis() - chat.peer.lastSeenAt < 120_000 -> "online"
                        else -> "FChaT conversation"
                    },
                    color = if (chat.peer?.lastSeenAt != null && System.currentTimeMillis() - (chat.peer.lastSeenAt ?: 0L) < 120_000) FChatColors.Green else FChatColors.Muted,
                    fontSize = 10.sp
                )
            }
            IconButton(onClick = { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Voice & Video Calls" }) }) { Icon(Icons.Outlined.Call, "Voice call options", tint = FChatColors.PurpleBright) }
            IconButton(onClick = { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Chats, Groups & Channels" }) }) { Icon(Icons.Outlined.MoreVert, "Chat options", tint = FChatColors.PurpleBright) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.055f)))
        Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), horizontalArrangement = Arrangement.Center) {
            Box(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.055f)).padding(horizontal = 13.dp, vertical = 6.dp)) {
                Text("TODAY", color = FChatColors.Faint, fontSize = 9.sp, letterSpacing = 1.1.sp)
            }
        }
        if (vm.isLoading && vm.messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = FChatColors.PurpleBright, strokeWidth = 2.dp) }
        } else {
            if (vm.hasMoreMessages || vm.isLoadingOlderMessages) {
                TextButton(
                    onClick = { vm.loadOlderMessages() },
                    enabled = vm.hasMoreMessages && !vm.isLoadingOlderMessages,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    if (vm.isLoadingOlderMessages) CircularProgressIndicator(Modifier.size(13.dp), color = FChatColors.PurpleBright, strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.History, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (vm.isLoadingOlderMessages) "Loading earlier messages…" else "Load earlier messages", color = FChatColors.PurpleBright, fontSize = 10.sp)
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                items(vm.messages, key = { it.id }) { message ->
                    MessageBubble(
                        message,
                        isMine = message.senderId == vm.user?.id || message.senderId == "preview-user",
                        readByPeer = chat.kind == "direct" && (chat.peer?.lastReadAt ?: 0L) >= message.createdAt,
                        onRetry = { vm.retryMessage(message) },
                        onOpen = { selectedMessage = message },
                        onPlay = { vm.playVoiceMessage(message) },
                        onVote = { optionIds -> vm.votePoll(message, optionIds) },
                        isPlaying = vm.playingMediaMessageId == message.id
                    )
                }
            }
        }
        if (chat.kind == "fchat") {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 13.dp), radius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.VerifiedUser, null, tint = FChatColors.PurpleBright)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Official FChaT chat", color = FChatColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text("This is a read-only space for account notices and sign-in codes.", color = FChatColors.Muted, fontSize = 10.sp)
                    }
                }
            }
        } else {
            vm.replyingTo?.let { reply ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 4.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF26203C)).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Replying to ${reply.senderName ?: "message"}", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        Text(reply.body.ifBlank { reply.kind }, color = FChatColors.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { vm.setReplyTarget(null) }) { Icon(Icons.Outlined.Close, "Cancel reply", tint = FChatColors.Muted) }
                }
            }
            if (vm.isRecordingVoice) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFF718D)))
                    Spacer(Modifier.width(8.dp))
                    Text("Recording voice message · tap microphone to send", color = Color(0xFFFFA0B2), fontSize = 10.sp)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 7.dp, bottom = 9.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF211B39), Color(0xFF171426))))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(25.dp))
                    .padding(start = 7.dp, end = 7.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconButton(onClick = { showAttachMenu = true }) { Icon(Icons.Outlined.Add, "Attach", tint = FChatColors.PurpleBright) }
                    DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }, modifier = Modifier.background(Color(0xFF211D35))) {
                        DropdownMenuItem(text = { Text("Photo", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Image, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; photoPicker.launch("image/*") })
                        DropdownMenuItem(text = { Text("Video", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Videocam, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; videoPicker.launch("video/*") })
                        DropdownMenuItem(text = { Text("Record video note", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.RadioButtonChecked, null, tint = FChatColors.PurpleBright) }, onClick = {
                            showAttachMenu = false
                            val capture = Intent(MediaStore.ACTION_VIDEO_CAPTURE).putExtra(MediaStore.EXTRA_DURATION_LIMIT, 60)
                            runCatching { videoNoteCapture.launch(capture) }.onFailure { vm.showNotice("A camera app is not available on this device.") }
                        })
                        DropdownMenuItem(text = { Text("File, audio or document", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.AttachFile, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; filePicker.launch("*/*") })
                        DropdownMenuItem(text = { Text("Create poll", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Poll, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; showPollDialog = true })
                    }
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it.take(2000); vm.sendTypingIndicator() },
                    modifier = Modifier.weight(1f).padding(vertical = 9.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = FChatColors.Text, fontSize = 13.sp),
                    cursorBrush = SolidColor(FChatColors.PurpleBright),
                    decorationBox = { inner -> Box { if (draft.isEmpty()) Text("Write a message…", color = FChatColors.Faint, fontSize = 13.sp); inner() } }
                )
                IconButton(onClick = {
                    if (vm.isRecordingVoice) vm.stopVoiceRecordingAndSend()
                    else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.startVoiceRecording()
                    else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                }) {
                    Icon(if (vm.isRecordingVoice) Icons.Outlined.StopCircle else Icons.Outlined.Mic, if (vm.isRecordingVoice) "Stop recording and send" else "Record voice message", tint = if (vm.isRecordingVoice) Color(0xFFFF829B) else FChatColors.PurpleBright)
                }
                Box(
                    Modifier.size(42.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(FChatColors.PurpleBright, FChatColors.Purple)))
                        .clickable { vm.sendMessage(draft); draft = "" },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Outlined.Send, "Send message", tint = Color.White, modifier = Modifier.size(19.dp)) }
            }
        }
    }
    if (showPollDialog) {
        AlertDialog(
            onDismissRequest = { showPollDialog = false },
            containerColor = Color(0xFF211D35),
            title = { Text("Create a poll", color = FChatColors.Text) },
            text = {
                Column {
                    OutlinedTextField(value = pollQuestion, onValueChange = { pollQuestion = it.take(300) }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright))
                    Spacer(Modifier.height(9.dp))
                    OutlinedTextField(value = pollOptions, onValueChange = { pollOptions = it.take(1000) }, label = { Text("Options · one per line") }, modifier = Modifier.fillMaxWidth(), minLines = 3, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = pollAnonymous, onCheckedChange = { pollAnonymous = it }, colors = CheckboxDefaults.colors(checkedColor = FChatColors.PurpleBright))
                        Text("Anonymous voting", color = FChatColors.Muted, fontSize = 11.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = pollMultipleChoice, onCheckedChange = { pollMultipleChoice = it }, colors = CheckboxDefaults.colors(checkedColor = FChatColors.PurpleBright))
                        Text("Multiple choices", color = FChatColors.Muted, fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.createPoll(pollQuestion, pollOptions, pollAnonymous, pollMultipleChoice); showPollDialog = false; pollQuestion = ""; pollOptions = "Option one\nOption two" }) {
                    Text("Publish poll", color = FChatColors.PurpleBright)
                }
            },
            dismissButton = { TextButton(onClick = { showPollDialog = false }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
    selectedMessage?.let { msg ->
        MessageActionsDialog(
            message = msg,
            isMine = msg.senderId == vm.user?.id || msg.senderId == "preview-user",
            onDismiss = { selectedMessage = null },
            onReact = { emoji -> vm.reactToMessage(msg, emoji); selectedMessage = null },
            onPin = { pin -> vm.pinMessage(msg, pin); selectedMessage = null },
            onDelete = { vm.deleteMessage(msg); selectedMessage = null },
            onEdit = { text -> vm.editMessage(msg, text); selectedMessage = null },
            onForward = { ids -> vm.forwardMessage(msg, ids); selectedMessage = null },
            onReply = { vm.setReplyTarget(msg); selectedMessage = null },
            onClosePoll = { vm.closePoll(msg); selectedMessage = null }
        )
    }
}

@Composable
private fun MessageActionsDialog(
    message: Message,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onPin: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onEdit: (String) -> Unit,
    onForward: (List<String>) -> Unit,
    onReply: () -> Unit,
    onClosePoll: () -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    var editText by remember { mutableStateOf(message.body) }
    var forwarding by remember { mutableStateOf(false) }
    var targetIds by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF211D35),
        title = { Text(if (editing) "Edit message" else if (forwarding) "Forward message" else "Message actions", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                if (editing) {
                    OutlinedTextField(value = editText, onValueChange = { editText = it.take(2000) }, modifier = Modifier.fillMaxWidth(), minLines = 2, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text))
                } else if (forwarding) {
                    Text("Enter one or more destination chat IDs, separated by commas.", color = FChatColors.Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(9.dp))
                    OutlinedTextField(value = targetIds, onValueChange = { targetIds = it }, modifier = Modifier.fillMaxWidth(), minLines = 2, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text))
                } else {
                    Text("React", color = FChatColors.Muted, fontSize = 10.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("👍", "❤️", "😂", "😮", "😢", "🔥", "👎", "🎉").forEach { emoji ->
                            Text(emoji, modifier = Modifier.clip(CircleShape).clickable { onReact(emoji) }.padding(4.dp), fontSize = 19.sp)
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    TextButton(onClick = onReply) { Text("Reply", color = FChatColors.PurpleBright) }
                    if (isMine) TextButton(onClick = { editing = true }) { Text("Edit message", color = FChatColors.PurpleBright) }
                    if (message.poll != null && !message.poll.closed) TextButton(onClick = onClosePoll) { Text("Close poll", color = Color(0xFFFFC36D)) }
                    TextButton(onClick = { onPin(message.pinnedAt == null) }) { Text(if (message.pinnedAt == null) "Pin message" else "Unpin message", color = FChatColors.PurpleBright) }
                    TextButton(onClick = { forwarding = true }) { Text("Forward…", color = FChatColors.PurpleBright) }
                    TextButton(onClick = onDelete) { Text("Delete message", color = Color(0xFFFF92A6)) }
                }
            }
        },
        confirmButton = {
            if (editing) TextButton(onClick = { onEdit(editText) }) { Text("Save", color = FChatColors.PurpleBright) }
            else if (forwarding) TextButton(onClick = { onForward(targetIds.split(',').map { it.trim() }.filter { it.isNotBlank() }) }) { Text("Forward", color = FChatColors.PurpleBright) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = FChatColors.Muted) } }
    )
}

@Composable
private fun MessageBubble(message: Message, isMine: Boolean, readByPeer: Boolean, onRetry: () -> Unit, onOpen: () -> Unit, onPlay: () -> Unit, onVote: (List<String>) -> Unit, isPlaying: Boolean) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
        if (!isMine && message.senderName != null) {
            Text(message.senderName, color = FChatColors.Lavender, fontSize = 10.sp, modifier = Modifier.padding(start = 9.dp, bottom = 4.dp))
        }
        Column(
            Modifier.widthIn(max = 310.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = if (isMine) 20.dp else 6.dp, bottomEnd = if (isMine) 6.dp else 20.dp))
                .background(if (isMine) Brush.linearGradient(listOf(Color(0xFF7650D5), Color(0xFF4F399F))) else Brush.linearGradient(listOf(Color(0xFF28243B), Color(0xFF1D1A2D))))
                .border(1.dp, Color.White.copy(alpha = if (isMine) 0.12f else 0.065f), RoundedCornerShape(20.dp))
                .clickable { if (message.id.startsWith("local-")) onRetry() else onOpen() }
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (message.deletedAt != null) {
                Text("This message was deleted.", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            } else {
                message.replyTo?.let { reply ->
                    Column(Modifier.fillMaxWidth().padding(bottom = 7.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = 0.10f)).padding(8.dp)) {
                        Text(reply.senderName ?: "Reply", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        Text(reply.body?.ifBlank { reply.kind ?: "Message" } ?: "Message", color = Color.White.copy(alpha = 0.72f), fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                when (message.kind) {
                    "photo" -> {
                        if (message.media?.url != null && !message.media.expired) {
                            FChatImage(url = message.media.url, contentDescription = "Shared photo", modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(13.dp)))
                        } else Text(if (message.media?.expired == true) "File expired" else "📷 Photo", color = Color.White, fontSize = 12.sp)
                        if (message.body.isNotBlank()) Text(message.body, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                    "voice" -> Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPlay) {
                            Icon(if (isPlaying) Icons.Outlined.StopCircle else Icons.Outlined.PlayCircle, if (isPlaying) "Stop voice message" else "Play voice message", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("Voice message", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${((message.media?.durationMs ?: 0L) / 1000L)} sec", color = Color.White.copy(alpha = 0.65f), fontSize = 9.sp)
                        }
                    }
                    "video", "video_note" -> {
                        if (message.media?.url != null && message.media.expired.not()) {
                            FChatVideo(message.media.url, modifier = Modifier.width(250.dp).height(190.dp).clip(RoundedCornerShape(13.dp)))
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.PlayCircle, null, tint = Color.White, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (message.media?.expired == true) "File expired" else if (message.kind == "video_note") "Video note" else "Video", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                    "audio" -> Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPlay) {
                            Icon(if (isPlaying) Icons.Outlined.StopCircle else Icons.Outlined.PlayCircle, if (isPlaying) "Stop audio" else "Play audio", tint = Color.White, modifier = Modifier.size(29.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(message.media?.fileName ?: "Audio file", color = Color.White, fontSize = 11.sp)
                            Text("${((message.media?.durationMs ?: 0L) / 1000L)} sec", color = Color.White.copy(alpha = 0.62f), fontSize = 9.sp)
                        }
                    }
                    "document" -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AttachFile, null, tint = Color.White, modifier = Modifier.size(25.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(message.media?.fileName ?: "Document", color = Color.White, fontSize = 11.sp)
                    }
                    "poll" -> Column {
                        Text("📊 Poll", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text(message.body.ifBlank { "Open poll" }, color = Color.White, fontSize = 11.sp)
                    }
                    else -> Text(message.body.ifBlank { if (message.e2ee != null) "🔒 Encrypted message" else "" }, color = Color.White, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
            if (message.reactions.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Text(message.reactions.joinToString("  ") { "${it.emoji} ${it.count}" }, color = Color.White, fontSize = 10.sp)
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                if (message.pinnedAt != null) { Icon(Icons.Outlined.PushPin, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(10.dp)); Spacer(Modifier.width(3.dp)) }
                Text(formatTime(message.createdAt), color = Color.White.copy(alpha = 0.60f), fontSize = 9.sp)
                if (isMine) {
                    Spacer(Modifier.width(4.dp))
                    Text(if (readByPeer) "✓✓" else "✓", color = if (readByPeer) Color(0xFFB7DDFF) else Color.White.copy(alpha = 0.60f), fontSize = 9.sp)
                }
                if (message.editedAt != null) { Spacer(Modifier.width(4.dp)); Text("edited", color = Color.White.copy(alpha = 0.55f), fontSize = 8.sp) }
                if (message.id.startsWith("local-") && !message.id.startsWith("preview")) { Spacer(Modifier.width(4.dp)); Icon(Icons.Outlined.Schedule, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(11.dp)) }
            }
        }
    }
}

@Composable
private fun CallsScreen(vm: FChatViewModel) {
    var selectedChatId by remember { mutableStateOf("") }
    var callKind by remember { mutableStateOf("voice") }
    LaunchedEffect(Unit) { vm.loadCallOverview() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 25.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Calls", color = FChatColors.Text, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                Text("Voice and video, together.", color = FChatColors.Muted, fontSize = 12.sp)
            }
            IconButton(onClick = { vm.loadCallOverview() }) { Icon(Icons.Outlined.Refresh, "Refresh calls", tint = FChatColors.PurpleBright) }
        }
        Spacer(Modifier.height(15.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 23.dp, innerPadding = 15.dp) {
            Text("START A CALL", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(9.dp))
            Text("Choose a conversation", color = FChatColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            vm.chats.filter { it.kind in setOf("direct", "group", "channel") }.forEach { chat ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(if (selectedChatId == chat.id) Color(0x337F5AD8) else Color.White.copy(alpha = 0.035f)).clickable { selectedChatId = chat.id }.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(chat.name, 32.dp)
                    Spacer(Modifier.width(9.dp))
                    Text(chat.name, color = FChatColors.Text, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    if (selectedChatId == chat.id) Icon(Icons.Outlined.CheckCircle, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.height(6.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip("Voice", callKind == "voice") { callKind = "voice" }
                FilterChip("Video", callKind == "video") { callKind = "video" }
            }
            PrimaryButton("Start ${callKind} call", vm.isLoading, Modifier.fillMaxWidth()) {
                if (selectedChatId.isBlank()) vm.showNotice("Select a direct chat, group or channel first.") else vm.startCall(selectedChatId, callKind)
            }
            Text("FChaT creates the call session and joins it through your backend.", color = FChatColors.Faint, fontSize = 9.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(13.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 21.dp, innerPadding = 13.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("CALL ACTIVITY", color = FChatColors.Text, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.loadCallOverview() }) { Text("Refresh", color = FChatColors.PurpleBright, fontSize = 10.sp) }
            }
            Text(vm.callOverview ?: "Loading active calls, scheduled calls and history…", color = FChatColors.Muted, fontSize = 9.sp, lineHeight = 14.sp)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Voice & Video Calls" }) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Icon(Icons.Outlined.Tune, null, tint = FChatColors.PurpleBright); Spacer(Modifier.width(7.dp)); Text("Call history, scheduling, links and controls", color = FChatColors.Text, fontSize = 11.sp)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun PeopleScreen(vm: FChatViewModel) {
    var showAddContact by remember { mutableStateOf(false) }
    var contactEmail by remember { mutableStateOf("") }
    var usernameQuery by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text("People", color = FChatColors.Text, fontSize = 29.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 25.dp, bottom = 5.dp))
        Text("Find your people and start a conversation.", color = FChatColors.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(15.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = usernameQuery, onValueChange = { usernameQuery = it }, modifier = Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.05f)).padding(horizontal = 12.dp, vertical = 13.dp),
                singleLine = true, textStyle = MaterialTheme.typography.bodySmall.copy(color = FChatColors.Text, fontSize = 12.sp), cursorBrush = SolidColor(FChatColors.PurpleBright),
                decorationBox = { inner -> Box { if (usernameQuery.isEmpty()) Text("Find people by @username…", color = FChatColors.Faint, fontSize = 11.sp); inner() } }
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { vm.searchPeople(usernameQuery) }) { Icon(Icons.Outlined.Search, "Search people", tint = FChatColors.PurpleBright) }
        }
        vm.userSearchResults.forEach { result ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.04f)).clickable { vm.startConversation(result) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(result.displayName, 36.dp)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) { Text(result.displayName, color = FChatColors.Text, fontSize = 11.sp); Text(result.username?.let { "@$it" } ?: "FChaT user", color = FChatColors.Muted, fontSize = 9.sp) }
                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(10.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 20.dp) {
            Row(Modifier.clickable { showAddContact = true }.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.PersonAddAlt1, null, tint = FChatColors.PurpleBright)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Add a new contact", color = FChatColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text("Your contacts help you find people on FChaT.", color = FChatColors.Muted, fontSize = 10.sp)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = FChatColors.Faint)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("CONTACTS", color = FChatColors.Faint, fontSize = 9.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(9.dp))
        if (vm.contacts.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text("Your contacts will appear here.", color = FChatColors.Muted, fontSize = 12.sp) }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(vm.contacts, key = { it.id }) { contact ->
                    ContactRow(contact) { vm.startConversation(contact) }
                }
            }
        }
    }
    if (showAddContact) {
        AlertDialog(
            onDismissRequest = { showAddContact = false; contactEmail = "" },
            containerColor = Color(0xFF211D35),
            title = { Text("Add a contact", color = FChatColors.Text) },
            text = {
                Column {
                    Text("Add someone who already has an FChaT account using their exact email address.", color = FChatColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(13.dp))
                    FChatTextField(contactEmail, { contactEmail = it }, "Email address", keyboardType = KeyboardType.Email)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.addContactByEmail(contactEmail); showAddContact = false; contactEmail = "" }) {
                    Text("Add contact", color = FChatColors.PurpleBright)
                }
            },
            dismissButton = { TextButton(onClick = { showAddContact = false }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
}

@Composable
private fun ContactRow(contact: Contact, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.055f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(contact.displayName, 45.dp, contact.lastSeenAt?.let { System.currentTimeMillis() - it < 120_000 } == true, imageUrl = contact.avatarUrl)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(contact.displayName, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(contact.username?.let { "@$it" } ?: contact.email, color = FChatColors.Muted, fontSize = 10.sp)
        }
        Icon(Icons.Outlined.ChatBubbleOutline, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun SettingsScreen(vm: FChatViewModel) {
    var showPasswordDialog by remember { mutableStateOf(false) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadAvatar(uri)
    }
    var password by remember { mutableStateOf("") }
    val user = vm.user
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text("Settings", color = FChatColors.Text, fontSize = 29.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 25.dp, bottom = 16.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 25.dp) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(user?.displayName ?: "FChaT", 58.dp, imageUrl = user?.avatarUrl)
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(user?.displayName ?: "Your profile", color = FChatColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(user?.username?.let { "@$it" } ?: (user?.email ?: "Not signed in"), color = FChatColors.Muted, fontSize = 11.sp)
                    if (!user?.bio.isNullOrBlank()) Text(user?.bio.orEmpty(), color = FChatColors.Faint, fontSize = 10.sp, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { avatarPicker.launch("image/*") }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
                        Text("Edit photo", color = FChatColors.PurpleBright, fontSize = 9.sp)
                    }
                    if (!user?.avatarUrl.isNullOrBlank()) {
                        TextButton(onClick = { vm.deleteAvatar() }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
                            Text("Remove", color = Color(0xFFFF9DAE), fontSize = 9.sp)
                        }
                    }
                }
            }
        }
        if (vm.isPreview) {
            Text("PREVIEW BUILD", color = FChatColors.PurpleBright, fontSize = 9.sp, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 15.dp, bottom = 5.dp))
            Text("Add your API key in local.properties to connect your real account.", color = FChatColors.Muted, fontSize = 10.sp)
        }
        if (user?.hasPassword == false && !vm.isPreview) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth(), radius = 18.dp) {
                Row(Modifier.clickable { showPasswordDialog = true }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, null, tint = FChatColors.PurpleBright)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Unlock all features", color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Create your FChaT password to use chats and more.", color = FChatColors.Muted, fontSize = 10.sp)
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = FChatColors.Faint)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        SettingsSection("ACCOUNT") {
            SettingsRow(Icons.Outlined.PersonOutline, "Personal information", "Name, username and bio") { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Social & Profiles" }) }
            SettingsRow(Icons.Outlined.Shield, "Privacy and security", "Control who can find and message you") { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Privacy, Encryption & Platform" }) }
            SettingsRow(Icons.Outlined.Devices, "Active sessions", "Manage devices signed in to your account") { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Account & Security" }) }
        }
        Spacer(Modifier.height(12.dp))
        SettingsSection("PREFERENCES") {
            SettingsRow(Icons.Outlined.NotificationsNone, "Notifications", "Messages, calls and sounds") { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Privacy, Encryption & Platform" }) }
            SettingsRow(Icons.Outlined.Palette, "Appearance", "Dark mode · Purple glass") { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Privacy, Encryption & Platform" }) }
            SettingsRow(Icons.Outlined.Storage, "Data and storage", "Media and cache controls") { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Media & Stickers" }) }
        }
        Spacer(Modifier.height(12.dp))
        SettingsSection("MORE") {
            SettingsRow(Icons.Outlined.HelpOutline, "Help and support", "Get help with FChaT") { vm.openFeatureModule(com.fchat.mobile.data.FeatureCatalog.modules.first { it.title == "Platform & Other" }) }
            SettingsRow(Icons.Outlined.Info, "About FChaT", "Version 0.2.0") { vm.showNotice("FChaT 0.4.0 · Native Android · Kotlin + Compose") }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = { vm.logout() },
            modifier = Modifier.fillMaxWidth().height(49.dp),
            shape = RoundedCornerShape(17.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FF8298)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF9BAE))
        ) {
            Icon(Icons.Outlined.Logout, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(8.dp)); Text("Log out", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
    }
    if (showPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false; password = "" },
            containerColor = Color(0xFF211D35),
            title = { Text("Create password", color = FChatColors.Text) },
            text = {
                Column {
                    Text("Your password unlocks messaging and the rest of FChaT. It is not used to sign in.", color = FChatColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))
                    FChatTextField(password, { password = it }, "At least 8 characters", keyboardType = KeyboardType.Password, password = true)
                }
            },
            confirmButton = { TextButton(onClick = { vm.createPassword(password); showPasswordDialog = false; password = "" }) { Text("Create", color = FChatColors.PurpleBright) } },
            dismissButton = { TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title, color = FChatColors.Faint, fontSize = 9.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 5.dp, bottom = 7.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 20.dp, innerPadding = 3.dp, content = content)
    }
}

@Composable
private fun SettingsRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF8F68F9).copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = FChatColors.Faint, fontSize = 9.sp)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = FChatColors.Faint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun BottomNavigationBar(vm: FChatViewModel) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = 7.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xE6252138), Color(0xE91A172A))))
            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(25.dp))
            .padding(horizontal = 7.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavItem("Chats", Icons.Outlined.ChatBubbleOutline, vm.tab == FChatViewModel.MainTab.CHATS, Modifier.weight(1f)) { vm.openTab(FChatViewModel.MainTab.CHATS) }
        NavItem("Calls", Icons.Outlined.Call, vm.tab == FChatViewModel.MainTab.CALLS, Modifier.weight(1f)) { vm.openTab(FChatViewModel.MainTab.CALLS) }
        NavItem("Explore", Icons.Outlined.Explore, vm.tab == FChatViewModel.MainTab.EXPLORE, Modifier.weight(1f)) { vm.openTab(FChatViewModel.MainTab.EXPLORE) }
        NavItem("People", Icons.Outlined.PeopleAlt, vm.tab == FChatViewModel.MainTab.PEOPLE, Modifier.weight(1f)) { vm.openTab(FChatViewModel.MainTab.PEOPLE) }
        NavItem("Settings", Icons.Outlined.Settings, vm.tab == FChatViewModel.MainTab.SETTINGS, Modifier.weight(1f)) { vm.openTab(FChatViewModel.MainTab.SETTINGS) }
    }
}

@Composable
private fun NavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(17.dp)).clickable(onClick = onClick)
            .background(if (selected) Color(0xFF7651D0).copy(alpha = 0.27f) else Color.Transparent)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (selected) FChatColors.PurpleBright else FChatColors.Faint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = if (selected) FChatColors.Text else FChatColors.Faint, fontSize = 9.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun BrandMark(size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.31f))
            .background(Brush.linearGradient(listOf(Color(0xFFB18AFF), Color(0xFF7045D6), Color(0xFF38236E))))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(size * 0.31f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Forum, null, tint = Color.White, modifier = Modifier.size(size * 0.52f))
        Box(Modifier.align(Alignment.BottomEnd).padding(end = size * 0.17f, bottom = size * 0.16f).size(size * 0.12f).clip(CircleShape).background(Color(0xFFD8C9FF)))
    }
}

@Composable
private fun Avatar(name: String, size: androidx.compose.ui.unit.Dp, online: Boolean = false, imageUrl: String? = null) {
    val palette = listOf(
        listOf(Color(0xFF9867EA), Color(0xFF453078)),
        listOf(Color(0xFF4D9AA4), Color(0xFF28545F)),
        listOf(Color(0xFFDB8C7B), Color(0xFF7C435E)),
        listOf(Color(0xFF6489D8), Color(0xFF39477E)),
        listOf(Color(0xFFB98B54), Color(0xFF694C65))
    )
    val colors = palette[abs(name.hashCode()) % palette.size]
    Box(Modifier.size(size)) {
        Box(
            Modifier.fillMaxSize().clip(CircleShape)
                .background(Brush.linearGradient(colors))
                .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (!imageUrl.isNullOrBlank()) {
                FChatImage(imageUrl, contentDescription = "$name avatar", modifier = Modifier.fillMaxSize().clip(CircleShape))
            } else {
                Text(name.trim().take(1).uppercase().ifBlank { "F" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
            }
        }
        if (online) Box(Modifier.align(Alignment.BottomEnd).size(size * 0.23f).clip(CircleShape).background(FChatColors.Green).border(2.dp, FChatColors.Background, CircleShape))
    }
}

@Composable
private fun GlassSearchField(value: String, onValueChange: (String) -> Unit, onSearch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(17.dp))
            .background(Color.White.copy(alpha = 0.055f)).border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(17.dp))
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, null, tint = FChatColors.Faint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        BasicTextField(value, onValueChange, modifier = Modifier.weight(1f), singleLine = true, textStyle = MaterialTheme.typography.bodySmall.copy(color = FChatColors.Text, fontSize = 12.sp), cursorBrush = SolidColor(FChatColors.PurpleBright), decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text("Search messages or people…", color = FChatColors.Faint, fontSize = 12.sp)
                inner()
            }
        })
        IconButton(onClick = onSearch, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Outlined.Search, "Search all chats", tint = FChatColors.PurpleBright, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (selected) Brush.linearGradient(listOf(Color(0xFF8A61EB), Color(0xFF6344BC))) else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.035f))))
            .border(1.dp, if (selected) Color.White.copy(alpha = 0.19f) else Color.White.copy(alpha = 0.055f), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp)
    ) { Text(label, color = if (selected) Color.White else FChatColors.Muted, fontSize = 10.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) }
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    radius: androidx.compose.ui.unit.Dp = 22.dp,
    innerPadding: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(Color(0xFF29233F).copy(alpha = 0.72f), Color(0xFF171526).copy(alpha = 0.86f))))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(radius))
            .padding(innerPadding),
        content = content
    )
}

@Composable
private fun FChatTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    leading: @Composable (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(hint, color = FChatColors.Faint, fontSize = 13.sp) },
        leadingIcon = leading,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(17.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = FChatColors.Text,
            unfocusedTextColor = FChatColors.Text,
            focusedBorderColor = FChatColors.PurpleBright.copy(alpha = 0.65f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.11f),
            focusedContainerColor = Color.White.copy(alpha = 0.055f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.045f),
            cursorColor = FChatColors.PurpleBright
        )
    )
}

@Composable
private fun PrimaryButton(label: String, loading: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !loading,
        modifier = modifier.height(51.dp),
        shape = RoundedCornerShape(17.dp),
        colors = ButtonDefaults.buttonColors(containerColor = FChatColors.Purple, disabledContainerColor = FChatColors.Purple.copy(alpha = 0.5f)),
        contentPadding = PaddingValues(horizontal = 18.dp)
    ) {
        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        else {
            Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp)); Icon(Icons.Outlined.ArrowForward, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

private fun formatTime(timestamp: Long?): String {
    if (timestamp == null || timestamp <= 0L) return ""
    return runCatching { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp)) }.getOrDefault("")
}

@Composable
private fun PollMessageContent(message: Message, onVote: (List<String>) -> Unit) {
    val poll = message.poll
    if (poll == null) {
        Text("📊 Poll", color = Color.White, fontSize = 12.sp)
        return
    }
    var selected by remember(poll.id) { mutableStateOf<Set<String>>(emptySet()) }
    Column(Modifier.widthIn(min = 200.dp, max = 270.dp)) {
        Text("POLL", color = Color.White.copy(alpha = 0.68f), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(5.dp))
        Text(poll.question, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        poll.options.forEach { option ->
            val chosen = option.id in selected
            val total = poll.totalVotes.coerceAtLeast(1)
            val percent = (option.votes * 100 / total).coerceIn(0, 100)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (chosen) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.075f))
                    .clickable(enabled = !poll.closed && !option.voted) {
                        selected = if (poll.multipleChoice) {
                            if (chosen) selected - option.id else selected + option.id
                        } else setOf(option.id)
                    }.padding(horizontal = 9.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(option.text, color = Color.White, fontSize = 10.sp, modifier = Modifier.weight(1f))
                if (poll.totalVotes > 0 || poll.closed) Text("$percent%", color = Color.White.copy(alpha = 0.75f), fontSize = 9.sp)
                if (option.voted) Icon(Icons.Outlined.CheckCircle, null, tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        if (!poll.closed && selected.isNotEmpty()) {
            TextButton(onClick = { onVote(selected.toList()); selected = emptySet() }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                Text("Vote", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text("${poll.totalVotes} votes${if (poll.closed) " · closed" else if (poll.anonymous) " · anonymous" else ""}", color = Color.White.copy(alpha = 0.65f), fontSize = 8.sp)
    }
}

private fun kindLabel(kind: String?): String = when (kind) {
    "photo" -> "Photo"
    "voice" -> "Voice message"
    "video" -> "Video"
    "audio" -> "Audio"
    "document" -> "Document"
    "poll" -> "Poll"
    else -> "No messages yet"
}
