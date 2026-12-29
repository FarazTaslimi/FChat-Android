package com.fchat.mobile.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.ExperimentalMaterial3Api
import com.fchat.mobile.BuildConfig
import com.fchat.mobile.data.CallInfo
import com.fchat.mobile.data.Chat
import com.fchat.mobile.data.Contact
import com.fchat.mobile.data.Message
import com.fchat.mobile.data.MessageReaction
import com.fchat.mobile.data.UserSearchItem
import kotlin.math.roundToInt

@Composable
fun FChatApp(vm: FChatViewModel) {
    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackdrop()
        if (vm.isLocked) {
            LockScreen(vm)
            return@Box
        }
        if (vm.activeCall != null) {
            CallOverlay(vm)
            return@Box
        }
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
        if (vm.loginPasswordPrompt) EmailCodePasswordDialog(vm)
        if (vm.resetDialogOpen) PasswordResetDialog(vm)
        if (vm.incomingCall != null) IncomingCallDialog(vm)
        if (vm.viewerUrl != null) MediaViewerOverlay(vm)
        if (vm.aiOutputTitle != null) AiOutputDialog(vm)
        AnimatedVisibility(
            visible = vm.error != null || vm.notice != null,
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = if (vm.screen in setOf(FChatViewModel.Screen.EMAIL, FChatViewModel.Screen.CODE, FChatViewModel.Screen.DISPLAY_NAME)) 20.dp else 92.dp)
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
                    tint = if (vm.error != null) FChatColors.Danger else FChatColors.PurpleBright,
                    modifier = Modifier.size(19.dp)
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

/* --------------------------------------------------------------- Auth screens */

@Composable
private fun EmailScreen(vm: FChatViewModel) {
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 26.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(72.dp))
        BrandMark(size = 82.dp)
        Spacer(Modifier.height(22.dp))
        Text("FChaT", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = FChatColors.Text)
        Text("Your world, in one place.", color = FChatColors.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(44.dp))
        Column(Modifier.fillMaxWidth()) {
            Text("Welcome back", fontSize = 25.sp, fontWeight = FontWeight.SemiBold, color = FChatColors.Text)
            Spacer(Modifier.height(7.dp))
            Text("Sign in or create your account with your email.", color = FChatColors.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(22.dp))
            FChatTextField(
                value = vm.email,
                onValueChange = { vm.updateEmailInput(it) },
                hint = "Email address",
                leading = { Icon(Icons.Outlined.MailOutline, null, tint = FChatColors.Muted) },
                keyboardType = KeyboardType.Email
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Continue", vm.isLoading, Modifier.fillMaxWidth()) { vm.startLogin() }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { vm.openPasswordReset() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Forgot password?", color = FChatColors.PurpleBright, fontSize = 12.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text("We send a secure 6-digit sign-in code.", color = FChatColors.Faint, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        Spacer(Modifier.height(54.dp))
        Text("PRIVATE CONVERSATIONS · YOUR PEOPLE · YOUR SPACE", color = FChatColors.Faint, fontSize = 9.sp, letterSpacing = 1.1.sp)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CodeScreen(vm: FChatViewModel) {
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.backToEmail() }) { Icon(Icons.Outlined.ArrowBack, "Back", tint = FChatColors.Text) }
            Text("Verify email", color = FChatColors.Text, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(42.dp))
        BrandMark(size = 68.dp)
        Spacer(Modifier.height(24.dp))
        Text(if (vm.emailCodeRequested) "Check your email" else "Enter your code", fontSize = 27.sp, color = FChatColors.Text, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(if (vm.emailCodeRequested) "Enter the 6-digit code sent to" else "Enter the 6-digit code sent to your device or email", color = FChatColors.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(3.dp))
        Text(vm.email, color = FChatColors.Lavender, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(26.dp))
        FChatTextField(
            value = vm.code,
            onValueChange = { vm.updateCodeInput(it) },
            hint = "6-digit code",
            leading = { Icon(Icons.Outlined.Lock, null, tint = FChatColors.Muted) },
            keyboardType = KeyboardType.Number
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Verify and continue", vm.isLoading, Modifier.fillMaxWidth()) { vm.verifyCode() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.resendCode() }) { Text("Resend code", color = FChatColors.PurpleBright, fontSize = 12.sp) }
            if (!vm.emailCodeRequested) {
                TextButton(onClick = { vm.openEmailCodePrompt() }) { Text("Send code to email", color = FChatColors.PurpleBright, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(16.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 18.dp, innerPadding = 13.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, null, tint = FChatColors.Lavender, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Text(
                    "A code can go to an active FChaT device or to your email. If you set a password, the app asks for it before sending an email code.",
                    color = FChatColors.Muted, fontSize = 10.sp, lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
private fun DisplayNameScreen(vm: FChatViewModel) {
    var name by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(70.dp))
        BrandMark(size = 76.dp)
        Spacer(Modifier.height(24.dp))
        Text("Make it yours", fontSize = 29.sp, fontWeight = FontWeight.Bold, color = FChatColors.Text)
        Spacer(Modifier.height(8.dp))
        Text("Choose the name people will see on FChaT.", color = FChatColors.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))
        FChatTextField(name, { name = it }, "Display name", leading = { Icon(Icons.Outlined.PersonOutline, null, tint = FChatColors.Muted) })
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Continue", vm.isLoading, Modifier.fillMaxWidth()) { vm.submitDisplayName(name) }
    }
}

@Composable
private fun EmailCodePasswordDialog(vm: FChatViewModel) {
    var password by remember(vm.loginPasswordPrompt) { mutableStateOf("") }
    GlassDialog(
        onDismiss = { vm.dismissLoginPasswordPrompt() },
        title = "Send code to email",
        confirmLabel = if (vm.isLoading) "Sending…" else "Send code",
        confirmEnabled = !vm.isLoading,
        onConfirm = { vm.requestEmailCode(password) }
    ) {
        Text("Enter your account password. If this account has no password, leave this empty.", color = FChatColors.Muted, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(12.dp))
        FChatTextField(password, { password = it }, "Account password (if you set one)", keyboardType = KeyboardType.Password, password = true)
        if (vm.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(vm.error.orEmpty(), color = FChatColors.Danger, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun PasswordResetDialog(vm: FChatViewModel) {
    var resetEmail by remember { mutableStateOf(vm.resetEmail) }
    var resetCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    GlassDialog(
        onDismiss = { vm.closePasswordReset() },
        title = if (vm.passwordResetStep == 1) "Reset password" else "Enter reset code",
        confirmLabel = if (vm.isLoading) "Please wait…" else if (vm.passwordResetStep == 1) "Send code" else "Change password",
        confirmEnabled = !vm.isLoading,
        onConfirm = {
            if (vm.passwordResetStep == 1) vm.requestPasswordReset(resetEmail)
            else vm.verifyPasswordReset(resetCode, newPassword)
        }
    ) {
        if (vm.passwordResetStep == 1) {
            Text("We send a reset code to your email if this account has a password.", color = FChatColors.Muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            FChatTextField(resetEmail, { resetEmail = it }, "Email address", keyboardType = KeyboardType.Email)
        } else {
            Text("Enter the code sent to $resetEmail and choose a new password.", color = FChatColors.Muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            FChatTextField(resetCode, { resetCode = it.filter(Char::isDigit).take(6) }, "6-digit code", keyboardType = KeyboardType.Number)
            Spacer(Modifier.height(10.dp))
            FChatTextField(newPassword, { newPassword = it }, "New password (8+ characters)", keyboardType = KeyboardType.Password, password = true)
        }
        if (vm.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(vm.error.orEmpty(), color = FChatColors.Danger, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

/* --------------------------------------------------------------- Main shell */

@Composable
private fun MainShell(vm: FChatViewModel) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        if (vm.isOffline && !vm.isPreview) OfflineBanner(vm)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (vm.screen) {
                FChatViewModel.Screen.CALLS -> CallsScreen(vm)
                FChatViewModel.Screen.PEOPLE -> PeopleScreen(vm)
                FChatViewModel.Screen.SETTINGS -> SettingsScreen(vm)
                FChatViewModel.Screen.EXPLORE -> ExploreScreen(vm)
                FChatViewModel.Screen.FEATURE -> FeatureModuleScreen(vm)
                else -> ChatsScreen(vm)
            }
        }
        BottomNavigationBar(vm)
    }
}

/* --------------------------------------------------------------- Chats list */

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatsScreen(vm: FChatViewModel) {
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf("All") }
    var folderTarget by remember { mutableStateOf<Chat?>(null) }
    LaunchedEffect(Unit) { vm.loadFolders() }
    var showNewMenu by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createKind by remember { mutableStateOf("group") }
    var createName by remember { mutableStateOf("") }
    var createVisibility by remember { mutableStateOf("private") }
    val archivedCount = vm.chats.count { it.archived }
    val baseChats = if (vm.activeFolderId != null) vm.folderChats else vm.chats
    val filtered = baseChats.filter { chat ->
        val matchesQuery = query.isBlank() || chat.name.contains(query, true) || (chat.lastMessage ?: "").contains(query, true)
        val matchesFilter = when {
            activeFilter == "Archived" -> chat.archived
            vm.activeFolderId != null -> true
            else -> !chat.archived
        }
        matchesQuery && matchesFilter
    }.sortedWith(compareByDescending<Chat> { it.pinned }.thenByDescending { it.lastMessageAt ?: it.updatedAt ?: 0L })

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark(size = 42.dp)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("FChaT", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = FChatColors.Text, letterSpacing = (-0.5).sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val online = vm.isConnected || vm.isPreview
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (vm.isOffline) FChatColors.Danger else if (online) FChatColors.Green else FChatColors.Faint))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (vm.isPreview) "PREVIEW MODE" else if (vm.isOffline) "OFFLINE · SAVED CHATS" else if (vm.isConnected) "CONNECTED" else "CONNECTING…",
                        color = if (vm.isOffline) FChatColors.Danger else FChatColors.Faint,
                        fontSize = 8.sp, letterSpacing = 1.0.sp
                    )
                }
            }
            IconButton(onClick = {
                searchOpen = !searchOpen
                if (!searchOpen) { query = ""; vm.searchAll("") }
            }) { Icon(if (searchOpen) Icons.Outlined.Close else Icons.Outlined.Search, "Search", tint = FChatColors.Text) }
            Box {
                IconButton(onClick = { showNewMenu = true }) {
                    Icon(Icons.Outlined.AddCircleOutline, "New chat or community", tint = FChatColors.PurpleBright)
                }
                DropdownMenu(expanded = showNewMenu, onDismissRequest = { showNewMenu = false }, modifier = Modifier.background(FChatColors.Surface)) {
                    DropdownMenuItem(text = { Text("New message", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.PersonAddAlt1, null, tint = FChatColors.PurpleBright) }, onClick = { showNewMenu = false; vm.openPeople() })
                    DropdownMenuItem(text = { Text("New group", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Groups, null, tint = FChatColors.PurpleBright) }, onClick = { showNewMenu = false; createKind = "group"; showCreateDialog = true })
                    DropdownMenuItem(text = { Text("New channel", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Campaign, null, tint = FChatColors.PurpleBright) }, onClick = { showNewMenu = false; createKind = "channel"; showCreateDialog = true })
                }
            }
        }

        if (searchOpen) {
            GlassSearchField(query, { query = it; vm.searchAll(it) }) { vm.searchAll(query) }
            if (vm.globalSearchChats.isNotEmpty() || vm.globalSearchMessages.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(18.dp)).background(FChatColors.Surface).border(1.dp, FChatColors.Border, RoundedCornerShape(18.dp)).padding(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SEARCH RESULTS", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { query = ""; vm.searchAll(""); searchOpen = false }) { Text("Close", color = FChatColors.Muted, fontSize = 10.sp) }
                    }
                    vm.globalSearchChats.take(4).forEach { result ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.openChat(result) }.padding(vertical = 6.dp, horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Forum, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(result.name, color = FChatColors.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text("Chat", color = FChatColors.Faint, fontSize = 9.sp)
                        }
                    }
                    vm.globalSearchMessages.take(6).forEach { result ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.openSearchResult(result) }.padding(vertical = 6.dp, horizontal = 3.dp)) {
                            Text("${result.chatName} · ${result.senderName}", color = FChatColors.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(result.body.ifBlank { result.kind }, color = FChatColors.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else {
            if (vm.isPreview || vm.user?.hasPassword == true) StoriesTray(vm)
        }

        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Chats", color = FChatColors.Text, fontSize = 27.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${vm.chats.count { !it.archived }} chats", color = FChatColors.Faint, fontSize = 11.sp, modifier = Modifier.padding(end = 12.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("All", vm.activeFolderId == null && activeFilter == "All") { activeFilter = "All"; vm.openFolder(null) }
            vm.folders.forEach { folder ->
                FilterChip("${folder.icon ?: "📁"} ${folder.name}", vm.activeFolderId == folder.id) { activeFilter = "All"; vm.openFolder(folder) }
            }
            FilterChip(if (archivedCount > 0) "Archived $archivedCount" else "Archived", activeFilter == "Archived") { activeFilter = "Archived"; vm.openFolder(null) }
        }

        if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = when {
                        vm.chats.isEmpty() -> "No chats yet"
                        activeFilter == "Archived" -> "Archive is empty"
                        else -> "No chats match this filter"
                    },
                    subtitle = if (vm.chats.isEmpty()) "Start a new chat from the + button." else "Try another filter or search."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filtered, key = { it.id }) { chat ->
                    ChatListItem(
                        chat = chat,
                        onClick = { vm.openChat(chat) },
                        onPin = { vm.toggleChatPin(chat) },
                        onMute = { vm.toggleChatMute(chat) },
                        onArchive = { vm.toggleChatArchive(chat) },
                        onUnread = { vm.markChatUnread(chat) },
                        onAddToFolder = { folderTarget = chat },
                        onDelete = { vm.deleteChat(chat) }
                    )
                }
            }
        }
    }

    folderTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { folderTarget = null },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Add to folder", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    if (vm.folders.isEmpty()) Text("Create a folder in Explore → Organization first.", color = FChatColors.Muted, fontSize = 12.sp)
                    vm.folders.forEach { folder ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp)).background(FChatColors.InputFill)
                                .clickable { vm.addChatToFolder(folder.id, target.id); folderTarget = null }
                                .padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(folder.icon ?: "📁", fontSize = 14.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(folder.name, color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { folderTarget = null }) { Text("Close", color = FChatColors.PurpleBright) } }
        )
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false; createName = "" },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (createKind == "group") "Create a group" else "Create a channel", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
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
                    Text("Create", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false; createName = "" }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatListItem(
    chat: Chat,
    onClick: () -> Unit,
    onPin: () -> Unit,
    onMute: () -> Unit,
    onArchive: () -> Unit,
    onUnread: () -> Unit,
    onAddToFolder: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember(chat.id) { mutableStateOf(false) }
    var confirmDelete by remember(chat.id) { mutableStateOf(false) }
    val online = chat.peer?.lastSeenAt?.let { System.currentTimeMillis() - it < 120_000 } == true
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
                .background(if (menuOpen) FChatColors.InputFill else Color.Transparent)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(chat.name, size = 54.dp, online = online, imageUrl = chat.peer?.avatarUrl ?: chat.avatarUrl)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (chat.kind == "channel") {
                        Icon(Icons.Outlined.Campaign, null, tint = FChatColors.Lavender, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                    } else if (chat.kind == "group") {
                        Icon(Icons.Outlined.Groups, null, tint = FChatColors.Lavender, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                    } else if (chat.kind == "fchat") {
                        Icon(Icons.Outlined.Verified, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                    } else if (chat.kind == "saved") {
                        Icon(Icons.Outlined.BookmarkBorder, null, tint = FChatColors.Lavender, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(chat.name, color = FChatColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (chat.pinned) { Spacer(Modifier.width(5.dp)); Icon(Icons.Outlined.PushPin, null, tint = FChatColors.Faint, modifier = Modifier.size(12.dp)) }
                    Spacer(Modifier.weight(1f))
                    Text(formatChatTime(chat.lastMessageAt ?: chat.updatedAt), color = if (chat.unreadCount > 0) FChatColors.PurpleBright else FChatColors.Faint, fontSize = 10.sp)
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (chat.kind == "fchat") {
                        Icon(Icons.Outlined.Verified, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        chat.lastMessage?.ifBlank { kindLabel(chat.lastMessageKind) } ?: kindLabel(chat.lastMessageKind),
                        color = if (chat.unreadCount > 0) FChatColors.Text.copy(alpha = 0.9f) else FChatColors.Muted,
                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (chat.unreadCount > 0) FontWeight.Medium else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    if (chat.muted) { Icon(Icons.Outlined.NotificationsOff, null, tint = FChatColors.Faint, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(5.dp)) }
                    if (chat.unreadCount > 0) {
                        Box(Modifier.defaultMinSize(minWidth = 21.dp).height(21.dp).clip(CircleShape).background(Brush.linearGradient(listOf(FChatColors.Purple, Color(0xFF7044D9)))), contentAlignment = Alignment.Center) {
                            Text(if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp))
                        }
                    }
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.MoreVert, "Chat options", tint = FChatColors.Faint, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, modifier = Modifier.background(FChatColors.Surface)) {
                    DropdownMenuItem(text = { Text(if (chat.pinned) "Unpin" else "Pin to top", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.PushPin, null, tint = FChatColors.PurpleBright) }, onClick = { menuOpen = false; onPin() })
                    DropdownMenuItem(text = { Text(if (chat.muted) "Unmute" else "Mute", color = FChatColors.Text) }, leadingIcon = { Icon(if (chat.muted) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff, null, tint = FChatColors.PurpleBright) }, onClick = { menuOpen = false; onMute() })
                    DropdownMenuItem(text = { Text(if (chat.archived) "Unarchive" else "Archive", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Archive, null, tint = FChatColors.PurpleBright) }, onClick = { menuOpen = false; onArchive() })
                    if (chat.kind != "fchat" && chat.kind != "saved") {
                        DropdownMenuItem(text = { Text("Mark as unread", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.MarkEmailUnread, null, tint = FChatColors.PurpleBright) }, onClick = { menuOpen = false; onUnread() })
                        DropdownMenuItem(text = { Text("Add to folder", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.FolderCopy, null, tint = FChatColors.PurpleBright) }, onClick = { menuOpen = false; onAddToFolder() })
                    }
                    if (chat.kind != "fchat" && chat.kind != "saved") {
                        DropdownMenuItem(text = { Text("Delete chat", color = FChatColors.Danger) }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = FChatColors.Danger) }, onClick = { menuOpen = false; confirmDelete = true })
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete chat?", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = { Text("This removes the chat for you. This action cannot be undone.", color = FChatColors.Muted, fontSize = 12.sp, lineHeight = 18.sp) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete", color = FChatColors.Danger, fontWeight = FontWeight.SemiBold) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
}

/* --------------------------------------------------------------- Conversation */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversationScreen(vm: FChatViewModel) {
    val chat = vm.selectedChat ?: run {
        LaunchedEffect(Unit) { vm.backToChats() }
        return
    }
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    var showAttachMenu by remember { mutableStateOf(false) }
    var showChatMenu by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showStickers by remember { mutableStateOf(false) }
    var showQuickReplies by remember { mutableStateOf(false) }
    var showSchedule by remember { mutableStateOf(false) }
    var showScheduled by remember { mutableStateOf(false) }
    var translateMessage by remember { mutableStateOf<Message?>(null) }
    var selectedMessage by remember { mutableStateOf<Message?>(null) }
    var forwardingMessage by remember { mutableStateOf<Message?>(null) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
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
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadPickedFile(uri, "audio")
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

    val lastMessageId = vm.messages.lastOrNull()?.id
    LaunchedEffect(lastMessageId) {
        if (vm.messages.isNotEmpty()) runCatching { listState.animateScrollToItem(vm.messages.lastIndex) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.backToChats() }) { Icon(Icons.Outlined.ArrowBack, "Back", tint = FChatColors.Text) }
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { showInfo = true }.padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            Avatar(chat.name, 42.dp, online = vm.isPeerOnline, imageUrl = chat.peer?.avatarUrl ?: chat.avatarUrl)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(chat.name, fontSize = 15.sp, color = FChatColors.Text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        vm.typingLabel != null -> "${vm.typingLabel} is typing…"
                        chat.kind == "fchat" -> "Official FChaT messages"
                        chat.kind == "group" -> "Group · ${chat.role ?: "Member"}"
                        chat.kind == "channel" -> "Channel · ${if (chat.isOwner) "You own this" else "Following"}"
                        chat.kind == "saved" -> "Saved Messages"
                        chat.peer != null -> formatLastSeen(chat.peer?.lastSeenAt)
                        else -> "FChaT conversation"
                    },
                    color = if (vm.isPeerOnline) FChatColors.Green else FChatColors.Muted,
                    fontSize = 10.sp
                )
            }
            }
            IconButton(onClick = { showSearch = !showSearch; if (!showSearch) vm.searchInChat("") }) {
                Icon(if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search, "Search in chat", tint = FChatColors.PurpleBright)
            }
            if (chat.kind != "fchat" && chat.kind != "saved") {
                IconButton(onClick = { vm.startCall(chat.id, "voice") }) {
                    Icon(Icons.Outlined.Call, "Voice call", tint = FChatColors.PurpleBright)
                }
            }
            Box {
                IconButton(onClick = { showChatMenu = true }) { Icon(Icons.Outlined.MoreVert, "Chat options", tint = FChatColors.PurpleBright) }
                DropdownMenu(expanded = showChatMenu, onDismissRequest = { showChatMenu = false }, modifier = Modifier.background(FChatColors.Surface)) {
                    DropdownMenuItem(text = { Text(if (chat.muted) "Unmute" else "Mute", color = FChatColors.Text) }, leadingIcon = { Icon(if (chat.muted) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff, null, tint = FChatColors.PurpleBright) }, onClick = { showChatMenu = false; vm.toggleChatMute(chat) })
                    if (chat.kind != "fchat" && chat.kind != "saved") {
                        DropdownMenuItem(text = { Text(if (chat.archived) "Unarchive" else "Archive", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Archive, null, tint = FChatColors.PurpleBright) }, onClick = { showChatMenu = false; vm.toggleChatArchive(chat) })
                        DropdownMenuItem(text = { Text("Delete chat", color = FChatColors.Danger) }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = FChatColors.Danger) }, onClick = { showChatMenu = false; confirmDeleteChat = true })
                    }
                    DropdownMenuItem(text = { Text("Summarize chat", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null, tint = FChatColors.PurpleBright) }, onClick = { showChatMenu = false; vm.summarizeChat() })
                    DropdownMenuItem(text = { Text("Scheduled messages", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Schedule, null, tint = FChatColors.PurpleBright) }, onClick = { showChatMenu = false; showScheduled = true })
                    DropdownMenuItem(text = { Text("Quick replies", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Bolt, null, tint = FChatColors.PurpleBright) }, onClick = { showChatMenu = false; showQuickReplies = true })
                    DropdownMenuItem(text = { Text("Refresh", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Refresh, null, tint = FChatColors.PurpleBright) }, onClick = { showChatMenu = false; vm.openChat(chat) })
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(FChatColors.Border))
        if (vm.isOffline && !vm.isPreview) OfflineBanner(vm)
        if (showSearch) ChatSearchPanel(vm, onClose = { showSearch = false; vm.searchInChat("") })

        if (vm.pinnedMessages.isNotEmpty()) {
            val pinned = vm.pinnedMessages.last()
            Row(
                Modifier.fillMaxWidth().clickable { selectedMessage = pinned }.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(3.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(FChatColors.PurpleBright))
                Spacer(Modifier.width(9.dp))
                Icon(Icons.Outlined.PushPin, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text("Pinned message${if (vm.pinnedMessages.size > 1) " · ${vm.pinnedMessages.size}" else ""}", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    Text(pinned.body.ifBlank { kindLabel(pinned.kind) }, color = FChatColors.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (vm.isLoading && vm.messages.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = FChatColors.PurpleBright, strokeWidth = 2.dp) }
            } else if (vm.messages.isEmpty()) {
                EmptyState(icon = Icons.Outlined.ChatBubbleOutline, title = "No messages yet", subtitle = if (chat.kind == "fchat") "Account notices appear here." else "Say hello and start the conversation.")
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (vm.hasMoreMessages || vm.isLoadingOlderMessages) {
                        item(key = "load_older") {
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
                                if (vm.isLoadingOlderMessages) CircularProgressIndicator(Modifier.size(16.dp), color = FChatColors.PurpleBright, strokeWidth = 2.dp)
                                else TextButton(onClick = { vm.loadOlderMessages() }) {
                                    Icon(Icons.Outlined.History, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Load earlier messages", color = FChatColors.PurpleBright, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    itemsIndexed(vm.messages, key = { _, m -> m.id }) { index, message ->
                        val previous = vm.messages.getOrNull(index - 1)
                        if (previous == null || dayKey(previous.createdAt) != dayKey(message.createdAt)) {
                            Row(Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 5.dp), horizontalArrangement = Arrangement.Center) {
                                Box(Modifier.clip(CircleShape).background(FChatColors.InputFill).padding(horizontal = 12.dp, vertical = 4.dp)) {
                                    Text(formatDateHeader(message.createdAt), color = FChatColors.Muted, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        val isMine = message.senderId == vm.user?.id || message.senderId == "preview-user"
                        val pending = message.id.startsWith("local-")
                        MessageBubble(
                            message = message,
                            isMine = isMine,
                            showSender = !isMine && chat.kind in setOf("group", "channel") && !message.senderName.isNullOrBlank(),
                            readByPeer = chat.kind == "direct" && (chat.peer?.lastReadAt ?: 0L) >= message.createdAt,
                            pending = pending,
                            onOpen = { if (pending) vm.retryMessage(message) else selectedMessage = message },
                            onReply = { if (!pending) vm.setReplyTarget(message) else vm.retryMessage(message) },
                            onPlay = { vm.playVoiceMessage(message) },
                            onVote = { optionIds -> vm.votePoll(message, optionIds) },
                            isPlaying = vm.playingMediaMessageId == message.id,
                            playbackPositionMs = if (vm.playingMediaMessageId == message.id) vm.playbackPositionMs else 0,
                            playbackDurationMs = if (vm.playingMediaMessageId == message.id) vm.playbackDurationMs else (message.media?.durationMs?.toInt() ?: 0),
                            onSeek = { fraction ->
                                if (vm.playingMediaMessageId == message.id) vm.seekVoice(fraction)
                                else { vm.playVoiceMessage(message); vm.seekVoice(fraction) }
                            },
                            transcript = vm.transcripts[message.id],
                            onTranscribe = { vm.transcribeMessage(message) },
                            onOpenMedia = { url -> vm.openViewer(url) }
                        )
                    }
                }
            }
        }

        if (chat.kind == "fchat") {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), radius = 18.dp) {
                Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.VerifiedUser, null, tint = FChatColors.PurpleBright)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Official FChaT chat", color = FChatColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text("Read-only. Account notices and sign-in codes appear here.", color = FChatColors.Muted, fontSize = 10.sp, lineHeight = 14.sp)
                    }
                }
            }
        } else {
            vm.replyingTo?.let { reply ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).clip(RoundedCornerShape(14.dp)).background(FChatColors.SurfaceSoft).padding(start = 11.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.width(3.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(FChatColors.PurpleBright))
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Reply to ${reply.senderName ?: "message"}", color = FChatColors.PurpleBright, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        Text(reply.body.ifBlank { kindLabel(reply.kind) }, color = FChatColors.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { vm.setReplyTarget(null) }, modifier = Modifier.size(30.dp)) { Icon(Icons.Outlined.Close, "Cancel reply", tint = FChatColors.Muted, modifier = Modifier.size(17.dp)) }
                }
            }
            if (vm.isRecordingVoice) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF718D)))
                    Spacer(Modifier.width(8.dp))
                    Text("Recording voice message · tap the microphone to send", color = Color(0xFFFFA0B2), fontSize = 11.sp)
                }
            }
            SmartRepliesRow(vm)
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 7.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.horizontalGradient(listOf(FChatColors.SurfaceSoft, FChatColors.Surface)))
                    .border(1.dp, FChatColors.Border, RoundedCornerShape(26.dp))
                    .padding(start = 4.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Box {
                    IconButton(onClick = { showAttachMenu = true }) { Icon(Icons.Outlined.Add, "Attach", tint = FChatColors.PurpleBright) }
                    DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }, modifier = Modifier.background(FChatColors.Surface)) {
                        DropdownMenuItem(text = { Text("Photo", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Image, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; photoPicker.launch("image/*") })
                        DropdownMenuItem(text = { Text("Video", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Videocam, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; videoPicker.launch("video/*") })
                        DropdownMenuItem(text = { Text("Video message", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.RadioButtonChecked, null, tint = FChatColors.PurpleBright) }, onClick = {
                            showAttachMenu = false
                            val capture = Intent(MediaStore.ACTION_VIDEO_CAPTURE).putExtra(MediaStore.EXTRA_DURATION_LIMIT, 60)
                            runCatching { videoNoteCapture.launch(capture) }.onFailure { vm.showNotice("A camera app is not available on this device.") }
                        })
                        DropdownMenuItem(text = { Text("Audio", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Audiotrack, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; audioPicker.launch("audio/*") })
                        DropdownMenuItem(text = { Text("File", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.AttachFile, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; filePicker.launch("*/*") })
                        DropdownMenuItem(text = { Text("Poll", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Poll, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; showPollDialog = true })
                        DropdownMenuItem(text = { Text("Stickers", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.EmojiEmotions, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; showStickers = true })
                        DropdownMenuItem(text = { Text("Quick replies", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Bolt, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; showQuickReplies = true })
                        DropdownMenuItem(text = { Text("Schedule message", color = FChatColors.Text) }, leadingIcon = { Icon(Icons.Outlined.Schedule, null, tint = FChatColors.PurpleBright) }, onClick = { showAttachMenu = false; showSchedule = true })
                    }
                }
                BasicTextField(
                    value = vm.draft,
                    onValueChange = { vm.onDraftChange(it) },
                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp, vertical = 10.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = FChatColors.Text, fontSize = 14.sp, lineHeight = 19.sp),
                    cursorBrush = SolidColor(FChatColors.PurpleBright),
                    maxLines = 5,
                    decorationBox = { inner -> Box { if (vm.draft.isEmpty()) Text("Message", color = FChatColors.Faint, fontSize = 14.sp); inner() } }
                )
                if (vm.draft.isBlank()) {
                    IconButton(onClick = {
                        if (vm.isRecordingVoice) vm.stopVoiceRecordingAndSend()
                        else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.startVoiceRecording()
                        else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }) {
                        Icon(if (vm.isRecordingVoice) Icons.Outlined.StopCircle else Icons.Outlined.Mic, if (vm.isRecordingVoice) "Stop and send" else "Record voice message", tint = if (vm.isRecordingVoice) Color(0xFFFF829B) else FChatColors.PurpleBright)
                    }
                } else {
                    Box(
                        Modifier.padding(bottom = 2.dp).size(42.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(FChatColors.PurpleBright, FChatColors.Purple)))
                            .clickable { vm.sendMessage(vm.draft) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.Send, "Send message", tint = Color.White, modifier = Modifier.size(19.dp)) }
                }
            }
        }
    }

    if (showPollDialog) {
        var optionsText by remember { mutableStateOf(pollOptions) }
        AlertDialog(
            onDismissRequest = { showPollDialog = false },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Create a poll", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(value = pollQuestion, onValueChange = { pollQuestion = it.take(300) }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright))
                    Spacer(Modifier.height(9.dp))
                    OutlinedTextField(value = optionsText, onValueChange = { optionsText = it.take(1000); pollOptions = it }, label = { Text("Options · one per line") }, modifier = Modifier.fillMaxWidth(), minLines = 3, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright))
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
                TextButton(onClick = { vm.createPoll(pollQuestion, optionsText, pollAnonymous, pollMultipleChoice); showPollDialog = false; pollQuestion = ""; optionsText = "Option one\nOption two" }) {
                    Text("Publish poll", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { showPollDialog = false }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }

    if (confirmDeleteChat) {
        AlertDialog(
            onDismissRequest = { confirmDeleteChat = false },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete chat?", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = { Text("This removes the chat for you. This action cannot be undone.", color = FChatColors.Muted, fontSize = 12.sp, lineHeight = 18.sp) },
            confirmButton = { TextButton(onClick = { confirmDeleteChat = false; vm.deleteChat(chat) }) { Text("Delete", color = FChatColors.Danger, fontWeight = FontWeight.SemiBold) } },
            dismissButton = { TextButton(onClick = { confirmDeleteChat = false }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }

    selectedMessage?.let { msg ->
        val isMine = msg.senderId == vm.user?.id || msg.senderId == "preview-user"
        val canManage = isMine || chat.kind == "group" || chat.kind == "channel"
        MessageActionSheet(
            message = msg,
            isMine = isMine,
            canManage = canManage,
            onDismiss = { selectedMessage = null },
            onReact = { emoji -> vm.reactToMessage(msg, emoji); selectedMessage = null },
            onReply = { vm.setReplyTarget(msg); selectedMessage = null },
            onCopy = {
                clipboard.setText(AnnotatedString(msg.body))
                vm.showNotice("Message copied.")
                selectedMessage = null
            },
            onForward = { forwardingMessage = msg; selectedMessage = null },
            onPin = { pin -> vm.pinMessage(msg, pin); selectedMessage = null },
            onEdit = { editingMessage = msg; selectedMessage = null },
            onDelete = { vm.deleteMessage(msg); selectedMessage = null },
            onClosePoll = { vm.closePoll(msg); selectedMessage = null },
            onTranslate = { translateMessage = msg; selectedMessage = null },
            onTranscribe = { vm.transcribeMessage(msg); selectedMessage = null },
            onSaveMedia = { msg.media?.url?.let { url -> vm.saveMedia(url, msg.media?.fileName ?: "fchat-${msg.id.take(8)}.jpg") }; selectedMessage = null }
        )
    }

    forwardingMessage?.let { msg ->
        ForwardChatDialog(vm, msg, onDismiss = { forwardingMessage = null })
    }

    editingMessage?.let { msg ->
        var editText by remember(msg.id) { mutableStateOf(msg.body) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Edit message", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = editText, onValueChange = { editText = it.take(2000) }, modifier = Modifier.fillMaxWidth(), minLines = 2, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright))
            },
            confirmButton = {
                TextButton(onClick = { vm.editMessage(msg, editText); editingMessage = null }, enabled = editText.isNotBlank()) {
                    Text("Save", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { editingMessage = null }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }

    if (showInfo) ChatInfoSheet(vm, chat, onDismiss = { showInfo = false })
    if (showStickers) StickerPickerSheet(vm, onDismiss = { showStickers = false })
    if (showQuickReplies) QuickRepliesSheet(vm, onDismiss = { showQuickReplies = false })
    if (showSchedule) ScheduleMessageDialog(vm, text = vm.draft, onDismiss = { showSchedule = false })
    if (showScheduled) ScheduledMessagesDialog(vm, onDismiss = { showScheduled = false })
    translateMessage?.let { msg ->
        val languages = listOf("fa" to "Persian", "en" to "English", "ar" to "Arabic", "tr" to "Turkish", "ru" to "Russian", "de" to "German", "fr" to "French", "es" to "Spanish", "zh" to "Chinese")
        AlertDialog(
            onDismissRequest = { translateMessage = null },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Translate to…", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    languages.forEach { (code, label) ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(13.dp))
                                .clickable { vm.translateMessage(msg, code); translateMessage = null }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { translateMessage = null }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfflineBanner(vm: FChatViewModel) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp).clip(RoundedCornerShape(14.dp))
            .background(FChatColors.InputFill).border(1.dp, FChatColors.Border, RoundedCornerShape(14.dp))
            .clickable { vm.retryConnection() }.padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.CloudOff, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("You are offline. Showing saved chats and messages.", color = FChatColors.Text, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text("Retry", color = FChatColors.PurpleBright, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatInfoSheet(vm: FChatViewModel, chat: Chat, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startCall(chat.id, "video") else vm.startCall(chat.id, "video")
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var showAddMember by remember { mutableStateOf(false) }
    var memberQuery by remember { mutableStateOf("") }
    LaunchedEffect(chat.id) {
        if (!vm.isPreview) {
            vm.refreshChatMembers()
            vm.loadJoinRequests()
            vm.loadChatMedia()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = FChatColors.Faint) }
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Avatar(chat.name, 76.dp, online = chat.kind == "direct" && chat.peer?.lastSeenAt?.let { System.currentTimeMillis() - it < 120_000 } == true, imageUrl = chat.peer?.avatarUrl ?: chat.avatarUrl)
            Spacer(Modifier.height(10.dp))
            Text(chat.name, color = FChatColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when (chat.kind) {
                    "group" -> "Group · ${chat.role ?: "Member"}"
                    "channel" -> "Channel"
                    "saved" -> "Saved Messages"
                    "fchat" -> "Official FChaT chat"
                    else -> chat.peer?.username?.let { "@$it" } ?: formatLastSeen(chat.peer?.lastSeenAt)
                },
                color = FChatColors.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
            )
            if (chat.kind == "direct") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Icon(if (vm.isChatEncrypted(chat)) Icons.Outlined.Lock else Icons.Outlined.LockOpen, null, tint = if (vm.isChatEncrypted(chat)) FChatColors.Green else FChatColors.Faint, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (vm.isChatEncrypted(chat)) "End-to-end encrypted" else "Encryption is off", color = if (vm.isChatEncrypted(chat)) FChatColors.Green else FChatColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(18.dp))
            if (chat.kind != "fchat" && chat.kind != "saved") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoAction(
                        icon = if (chat.muted) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff,
                        label = if (chat.muted) "Unmute" else "Mute",
                        modifier = Modifier.weight(1f)
                    ) { vm.toggleChatMute(chat) }
                    InfoAction(Icons.Outlined.PushPin, if (chat.pinned) "Unpin" else "Pin", Modifier.weight(1f)) { vm.toggleChatPin(chat) }
                    InfoAction(Icons.Outlined.Archive, if (chat.archived) "Unarchive" else "Archive", Modifier.weight(1f)) { vm.toggleChatArchive(chat) }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoAction(Icons.Outlined.Call, "Voice call", Modifier.weight(1f)) { onDismiss(); vm.startCall(chat.id, "voice") }
                    InfoAction(Icons.Outlined.Videocam, "Video call", Modifier.weight(1f)) {
                        onDismiss()
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) vm.startCall(chat.id, "video")
                        else cameraPermission.launch(Manifest.permission.CAMERA)
                    }
                    InfoAction(Icons.Outlined.DeleteOutline, "Delete", Modifier.weight(1f), danger = true) { confirmDelete = true }
                }
                if (chat.kind == "direct") {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        InfoAction(if (vm.isChatEncrypted(chat)) Icons.Outlined.Lock else Icons.Outlined.LockOpen, if (vm.isChatEncrypted(chat)) "Encryption on" else "Encrypt chat", Modifier.weight(1f)) { vm.toggleChatEncryption(chat) }
                    }
                }
                if ((chat.kind == "group" || chat.kind == "channel") && chat.isOwner) {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        InfoAction(Icons.Outlined.PersonAddAlt1, "Add member", Modifier.weight(1f)) { showAddMember = true }
                        InfoAction(Icons.Outlined.Link, if (vm.inviteCode == null) "Invite link" else "New link", Modifier.weight(1f)) { vm.createInviteLink() }
                        InfoAction(Icons.Outlined.Logout, "Leave", Modifier.weight(1f), danger = true) { onDismiss(); vm.leaveChat(chat) }
                    }
                    vm.inviteCode?.let { code ->
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(FChatColors.InputFill).clickable {
                                clipboard.setText(AnnotatedString("https://fchat.app/invite/$code")); vm.showNotice("Invite link copied.")
                            }.padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Link, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Invite code: $code · tap to copy", color = FChatColors.Text, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            if (vm.chatMediaItems.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionLabel("Shared media", modifier = Modifier.padding(start = 2.dp, bottom = 6.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    vm.chatMediaItems.forEach { item ->
                        val url = item.media?.url ?: return@forEach
                        Box(Modifier.size(72.dp).clip(RoundedCornerShape(13.dp)).background(FChatColors.InputFill).clickable { onDismiss(); vm.openViewer(url) }) {
                            if (item.media?.kind == "photo") FChatImage(url, contentDescription = "Shared media", modifier = Modifier.fillMaxSize())
                            else Icon(if (item.media?.kind == "video" || item.media?.kind == "video_note") Icons.Outlined.Videocam else Icons.Outlined.AttachFile, null, tint = FChatColors.Lavender, modifier = Modifier.align(Alignment.Center))
                        }
                    }
                }
            }
            if ((chat.kind == "group" || chat.kind == "channel") && vm.chatMembers.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionLabel("Members · ${vm.chatMembers.size}", modifier = Modifier.padding(start = 2.dp, bottom = 6.dp))
                vm.chatMembers.take(30).forEach { member ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(member.displayName ?: "Member", 34.dp, imageUrl = member.avatarUrl)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(member.displayName ?: "Member", color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(member.username?.let { "@$it · ${member.role ?: "member"}" } ?: (member.role ?: "member"), color = FChatColors.Muted, fontSize = 10.sp)
                        }
                        if (chat.isOwner && member.role != "owner" && member.id != vm.user?.id) {
                            IconButton(onClick = { vm.setChatMemberRole(member.id, if (member.role == "admin") "member" else "admin") }, modifier = Modifier.size(32.dp)) {
                                Icon(if (member.role == "admin") Icons.Outlined.Star else Icons.Outlined.StarBorder, "Change admin role", tint = FChatColors.PurpleBright, modifier = Modifier.size(17.dp))
                            }
                            IconButton(onClick = { vm.removeChatMember(member.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Outlined.PersonRemove, "Remove member", tint = FChatColors.Danger, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
            if (vm.joinRequests.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionLabel("Join requests", modifier = Modifier.padding(start = 2.dp, bottom = 6.dp))
                vm.joinRequests.forEach { request ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(request.displayName ?: "User", 34.dp)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(request.displayName ?: "User", color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(request.username?.let { "@$it" } ?: "wants to join", color = FChatColors.Muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { vm.decideJoinRequest(request, true) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.CheckCircle, "Approve", tint = FChatColors.Green, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = { vm.decideJoinRequest(request, false) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Close, "Decline", tint = FChatColors.Danger, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
            if (confirmDelete) {
                Spacer(Modifier.height(14.dp))
                GlassCard(Modifier.fillMaxWidth(), radius = 18.dp) {
                    Text("Delete this chat for you? This cannot be undone.", color = FChatColors.Text, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip("Cancel", selected = false) { confirmDelete = false }
                        FilterChip("Delete chat", selected = true) { onDismiss(); vm.deleteChat(chat) }
                    }
                }
            }
        }
    }
    if (showAddMember) {
        AlertDialog(
            onDismissRequest = { showAddMember = false },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Add member", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    FChatTextField(memberQuery, { memberQuery = it }, "Search @username")
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { vm.searchPeople(memberQuery) }) { Text("Search", color = FChatColors.PurpleBright) }
                    vm.userSearchResults.take(8).forEach { result ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable { vm.addChatMember(result.id); showAddMember = false }
                                .padding(horizontal = 6.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(result.displayName, 32.dp, imageUrl = result.avatarUrl)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(result.displayName, color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(result.username?.let { "@$it" } ?: "", color = FChatColors.Muted, fontSize = 10.sp)
                            }
                            Icon(Icons.Outlined.Add, "Add", tint = FChatColors.PurpleBright, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddMember = false }) { Text("Close", color = FChatColors.Muted) } }
        )
    }
}

@Composable
private fun InfoAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier, danger: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(FChatColors.InputFill).clickable(onClick = onClick).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (danger) FChatColors.Danger else FChatColors.PurpleBright, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, color = if (danger) FChatColors.Danger else FChatColors.Text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

private fun dayKey(timestamp: Long): String {
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
    return "${cal.get(java.util.Calendar.YEAR)}-${cal.get(java.util.Calendar.DAY_OF_YEAR)}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionSheet(
    message: Message,
    isMine: Boolean,
    canManage: Boolean,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onPin: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onClosePoll: () -> Unit,
    onTranslate: () -> Unit,
    onTranscribe: () -> Unit,
    onSaveMedia: () -> Unit
) {
    val pending = message.id.startsWith("local-")
    val alive = message.deletedAt == null && !pending
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.22f)) }
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 18.dp)) {
            if (alive) {
                Text("REACT", color = FChatColors.Faint, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("👍", "❤️", "😂", "😮", "😢", "🔥", "🎉", "👎").forEach { emoji ->
                        Box(Modifier.size(44.dp).clip(CircleShape).background(FChatColors.InputFill).clickable { onReact(emoji) }, contentAlignment = Alignment.Center) {
                            Text(emoji, fontSize = 21.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
                Spacer(Modifier.height(6.dp))
            }
            SheetAction(Icons.Outlined.Reply, "Reply") { onReply() }
            if (alive && message.body.isNotBlank()) SheetAction(Icons.Outlined.ContentCopy, "Copy text") { onCopy() }
            if (alive) SheetAction(Icons.Outlined.Forward, "Forward") { onForward() }
            if (alive) SheetAction(Icons.Outlined.PushPin, if (message.pinnedAt == null) "Pin message" else "Unpin message") { onPin(message.pinnedAt == null) }
            if (alive && isMine && message.kind == "text") SheetAction(Icons.Outlined.Edit, "Edit message") { onEdit() }
            if (alive && message.body.isNotBlank() && message.poll == null) SheetAction(Icons.Outlined.Translate, "Translate") { onTranslate() }
            if (alive && message.media != null && message.kind in setOf("voice", "audio", "video_note", "video")) SheetAction(Icons.Outlined.Subtitles, "Convert to text") { onTranscribe() }
            if (alive && message.media?.url != null && message.kind in setOf("photo", "video", "document", "sticker")) SheetAction(Icons.Outlined.Download, "Save media") { onSaveMedia() }
            if (alive && message.poll != null && !message.poll.closed) SheetAction(Icons.Outlined.DoneAll, "Close poll") { onClosePoll() }
            if (alive && canManage) SheetAction(Icons.Outlined.DeleteOutline, "Delete message", danger = true) { onDelete() }
        }
    }
}

@Composable
private fun SheetAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, danger: Boolean = false, onClick: () -> Unit) {
    val color = if (danger) FChatColors.Danger else FChatColors.Text
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(13.dp))
        Text(label, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ForwardChatDialog(vm: FChatViewModel, message: Message, onDismiss: () -> Unit) {
    var selection by remember(message.id) { mutableStateOf(setOf<String>()) }
    val targets = vm.chats.filter { it.kind != "fchat" }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Forward to…", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                if (targets.isEmpty()) Text("No chats available.", color = FChatColors.Muted, fontSize = 12.sp)
                targets.forEach { chat ->
                    val picked = chat.id in selection
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (picked) Color(0x337F5AD8) else Color.Transparent)
                            .clickable { selection = if (picked) selection - chat.id else selection + chat.id }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(chat.name, 36.dp, imageUrl = chat.peer?.avatarUrl ?: chat.avatarUrl)
                        Spacer(Modifier.width(10.dp))
                        Text(chat.name, color = FChatColors.Text, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(if (picked) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = if (picked) FChatColors.PurpleBright else FChatColors.Faint, modifier = Modifier.size(19.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.forwardMessage(message, selection.toList()); onDismiss() }, enabled = selection.isNotEmpty()) {
                Text("Forward", color = if (selection.isEmpty()) FChatColors.Faint else FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = FChatColors.Muted) } }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    isMine: Boolean,
    showSender: Boolean,
    readByPeer: Boolean,
    pending: Boolean,
    onOpen: () -> Unit,
    onReply: () -> Unit,
    onPlay: () -> Unit,
    onVote: (List<String>) -> Unit,
    isPlaying: Boolean,
    playbackPositionMs: Int = 0,
    playbackDurationMs: Int = 0,
    onSeek: (Float) -> Unit = {},
    transcript: String? = null,
    onTranscribe: () -> Unit = {},
    onOpenMedia: (String) -> Unit = {}
) {
    val density = LocalDensity.current
    val replyThreshold = with(density) { 64.dp.toPx() }
    val bubbleText = if (isMine) Color.White else FChatColors.BubbleInText
    val bubbleMuted = if (isMine) Color.White.copy(alpha = 0.62f) else FChatColors.BubbleInMuted
    val bubbleSoft = if (isMine) Color.White.copy(alpha = 0.13f) else FChatColors.InputFill
    val bubbleAccent = if (isMine) Color.White.copy(alpha = 0.88f) else FChatColors.PurpleDeep
    var dragX by remember(message.id) { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxWidth()) {
        if (dragX > 10f) {
            Row(
                Modifier.align(Alignment.CenterStart).padding(start = 12.dp).alpha((dragX / replyThreshold).coerceIn(0f, 1f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(FChatColors.Purple.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Reply, "Reply", tint = FChatColors.Lavender, modifier = Modifier.size(17.dp))
                }
            }
        }
        Column(
            Modifier.align(if (isMine) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = 315.dp)
                .offset { IntOffset(dragX.roundToInt(), 0) }
                .pointerInput(message.id) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            dragX = (dragX + amount).coerceIn(0f, replyThreshold * 1.25f)
                        },
                        onDragEnd = {
                            if (dragX >= replyThreshold) onReply()
                            dragX = 0f
                        },
                        onDragCancel = { dragX = 0f }
                    )
                }
        ) {
            if (showSender) {
                Text(message.senderName.orEmpty(), color = FChatColors.Lavender, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp, bottom = 3.dp))
            }
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = if (isMine) 20.dp else 6.dp, bottomEnd = if (isMine) 6.dp else 20.dp))
                    .background(
                        if (isMine) Brush.linearGradient(listOf(FChatColors.BubbleOutStart, FChatColors.BubbleOutEnd))
                        else Brush.linearGradient(listOf(FChatColors.BubbleInStart, FChatColors.BubbleInEnd))
                    )
                    .border(1.dp, if (isMine) Color.White.copy(alpha = 0.12f) else FChatColors.Border, RoundedCornerShape(20.dp))
                    .combinedClickable(
                        onClick = { onOpen() },
                        onLongClick = { onOpen() }
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                if (message.deletedAt != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.DeleteOutline, null, tint = bubbleMuted, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("This message was deleted.", color = bubbleMuted, fontSize = 12.sp)
                    }
                } else {
                    message.replyTo?.let { reply ->
                        Column(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(10.dp)).background(bubbleSoft).padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(2.dp).height(10.dp).clip(RoundedCornerShape(1.dp)).background(bubbleAccent))
                                Spacer(Modifier.width(5.dp))
                                Text(reply.senderName ?: "Reply", color = bubbleAccent, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(reply.body?.ifBlank { kindLabel(reply.kind) } ?: "Message", color = bubbleMuted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    when {
                        message.poll != null -> PollMessageContent(message, onVote, textColor = bubbleText, mutedColor = bubbleMuted, chipColor = bubbleSoft, accentColor = bubbleAccent)
                        message.kind == "sticker" -> {
                            if (message.media?.url != null && message.media.expired != true) {
                                FChatImage(
                                    url = message.media.url,
                                    contentDescription = "Sticker",
                                    modifier = Modifier.size(120.dp).clickable { onOpenMedia(message.media.url) },
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                                )
                            } else Text("Sticker", color = bubbleText, fontSize = 12.sp)
                        }
                        message.kind == "photo" -> {
                            if (message.media?.url != null && !message.media.expired) {
                                FChatImage(
                                    url = message.media.url,
                                    contentDescription = "Shared photo",
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 230.dp).clip(RoundedCornerShape(13.dp)).clickable { onOpenMedia(message.media.url) }
                                )
                            } else Text(if (message.media?.expired == true) "File expired" else "📷 Photo", color = bubbleText, fontSize = 12.sp)
                            if (message.body.isNotBlank()) Text(message.body, color = bubbleText, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                        }
                        message.kind == "voice" -> Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onPlay) {
                                    Icon(if (isPlaying) Icons.Outlined.StopCircle else Icons.Outlined.PlayCircle, if (isPlaying) "Stop voice message" else "Play voice message", tint = bubbleText, modifier = Modifier.size(30.dp))
                                }
                                VoiceWaveform(
                                    seed = message.id,
                                    progress = if (isPlaying && playbackDurationMs > 0) playbackPositionMs.toFloat() / playbackDurationMs else 0f,
                                    active = isPlaying,
                                    color = bubbleText,
                                    mutedColor = bubbleText.copy(alpha = 0.35f),
                                    onSeek = onSeek
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("${((message.media?.durationMs ?: 0L) / 1000L)}s", color = bubbleMuted, fontSize = 9.sp)
                            }
                            if (!transcript.isNullOrBlank()) {
                                Text(transcript, color = bubbleText, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
                            } else if (message.media?.url != null) {
                                Text("Convert to text", color = bubbleAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 2.dp, start = 4.dp).clickable { onTranscribe() })
                            }
                        }
                        message.kind == "video" || message.kind == "video_note" -> {
                            if (message.media?.url != null && message.media.expired == false) {
                                FChatVideo(message.media.url, modifier = Modifier.width(248.dp).height(190.dp).clip(RoundedCornerShape(13.dp)))
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.PlayCircle, null, tint = bubbleText, modifier = Modifier.size(30.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (message.media?.expired == true) "File expired" else if (message.kind == "video_note") "Video message" else "Video", color = bubbleText, fontSize = 12.sp)
                                }
                            }
                        }
                        message.kind == "audio" -> Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onPlay) {
                                Icon(if (isPlaying) Icons.Outlined.StopCircle else Icons.Outlined.PlayCircle, if (isPlaying) "Stop audio" else "Play audio", tint = bubbleText, modifier = Modifier.size(29.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Column {
                                Text(message.media?.fileName ?: "Audio file", color = bubbleText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                Text("${((message.media?.durationMs ?: 0L) / 1000L)} sec", color = bubbleMuted, fontSize = 9.sp)
                            }
                        }
                        message.kind == "document" -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(bubbleSoft), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.AttachFile, null, tint = bubbleText, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(message.media?.fileName ?: "Document", color = bubbleText, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (message.media != null) Text(formatBytes(message.media?.sizeBytes ?: 0L), color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)
                            }
                        }
                        else -> Text(
                            message.body.ifBlank { if (message.e2ee != null) "🔒 Encrypted message" else "" },
                            color = bubbleText, fontSize = 14.sp, lineHeight = 20.sp
                        )
                    }
                }
                if (message.reactions.isNotEmpty()) {
                    Spacer(Modifier.height(5.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        message.reactions.forEach { reaction ->
                            Row(
                                Modifier.clip(CircleShape)
                                    .background(if (reaction.mine) FChatColors.Purple.copy(alpha = 0.55f) else bubbleSoft)
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(reaction.emoji, fontSize = 11.sp)
                                if (reaction.count > 1) { Spacer(Modifier.width(3.dp)); Text(reaction.count.toString(), color = bubbleText, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                    if (message.pinnedAt != null) { Icon(Icons.Outlined.PushPin, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(10.dp)); Spacer(Modifier.width(3.dp)) }
                    Text(formatTime(message.createdAt), color = bubbleMuted, fontSize = 9.sp)
                    if (isMine && !pending) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Outlined.DoneAll, null, tint = if (readByPeer) (if (isMine) Color(0xFFB7DDFF) else FChatColors.Green) else bubbleMuted, modifier = Modifier.size(13.dp))
                    }
                    if (message.editedAt != null) { Spacer(Modifier.width(4.dp)); Text("edited", color = bubbleMuted, fontSize = 8.sp) }
                    if (pending) { Spacer(Modifier.width(4.dp)); Icon(Icons.Outlined.Schedule, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(11.dp)) }
                }
            }
        }
    }
}

@Composable
private fun PollMessageContent(
    message: Message,
    onVote: (List<String>) -> Unit,
    textColor: Color = FChatColors.BubbleInText,
    mutedColor: Color = FChatColors.BubbleInMuted,
    chipColor: Color = FChatColors.InputFill,
    accentColor: Color = FChatColors.PurpleBright
) {
    val poll = message.poll
    if (poll == null) {
        Text("📊 Poll", color = textColor, fontSize = 12.sp)
        return
    }
    var selected by remember(poll.id) { mutableStateOf<Set<String>>(emptySet()) }
    Column(Modifier.widthIn(min = 210.dp, max = 280.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Poll, null, tint = accentColor, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(if (poll.quiz) "QUIZ" else "POLL", color = accentColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(poll.question, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        poll.options.forEach { option ->
            val chosen = option.id in selected
            val total = poll.totalVotes.coerceAtLeast(1)
            val percent = (option.votes * 100 / total).coerceIn(0, 100)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (chosen) chipColor else if (option.voted) FChatColors.Purple.copy(alpha = 0.38f) else chipColor)
                    .clickable(enabled = !poll.closed && !option.voted) {
                        selected = if (poll.multipleChoice) {
                            if (chosen) selected - option.id else selected + option.id
                        } else setOf(option.id)
                    }.padding(horizontal = 9.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(option.text, color = textColor, fontSize = 11.sp, modifier = Modifier.weight(1f))
                if (poll.totalVotes > 0 || poll.closed) Text("$percent%", color = mutedColor, fontSize = 9.sp)
                if (option.voted) { Spacer(Modifier.width(4.dp)); Icon(Icons.Outlined.CheckCircle, null, tint = accentColor, modifier = Modifier.size(13.dp)) }
            }
        }
        if (!poll.closed && selected.isNotEmpty()) {
            TextButton(onClick = { onVote(selected.toList()); selected = emptySet() }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                Text("Vote", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text("${poll.totalVotes} votes${if (poll.closed) " · closed" else if (poll.anonymous) " · anonymous" else ""}", color = mutedColor, fontSize = 9.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

/* --------------------------------------------------------------- Calls */

@Composable
private fun CallsScreen(vm: FChatViewModel) {
    var selectedChatId by remember { mutableStateOf("") }
    var callKind by remember { mutableStateOf("voice") }
    var showChatPicker by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.loadCalls() }
    val callableChats = vm.chats.filter { it.kind in setOf("direct", "group", "channel") && !it.archived }
    val selectedChat = callableChats.firstOrNull { it.id == selectedChatId }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Calls", color = FChatColors.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Voice and video sessions for your chats.", color = FChatColors.Muted, fontSize = 12.sp)
            }
            IconButton(onClick = { vm.loadCalls() }) { Icon(Icons.Outlined.Refresh, "Refresh calls", tint = FChatColors.PurpleBright) }
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 23.dp, innerPadding = 15.dp) {
            SectionLabel("Start a call")
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(FChatColors.InputFill).clickable { showChatPicker = true }.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedChat != null) Avatar(selectedChat.name, 36.dp, imageUrl = selectedChat.peer?.avatarUrl ?: selectedChat.avatarUrl)
                else Icon(Icons.Outlined.Forum, null, tint = FChatColors.PurpleBright)
                Spacer(Modifier.width(10.dp))
                Text(selectedChat?.name ?: "Choose a conversation", color = if (selectedChat != null) FChatColors.Text else FChatColors.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.ChevronRight, null, tint = FChatColors.Faint)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip("Voice", callKind == "voice") { callKind = "voice" }
                FilterChip("Video", callKind == "video") { callKind = "video" }
            }
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Start ${callKind} call", vm.isLoading, Modifier.fillMaxWidth()) {
                if (selectedChatId.isBlank()) vm.showNotice("Choose a conversation first.") else vm.startCall(selectedChatId, callKind)
            }
        }
        if (vm.callsActive.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionLabel("Active now")
            Spacer(Modifier.height(7.dp))
            vm.callsActive.forEach { call -> CallRow(call, active = true); Spacer(Modifier.height(6.dp)) }
        }
        if (vm.callsScheduled.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionLabel("Scheduled")
            Spacer(Modifier.height(7.dp))
            vm.callsScheduled.forEach { call -> CallRow(call); Spacer(Modifier.height(6.dp)) }
        }
        Spacer(Modifier.height(16.dp))
        SectionLabel("Recent calls")
        Spacer(Modifier.height(7.dp))
        if (vm.callsHistory.isEmpty() && vm.callsActive.isEmpty() && vm.callsScheduled.isEmpty()) {
            EmptyState(icon = Icons.Outlined.Call, title = "No calls yet", subtitle = "Start a voice or video call from any chat.")
        } else {
            vm.callsHistory.take(30).forEach { call -> CallRow(call); Spacer(Modifier.height(6.dp)) }
        }
        Spacer(Modifier.height(20.dp))
    }
    if (showChatPicker) {
        AlertDialog(
            onDismissRequest = { showChatPicker = false },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Choose a chat", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    if (callableChats.isEmpty()) Text("No chat is available for calls.", color = FChatColors.Muted, fontSize = 12.sp)
                    callableChats.forEach { chat ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { selectedChatId = chat.id; showChatPicker = false }.padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(chat.name, 36.dp, imageUrl = chat.peer?.avatarUrl ?: chat.avatarUrl)
                            Spacer(Modifier.width(10.dp))
                            Text(chat.name, color = FChatColors.Text, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (chat.id == selectedChatId) Icon(Icons.Outlined.CheckCircle, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showChatPicker = false }) { Text("Close", color = FChatColors.PurpleBright) } }
        )
    }
}

@Composable
private fun CallRow(call: CallInfo, active: Boolean = false) {
    val incoming = call.direction == "incoming" || call.direction == "missed"
    val missed = call.direction == "missed"
    GlassCard(Modifier.fillMaxWidth(), radius = 18.dp, innerPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background((if (missed) FChatColors.Danger else FChatColors.Purple).copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(
                    when {
                        call.kind == "video" -> Icons.Outlined.Videocam
                        incoming -> Icons.Outlined.CallReceived
                        else -> Icons.Outlined.CallMade
                    },
                    null, tint = if (missed) FChatColors.Danger else FChatColors.PurpleBright, modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    call.title?.takeIf { it.isNotBlank() }
                        ?: call.participants.firstOrNull { it.displayName != null }?.displayName
                        ?: if (call.kind == "video") "Video call" else "Voice call",
                    color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append(call.kind.replaceFirstChar { it.uppercase() })
                        if (active) append(" · active")
                        else if (missed) append(" · missed")
                        call.durationMs?.takeIf { it > 0 }?.let { append(" · ${it / 1000L}s") }
                        call.endedAt?.let { if (!active) append(" · ${formatChatTime(it)}") }
                        call.startedAt?.let { if (active) append(" · ${formatChatTime(it)}") }
                    },
                    color = if (missed) FChatColors.Danger else FChatColors.Muted, fontSize = 10.sp
                )
            }
            if (active) Box(Modifier.size(8.dp).clip(CircleShape).background(FChatColors.Green))
        }
    }
}

/* --------------------------------------------------------------- People */

@Composable
private fun PeopleScreen(vm: FChatViewModel) {
    var showAddContact by remember { mutableStateOf(false) }
    var contactEmail by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.openTab(FChatViewModel.MainTab.CHATS) }) { Icon(Icons.Outlined.ArrowBack, "Back", tint = FChatColors.Text) }
            Column(Modifier.weight(1f)) {
                Text("People", color = FChatColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Find people and start a conversation.", color = FChatColors.Muted, fontSize = 11.sp)
            }
            IconButton(onClick = { showAddContact = true }) { Icon(Icons.Outlined.PersonAddAlt1, "Add contact", tint = FChatColors.PurpleBright) }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(FChatColors.InputFill).padding(horizontal = 13.dp, vertical = 13.dp),
                singleLine = true, textStyle = MaterialTheme.typography.bodySmall.copy(color = FChatColors.Text, fontSize = 12.sp), cursorBrush = SolidColor(FChatColors.PurpleBright),
                decorationBox = { inner -> Box { if (query.isEmpty()) Text("Search by @username…", color = FChatColors.Faint, fontSize = 12.sp); inner() } }
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { vm.searchPeople(query) }) { Icon(Icons.Outlined.Search, "Search people", tint = FChatColors.PurpleBright) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 10.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (vm.userSearchResults.isNotEmpty()) {
                item { SectionLabel("Search results") }
                items(vm.userSearchResults, key = { "search-${it.id}" }) { result ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(FChatColors.InputFill).border(1.dp, Color.White.copy(alpha = 0.055f), RoundedCornerShape(17.dp)).clickable { vm.startConversation(result) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(result.displayName, 40.dp, imageUrl = result.avatarUrl)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(result.displayName, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(result.username?.let { "@$it" } ?: "FChaT user", color = FChatColors.Muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { vm.startConversation(result) }) { Icon(Icons.Outlined.ChatBubbleOutline, "Start chat", tint = FChatColors.PurpleBright, modifier = Modifier.size(19.dp)) }
                        IconButton(onClick = { vm.blockUser(result.id) }) { Icon(Icons.Outlined.Block, "Block user", tint = FChatColors.Faint, modifier = Modifier.size(18.dp)) }
                    }
                }
                item { Spacer(Modifier.height(6.dp)) }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), radius = 18.dp) {
                    Row(Modifier.clickable { showAddContact = true }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(FChatColors.Purple.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.PersonAddAlt1, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Add a contact", color = FChatColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Use the exact email of an existing FChaT account.", color = FChatColors.Muted, fontSize = 10.sp)
                        }
                        Icon(Icons.Outlined.ChevronRight, null, tint = FChatColors.Faint)
                    }
                }
            }
            item { Spacer(Modifier.height(2.dp)); SectionLabel("Contacts") }
            if (vm.contacts.isEmpty()) {
                item { EmptyState(icon = Icons.Outlined.PeopleAlt, title = "No contacts yet", subtitle = "Add someone by email or search by username.") }
            } else {
                items(vm.contacts, key = { "contact-${it.id}" }) { contact ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(FChatColors.InputFill).border(1.dp, Color.White.copy(alpha = 0.055f), RoundedCornerShape(17.dp)).clickable { vm.startConversation(contact) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(contact.displayName, 42.dp, contact.lastSeenAt?.let { System.currentTimeMillis() - it < 120_000 } == true, imageUrl = contact.avatarUrl)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(contact.displayName, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(contact.username?.let { "@$it" } ?: contact.email, color = FChatColors.Muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { vm.startConversation(contact) }) { Icon(Icons.Outlined.ChatBubbleOutline, "Start chat", tint = FChatColors.PurpleBright, modifier = Modifier.size(19.dp)) }
                        IconButton(onClick = { vm.removeContact(contact) }) { Icon(Icons.Outlined.PersonRemove, "Remove contact", tint = FChatColors.Faint, modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        }
    }
    if (showAddContact) {
        var contactEmailState by remember { mutableStateOf(contactEmail) }
        AlertDialog(
            onDismissRequest = { showAddContact = false; contactEmail = "" },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Add a contact", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Add someone who already has a FChaT account using their exact email address.", color = FChatColors.Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    FChatTextField(contactEmailState, { contactEmailState = it; contactEmail = it }, "Email address", keyboardType = KeyboardType.Email)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.addContactByEmail(contactEmailState); showAddContact = false; contactEmail = ""; contactEmailState = "" }) {
                    Text("Add contact", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { showAddContact = false; contactEmail = "" }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
}

/* --------------------------------------------------------------- Settings */

@Composable
private fun SettingsScreen(vm: FChatViewModel) {
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showLockDialog by remember { mutableStateOf(false) }
    var lockPin by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadAvatar(uri)
    }
    val user = vm.user
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Text("Settings", color = FChatColors.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 14.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 25.dp) {
            Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Avatar(user?.displayName ?: "FChaT", 60.dp, online = !vm.isPreview, imageUrl = user?.avatarUrl)
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(FChatColors.Purple).clickable { avatarPicker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.CameraAlt, "Change photo", tint = Color.White, modifier = Modifier.size(12.dp)) }
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(user?.displayName ?: "Your profile", color = FChatColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (!user?.emojiStatus.isNullOrBlank()) { Spacer(Modifier.width(5.dp)); Text(user?.emojiStatus.orEmpty(), fontSize = 13.sp) }
                    }
                    Text(user?.username?.let { "@$it" } ?: (user?.email ?: "Not signed in"), color = FChatColors.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!user?.bio.isNullOrBlank()) Text(user?.bio.orEmpty(), color = FChatColors.Faint, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { vm.openFeature("Account & Security") }) { Icon(Icons.Outlined.Edit, "Edit profile", tint = FChatColors.PurpleBright, modifier = Modifier.size(18.dp)) }
            }
        }
        if (vm.isPreview) {
            Spacer(Modifier.height(12.dp))
            Text("PREVIEW BUILD", color = FChatColors.PurpleBright, fontSize = 9.sp, letterSpacing = 1.5.sp)
            Text("Add your API key in local.properties to connect your real account.", color = FChatColors.Muted, fontSize = 10.sp)
        }
        if (user?.hasPassword == false && !vm.isPreview) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth(), radius = 18.dp) {
                Row(Modifier.clickable { showPasswordDialog = true }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFFFC36D).copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Lock, null, tint = Color(0xFFFFC36D), modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Unlock all features", color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Create your FChaT password to use chats and more.", color = FChatColors.Muted, fontSize = 10.sp)
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = FChatColors.Faint)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SettingsSection("APPEARANCE") {
            Column(Modifier.padding(horizontal = 11.dp, vertical = 11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Theme", color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    FilterChip("Dark", vm.darkTheme) { vm.setThemeMode(true) }
                    Spacer(Modifier.width(7.dp))
                    FilterChip("Light", !vm.darkTheme) { vm.setThemeMode(false) }
                }
                Spacer(Modifier.height(12.dp))
                Text("Accent color", color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    accentOptions.forEach { option ->
                        val selected = vm.accentKey == option.key
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { vm.setAccent(option.key) }) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(option.primary, option.deep)))
                                    .border(2.dp, if (selected) FChatColors.Text else Color.Transparent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) { if (selected) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(17.dp)) }
                            Spacer(Modifier.height(4.dp))
                            Text(option.label, color = if (selected) FChatColors.Text else FChatColors.Muted, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SettingsSection("ACCOUNT") {
            SettingsRow(Icons.Outlined.PersonOutline, "Account & security", "Profile, username, password, sessions") { vm.openFeature("Account & Security") }
            SettingsRow(Icons.Outlined.Shield, "Privacy & encryption", "Last seen, read receipts, E2EE, private mode") { vm.openFeature("Privacy & Encryption") }
            SettingsRow(Icons.Outlined.Block, "People & safety", "Contacts and blocked users") { vm.openFeature("People & Safety") }
        }
        Spacer(Modifier.height(12.dp))
        SettingsSection("CHATS & DATA") {
            SettingsRow(Icons.Outlined.FolderCopy, "Chat folders", "Organize your chats") { vm.openFeature("Organization") }
            SettingsRow(Icons.Outlined.Storage, "Data and storage", "Media usage and sticker packs") { vm.openFeature("Media & Stickers") }
            SettingsRow(Icons.Outlined.Lock, "App lock", if (vm.lockEnabled) "PIN lock is on" else "Protect the app with a 4-digit PIN") { showLockDialog = true }
            SettingsRow(Icons.Outlined.VisibilityOff, "Hide message preview", if (vm.hidePreview) "Notifications show no text" else "Notifications show message text") { vm.toggleHidePreview(!vm.hidePreview) }
            SettingsRow(Icons.Outlined.NotificationsNone, "Notifications & privacy", "Message and call privacy") { vm.openFeature("Privacy & Encryption") }
        }
        Spacer(Modifier.height(12.dp))
        SettingsSection("MORE") {
            SettingsRow(Icons.Outlined.HelpOutline, "Help and about", "FChaT ${if (vm.isPreview) "preview" else BuildConfig.VERSION_NAME} · Android") { vm.showNotice("FChaT ${BuildConfig.VERSION_NAME} · Native Android · Kotlin + Compose") }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = { vm.logout() },
            modifier = Modifier.fillMaxWidth().height(49.dp),
            shape = RoundedCornerShape(17.dp),
            border = BorderStroke(1.dp, Color(0x66FF8298)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF9BAE))
        ) {
            Icon(Icons.Outlined.Logout, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(8.dp)); Text("Log out", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
        Spacer(Modifier.height(20.dp))
    }
    if (showPasswordDialog) {
        var passwordState by remember { mutableStateOf(password) }
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false; password = "" },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Create password", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Your password unlocks messaging and the rest of FChaT. You need it to get a login code by email.", color = FChatColors.Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(14.dp))
                    FChatTextField(passwordState, { passwordState = it; password = it }, "At least 8 characters", keyboardType = KeyboardType.Password, password = true)
                }
            },
            confirmButton = { TextButton(onClick = { vm.createPassword(passwordState); showPasswordDialog = false; password = ""; passwordState = "" }) { Text("Create", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold) } },
            dismissButton = { TextButton(onClick = { showPasswordDialog = false; password = "" }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
    if (showLockDialog) {
        AlertDialog(
            onDismissRequest = { showLockDialog = false; lockPin = "" },
            containerColor = FChatColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (vm.lockEnabled) "Turn off app lock" else "Set app lock", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        if (vm.lockEnabled) "Enter your current PIN to turn off the lock." else "Choose a 4-digit PIN. The app asks for it when you come back.",
                        color = FChatColors.Muted, fontSize = 12.sp, lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    FChatTextField(lockPin, { lockPin = it.filter(Char::isDigit).take(4) }, "4-digit PIN", keyboardType = KeyboardType.Number, password = true)
                    if (vm.error != null) Text(vm.error.orEmpty(), color = FChatColors.Danger, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (vm.lockEnabled) vm.disableLock(lockPin) else vm.setLockPin(lockPin)
                    if (!vm.lockEnabled) { showLockDialog = false; lockPin = "" }
                }, enabled = lockPin.length == 4) {
                    Text(if (vm.lockEnabled) "Turn off" else "Set PIN", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { showLockDialog = false; lockPin = ""; vm.clearNotice() }) { Text("Cancel", color = FChatColors.Muted) } }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SectionLabel(title, modifier = Modifier.padding(start = 5.dp, bottom = 7.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 20.dp, innerPadding = 3.dp, content = content)
    }
}

@Composable
private fun SettingsRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF8F68F9).copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = FChatColors.Faint, fontSize = 10.sp)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = FChatColors.Faint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun BottomNavigationBar(vm: FChatViewModel) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, top = 5.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(Brush.horizontalGradient(listOf(FChatColors.Surface, FChatColors.BackgroundLift)))
            .border(1.dp, FChatColors.Border, RoundedCornerShape(25.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavItem("Chats", Icons.Outlined.ChatBubbleOutline, vm.tab == FChatViewModel.MainTab.CHATS && vm.screen == FChatViewModel.Screen.MAIN, Modifier.weight(1f)) { vm.openTab(FChatViewModel.MainTab.CHATS) }
        NavItem("Calls", Icons.Outlined.Call, vm.tab == FChatViewModel.MainTab.CALLS && vm.screen == FChatViewModel.Screen.CALLS, Modifier.weight(1f)) { vm.openTab(FChatViewModel.MainTab.CALLS) }
        NavItem("Explore", Icons.Outlined.Explore, (vm.tab == FChatViewModel.MainTab.EXPLORE && vm.screen in setOf(FChatViewModel.Screen.EXPLORE, FChatViewModel.Screen.FEATURE, FChatViewModel.Screen.PEOPLE)), Modifier.weight(1f)) { vm.openTab(FChatViewModel.MainTab.EXPLORE) }
        NavItem("Settings", Icons.Outlined.Settings, vm.tab == FChatViewModel.MainTab.SETTINGS && vm.screen == FChatViewModel.Screen.SETTINGS, Modifier.weight(1f)) { vm.openTab(FChatViewModel.MainTab.SETTINGS) }
    }
}

@Composable
private fun NavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(17.dp)).clickable(onClick = onClick)
            .background(if (selected) FChatColors.Purple.copy(alpha = 0.27f) else Color.Transparent)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (selected) FChatColors.PurpleBright else FChatColors.Faint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = if (selected) FChatColors.Text else FChatColors.Faint, fontSize = 9.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun GlassSearchField(value: String, onValueChange: (String) -> Unit, onSearch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp).clip(RoundedCornerShape(17.dp))
            .background(FChatColors.InputFill).border(1.dp, FChatColors.Border, RoundedCornerShape(17.dp))
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, null, tint = FChatColors.Faint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        BasicTextField(
            value, onValueChange,
            modifier = Modifier.weight(1f), singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(color = FChatColors.Text, fontSize = 13.sp),
            cursorBrush = SolidColor(FChatColors.PurpleBright),
            decorationBox = { inner -> Box { if (value.isEmpty()) Text("Search chats, people and messages…", color = FChatColors.Faint, fontSize = 13.sp); inner() } }
        )
        IconButton(onClick = onSearch, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Outlined.Search, "Search all chats", tint = FChatColors.PurpleBright, modifier = Modifier.size(17.dp))
        }
    }
}
