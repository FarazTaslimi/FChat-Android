package com.fchat.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.BuildConfig
import com.fchat.mobile.R
import com.fchat.mobile.data.AiStatus
import com.fchat.mobile.data.AppUpdateInfo
import com.fchat.mobile.data.AppUpdater
import com.fchat.mobile.data.BotItem
import com.fchat.mobile.data.CallHistoryItem
import com.fchat.mobile.data.CallInfo
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.ContactInfo
import com.fchat.mobile.data.E2eeDeviceKey
import com.fchat.mobile.data.E2eeStatus
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.MarkedMessageItem
import com.fchat.mobile.data.MediaUsage
import com.fchat.mobile.data.PrivacySettings
import com.fchat.mobile.data.QuickReplyItem
import com.fchat.mobile.data.SessionInfo
import com.fchat.mobile.data.StickerPackItem
import com.fchat.mobile.data.addContact
import com.fchat.mobile.data.aiAssistant
import com.fchat.mobile.data.changePassword
import com.fchat.mobile.data.createBot
import com.fchat.mobile.data.createQuickReply
import com.fchat.mobile.data.deleteAccount
import com.fchat.mobile.data.deleteAvatar
import com.fchat.mobile.data.deleteBot
import com.fchat.mobile.data.deleteContact
import com.fchat.mobile.data.deleteE2eeKey
import com.fchat.mobile.data.deleteQuickReply
import com.fchat.mobile.data.exportAccountJson
import com.fchat.mobile.data.fetchAboutInfo
import com.fchat.mobile.data.fetchActiveCalls
import com.fchat.mobile.data.fetchAiStatus
import com.fchat.mobile.data.fetchCallHistory
import com.fchat.mobile.data.fetchContacts
import com.fchat.mobile.data.fetchE2eeKeys
import com.fchat.mobile.data.fetchE2eeStatus
import com.fchat.mobile.data.fetchMarks
import com.fchat.mobile.data.fetchMediaUsage
import com.fchat.mobile.data.fetchMyBots
import com.fchat.mobile.data.fetchPrivacy
import com.fchat.mobile.data.fetchQuickReplies
import com.fchat.mobile.data.fetchSessions
import com.fchat.mobile.data.fetchStickerPacks
import com.fchat.mobile.data.installStickerPack
import com.fchat.mobile.data.joinCallByLink
import com.fchat.mobile.data.logoutAll
import com.fchat.mobile.data.revokeSession
import com.fchat.mobile.data.setAvatar
import com.fchat.mobile.data.setPrivateMode
import com.fchat.mobile.data.setUsername
import com.fchat.mobile.data.startCall
import com.fchat.mobile.data.startDirectChat
import com.fchat.mobile.data.updatePrivacy
import com.fchat.mobile.data.updateProfile
import com.fchat.mobile.data.uploadMedia
import kotlinx.coroutines.launch
import org.json.JSONObject

// ---------------- CONTACTS SCREEN ----------------

