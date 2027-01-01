package com.fchat.mobile.ui

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.fchat.mobile.data.AppUpdateInfo
import com.fchat.mobile.data.AppUpdater
import com.fchat.mobile.data.CallInfo
import com.fchat.mobile.data.ChatFolder
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.Prefs
import com.fchat.mobile.data.RealtimeClient
import com.fchat.mobile.data.Story
import com.fchat.mobile.data.fetchChats
import com.fchat.mobile.data.fetchFolders
import com.fchat.mobile.data.fetchStories
import com.fchat.mobile.data.parseCallInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun FChatApp() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()

    var lang by remember { mutableStateOf(prefs.lang) }
    var dark by remember { mutableStateOf(prefs.dark) }
    var token by remember { mutableStateOf(prefs.token) }
    var user by remember { mutableStateOf<FcUser?>(null) }
    var accounts by remember { mutableStateOf(prefs.accounts()) }
    var booting by remember { mutableStateOf(!prefs.token.isNullOrBlank()) }
    var addingAccount by remember { mutableStateOf(false) }

    var route by remember { mutableStateOf(AppRoute.Chats) }
    var openChat by remember { mutableStateOf<ChatItem?>(null) }
    var infoChat by remember { mutableStateOf<ChatItem?>(null) }
    var openStory by remember { mutableStateOf<Story?>(null) }
    var showStoryComposer by remember { mutableStateOf(false) }
    var showSetPasswordDialog by remember { mutableStateOf(false) }
    var activeCall by remember { mutableStateOf<CallInfo?>(null) }
    var incomingCall by remember { mutableStateOf<CallInfo?>(null) }

    var chats by remember { mutableStateOf<List<ChatItem>>(emptyList()) }
    var stories by remember { mutableStateOf<List<Story>>(emptyList()) }
    var folders by remember { mutableStateOf<List<ChatFolder>>(emptyList()) }
    var onlineUsers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var typingLabels by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var connected by remember { mutableStateOf(false) }
    var realtimeRef by remember { mutableStateOf<RealtimeClient?>(null) }
    var messageSignal by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var signalCounter by remember { mutableLongStateOf(0L) }
    var toast by remember { mutableStateOf<String?>(null) }
    var pendingUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

    val tg = if (dark) TelegramNight else TelegramDay
    val font = appFont(lang)
    val layoutDir = if (lang == "fa") LayoutDirection.Rtl else LayoutDirection.Ltr
    val view = LocalView.current

    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = !dark
        }
    }

    fun showToast(msg: String) {
        toast = msg
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2600)
            toast = null
        }
    }

    fun logoutCurrent() {
        val tok = token
        if (!tok.isNullOrBlank()) scope.launch { FcApi.logout(tok) }
        realtimeRef?.close()
        realtimeRef = null
        prefs.clearSession()
        token = null
        user = null
        chats = emptyList()
        stories = emptyList()
        folders = emptyList()
        openChat = null
        infoChat = null
        route = AppRoute.Chats
    }

    suspend fun refreshAll(tok: String) {
        runCatching { chats = FcApi.fetchChats(tok) }
        if (user?.hasPassword == true) {
            runCatching { stories = FcApi.fetchStories(tok) }
            runCatching { folders = FcApi.fetchFolders(tok) }
        }
    }

    // Silent startup check for newer GitHub Releases
    LaunchedEffect(Unit) {
        runCatching { AppUpdater.checkForUpdate() }
            .onSuccess { if (it != null) pendingUpdate = it }
    }

    // Boot session verification
    LaunchedEffect(token) {
        val tok = token
        if (tok.isNullOrBlank()) {
            booting = false
            return@LaunchedEffect
        }
        try {
            val me = FcApi.me(tok)
            user = me
            prefs.displayName = me.displayName
            refreshAll(tok)
        } catch (e: FcException) {
            if (e.status == 401 && e.code != "api_key_required") {
                logoutCurrent()
            } else {
                showToast(e.serverMessage.ifBlank { "Connection issue" })
            }
        } finally {
            booting = false
        }
    }

    // App-scoped WebSocket lifecycle
    DisposableEffect(token, user?.displayName) {
        val tok = token
        if (tok.isNullOrBlank() || user?.displayName.isNullOrBlank()) {
            onDispose {}
        } else {
            val client = RealtimeClient(
                token = tok,
                onConnectionChanged = { isUp ->
                    connected = isUp
                    if (isUp) scope.launch { refreshAll(tok) }
                },
                onEvent = { raw ->
                    if (raw.isEmpty()) {
                        logoutCurrent()
                        return@RealtimeClient
                    }
                    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return@RealtimeClient
                    when (obj.optString("type")) {
                        "message.new", "message.updated", "message.deleted", "poll.updated", "topic.updated", "chat.read" -> {
                            val cid = obj.optString("chatId", "")
                            signalCounter += 1L
                            messageSignal = signalCounter to cid
                            scope.launch { refreshAll(tok) }
                        }
                        "chat.refresh" -> {
                            val cid = obj.optString("chatId", "")
                            signalCounter += 1L
                            messageSignal = signalCounter to cid
                            scope.launch { refreshAll(tok) }
                        }
                        "presence" -> {
                            val uid = obj.optString("userId", "")
                            val isOn = obj.optBoolean("online", false)
                            if (uid.isNotBlank()) {
                                onlineUsers = if (isOn) onlineUsers + uid else onlineUsers - uid
                            }
                        }
                        "typing" -> {
                            val cid = obj.optString("chatId", "")
                            val who = obj.optString("displayName", "Someone")
                            if (cid.isNotBlank()) {
                                typingLabels = typingLabels + (cid to "$who is typing...")
                                scope.launch {
                                    delay(5000)
                                    typingLabels = typingLabels - cid
                                }
                            }
                        }
                        "call.incoming" -> {
                            obj.optJSONObject("call")?.let { c ->
                                val parsed = parseCallInfo(c)
                                if (activeCall == null) incomingCall = parsed
                            }
                        }
                        "call.ended", "call.cancelled" -> {
                            val cid = obj.optString("callId", "")
                            if (incomingCall?.id == cid) incomingCall = null
                            if (activeCall?.id == cid) activeCall = null
                        }
                    }
                },
            )
            realtimeRef = client
            client.connect()
            onDispose {
                client.close()
                if (realtimeRef === client) realtimeRef = null
            }
        }
    }

    CompositionLocalProvider(
        LocalTg provides tg,
        LocalTgFont provides font,
        LocalLayoutDirection provides layoutDir,
    ) {
        Box(modifier = Modifier.fillMaxSize().background(tg.bg)) {
            when {
                booting -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = tg.accent)
                    }
                }
                token.isNullOrBlank() || addingAccount -> {
                    TgAuthFlow(
                        initialEmail = if (addingAccount) "" else (prefs.email ?: ""),
                        lang = lang,
                        dark = dark,
                        onToggleLang = { lang = if (lang == "fa") "en" else "fa"; prefs.lang = lang },
                        onToggleDark = { dark = !dark; prefs.dark = dark },
                        onCancelAddAccount = if (addingAccount) ({ addingAccount = false }) else null,
                        onAuthenticated = { newToken, newEmail, newUser ->
                            prefs.addAccount(newToken, newEmail, newUser.displayName)
                            token = newToken
                            user = newUser
                            accounts = prefs.accounts()
                            addingAccount = false
                            route = AppRoute.Chats
                            openChat = null
                            infoChat = null
                            scope.launch { refreshAll(newToken) }
                        },
                    )
                }
                infoChat != null -> {
                    TgChatInfoScreen(
                        token = token!!,
                        initialChat = infoChat!!,
                        onBack = { infoChat = null },
                        onChatDeletedOrLeft = {
                            infoChat = null
                            openChat = null
                            scope.launch { refreshAll(token!!) }
                        },
                        onToast = ::showToast,
                    )
                }
                openChat != null -> {
                    val current = openChat!!
                    TgConversationScreen(
                        token = token!!,
                        initialChat = current,
                        me = user,
                        allChats = chats,
                        onlineUsers = onlineUsers,
                        typingLabel = typingLabels[current.id],
                        activeCall = activeCall,
                        realtime = realtimeRef,
                        messageEventSignal = messageSignal,
                        onBack = {
                            openChat = null
                            scope.launch { refreshAll(token!!) }
                        },
                        onOpenInfo = { infoChat = it },
                        onStartCall = { activeCall = it },
                        onChatsChanged = { scope.launch { refreshAll(token!!) } },
                        onToast = ::showToast,
                    )
                }
                route == AppRoute.Contacts -> TgContactsScreen(
                    token = token!!,
                    onBack = { route = AppRoute.Chats },
                    onOpenChat = { c -> route = AppRoute.Chats; openChat = c },
                    onToast = ::showToast,
                )
                route == AppRoute.Calls -> TgCallsScreen(
                    token = token!!,
                    onBack = { route = AppRoute.Chats },
                    onJoinCall = { activeCall = it },
                    onToast = ::showToast,
                )
                route == AppRoute.Feed -> TgSocialScreen(
                    token = token!!,
                    me = user,
                    onBack = { route = AppRoute.Chats },
                    onToast = ::showToast,
                )
                route == AppRoute.Productivity -> TgProductivityScreen(
                    token = token!!,
                    onBack = { route = AppRoute.Chats },
                    onToast = ::showToast,
                )
                route == AppRoute.BotsStickers -> TgBotsStickersScreen(
                    token = token!!,
                    onBack = { route = AppRoute.Chats },
                    onToast = ::showToast,
                )
                route == AppRoute.Bookmarks -> TgBookmarksScreen(
                    token = token!!,
                    onBack = { route = AppRoute.Chats },
                    onToast = ::showToast,
                )
                route == AppRoute.Settings -> TgSettingsScreen(
                    token = token!!,
                    user = user,
                    dark = dark,
                    lang = lang,
                    onToggleDark = { dark = !dark; prefs.dark = dark },
                    onToggleLang = { lang = if (lang == "fa") "en" else "fa"; prefs.lang = lang },
                    onUserUpdated = { u -> user = u; prefs.displayName = u.displayName; scope.launch { refreshAll(token!!) } },
                    onLogout = ::logoutCurrent,
                    onBack = { route = AppRoute.Chats },
                    onUpdateFound = { pendingUpdate = it },
                    onToast = ::showToast,
                )
                else -> TgMainScreen(
                    token = token!!,
                    user = user,
                    dark = dark,
                    connected = connected,
                    chats = chats,
                    stories = stories,
                    folders = folders,
                    onlineUsers = onlineUsers,
                    typingLabels = typingLabels,
                    accounts = accounts,
                    onToggleDark = { dark = !dark; prefs.dark = dark },
                    onRefresh = { scope.launch { refreshAll(token!!) } },
                    onOpenChat = { c ->
                        if (user?.hasPassword == false && c.kind != "fchat") showSetPasswordDialog = true
                        else openChat = c
                    },
                    onOpenStory = { openStory = it },
                    onOpenStoryComposer = {
                        if (user?.hasPassword == false) showSetPasswordDialog = true else showStoryComposer = true
                    },
                    onOpenRoute = { target ->
                        if (user?.hasPassword == false && target != AppRoute.Settings) showSetPasswordDialog = true
                        else route = target
                    },
                    onAddAccount = { addingAccount = true },
                    onSwitchAccount = { acc ->
                        if (prefs.switchAccount(acc)) {
                            realtimeRef?.close()
                            token = acc.token
                            openChat = null
                            infoChat = null
                            route = AppRoute.Chats
                        }
                    },
                    onShowSetPassword = { showSetPasswordDialog = true },
                    onToast = ::showToast,
                )
            }

            // Story Viewer Overlay
            openStory?.let { story ->
                TgStoryViewerDialog(
                    token = token!!,
                    initialStory = story,
                    allStories = stories,
                    onDismiss = { openStory = null },
                    onStoriesChanged = { scope.launch { refreshAll(token!!) } },
                    onToast = ::showToast,
                )
            }

            // Story Composer Dialog
            if (showStoryComposer && token != null) {
                TgStoryComposerDialog(
                    token = token!!,
                    onDismiss = { showStoryComposer = false },
                    onCreated = {
                        showStoryComposer = false
                        scope.launch { refreshAll(token!!) }
                    },
                    onToast = ::showToast,
                )
            }

            // Active Call Overlay
            activeCall?.let { call ->
                if (token != null) {
                    TgCallOverlay(
                        token = token!!,
                        initialCall = call,
                        onDismiss = { activeCall = null },
                        onToast = ::showToast,
                    )
                }
            }

            // Incoming Call Banner
            incomingCall?.let { call ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1E2D3B))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Incoming ${call.kind} call", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, fontFamily = font)
                        Text(call.title ?: "Tap to join", color = Color(0xFFB3D0EA), fontSize = 12.5.sp, fontFamily = font)
                    }
                    Text("Decline", color = tg.danger, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { incomingCall = null }.padding(6.dp), fontFamily = font)
                    Text("Accept", color = tg.success, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { activeCall = call; incomingCall = null }.padding(6.dp), fontFamily = font)
                }
            }

            // Set First Password Dialog
            if (showSetPasswordDialog && token != null) {
                var pw by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showSetPasswordDialog = false },
                    containerColor = tg.surface,
                    title = { Text("Create Account Password", color = tg.text, fontFamily = font, fontWeight = FontWeight.SemiBold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Set a password (8+ characters) to unlock all chats, groups, stories, calls, and settings.", color = tg.textSecondary, fontSize = 13.5.sp, fontFamily = font)
                            TgOutlinedField(pw, { pw = it }, "Password", "••••••••", isPassword = true)
                        }
                    },
                    confirmButton = {
                        TextButton(enabled = pw.trim().length >= 8, onClick = {
                            showSetPasswordDialog = false
                            scope.launch {
                                runCatching {
                                    val updated = FcApi.setPassword(token!!, pw)
                                    user = updated
                                    refreshAll(token!!)
                                    showToast("All features unlocked!")
                                }.onFailure { showToast(it.message ?: "Failed") }
                            }
                        }) { Text("Unlock", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
                    },
                    dismissButton = { TextButton(onClick = { showSetPasswordDialog = false }) { Text("Later", color = tg.textSecondary, fontFamily = font) } },
                )
            }

            // In-App APK Update Dialog
            pendingUpdate?.let { info ->
                TgUpdateDialog(
                    info = info,
                    onDismiss = { pendingUpdate = null },
                    onToast = ::showToast,
                )
            }

            // Sleek Telegram-style Toast Pill
            AnimatedVisibility(
                visible = toast != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 78.dp, start = 24.dp, end = 24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xE6222E3A))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(toast.orEmpty(), color = Color.White, fontSize = 13.5.sp, fontFamily = font)
                }
            }
        }
    }
}