@Composable
fun TgContactsScreen(
    token: String,
    onBack: () -> Unit,
    onOpenChat: (ChatItem) -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val scope = rememberCoroutineScope()
    var contacts by remember { mutableStateOf<List<ContactInfo>>(emptyList()) }
    var showAdd by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    suspend fun reload() { runCatching { contacts = FcApi.fetchContacts(token) } }
    LaunchedEffect(Unit) { reload() }

    Column(modifier = Modifier.fillMaxSize().background(tg.bg)) {
        TgTopBar(
            title = "Contacts",
            onNavClick = onBack,
            actions = {
                Text("Add", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { showAdd = true }.padding(horizontal = 14.dp, vertical = 10.dp), fontFamily = font)
            },
        )
        LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding()) {
            if (contacts.isEmpty()) item { Text("No contacts yet. Tap Add to add a friend by email.", color = tg.textSecondary, modifier = Modifier.padding(24.dp), fontFamily = font) }
            items(contacts, key = { it.id }) { c ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        scope.launch {
                            runCatching { FcApi.startDirectChat(token, c.id) }
                                .onSuccess(onOpenChat)
                                .onFailure { onToast(it.message ?: "Failed") }
                        }
                    }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TgAvatar(c.id, c.displayName, null, size = 46.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.displayName, color = tg.text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                        Text(c.username?.let { "@$it" } ?: (c.email ?: ""), color = tg.textSecondary, fontSize = 13.sp, fontFamily = font)
                    }
                    Text("Remove", color = tg.danger, fontSize = 12.5.sp, modifier = Modifier.clickable {
                        scope.launch { runCatching { FcApi.deleteContact(token, c.id) }.onSuccess { reload() } }
                    }.padding(6.dp))
                }
                HorizontalDivider(color = tg.divider, thickness = 0.6.dp, modifier = Modifier.padding(start = 74.dp))
            }
        }
    }

    if (showAdd) {
        var email by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = tg.surface,
            title = { Text("Add Contact", color = tg.text, fontFamily = font) },
            text = { TgOutlinedField(email, { email = it }, "Friend's email", "sara@example.com") },
            confirmButton = {
                TextButton(enabled = email.contains("@"), onClick = {
                    showAdd = false
                    scope.launch {
                        runCatching { FcApi.addContact(token, email.trim()) }
                            .onSuccess { reload(); onToast("Contact added") }
                            .onFailure { onToast(it.message ?: "Not found") }
                    }
                }) { Text("Add", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }
}

// ---------------- CALLS SCREEN ----------------

@Composable
fun TgCallsScreen(
    token: String,
    onBack: () -> Unit,
    onJoinCall: (CallInfo) -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val scope = rememberCoroutineScope()
    var active by remember { mutableStateOf<List<CallInfo>>(emptyList()) }
    var history by remember { mutableStateOf<List<CallHistoryItem>>(emptyList()) }
    var showJoinLink by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        runCatching { active = FcApi.fetchActiveCalls(token) }
        runCatching { history = FcApi.fetchCallHistory(token) }
    }

    Column(modifier = Modifier.fillMaxSize().background(tg.bgGrouped)) {
        TgTopBar(
            title = "Calls",
            onNavClick = onBack,
            actions = {
                Text("Join link", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { showJoinLink = true }.padding(horizontal = 12.dp, vertical = 10.dp), fontFamily = font)
            },
        )
        LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding()) {
            if (active.isNotEmpty()) {
                item { SectionHeader("Active Calls") }
                items(active, key = { it.id }) { c ->
                    Row(modifier = Modifier.fillMaxWidth().background(tg.surface).clickable { onJoinCall(c) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(painter = painterResource(if (c.kind == "video") R.drawable.ic_video else R.drawable.ic_call), contentDescription = null, colorFilter = ColorFilter.tint(tg.success), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(c.title ?: "Active ${c.kind} call", color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), fontFamily = font)
                        Text("JOIN", color = tg.success, fontWeight = FontWeight.Bold, fontFamily = font)
                    }
                }
            }
            item { SectionHeader("Recent Calls") }
            if (history.isEmpty()) item { Text("No recent calls yet.", color = tg.textSecondary, modifier = Modifier.padding(24.dp), fontFamily = font) }
            items(history, key = { it.call.id }) { h ->
                Row(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.size(42.dp).clip(CircleShape).background(tg.accentSoft), contentAlignment = Alignment.Center) {
                        Image(painter = painterResource(if (h.call.kind == "video") R.drawable.ic_video else R.drawable.ic_call), contentDescription = null, colorFilter = ColorFilter.tint(if (h.direction == "missed") tg.danger else tg.accent), modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(h.call.title ?: "${h.call.kind.replaceFirstChar { it.uppercase() }} Call", color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFamily = font)
                        Text("${h.direction.replaceFirstChar { it.uppercase() }} • ${formatTgTime(h.call.startedAt)}", color = if (h.direction == "missed") tg.danger else tg.textSecondary, fontSize = 12.5.sp, fontFamily = font)
                    }
                    if (h.call.chatId != null) {
                        Text("Call again", color = tg.accent, fontSize = 13.sp, modifier = Modifier.clickable {
                            scope.launch {
                                runCatching { FcApi.startCall(token, chatId = h.call.chatId, kind = h.call.kind) }
                                    .onSuccess(onJoinCall)
                                    .onFailure { onToast(it.message ?: "Failed") }
                            }
                        })
                    }
                }
                HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
            }
        }
    }

    if (showJoinLink) {
        var link by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinLink = false },
            containerColor = tg.surface,
            title = { Text("Join Call by Link", color = tg.text, fontFamily = font) },
            text = { TgOutlinedField(link, { link = it }, "Call link token") },
            confirmButton = {
                TextButton(enabled = link.isNotBlank(), onClick = {
                    showJoinLink = false
                    scope.launch {
                        runCatching { FcApi.joinCallByLink(token, link.trim()) }
                            .onSuccess(onJoinCall)
                            .onFailure { onToast(it.message ?: "Invalid link") }
                    }
                }) { Text("Join", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showJoinLink = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }
}

// ---------------- BOTS & STICKER PACKS SCREEN ----------------

@Composable
fun TgBotsStickersScreen(
    token: String,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bots by remember { mutableStateOf<List<BotItem>>(emptyList()) }
    var packs by remember { mutableStateOf<List<StickerPackItem>>(emptyList()) }
    var showNewBot by remember { mutableStateOf(false) }
    var newBotToken by remember { mutableStateOf<String?>(null) }

    BackHandler { onBack() }

    suspend fun reload() {
        runCatching { bots = FcApi.fetchMyBots(token) }
        runCatching { packs = FcApi.fetchStickerPacks(token) }
    }
    LaunchedEffect(Unit) { reload() }

    Column(modifier = Modifier.fillMaxSize().background(tg.bgGrouped)) {
        TgTopBar(
            title = "Bots & Stickers",
            onNavClick = onBack,
            actions = {
                Text("+ Bot", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { showNewBot = true }.padding(horizontal = 12.dp, vertical = 10.dp), fontFamily = font)
            },
        )
        LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding()) {
            item { SectionHeader("My Bots") }
            if (bots.isEmpty()) item { Text("No bots created yet. Tap + Bot to create one.", color = tg.textSecondary, modifier = Modifier.padding(16.dp), fontFamily = font) }
            items(bots, key = { it.id }) { b ->
                Row(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(tg.accentSoft), contentAlignment = Alignment.Center) {
                        Image(painter = painterResource(R.drawable.ic_bot), contentDescription = null, colorFilter = ColorFilter.tint(tg.accent), modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(b.name, color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                        Text("@${b.username}", color = tg.accent, fontSize = 12.5.sp, fontFamily = font)
                    }
                    Text("Delete", color = tg.danger, fontSize = 12.5.sp, modifier = Modifier.clickable {
                        scope.launch { runCatching { FcApi.deleteBot(token, b.id) }.onSuccess { reload() } }
                    })
                }
                HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
            }
            item { SectionHeader("Sticker Packs") }
            if (packs.isEmpty()) item { Text("No sticker packs found yet.", color = tg.textSecondary, modifier = Modifier.padding(16.dp), fontFamily = font) }
            items(packs, key = { it.id }) { p ->
                Row(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.title, color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFamily = font)
                        Text("${p.kind} • ${p.name}", color = tg.textSecondary, fontSize = 12.5.sp, fontFamily = font)
                    }
                    Text(if (p.installed) "Remove" else "Install", color = if (p.installed) tg.danger else tg.accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                        scope.launch { runCatching { FcApi.installStickerPack(token, p.id, !p.installed) }.onSuccess { reload() } }
                    }.padding(8.dp))
                }
                HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
            }
        }
    }

    if (showNewBot) {
        var name by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewBot = false },
            containerColor = tg.surface,
            title = { Text("Create Bot", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TgOutlinedField(name, { name = it }, "Bot name", "Helper Bot")
                    TgOutlinedField(username, { username = it }, "Username", "helper_bot")
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && username.isNotBlank(), onClick = {
                    showNewBot = false
                    scope.launch {
                        runCatching { FcApi.createBot(token, name.trim(), username.trim(), "") }
                            .onSuccess { (_, tok) -> newBotToken = tok; reload() }
                            .onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Create", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showNewBot = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    newBotToken?.let { tok ->
        AlertDialog(
            onDismissRequest = { newBotToken = null },
            containerColor = tg.surface,
            title = { Text("Bot Token (Save Now!)", color = tg.text, fontFamily = font) },
            text = { Text(tok, color = tg.accent, fontSize = 13.sp, fontFamily = font) },
            confirmButton = {
                TextButton(onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("Bot token", tok))
                    onToast("Token copied")
                    newBotToken = null
                }) { Text("Copy & Close", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
        )
    }
}

// ---------------- BOOKMARKS & QUICK REPLIES ----------------

@Composable
fun TgBookmarksScreen(
    token: String,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val scope = rememberCoroutineScope()
    var marks by remember { mutableStateOf<List<MarkedMessageItem>>(emptyList()) }
    var qrs by remember { mutableStateOf<List<QuickReplyItem>>(emptyList()) }
    var showNewQr by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    suspend fun reload() {
        runCatching { marks = FcApi.fetchMarks(token) }
        runCatching { qrs = FcApi.fetchQuickReplies(token) }
    }
    LaunchedEffect(Unit) { reload() }

    Column(modifier = Modifier.fillMaxSize().background(tg.bgGrouped)) {
        TgTopBar(
            title = "Bookmarks & Quick Replies",
            onNavClick = onBack,
            actions = {
                Text("+ Reply", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { showNewQr = true }.padding(horizontal = 12.dp, vertical = 10.dp), fontFamily = font)
            },
        )
        LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding()) {
            item { SectionHeader("Bookmarked Messages") }
            if (marks.isEmpty()) item { Text("Long-tap any message in a chat to bookmark it.", color = tg.textSecondary, modifier = Modifier.padding(16.dp), fontFamily = font) }
            items(marks, key = { it.messageId }) { m ->
                Column(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("${m.chatName} • ${m.senderName}", color = tg.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                    Text(m.body.ifBlank { m.kind }, color = tg.text, fontSize = 14.sp, fontFamily = font)
                }
                HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
            }
            item { SectionHeader("Quick Replies") }
            if (qrs.isEmpty()) item { Text("No quick replies saved.", color = tg.textSecondary, modifier = Modifier.padding(16.dp), fontFamily = font) }
            items(qrs, key = { it.id }) { q ->
                Row(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(q.title, color = tg.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                        Text(q.body, color = tg.textSecondary, fontSize = 13.sp, maxLines = 2, fontFamily = font)
                    }
                    Text("Delete", color = tg.danger, fontSize = 12.5.sp, modifier = Modifier.clickable {
                        scope.launch { runCatching { FcApi.deleteQuickReply(token, q.id) }.onSuccess { reload() } }
                    })
                }
                HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
            }
        }
    }

    if (showNewQr) {
        var t by remember { mutableStateOf("") }
        var b by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewQr = false },
            containerColor = tg.surface,
            title = { Text("New Quick Reply", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TgOutlinedField(t, { t = it }, "Title", "Address")
                    TgOutlinedField(b, { b = it }, "Message", "Our office is at...")
                }
            },
            confirmButton = {
                TextButton(enabled = t.isNotBlank() && b.isNotBlank(), onClick = {
                    showNewQr = false
                    scope.launch {
                        runCatching { FcApi.createQuickReply(token, t.trim(), b.trim()) }
                            .onSuccess { reload(); onToast("Saved") }
                    }
                }) { Text("Save", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showNewQr = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }
}

// ---------------- FULL TELEGRAM SETTINGS SCREEN ----------------

@Composable
fun TgSettingsScreen(
    token: String,
    user: FcUser?,
    dark: Boolean,
    lang: String,
    onToggleDark: () -> Unit,
    onToggleLang: () -> Unit,
    onUserUpdated: (FcUser) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    onUpdateFound: (AppUpdateInfo) -> Unit = {},
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var privacy by remember { mutableStateOf<PrivacySettings?>(null) }
    var sessions by remember { mutableStateOf<List<SessionInfo>>(emptyList()) }
    var usage by remember { mutableStateOf<MediaUsage?>(null) }
    var e2ee by remember { mutableStateOf<E2eeStatus?>(null) }
    var keys by remember { mutableStateOf<List<E2eeDeviceKey>>(emptyList()) }
    var aiStatus by remember { mutableStateOf<AiStatus?>(null) }
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showProfileEdit by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showSessionsDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var showDeleteAccount by remember { mutableStateOf(false) }
    var checkingUpdates by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val mid = FcApi.uploadMedia(token, "avatar", bytes, mime, "avatar.jpg")
                    val u = FcApi.setAvatar(token, mid)
                    onUserUpdated(u)
                    onToast("Avatar updated")
                }.onFailure { onToast(it.message ?: "Avatar upload failed") }
            }
        }
    }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        if (user?.hasPassword == true) {
            runCatching { privacy = FcApi.fetchPrivacy(token) }
            runCatching { usage = FcApi.fetchMediaUsage(token) }
            runCatching { e2ee = FcApi.fetchE2eeStatus(token) }
            runCatching { keys = FcApi.fetchE2eeKeys(token) }
        }
        runCatching { sessions = FcApi.fetchSessions(token) }
        runCatching { aiStatus = FcApi.fetchAiStatus(token) }
    }

    Column(modifier = Modifier.fillMaxSize().background(tg.bgGrouped)) {
        TgTopBar(
            title = "Settings",
            onNavClick = onBack,
            actions = {
                Text("Edit", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { showProfileEdit = true }.padding(horizontal = 14.dp, vertical = 10.dp), fontFamily = font)
            },
        )
        LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding()) {
            // Profile Hero
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().background(tg.surface).padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(modifier = Modifier.clickable { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        TgAvatar(user?.id ?: "me", user?.displayName ?: "FChat", user?.avatarUrl, size = 68.dp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(listOfNotNull(user?.displayName ?: "User", user?.emojiStatus).joinToString(" "), color = tg.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = font)
                        Text(user?.username?.let { "@$it" } ?: "Tap Edit to set @username", color = tg.accent, fontSize = 13.5.sp, fontFamily = font)
                        Text(user?.email.orEmpty(), color = tg.textSecondary, fontSize = 13.sp, fontFamily = font)
                        if (!user?.bio.isNullOrBlank()) Text(user?.bio.orEmpty(), color = tg.text, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp), fontFamily = font)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Account & Appearance
            item { SectionHeader("Appearance & Language") }
            item {
                Column(modifier = Modifier.fillMaxWidth().background(tg.surface)) {
                    TgRowItem(if (dark) R.drawable.ic_moon else R.drawable.ic_sun, "Dark Mode", if (dark) "Telegram Night" else "Telegram Day", trailing = {
                        Switch(checked = dark, onCheckedChange = { onToggleDark() })
                    }) { onToggleDark() }
                    HorizontalDivider(color = tg.divider, thickness = 0.6.dp, modifier = Modifier.padding(start = 60.dp))
                    TgRowItem(R.drawable.ic_compass, "Language", if (lang == "fa") "فارسی (RTL)" else "English (LTR)") { onToggleLang() }
                    HorizontalDivider(color = tg.divider, thickness = 0.6.dp, modifier = Modifier.padding(start = 60.dp))
                    TgRowItem(R.drawable.ic_camera, "Change Profile Photo") {
                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    if (!user?.avatarUrl.isNullOrBlank()) {
                        TgRowItem(R.drawable.ic_trash, "Remove Profile Photo", iconTint = tg.danger) {
                            scope.launch { runCatching { onUserUpdated(FcApi.deleteAvatar(token)) } }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Privacy & Security
            item { SectionHeader("Privacy & Security") }
            item {
                Column(modifier = Modifier.fillMaxWidth().background(tg.surface)) {
                    privacy?.let { p ->
                        TgRowItem(R.drawable.ic_shield, "Discoverable in Search", if (p.discoverable) "Everyone" else "Hidden", trailing = {
                            Switch(checked = p.discoverable, onCheckedChange = { v ->
                                scope.launch { runCatching { privacy = FcApi.updatePrivacy(token, JSONObject().put("discoverable", v)) } }
                            })
                        }) {}
                        TgRowItem(R.drawable.ic_check_double, "Read Receipts", if (p.readReceipts) "On" else "Off", trailing = {
                            Switch(checked = p.readReceipts, onCheckedChange = { v ->
                                scope.launch { runCatching { privacy = FcApi.updatePrivacy(token, JSONObject().put("readReceipts", v)) } }
                            })
                        }) {}
                        TgRowItem(R.drawable.ic_lock, "Enable Strict Private Mode", "Contacts only + E2EE default") {
                            scope.launch {
                                runCatching { privacy = FcApi.setPrivateMode(token, true) }
                                    .onSuccess { onToast("Private mode enabled") }
                            }
                        }
                    }
                    TgRowItem(R.drawable.ic_lock, if (user?.hasPassword == true) "Change Password" else "Create Password") { showPasswordDialog = true }
                    TgRowItem(R.drawable.ic_settings, "Active Devices & Sessions", "${sessions.size} active") { showSessionsDialog = true }
                    e2ee?.let { e ->
                        TgRowItem(R.drawable.ic_shield, "End-to-End Encryption", "${e.devices} devices • Backup: ${if (e.backup) "Yes" else "No"}") {
                            infoDialog = "E2EE Devices" to (keys.joinToString("\n") { "${it.label ?: it.deviceId}" }.ifBlank { "No device keys registered yet." })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Data, Storage & AI
            item { SectionHeader("Data, Storage & AI") }
            item {
                Column(modifier = Modifier.fillMaxWidth().background(tg.surface)) {
                    usage?.let { u ->
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                            Text("Cloud Media Storage", color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFamily = font)
                            Text("${formatTgBytes(u.usedBytes)} / ${formatTgBytes(u.quotaBytes)} (TTL ${u.mediaTtlDays} days)", color = tg.textSecondary, fontSize = 12.5.sp, fontFamily = font)
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (u.usedBytes.toFloat() / u.quotaBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f) },
                                color = tg.accent,
                                trackColor = tg.chipBg,
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                            )
                        }
                    }
                    TgRowItem(R.drawable.ic_sparkles, "AI Assistant", if (aiStatus?.available == true) "Available (${aiStatus?.model ?: "enabled"})" else "Not configured on server") {
                        if (aiStatus?.available == true) showAiDialog = true else onToast("AI is not enabled on the server")
                    }
                    TgRowItem(R.drawable.ic_download, "Export Account Data (JSON)") {
                        scope.launch {
                            runCatching { FcApi.exportAccountJson(token) }
                                .onSuccess { infoDialog = "Account Export" to it.take(1600) }
                                .onFailure { onToast(it.message ?: "Export failed") }
                        }
                    }
                    TgRowItem(
                        icon = R.drawable.ic_refresh,
                        title = "Check for Updates",
                        subtitle = if (checkingUpdates) "Checking GitHub Releases..." else "Installed: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    ) {
                        if (checkingUpdates) return@TgRowItem
                        checkingUpdates = true
                        scope.launch {
                            runCatching { AppUpdater.checkForUpdate() }
                                .onSuccess { info ->
                                    if (info != null) onUpdateFound(info)
                                    else onToast("You're on the latest version")
                                }
                                .onFailure { onToast("Could not check for updates") }
                            checkingUpdates = false
                        }
                    }
                    TgRowItem(R.drawable.ic_note, "About FChat Backend") {
                        scope.launch { runCatching { FcApi.fetchAboutInfo() }.onSuccess { infoDialog = "About FChat" to it } }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Danger zone
            item {
                Column(modifier = Modifier.fillMaxWidth().background(tg.surface)) {
                    TgRowItem(R.drawable.ic_logout, "Log Out", iconTint = tg.danger, onClick = onLogout)
                    TgRowItem(R.drawable.ic_trash, "Delete Account", iconTint = tg.danger) { showDeleteAccount = true }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (showProfileEdit) {
        var username by remember { mutableStateOf(user?.username.orEmpty()) }
        var bio by remember { mutableStateOf(user?.bio.orEmpty()) }
        var emojiStatus by remember { mutableStateOf(user?.emojiStatus.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showProfileEdit = false },
            containerColor = tg.surface,
            title = { Text("Edit Profile", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TgOutlinedField(username, { username = it }, "Username (@)", "ali_reza")
                    TgOutlinedField(bio, { bio = it }, "Bio", "About you")
                    TgOutlinedField(emojiStatus, { emojiStatus = it }, "Emoji status", "🚀")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showProfileEdit = false
                    scope.launch {
                        runCatching {
                            var updated = user
                            if (username.isNotBlank() && username.trim().removePrefix("@") != user?.username) {
                                updated = FcApi.setUsername(token, username.trim())
                            }
                            updated = FcApi.updateProfile(token, bio, emojiStatus)
                            onUserUpdated(updated)
                            onToast("Profile saved")
                        }.onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Save", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showProfileEdit = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    if (showPasswordDialog) {
        var cur by remember { mutableStateOf("") }
        var next by remember { mutableStateOf("") }
        val hasPw = user?.hasPassword == true
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            containerColor = tg.surface,
            title = { Text(if (hasPw) "Change Password" else "Create Password", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasPw) TgOutlinedField(cur, { cur = it }, "Current password", isPassword = true)
                    TgOutlinedField(next, { next = it }, "New password (8+ chars)", isPassword = true)
                }
            },
            confirmButton = {
                TextButton(enabled = next.length >= 8, onClick = {
                    showPasswordDialog = false
                    scope.launch {
                        runCatching {
                            val u = if (hasPw) FcApi.changePassword(token, cur, next) else FcApi.setPassword(token, next)
                            onUserUpdated(u)
                            onToast("Password updated")
                        }.onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Save", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    if (showSessionsDialog) {
        AlertDialog(
            onDismissRequest = { showSessionsDialog = false },
            containerColor = tg.surface,
            title = { Text("Active Sessions", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sessions.forEach { s ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text((s.userAgent ?: "FChat Client") + if (s.current) " (this device)" else "", color = tg.text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, fontFamily = font)
                                Text(formatTgTime(s.createdAt), color = tg.textSecondary, fontSize = 12.sp, fontFamily = font)
                            }
                            if (!s.current) {
                                Text("Revoke", color = tg.danger, fontSize = 12.5.sp, modifier = Modifier.clickable {
                                    scope.launch {
                                        runCatching { FcApi.revokeSession(token, s.id) }
                                            .onSuccess { sessions = sessions.filterNot { it.id == s.id } }
                                    }
                                })
                            }
                        }
                    }
                    TextButton(onClick = {
                        showSessionsDialog = false
                        scope.launch { runCatching { FcApi.logoutAll(token) }; onLogout() }
                    }) { Text("Terminate all sessions", color = tg.danger, fontFamily = font) }
                }
            },
            confirmButton = { TextButton(onClick = { showSessionsDialog = false }) { Text("Close", color = tg.accent, fontFamily = font) } },
        )
    }

    if (showAiDialog) {
        var prompt by remember { mutableStateOf("") }
        var answer by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            containerColor = tg.surface,
            title = { Text("AI Assistant", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TgOutlinedField(prompt, { prompt = it }, "Ask anything", "Summarize my unread chats...")
                    if (answer.isNotBlank()) Text(answer, color = tg.text, fontSize = 13.5.sp, fontFamily = font, modifier = Modifier.heightIn(max = 220.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = prompt.isNotBlank(), onClick = {
                    scope.launch {
                        runCatching { FcApi.aiAssistant(token, prompt.trim()) }
                            .onSuccess { answer = it }
                            .onFailure { onToast(it.message ?: "AI failed") }
                    }
                }) { Text("Ask", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showAiDialog = false }) { Text("Close", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    if (showDeleteAccount) {
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDeleteAccount = false },
            containerColor = tg.surface,
            title = { Text("Delete Account?", color = tg.danger, fontFamily = font, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This permanently deletes all your chats, messages, and media.", color = tg.textSecondary, fontSize = 13.5.sp, fontFamily = font)
                    if (user?.hasPassword == true) TgOutlinedField(pw, { pw = it }, "Confirm password", isPassword = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteAccount = false
                    scope.launch {
                        runCatching { FcApi.deleteAccount(token, pw.takeIf { it.isNotBlank() }) }
                            .onSuccess { onLogout() }
                            .onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Delete Forever", color = tg.danger, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showDeleteAccount = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    infoDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { infoDialog = null },
            containerColor = tg.surface,
            title = { Text(title, color = tg.text, fontFamily = font) },
            text = { Text(body, color = tg.text, fontSize = 13.sp, fontFamily = font, modifier = Modifier.heightIn(max = 320.dp)) },
            confirmButton = { TextButton(onClick = { infoDialog = null }) { Text("OK", color = tg.accent, fontFamily = font) } },
        )
    }
}
