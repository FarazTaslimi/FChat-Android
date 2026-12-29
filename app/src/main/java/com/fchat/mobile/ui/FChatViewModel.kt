package com.fchat.mobile.ui

import android.app.Application
import android.content.ContentValues
import android.media.MediaMetadataRetriever
import android.os.Environment
import android.provider.MediaStore
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fchat.mobile.BuildConfig
import com.fchat.mobile.FChatService
import com.fchat.mobile.data.*
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Response
import okhttp3.WebSocket
import org.webrtc.SurfaceViewRenderer
import okhttp3.WebSocketListener
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.min

class FChatViewModel(application: Application) : AndroidViewModel(application) {
    enum class Screen { EMAIL, CODE, DISPLAY_NAME, MAIN, CHAT, CALLS, PEOPLE, SETTINGS, EXPLORE, FEATURE }
    enum class MainTab { CHATS, CALLS, EXPLORE, SETTINGS }

    private val tokenStore = SessionTokenStore(application)
    private val cache = AppCache(application)
    private val network = FChatNetwork(application, tokenStore)
    private val api = network.api
    private val gson = Gson()
    private var socket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var reconnectDelayMs = 1_000L
    private var typingClearJob: Job? = null
    private var lastTypingSentAt = 0L
    private var emailCodePassword: String? = null
    private var pendingSends: List<PendingSend> = emptyList()

    var screen by mutableStateOf(Screen.EMAIL)
        private set
    var tab by mutableStateOf(MainTab.CHATS)
        private set
    var user by mutableStateOf<User?>(null)
        private set
    var chats by mutableStateOf<List<Chat>>(emptyList())
        private set
    var messages by mutableStateOf<List<Message>>(emptyList())
        private set
    var pinnedMessages by mutableStateOf<List<Message>>(emptyList())
        private set
    var hasMoreMessages by mutableStateOf(false)
        private set
    var isLoadingOlderMessages by mutableStateOf(false)
        private set
    var typingLabel by mutableStateOf<String?>(null)
        private set
    var isPeerOnline by mutableStateOf(false)
        private set
    var contacts by mutableStateOf<List<Contact>>(emptyList())
        private set
    var stories by mutableStateOf<List<Story>>(emptyList())
        private set
    var activeStory by mutableStateOf<Story?>(null)
        private set
    var socialPosts by mutableStateOf<List<SocialPost>>(emptyList())
        private set
    var userSearchResults by mutableStateOf<List<UserSearchItem>>(emptyList())
        private set
    var globalSearchChats by mutableStateOf<List<Chat>>(emptyList())
        private set
    var globalSearchMessages by mutableStateOf<List<SearchMessage>>(emptyList())
        private set
    var discoverItems by mutableStateOf<List<DiscoverItem>>(emptyList())
        private set
    var selectedChat by mutableStateOf<Chat?>(null)
        private set
    var replyingTo by mutableStateOf<Message?>(null)
        private set
    var email by mutableStateOf("")
        private set
    var code by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isConnected by mutableStateOf(false)
        private set
    var isOffline by mutableStateOf(false)
        private set
    var hasCachedSession by mutableStateOf(false)
        private set
    var darkTheme by mutableStateOf(true)
        private set
    var accentKey by mutableStateOf("purple")
        private set
    var isPreview by mutableStateOf(BuildConfig.FCHAT_API_KEY.isBlank())
        private set
    var onboardingNameRequired by mutableStateOf(false)
        private set

    /* Auth recovery */
    var loginPasswordPrompt by mutableStateOf(false)
        private set
    var emailCodeRequested by mutableStateOf(false)
        private set
    var resetDialogOpen by mutableStateOf(false)
        private set
    var passwordResetStep by mutableStateOf(1)
        private set
    var resetEmail by mutableStateOf("")
        private set

    /* Voice / playback */
    var isRecordingVoice by mutableStateOf(false)
        private set
    private var voiceRecorder: MediaRecorder? = null
    private var voiceFile: File? = null
    private var voiceStartedAt: Long = 0L
    private var voiceLimitJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    var playingMediaMessageId by mutableStateOf<String?>(null)
        private set

    /* Feature screens */
    var selectedFeature by mutableStateOf<String?>(null)
        private set
    var featureLoading by mutableStateOf(false)
        private set
    var sessions by mutableStateOf<List<AuthSessionInfo>>(emptyList())
        private set
    var securityEvents by mutableStateOf<List<SecurityEvent>>(emptyList())
        private set
    var privacy by mutableStateOf<Privacy?>(null)
        private set
    var e2eeStatus by mutableStateOf<E2eeStatus?>(null)
        private set
    var notes by mutableStateOf<List<Note>>(emptyList())
        private set
    var taskLists by mutableStateOf<List<TaskList>>(emptyList())
        private set
    var events by mutableStateOf<List<EventInfo>>(emptyList())
        private set
    var bots by mutableStateOf<List<BotInfo>>(emptyList())
        private set
    var folders by mutableStateOf<List<FolderInfo>>(emptyList())
        private set
    var blocks by mutableStateOf<List<BlockItem>>(emptyList())
        private set
    var mediaUsage by mutableStateOf<MediaUsage?>(null)
        private set
    var stickerPacks by mutableStateOf<List<StickerPackInfo>>(emptyList())
        private set
    var callsActive by mutableStateOf<List<CallInfo>>(emptyList())
        private set
    var callsScheduled by mutableStateOf<List<CallInfo>>(emptyList())
        private set
    var callsHistory by mutableStateOf<List<CallInfo>>(emptyList())
        private set
    var autoReplies by mutableStateOf<List<AutoReplyInfo>>(emptyList())
        private set
    var businessLabels by mutableStateOf<List<BusinessLabel>>(emptyList())
        private set
    var highlights by mutableStateOf<List<HighlightInfo>>(emptyList())
        private set
    var aiStatus by mutableStateOf<AiStatus?>(null)
        private set
    var aiTurns by mutableStateOf<List<AiTurn>>(emptyList())
        private set
    var aiBusy by mutableStateOf(false)
        private set

    /* E2EE chats */
    var e2eeChatIds by mutableStateOf<Set<String>>(emptySet())
        private set
    private var e2eeKeyRegistered = false

    /* Drafts and chat extras */
    var draft by mutableStateOf("")
        private set
    private var draftSaveJob: Job? = null
    var scheduledMessages by mutableStateOf<List<ScheduledInfo>>(emptyList())
        private set
    var quickReplies by mutableStateOf<List<QuickReply>>(emptyList())
        private set
    var chatSearchResults by mutableStateOf<List<SearchMessage>>(emptyList())
        private set
    var chatMembers by mutableStateOf<List<ChatMember>>(emptyList())
        private set
    var joinRequests by mutableStateOf<List<JoinRequestItem>>(emptyList())
        private set
    var inviteCode by mutableStateOf<String?>(null)
        private set
    var chatMediaItems by mutableStateOf<List<ChatMediaItem>>(emptyList())
        private set
    var stickers by mutableStateOf<List<StickerItem>>(emptyList())
        private set
    private var stickerDetailsLoaded = false
    var transcripts by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var smartReplies by mutableStateOf<List<String>>(emptyList())
        private set
    var aiOutputTitle by mutableStateOf<String?>(null)
        private set
    var aiOutputText by mutableStateOf<String?>(null)
        private set
    var viewerUrl by mutableStateOf<String?>(null)
        private set

    /* Calls */
    var activeCall by mutableStateOf<CallInfo?>(null)
        private set
    var incomingCall by mutableStateOf<CallInfo?>(null)
        private set
    var callConnected by mutableStateOf(false)
        private set
    var callMuted by mutableStateOf(false)
        private set
    var callVideo by mutableStateOf(false)
        private set
    var callStartedAt by mutableStateOf(0L)
        private set
    var callStatusText by mutableStateOf("")
        private set
    private var callManager: CallManager? = null
    private var callPeerId: String? = null
    private var callIsInitiator = false

    /* Playback seek */
    var playbackPositionMs by mutableStateOf(0)
        private set
    var playbackDurationMs by mutableStateOf(0)
        private set
    private var playbackJob: Job? = null

    /* App lock */
    var lockEnabled by mutableStateOf(false)
        private set
    var isLocked by mutableStateOf(false)
        private set
    var hidePreview by mutableStateOf(false)
        private set

    /* Folders on the chat list */
    var activeFolderId by mutableStateOf<String?>(null)
        private set
    var folderChats by mutableStateOf<List<Chat>>(emptyList())
        private set

    init {
        darkTheme = cache.isDark
        accentKey = cache.accent.takeIf { key -> accentOptions.any { it.key == key } } ?: "purple"
        FChatColors.applyTheme(darkTheme, accentKey)
        pendingSends = cache.pendingSends()
        e2eeChatIds = cache.e2eeChats
        lockEnabled = cache.lockEnabled
        hidePreview = cache.hidePreview
        if (isPreview) {
            user = User(
                id = "preview-user", email = "you@example.com", displayName = "FChaT User",
                username = "yourname", hasPassword = true, bio = "Always around ✨"
            )
            chats = previewChats()
            contacts = listOf(
                Contact("sara", "sara@example.com", "Sara", "sara", System.currentTimeMillis() - 30000),
                Contact("alex", "alex@example.com", "Alex Morgan", "alex_m", System.currentTimeMillis() - 300000),
                Contact("maya", "maya@example.com", "Maya Chen", "maya", null)
            )
            val now = System.currentTimeMillis()
            stories = listOf(
                Story("preview-story-1", "sara", "Sara", caption = "Golden hour ✨", createdAt = now - 12 * 60_000, viewed = false),
                Story("preview-story-2", "alex", "Alex", caption = "Weekend plans", createdAt = now - 38 * 60_000, viewed = true),
                Story("preview-story-3", "maya", "Maya Chen", caption = "A little inspiration", createdAt = now - 70 * 60_000, viewed = false)
            )
            socialPosts = listOf(
                SocialPost("preview-post-1", "maya", "Maya Chen", "maya", body = "A little inspiration for today. Build something meaningful. ✨", likesCount = 24, liked = false, commentsCount = 4, createdAt = now - 3_600_000),
                SocialPost("preview-post-2", "alex", "Alex Morgan", "alex_m", body = "Weekend plans are coming together!", likesCount = 11, liked = true, commentsCount = 2, createdAt = now - 8_400_000)
            )
            screen = Screen.MAIN
            notice = "Preview mode · add your API key to connect your account"
        } else {
            restoreSession()
            registerConnectivity()
        }
    }

    /** Retries the connection as soon as the phone gets internet again. */
    private val connectivityCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (isPreview || isOffline) retryConnection()
        }
    }

    private fun registerConnectivity() {
        runCatching {
            val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            cm?.registerDefaultNetworkCallback(connectivityCallback)
        }
    }

    /* ---------------------------------------------------------- Auth */

    fun updateEmailInput(value: String) { email = value; error = null }
    fun updateCodeInput(value: String) { code = value.filter(Char::isDigit).take(6); error = null }
    fun clearNotice() { notice = null; error = null }
    fun showNotice(message: String) { notice = message }

    fun backToEmail() {
        screen = Screen.EMAIL; code = ""; error = null; notice = null
        loginPasswordPrompt = false; emailCodeRequested = false; emailCodePassword = null
    }

    fun openEmailCodePrompt() { loginPasswordPrompt = true; error = null }

    fun dismissLoginPasswordPrompt() { loginPasswordPrompt = false; error = null }

    /** Loads the account. Saved chats show first, then the app refreshes from the network. */
    private fun restoreSession() = viewModelScope.launch {
        val token = tokenStore.token()
        if (token.isNullOrBlank()) { screen = Screen.EMAIL; return@launch }
        val cachedUser = cache.user()
        if (cachedUser != null) {
            user = cachedUser
            chats = cache.chats()
            contacts = cache.contacts()
            stories = cache.stories()
            hasCachedSession = true
            screen = Screen.MAIN
            tab = MainTab.CHATS
            isLoading = false
            if (lockEnabled) isLocked = true
        } else if (cache.chats().isNotEmpty()) {
            // Saved chats exist but the profile was not saved. Open them offline, never the login screen.
            user = User(id = "offline-user", email = "", displayName = "You", hasPassword = true)
            chats = cache.chats()
            contacts = cache.contacts()
            stories = cache.stories()
            hasCachedSession = true
            screen = Screen.MAIN
            tab = MainTab.CHATS
            isLoading = false
            if (lockEnabled) isLocked = true
        } else {
            isLoading = true
        }
        try {
            user = api.me().user
            cache.saveUser(user)
            loadChatsInternal()
            runCatching { loadStoriesInternal() }
            runCatching { loadFoldersInternal() }
            runCatching { loadQuickRepliesInternal() }
            isOffline = false
            hasCachedSession = true
            screen = Screen.MAIN
            tab = MainTab.CHATS
            connectSocket()
            startBackgroundService()
            if (lockEnabled) isLocked = true
        } catch (e: Exception) {
            val code = (e as? HttpException)?.code()
            val gateFailure = isApiGateFailure(e)
            when {
                gateFailure -> {
                    screen = Screen.EMAIL
                    error = "The FChaT app connection is not configured correctly. Check the API key and client settings."
                }
                code == 401 -> {
                    tokenStore.clear()
                    cache.clearSession()
                    user = null
                    hasCachedSession = false
                    screen = Screen.EMAIL
                    error = "Your session has expired. Please sign in again."
                }
                cachedUser != null || hasCachedSession -> {
                    // Keep the saved chats on screen. Reconnect in the background.
                    isOffline = true
                    error = null
                    screen = Screen.MAIN
                    tab = MainTab.CHATS
                    scheduleReconnect()
                }
                else -> {
                    isOffline = true
                    screen = Screen.EMAIL
                    error = "No internet connection. Connect to the internet to load your chats."
                    scheduleReconnect()
                }
            }
        } finally { isLoading = false }
    }

    /* ---------------------------------------------------------- Theme & offline */

    fun setThemeMode(value: Boolean) {
        darkTheme = value
        cache.isDark = value
        FChatColors.applyTheme(darkTheme, accentKey)
    }

    fun setAccent(key: String) {
        if (accentOptions.none { it.key == key }) return
        accentKey = key
        cache.accent = key
        FChatColors.applyTheme(darkTheme, accentKey)
    }

    /** Tries the network again after the app was offline. */
    fun retryConnection() = viewModelScope.launch {
        if (isPreview) return@launch
        if (tokenStore.token().isNullOrBlank()) return@launch
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectDelayMs = 1_000L
        val cameFromEmail = screen == Screen.EMAIL && user == null
        try {
            user = api.me().user
            cache.saveUser(user)
            loadChatsInternal()
            runCatching { loadStoriesInternal() }
            runCatching { loadFoldersInternal() }
            runCatching { loadQuickRepliesInternal() }
            isOffline = false
            hasCachedSession = true
            error = null
            if (cameFromEmail) { screen = Screen.MAIN; tab = MainTab.CHATS }
            connectSocket()
            startBackgroundService()
            if (lockEnabled) isLocked = true
            flushPendingNow()
        } catch (e: Exception) {
            if ((e as? HttpException)?.code() == 401) {
                logout()
            } else {
                isOffline = true
                if (!hasCachedSession) error = "Still offline. Check your internet connection."
                scheduleReconnect()
            }
        }
    }

    private fun rememberMessages() {
        val chatId = selectedChat?.id ?: return
        cache.saveMessages(chatId, messages)
    }

    private fun savePending() {
        cache.savePendingSends(pendingSends)
    }

    private fun flushPendingNow() = viewModelScope.launch { runCatching { flushPendingSends() } }

    /** Sends messages that were typed while offline. */
    private suspend fun flushPendingSends() {
        if (pendingSends.isEmpty()) return
        val left = mutableListOf<PendingSend>()
        for (item in pendingSends) {
            try {
                val chat = chats.firstOrNull { it.id == item.chatId } ?: cache.chats().firstOrNull { it.id == item.chatId }
                val payload = if (chat != null && isChatEncrypted(chat)) buildEncryptedPayload(chat, item.body) else null
                if (chat != null && isChatEncrypted(chat) && payload == null) { left.add(item); continue }
                val body = if (payload != null) "🔒 Encrypted message" else item.body
                val response = api.sendMessage(item.chatId, MessageSendRequest(body, item.clientId, replyToId = item.replyToId, e2ee = payload))
                if (selectedChat?.id == item.chatId) {
                    messages = (messages.filterNot { it.clientId == item.clientId || it.id == "local-${item.clientId}" } + response.message).sortedBy { it.createdAt }
                }
                cache.saveMessages(item.chatId, cache.messages(item.chatId).filterNot { it.clientId == item.clientId || it.id == "local-${item.clientId}" } + response.message)
            } catch (e: Exception) {
                left.add(item)
                if (e is IOException) break
            }
        }
        pendingSends = left
        savePending()
        if (left.isEmpty()) {
            rememberMessages()
            runCatching { loadChatsInternal() }
        }
    }

    fun startLogin() = viewModelScope.launch {
        val normalized = email.trim()
        if (!normalized.contains("@") || normalized.length < 5) {
            error = "Enter a valid email address."
            return@launch
        }
        isLoading = true; error = null; notice = null
        try {
            val response = api.startAuth(EmailRequest(normalized))
            email = normalized
            emailCodeRequested = response.deliveredTo == "email"
            notice = if (response.deliveredTo == "session") {
                "We sent the code to your active FChaT device. You can also send it to your email."
            } else "We sent a 6-digit code to $normalized."
            screen = Screen.CODE
        } catch (e: Exception) {
            val apiErr = apiError(e)
            if (apiErr?.code == "email_code_password_required" || apiErr?.code == "password_incorrect") {
                email = normalized
                loginPasswordPrompt = true
                error = apiErr?.error ?: "Enter your password to get a code by email."
            } else error = readableError(e)
        } finally { isLoading = false }
    }

    /** Sends the login code to email. The server asks for the password only when the account has one. */
    fun requestEmailCode(password: String, resend: Boolean = false) = viewModelScope.launch {
        val normalized = email.trim()
        if (normalized.isBlank()) { error = "Enter your email address first."; return@launch }
        isLoading = true; error = null
        try {
            val request = EmailRequest(normalized, "email", password.takeIf { it.isNotBlank() })
            val response = if (resend) api.resendCode(request) else api.startAuth(request)
            email = normalized
            emailCodePassword = password.takeIf { it.isNotBlank() }
            emailCodeRequested = true
            loginPasswordPrompt = false
            notice = "We sent a 6-digit code to $normalized."
            screen = Screen.CODE
        } catch (e: Exception) {
            val apiErr = apiError(e)
            if (apiErr?.code == "email_code_password_required" || apiErr?.code == "password_incorrect") {
                loginPasswordPrompt = true
                error = apiErr?.error ?: "Enter your password to get a code by email."
            } else {
                loginPasswordPrompt = false
                error = readableError(e, apiErr)
            }
        } finally { isLoading = false }
    }

    fun resendCode() = viewModelScope.launch {
        isLoading = true; error = null
        try {
            val request = if (emailCodeRequested) {
                EmailRequest(email, "email", emailCodePassword)
            } else EmailRequest(email)
            val response = if (emailCodeRequested) api.resendCode(request) else api.resendCode(EmailRequest(email))
            notice = if (response.deliveredTo == "session") "The code was sent to your active FChaT device."
            else "A new code was sent to your email."
        } catch (e: Exception) {
            val apiErr = apiError(e)
            if (apiErr?.code == "email_code_password_required" || apiErr?.code == "password_incorrect") {
                loginPasswordPrompt = true
                error = apiErr?.error ?: "Enter your password to get a code by email."
            } else error = readableError(e, apiErr)
        } finally { isLoading = false }
    }

    fun openPasswordReset() {
        resetDialogOpen = true; passwordResetStep = 1; error = null; notice = null
        if (email.isNotBlank()) resetEmail = email
    }

    fun closePasswordReset() { resetDialogOpen = false; passwordResetStep = 1; error = null }

    fun requestPasswordReset(address: String) = viewModelScope.launch {
        val normalized = address.trim()
        if (!normalized.contains("@") || normalized.length < 5) { error = "Enter a valid email address."; return@launch }
        isLoading = true; error = null
        try {
            api.startPasswordReset(EmailRequest(normalized))
            resetEmail = normalized
            passwordResetStep = 2
            notice = "If this account has a password, we sent a reset code to $normalized."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun verifyPasswordReset(codeValue: String, newPassword: String) = viewModelScope.launch {
        if (codeValue.length != 6) { error = "Enter all 6 digits."; return@launch }
        if (newPassword.length < 8) { error = "Use at least 8 characters for the new password."; return@launch }
        isLoading = true; error = null
        try {
            api.verifyPasswordReset(PasswordResetRequest(resetEmail, codeValue, newPassword))
            resetDialogOpen = false
            passwordResetStep = 1
            notice = "Password changed. Sign in with your new password."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun verifyCode() = viewModelScope.launch {
        if (code.length != 6) { error = "Enter all 6 digits."; return@launch }
        isLoading = true; error = null
        try {
            val response = api.verifyCode(CodeRequest(email, code))
            tokenStore.save(response.token)
            user = response.user
            cache.saveUser(user)
            code = ""
            emailCodePassword = null
            if (response.user.displayName.isNullOrBlank()) {
                notice = "Welcome to FChaT. Choose the name people will see."
                screen = Screen.DISPLAY_NAME
                onboardingNameRequired = true
            } else {
                loadChatsInternal()
                loadStoriesInternal()
                runCatching { loadFoldersInternal() }
                connectSocket()
                startBackgroundService()
                screen = Screen.MAIN
                if (!response.user.hasPassword) notice = "Create a password in Settings to unlock all chats and features."
            }
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun submitDisplayName(name: String) = viewModelScope.launch {
        val clean = name.trim()
        if (clean.length !in 2..30) { error = "Your display name must be 2–30 characters."; return@launch }
        isLoading = true; error = null
        try {
            user = api.setDisplayName(DisplayNameRequest(clean)).user
            cache.saveUser(user)
            onboardingNameRequired = false
            loadChatsInternal()
            loadStoriesInternal()
            runCatching { loadFoldersInternal() }
            connectSocket()
            startBackgroundService()
            screen = Screen.MAIN
            if (user?.hasPassword != true) notice = "FChat is ready. Create a password in Settings to unlock all features."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun createPassword(password: String) = viewModelScope.launch {
        if (password.length < 8) { error = "Use at least 8 characters."; return@launch }
        isLoading = true; error = null
        try {
            user = api.createPassword(PasswordRequest(password)).user
            cache.saveUser(user)
            loadChatsInternal()
            notice = "All FChaT features are now unlocked."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun changePassword(current: String, newPassword: String) = viewModelScope.launch {
        if (current.isBlank()) { error = "Enter your current password."; return@launch }
        if (newPassword.length < 8) { error = "Use at least 8 characters for the new password."; return@launch }
        isLoading = true; error = null
        try {
            val body = JsonObject().apply {
                addProperty("currentPassword", current)
                addProperty("newPassword", newPassword)
            }
            network.requestRaw("POST", "/api/auth/password/change", body.toString())
            notice = "Password updated. Other devices were signed out."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun logoutAll() = viewModelScope.launch {
        if (isPreview) { logout(); return@launch }
        isLoading = true; error = null
        try {
            network.requestRaw("POST", "/api/auth/logout-all")
            logout()
        } catch (e: Exception) { error = readableError(e); isLoading = false }
    }

    fun logout() = viewModelScope.launch {
        if (!isPreview) runCatching { api.logout() }
        endCallSilently()
        FChatService.stop(getApplication())
        FChatService.activeChatId = null
        reconnectJob?.cancel()
        socket?.close(1000, "logout")
        socket = null
        e2eeKeyRegistered = false
        isLocked = false
        tokenStore.clear()
        cache.clearSession()
        pendingSends = emptyList()
        isOffline = false
        hasCachedSession = false
        user = null; chats = emptyList(); messages = emptyList(); contacts = emptyList(); replyingTo = null
        notice = null; error = null; screen = Screen.EMAIL; tab = MainTab.CHATS
        email = ""; code = ""; emailCodeRequested = false; emailCodePassword = null; loginPasswordPrompt = false
    }

    fun openTab(next: MainTab) {
        tab = next
        screen = when (next) {
            MainTab.CHATS -> Screen.MAIN
            MainTab.CALLS -> Screen.CALLS
            MainTab.EXPLORE -> Screen.EXPLORE
            MainTab.SETTINGS -> Screen.SETTINGS
        }
        if (next == MainTab.CALLS) loadCalls()
    }

    /* ---------------------------------------------------------- Chats */

    fun openChat(chat: Chat) = viewModelScope.launch {
        selectedChat = chat
        replyingTo = null
        pinnedMessages = emptyList()
        screen = Screen.CHAT
        error = null
        typingLabel = null
        FChatService.activeChatId = chat.id
        draftSaveJob?.cancel()
        draft = cache.draft(chat.id)
        scheduledMessages = emptyList()
        chatSearchResults = emptyList()
        chatMembers = emptyList()
        joinRequests = emptyList()
        inviteCode = null
        chatMediaItems = emptyList()
        transcripts = emptyMap()
        smartReplies = emptyList()
        viewerUrl = null
        isPeerOnline = chat.peer?.lastSeenAt?.let { System.currentTimeMillis() - it < 120_000L } == true
        hasMoreMessages = false
        if (isPreview) {
            messages = previewMessages(chat.id)
            return@launch
        }
        // Show saved messages at once so the chat opens offline too.
        val saved = hydrateMessages(cache.messages(chat.id))
        messages = saved
        if (saved.isNotEmpty()) {
            isLoading = false
            hasMoreMessages = true
        } else {
            isLoading = true
        }
        try {
            val page = api.getMessages(chat.id, 50)
            selectedChat = page.chat ?: chat
            isPeerOnline = selectedChat?.peer?.lastSeenAt?.let { System.currentTimeMillis() - it < 120_000L } == true
            val locals = messages.filter { it.id.startsWith("local-") }
            val hydrated = hydrateMessages(page.messages)
            val serverIds = hydrated.mapTo(mutableSetOf()) { it.id }
            messages = (hydrated + locals.filterNot { it.id.removePrefix("local-") in serverIds }).sortedBy { it.createdAt }
            hasMoreMessages = page.hasMore
            isOffline = false
            rememberMessages()
            runCatching { api.markRead(chat.id) }
            loadPinnedInternal(chat.id)
            runCatching { loadDraftInternal(chat.id) }
            runCatching { loadChatMembersInternal(chat.id) }
            runCatching { loadScheduledInternal(chat.id) }
            runCatching { loadQuickRepliesInternal() }
            runCatching { loadSmartRepliesInternal(chat.id) }
        } catch (e: Exception) {
            if (e is IOException && saved.isNotEmpty()) {
                isOffline = true
            } else if (e is IOException) {
                isOffline = true
                error = "You are offline. Messages will load when the connection returns."
            } else {
                error = readableError(e)
            }
        }
        finally { isLoading = false }
    }

    private suspend fun loadPinnedInternal(chatId: String) {
        runCatching {
            val raw = network.requestRaw("GET", "/api/chats/$chatId/pinned")
            pinnedMessages = gson.fromJson(raw, MessagesResponse::class.java).messages
        }
    }

    fun refreshPinned() = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        if (!isPreview) loadPinnedInternal(chat.id)
    }

    fun backToChats() {
        val closingChat = selectedChat
        val closingDraft = draft
        draftSaveJob?.cancel()
        if (!isPreview && closingChat != null) {
            cache.saveDraft(closingChat.id, closingDraft)
            viewModelScope.launch { runCatching { saveDraftFor(closingChat.id, closingDraft) } }
        }
        draft = ""
        smartReplies = emptyList()
        chatSearchResults = emptyList()
        transcripts = emptyMap()
        chatMembers = emptyList()
        joinRequests = emptyList()
        chatMediaItems = emptyList()
        viewerUrl = null
        FChatService.activeChatId = null
        selectedChat = null
        replyingTo = null
        typingLabel = null
        pinnedMessages = emptyList()
        hasMoreMessages = false
        screen = Screen.MAIN
        tab = MainTab.CHATS
        if (!isPreview) refreshChats()
    }

    fun setReplyTarget(message: Message?) { replyingTo = message }

    fun loadOlderMessages() = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        val oldest = messages.firstOrNull() ?: return@launch
        if (isPreview || !hasMoreMessages || isLoadingOlderMessages || oldest.id.startsWith("local-")) return@launch
        isLoadingOlderMessages = true
        try {
            val page = api.getMessages(chat.id, 50, before = oldest.id)
            val knownIds = messages.mapTo(mutableSetOf()) { it.id }
            messages = (hydrateMessages(page.messages).filterNot { it.id in knownIds } + messages).sortedBy { it.createdAt }
            hasMoreMessages = page.hasMore
            isOffline = false
        } catch (e: Exception) {
            if (e is IOException) isOffline = true else error = readableError(e)
        } finally {
            isLoadingOlderMessages = false
        }
    }

    fun sendMessage(text: String, silent: Boolean = false) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        val clean = text.trim()
        if (clean.isBlank()) return@launch
        val localId = UUID.randomUUID().toString()
        val encrypted = !isPreview && isChatEncrypted(chat)
        val localMessage = Message(
            id = "local-$localId", chatId = chat.id, senderId = user?.id ?: "preview-user",
            senderName = user?.displayName ?: "You", body = clean, createdAt = System.currentTimeMillis(),
            clientId = localId,
            replyTo = replyingTo?.let { ReplyPreview(it.id, it.senderName, it.body, it.kind, it.deletedAt != null) }
        )
        messages = messages + localMessage
        val replyId = replyingTo?.id
        draft = ""
        draftSaveJob?.cancel()
        if (isPreview) return@launch
        if (user?.hasPassword != true) {
            messages = messages.filterNot { it.id == localMessage.id }
            error = "Create a password in Settings to send messages."
            return@launch
        }
        replyingTo = null
        rememberMessages()
        runCatching { saveDraftNow() }
        try {
            var payload: com.google.gson.JsonElement? = null
            var bodyText = clean
            if (encrypted) {
                payload = buildEncryptedPayload(chat, clean)
                if (payload == null) {
                    messages = messages.filterNot { it.id == localMessage.id }
                    error = "Could not encrypt this message. Ask the contact to open FChaT once, then try again."
                    return@launch
                }
                bodyText = "🔒 Encrypted message"
            }
            val response = api.sendMessage(chat.id, MessageSendRequest(bodyText, localId, replyToId = replyId, silent = silent, e2ee = payload))
            val sent = hydrateMessage(response.message)
            messages = messages.filterNot { it.clientId == localId || it.id == localMessage.id } + sent
            messages = messages.sortedBy { it.createdAt }
            isOffline = false
            rememberMessages()
            runCatching { loadChatsInternal() }
            runCatching { loadSmartRepliesInternal(chat.id) }
        } catch (e: Exception) {
            if (e is IOException) {
                // Keep the message on screen and send it when the network returns.
                isOffline = true
                pendingSends = pendingSends.filterNot { it.clientId == localId } + PendingSend(chat.id, localId, clean, replyId, localMessage.createdAt)
                savePending()
                notice = "You are offline. The message will send when you reconnect."
                scheduleReconnect()
            } else {
                messages = messages.filterNot { it.id == localMessage.id }
                rememberMessages()
                error = readableError(e)
            }
        }
    }

    fun retryMessage(message: Message) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        if (message.body.isBlank()) return@launch
        val clientId = message.clientId ?: UUID.randomUUID().toString()
        try {
            var bodyText = message.body
            var payload: com.google.gson.JsonElement? = null
            if (!isPreview && isChatEncrypted(chat)) {
                payload = buildEncryptedPayload(chat, message.body)
                if (payload == null) {
                    error = "Could not encrypt this message. Ask the contact to open FChaT once, then try again."
                    return@launch
                }
                bodyText = "🔒 Encrypted message"
            }
            val response = api.sendMessage(chat.id, MessageSendRequest(bodyText, clientId, replyToId = message.replyTo?.id, e2ee = payload))
            val sent = hydrateMessage(response.message)
            messages = messages.filterNot { it.clientId == clientId || it.id == message.id } + sent
            messages = messages.sortedBy { it.createdAt }
            pendingSends = pendingSends.filterNot { it.clientId == clientId }
            savePending()
            rememberMessages()
            isOffline = false
            notice = null
            error = null
        } catch (e: Exception) {
            if (e is IOException) {
                isOffline = true
                notice = "Still offline. The message will send when you reconnect."
                if (pendingSends.none { it.clientId == clientId }) {
                    pendingSends = pendingSends + PendingSend(chat.id, clientId, message.body, message.replyTo?.id, message.createdAt)
                    savePending()
                }
                scheduleReconnect()
            }
            else error = readableError(e)
        }
    }

    fun refreshChats() = viewModelScope.launch {
        if (isPreview) return@launch
        if (chats.isEmpty()) isLoading = true
        try {
            loadChatsInternal()
            flushPendingNow()
        } catch (e: Exception) {
            if (e is IOException) {
                isOffline = true
                if (chats.isEmpty()) error = "You are offline. Saved chats will show when you reconnect."
            } else error = readableError(e)
        }
        finally { isLoading = false }
    }

    private suspend fun loadChatsInternal() {
        chats = api.getChats().chats
        cache.saveChats(chats)
        isOffline = false
    }

    private fun loadContacts() = viewModelScope.launch {
        if (isPreview) return@launch
        isLoading = contacts.isEmpty()
        try {
            contacts = api.getContacts().contacts
            cache.saveContacts(contacts)
        }
        catch (e: Exception) { if (e !is IOException) error = readableError(e) }
        finally { isLoading = false }
    }

    fun openPeople() {
        screen = Screen.PEOPLE
        tab = MainTab.EXPLORE
        if (!isPreview) loadContacts()
    }

    fun addContactByEmail(address: String) = viewModelScope.launch {
        val clean = address.trim()
        if (!clean.contains("@") || clean.length < 5) { error = "Enter a valid email address."; return@launch }
        if (isPreview) {
            val local = Contact("preview-${clean.hashCode()}", clean, clean.substringBefore("@").replaceFirstChar { it.uppercase() }, null)
            if (contacts.none { it.email.equals(clean, true) }) contacts = (contacts + local).sortedBy { it.displayName.lowercase() }
            notice = "Preview contact added locally."
            return@launch
        }
        isLoading = true; error = null
        try {
            val added = api.addContact(AddContactRequest(clean)).contact
            contacts = (contacts.filterNot { it.id == added.id } + added).sortedBy { it.displayName.lowercase() }
            notice = "${added.displayName} was added to your contacts."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun removeContact(contact: Contact) = viewModelScope.launch {
        if (isPreview) { contacts = contacts.filterNot { it.id == contact.id }; return@launch }
        try {
            network.requestRaw("DELETE", "/api/contacts/${contact.id}")
            contacts = contacts.filterNot { it.id == contact.id }
            notice = "Contact removed."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun startConversation(contact: Contact) = viewModelScope.launch {
        if (isPreview) {
            val chat = Chat("preview-${contact.id}", "direct", contact.displayName, peer = ChatPeer(contact.id, contact.displayName))
            selectedChat = chat
            messages = previewMessages(chat.id)
            screen = Screen.CHAT
            return@launch
        }
        isLoading = true; error = null
        try {
            val chat = api.createDirectChat(DirectChatRequest(contact.id)).chat
            loadChatsInternal()
            openChat(chat)
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun startConversation(result: UserSearchItem) = viewModelScope.launch {
        if (isPreview) {
            val fake = Contact(result.id, "${result.username ?: "person"}@example.com", result.displayName, result.username)
            startConversation(fake)
            return@launch
        }
        isLoading = true
        try {
            val chat = api.createDirectChat(DirectChatRequest(result.id)).chat
            loadChatsInternal()
            openChat(chat)
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun toggleChatArchive(chat: Chat) = viewModelScope.launch {
        if (isPreview) {
            chats = chats.map { if (it.id == chat.id) it.copy(archived = !it.archived) else it }
            return@launch
        }
        try {
            val body = JsonObject().apply { addProperty("archived", !chat.archived) }
            network.requestRaw("POST", "/api/chats/${chat.id}/archive", body.toString())
            loadChatsInternal()
            notice = if (chat.archived) "Chat restored from archive." else "Chat archived."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun toggleChatPin(chat: Chat) = viewModelScope.launch {
        if (isPreview) {
            chats = chats.map { if (it.id == chat.id) it.copy(pinned = !it.pinned) else it }
            return@launch
        }
        try {
            val body = JsonObject().apply { addProperty("pinned", !chat.pinned) }
            network.requestRaw("POST", "/api/chats/${chat.id}/pin", body.toString())
            loadChatsInternal()
        } catch (e: Exception) { error = readableError(e) }
    }

    fun toggleChatMute(chat: Chat) = viewModelScope.launch {
        if (isPreview) {
            chats = chats.map { if (it.id == chat.id) it.copy(muted = !it.muted) else it }
            return@launch
        }
        try {
            val body = JsonObject().apply { addProperty("muted", !chat.muted) }
            network.requestRaw("POST", "/api/chats/${chat.id}/mute", body.toString())
            loadChatsInternal()
        } catch (e: Exception) { error = readableError(e) }
    }

    fun markChatUnread(chat: Chat) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("POST", "/api/chats/${chat.id}/unread", "{}")
            loadChatsInternal()
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteChat(chat: Chat) = viewModelScope.launch {
        if (isPreview) { chats = chats.filterNot { it.id == chat.id }; return@launch }
        try {
            network.requestRaw("DELETE", "/api/chats/${chat.id}")
            chats = chats.filterNot { it.id == chat.id }
            if (selectedChat?.id == chat.id) backToChats()
            notice = "Chat deleted."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun createGroupOrChannel(name: String, kind: String, visibility: String = "private") = viewModelScope.launch {
        val clean = name.trim()
        if (clean.isBlank()) { error = "Enter a name first."; return@launch }
        if (isPreview) { notice = "Connect your backend to create real communities."; return@launch }
        isLoading = true; error = null
        try {
            val body = JsonObject().apply {
                addProperty("kind", kind)
                addProperty("name", clean)
                addProperty("visibility", visibility)
            }
            val raw = network.requestRaw("POST", "/api/chats", body.toString())
            val chat = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("chat"), Chat::class.java)
            loadChatsInternal()
            openChat(chat)
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun createPoll(question: String, rawOptions: String, anonymous: Boolean, multipleChoice: Boolean) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        val options = rawOptions.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
        if (question.trim().isBlank() || options.size !in 2..10) {
            error = "A poll needs a question and at least two different options."
            return@launch
        }
        if (chat.kind == "fchat" || (chat.kind == "channel" && chat.isOwner.not())) {
            error = "You cannot create a poll in this chat."
            return@launch
        }
        if (isPreview) { notice = "Poll creation is available when connected to your FChaT account."; return@launch }
        isLoading = true; error = null
        try {
            val body = JsonObject().apply {
                addProperty("question", question.trim())
                add("options", JsonArray().apply { options.forEach { add(it) } })
                addProperty("anonymous", anonymous)
                addProperty("quiz", false)
                addProperty("multipleChoice", multipleChoice)
            }
            val raw = network.requestRaw("POST", "/api/chats/${chat.id}/polls", body.toString())
            val posted = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = (messages + posted).sortedBy { it.createdAt }
            notice = "Poll published."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun votePoll(message: Message, selectedOptionIds: List<String>) = viewModelScope.launch {
        val poll = message.poll ?: return@launch
        if (poll.closed || selectedOptionIds.isEmpty()) return@launch
        if (isPreview) { notice = "Poll voting is available when connected."; return@launch }
        try {
            val body = JsonObject().apply {
                add("optionIds", JsonArray().apply { selectedOptionIds.forEach { add(it) } })
            }
            val raw = network.requestRaw("POST", "/api/polls/${poll.id}/vote", body.toString())
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun closePoll(message: Message) = viewModelScope.launch {
        val pollId = message.poll?.id ?: return@launch
        if (isPreview) { notice = "Poll management is available when connected."; return@launch }
        try {
            val raw = network.requestRaw("POST", "/api/polls/$pollId/close")
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun editMessage(message: Message, newText: String) = viewModelScope.launch {
        if (newText.isBlank()) { error = "Message text is empty."; return@launch }
        if (isPreview) { messages = messages.map { if (it.id == message.id) it.copy(body = newText, editedAt = System.currentTimeMillis()) else it }; return@launch }
        try {
            val body = JsonObject().apply { addProperty("body", newText) }
            val raw = network.requestRaw("PATCH", "/api/messages/${message.id}", body.toString())
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteMessage(message: Message) = viewModelScope.launch {
        if (isPreview) { messages = messages.map { if (it.id == message.id) it.copy(body = "", deletedAt = System.currentTimeMillis(), media = null) else it }; return@launch }
        try {
            network.requestRaw("DELETE", "/api/messages/${message.id}")
            messages = messages.map { if (it.id == message.id) it.copy(body = "", deletedAt = System.currentTimeMillis(), media = null) else it }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun reactToMessage(message: Message, emoji: String) = viewModelScope.launch {
        if (isPreview) {
            messages = messages.map { msg ->
                if (msg.id != message.id) msg else {
                    val existing = msg.reactions
                    val mine = existing.any { it.emoji == emoji && it.mine }
                    val next = if (mine) existing.filterNot { it.emoji == emoji && it.mine } else {
                        val other = existing.firstOrNull { it.emoji == emoji }
                        if (other != null) existing.map { if (it.emoji == emoji) it.copy(count = it.count + 1, mine = true) else it } else existing + MessageReaction(emoji, 1, true)
                    }
                    msg.copy(reactions = next)
                }
            }
            return@launch
        }
        try {
            val body = JsonObject().apply { addProperty("emoji", emoji) }
            val raw = network.requestRaw("POST", "/api/messages/${message.id}/reactions", body.toString())
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun pinMessage(message: Message, pin: Boolean) = viewModelScope.launch {
        if (isPreview) { messages = messages.map { if (it.id == message.id) it.copy(pinnedAt = if (pin) System.currentTimeMillis() else null) else it }; return@launch }
        try {
            val method = if (pin) "POST" else "DELETE"
            val raw = network.requestRaw(method, "/api/messages/${message.id}/pin")
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
            selectedChat?.let { loadPinnedInternal(it.id) }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun forwardMessage(message: Message, targetChatIds: List<String>) = viewModelScope.launch {
        if (targetChatIds.isEmpty()) { error = "Choose at least one chat."; return@launch }
        if (isPreview) { notice = "Forwarding is available when connected to your account."; return@launch }
        try {
            val body = JsonObject().apply {
                add("toChatIds", JsonArray().apply { targetChatIds.take(10).forEach { add(it.trim()) } })
            }
            network.requestRaw("POST", "/api/messages/${message.id}/forward", body.toString())
            notice = "Message forwarded."
            loadChatsInternal()
        } catch (e: Exception) { error = readableError(e); }
    }

    fun sendTypingIndicator() {
        if (isPreview) return
        val chatId = selectedChat?.id ?: return
        val now = System.currentTimeMillis()
        if (now - lastTypingSentAt < 2_900L) return
        lastTypingSentAt = now
        socket?.send(JsonObject().apply { addProperty("type", "typing"); addProperty("chatId", chatId) }.toString())
    }

    /* ---------------------------------------------------------- Media / voice */

    fun startVoiceRecording() {
        if (isPreview) { notice = "Voice recording needs a connected account."; return }
        if (isRecordingVoice) return
        runCatching {
            val file = File(getApplication<Application>().cacheDir, "fchat-voice-${UUID.randomUUID()}.m4a")
            @Suppress("DEPRECATION")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(getApplication()) else MediaRecorder()
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioSamplingRate(44100)
            recorder.setAudioEncodingBitRate(96000)
            recorder.setOutputFile(file.absolutePath)
            recorder.prepare()
            recorder.start()
            voiceRecorder = recorder
            voiceFile = file
            voiceStartedAt = System.currentTimeMillis()
            isRecordingVoice = true
            voiceLimitJob?.cancel()
            voiceLimitJob = viewModelScope.launch {
                delay(5 * 60 * 1000L)
                if (isRecordingVoice) {
                    notice = "Voice message reached the 5-minute limit."
                    stopVoiceRecordingAndSend()
                }
            }
            notice = "Recording voice message… tap again to send."
        }.onFailure { error = "Couldn't start recording: ${it.message ?: "microphone unavailable"}" }
    }

    fun stopVoiceRecordingAndSend() {
        val recorder = voiceRecorder ?: return
        val file = voiceFile
        val duration = (System.currentTimeMillis() - voiceStartedAt).coerceAtLeast(1L)
        voiceLimitJob?.cancel()
        voiceLimitJob = null
        runCatching { recorder.stop() }
        runCatching { recorder.release() }
        voiceRecorder = null
        voiceFile = null
        isRecordingVoice = false
        if (file != null && file.exists() && file.length() > 0) {
            if (file.length() > 10L * 1024L * 1024L) {
                error = "Voice messages must be 10 MB or smaller."
                file.delete()
                return
            }
            viewModelScope.launch { uploadFileBytes(file.readBytes(), "voice", "audio/mp4", file.name, duration); file.delete() }
        } else error = "The voice recording was empty."
    }

    fun uploadPickedFile(uri: Uri, requestedKind: String) = viewModelScope.launch {
        try {
            val resolver = getApplication<Application>().contentResolver
            val mime = resolver.getType(uri) ?: when (requestedKind) { "photo" -> "image/jpeg"; "video", "video_note" -> "video/mp4"; "audio" -> "audio/mp4"; else -> "application/octet-stream" }
            var fileName = "attachment"
            var sizeBytes = -1L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
                    if (sizeIndex >= 0) sizeBytes = cursor.getLong(sizeIndex)
                }
            }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("Can't read selected file")
            if (sizeBytes < 0) sizeBytes = bytes.size.toLong()
            val actualKind = when {
                requestedKind == "video_note" && mime.startsWith("video/") -> "video_note"
                mime.startsWith("image/") -> "photo"
                mime.startsWith("video/") -> "video"
                mime.startsWith("audio/") -> "audio"
                else -> "document"
            }
            var durationMs: Long? = null
            if (actualKind in setOf("video", "video_note", "audio")) {
                val retriever = MediaMetadataRetriever()
                runCatching { retriever.setDataSource(getApplication<Application>(), uri); durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() }
                runCatching { retriever.release() }
            }
            when (actualKind) {
                "video_note" -> if (durationMs == null || durationMs!! > 60_000L) throw IllegalArgumentException("Video notes must be 60 seconds or shorter.")
                "video" -> if (durationMs == null || durationMs!! > 180_000L) throw IllegalArgumentException("Videos must be 3 minutes or shorter.")
                "audio" -> if (durationMs == null || durationMs!! > 3_600_000L) throw IllegalArgumentException("Audio files must be 60 minutes or shorter.")
            }
            uploadFileBytes(bytes, actualKind, mime, fileName, durationMs)
        } catch (e: Exception) { error = e.message ?: "Couldn't read this attachment." }
    }

    private suspend fun uploadRawMedia(bytes: ByteArray, kind: String, mime: String, fileName: String, durationMs: Long?): String {
        val registration = JsonObject().apply {
            addProperty("kind", kind)
            addProperty("mimeType", mime)
            addProperty("sizeBytes", bytes.size)
            addProperty("fileName", fileName.take(200))
            if (durationMs != null && kind in setOf("voice", "video", "audio", "video_note")) addProperty("durationMs", durationMs)
        }
        val registerRaw = network.requestRaw("POST", "/api/media", registration.toString())
        val media = JsonParser.parseString(registerRaw).asJsonObject.getAsJsonObject("media")
        val uploadUrl = media.get("uploadUrl").asString
        val headersJson = media.getAsJsonObject("uploadHeaders")
        val headers = headersJson.entrySet().associate { it.key to it.value.asString }
        if (!network.uploadPresigned(uploadUrl, bytes, mime, headers)) throw IllegalStateException("The media upload failed. Try again.")
        return media.get("id").asString
    }

    private suspend fun uploadFileBytes(bytes: ByteArray, kind: String, mime: String, fileName: String, durationMs: Long?) {
        val maxBytes = when (kind) {
            "photo" -> 10L * 1024L * 1024L
            "voice" -> 10L * 1024L * 1024L
            else -> 25L * 1024L * 1024L
        }
        if (bytes.size.toLong() > maxBytes) { error = "This file exceeds the documented upload limit."; return }
        if (kind in setOf("audio", "video", "voice", "video_note") && (durationMs == null || durationMs <= 0L)) { error = "The media duration could not be read."; return }
        val chat = selectedChat ?: return
        if (chat.kind == "fchat") { error = "FChat is read-only."; return }
        if (user?.hasPassword != true) { error = "Create your account password to send media."; return }
        isLoading = true
        try {
            val mediaId = uploadRawMedia(bytes, kind, mime, fileName, durationMs)
            val clientId = UUID.randomUUID().toString()
            val sendBody = JsonObject().apply {
                addProperty("kind", kind)
                addProperty("mediaId", mediaId)
                addProperty("body", "")
                addProperty("clientId", clientId)
            }
            val sentRaw = network.requestRaw("POST", "/api/chats/${chat.id}/messages", sendBody.toString())
            val sent = gson.fromJson(JsonParser.parseString(sentRaw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = (messages.filterNot { it.clientId == sent.clientId } + sent).sortedBy { it.createdAt }
            loadChatsInternal()
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun playVoiceMessage(message: Message) {
        val media = message.media ?: return
        val url = media.url ?: run { error = if (media.expired) "This voice message has expired." else "This voice message is not available."; return }
        if (playingMediaMessageId == message.id) { stopMediaPlayback(); return }
        stopMediaPlayback()
        runCatching {
            val player = MediaPlayer()
            mediaPlayer = player
            val headers = mutableMapOf<String, String>()
            val target = Uri.parse(url)
            val apiHost = Uri.parse(BuildConfig.FCHAT_API_BASE_URL).host
            if (target.host == apiHost) {
                if (BuildConfig.FCHAT_API_KEY.isNotBlank()) headers["X-API-Key"] = BuildConfig.FCHAT_API_KEY
                headers["X-Client-Source"] = BuildConfig.FCHAT_API_SOURCE
            }
            player.setDataSource(getApplication<Application>(), target, headers)
            player.setOnPreparedListener {
                playingMediaMessageId = message.id
                playbackPositionMs = 0
                playbackDurationMs = it.duration.coerceAtLeast(1)
                it.start()
                startPlaybackTicker()
            }
            player.setOnCompletionListener { stopMediaPlayback() }
            player.setOnErrorListener { _, _, _ ->
                stopMediaPlayback()
                error = "Couldn't play this voice message."
                true
            }
            player.prepareAsync()
        }.onFailure {
            stopMediaPlayback()
            error = it.message ?: "Couldn't play this voice message."
        }
    }

    private fun startPlaybackTicker() {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            while (playingMediaMessageId != null) {
                runCatching { mediaPlayer?.let { if (it.isPlaying) playbackPositionMs = it.currentPosition } }
                delay(100L)
            }
        }
    }

    /** Jumps to a point in the voice message (0f..1f). */
    fun seekVoice(fraction: Float) {
        val player = mediaPlayer ?: return
        val duration = playbackDurationMs.takeIf { it > 0 } ?: return
        val target = (duration * fraction.coerceIn(0f, 1f)).toInt()
        runCatching {
            player.seekTo(target)
            playbackPositionMs = target
            if (!player.isPlaying) player.start()
        }
    }

    private fun stopMediaPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.reset() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        playingMediaMessageId = null
        playbackPositionMs = 0
    }

    /* ---------------------------------------------------------- Stories / social */

    fun refreshStories() = viewModelScope.launch {
        if (isPreview) return@launch
        try { loadStoriesInternal() } catch (e: Exception) { error = e.message ?: "Couldn't load stories." }
    }

    private suspend fun loadStoriesInternal() {
        if (user?.hasPassword != true) return
        val raw = network.requestRaw("GET", "/api/stories")
        stories = gson.fromJson(raw, StoriesResponse::class.java).stories
        cache.saveStories(stories)
    }

    fun openStory(story: Story) = viewModelScope.launch {
        if (isPreview) { activeStory = story; return@launch }
        try {
            val raw = network.requestRaw("GET", "/api/stories/${story.id}")
            val detail = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("story"), Story::class.java)
            if (!detail.mine) runCatching { network.requestRaw("POST", "/api/stories/${story.id}/view") }
            activeStory = detail.copy(viewed = true)
            stories = stories.map { if (it.id == story.id) it.copy(viewed = true) else it }
        } catch (e: Exception) { error = e.message ?: "Couldn't open this story." }
    }

    fun closeStory() { activeStory = null }

    fun reactToStory(story: Story, emoji: String) = viewModelScope.launch {
        if (isPreview) { notice = "Story reactions are available when connected."; return@launch }
        try {
            val body = JsonObject().apply { addProperty("emoji", emoji) }
            val raw = network.requestRaw("POST", "/api/stories/${story.id}/reactions", body.toString())
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("story"), Story::class.java)
            activeStory = updated
            stories = stories.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = e.message ?: "Couldn't react to this story." }
    }

    fun replyToStory(story: Story, text: String) = viewModelScope.launch {
        if (isPreview) { notice = "Story replies are available when connected."; return@launch }
        try {
            val body = JsonObject().apply { addProperty("body", text.trim()) }
            network.requestRaw("POST", "/api/stories/${story.id}/reply", body.toString())
            closeStory()
            notice = "Story reply sent."
        } catch (e: Exception) { error = e.message ?: "Couldn't reply to this story." }
    }

    fun deleteStory(story: Story) = viewModelScope.launch {
        if (isPreview) { stories = stories.filterNot { it.id == story.id }; return@launch }
        try {
            network.requestRaw("DELETE", "/api/stories/${story.id}")
            stories = stories.filterNot { it.id == story.id }
            if (activeStory?.id == story.id) activeStory = null
            notice = "Story deleted."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun uploadPickedStory(uri: Uri) = viewModelScope.launch {
        try {
            if (isPreview) { notice = "Publishing stories needs a connected account."; return@launch }
            if (user?.hasPassword != true) throw IllegalStateException("Create your account password to publish stories.")
            val resolver = getApplication<Application>().contentResolver
            val mime = resolver.getType(uri) ?: "image/jpeg"
            val kind = when { mime.startsWith("image/") -> "photo"; mime.startsWith("video/") -> "video"; else -> throw IllegalArgumentException("Stories support photos and videos.") }
            var fileName = "story"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) fileName = c.getString(0) ?: fileName }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("Can't read selected media.")
            val maxBytes = if (kind == "photo") 10L * 1024L * 1024L else 25L * 1024L * 1024L
            if (bytes.size.toLong() > maxBytes) throw IllegalArgumentException("This ${kind} exceeds the ${if (kind == "photo") "10 MB" else "25 MB"} limit.")
            var duration: Long? = null
            if (kind == "video") {
                val retriever = MediaMetadataRetriever()
                runCatching { retriever.setDataSource(getApplication<Application>(), uri); duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() }
                runCatching { retriever.release() }
            }
            if (kind == "video" && (duration == null || duration!! <= 0L || duration!! > 180_000L)) {
                throw IllegalArgumentException("Story videos must be 3 minutes or shorter and have a readable duration.")
            }
            isLoading = true
            val mediaId = uploadRawMedia(bytes, kind, mime, fileName, duration)
            val body = JsonObject().apply {
                addProperty("mediaId", mediaId)
                addProperty("caption", "")
                addProperty("audience", "contacts")
                addProperty("expiresInSeconds", 86400)
            }
            network.requestRaw("POST", "/api/stories", body.toString())
            loadStoriesInternal()
            notice = "Your story is live."
        } catch (e: Exception) { error = e.message ?: "Couldn't publish your story." }
        finally { isLoading = false }
    }

    fun loadSocialFeed() = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            val raw = network.requestRaw("GET", "/api/feed?limit=20")
            socialPosts = gson.fromJson(raw, FeedResponse::class.java).posts
        } catch (e: Exception) { error = e.message ?: "Couldn't load your feed." }
    }

    fun createSocialPost(bodyText: String) = viewModelScope.launch {
        val clean = bodyText.trim()
        if (clean.isBlank()) { error = "Write something before publishing."; return@launch }
        if (isPreview) { notice = "Preview posts aren't published to the server."; return@launch }
        try {
            val body = JsonObject().apply { addProperty("body", clean); addProperty("visibility", "public") }
            network.requestRaw("POST", "/api/posts", body.toString())
            loadSocialFeed()
            notice = "Your post is published."
        } catch (e: Exception) { error = e.message ?: "Couldn't publish your post." }
    }

    fun togglePostLike(post: SocialPost) = viewModelScope.launch {
        if (isPreview) {
            socialPosts = socialPosts.map { if (it.id == post.id) it.copy(liked = !it.liked, likesCount = (it.likesCount + if (it.liked) -1 else 1).coerceAtLeast(0)) else it }
            return@launch
        }
        try {
            val raw = network.requestRaw("POST", "/api/posts/${post.id}/like")
            val result = JsonParser.parseString(raw).asJsonObject
            val liked = result.get("liked")?.asBoolean ?: !post.liked
            val count = result.get("likesCount")?.asInt ?: post.likesCount
            socialPosts = socialPosts.map { if (it.id == post.id) it.copy(liked = liked, likesCount = count) else it }
        } catch (e: Exception) { error = e.message ?: "Couldn't update like." }
    }

    fun addPostComment(post: SocialPost, text: String) = viewModelScope.launch {
        if (text.isBlank()) return@launch
        if (isPreview) { notice = "Preview comments stay local."; return@launch }
        try {
            val body = JsonObject().apply { addProperty("body", text.trim()) }
            network.requestRaw("POST", "/api/posts/${post.id}/comments", body.toString())
            socialPosts = socialPosts.map { if (it.id == post.id) it.copy(commentsCount = it.commentsCount + 1) else it }
            notice = "Comment added."
        } catch (e: Exception) { error = e.message ?: "Couldn't add comment." }
    }

    /* ---------------------------------------------------------- Calls */

    fun loadCalls() = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            callsActive = gson.fromJson(network.requestRaw("GET", "/api/calls/active"), CallsResponse::class.java).calls
            callsScheduled = gson.fromJson(network.requestRaw("GET", "/api/calls/scheduled"), CallsResponse::class.java).calls
            callsHistory = gson.fromJson(network.requestRaw("GET", "/api/calls/history"), CallsResponse::class.java).calls
        } catch (e: Exception) { error = e.message ?: "Couldn't load calls." }
    }

    fun startCall(chatId: String, kind: String) = viewModelScope.launch {
        if (isPreview) { notice = "Connect to FChaT to start a real call."; return@launch }
        try {
            endCallSilently()
            val body = JsonObject().apply { addProperty("chatId", chatId); addProperty("kind", kind); addProperty("e2ee", true) }
            val raw = network.requestRaw("POST", "/api/calls", body.toString())
            val call = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("call"), CallInfo::class.java)
            network.requestRaw("POST", "/api/calls/${call.id}/join", "{}")
            val chat = chats.firstOrNull { it.id == chatId }
            callPeerId = chat?.peer?.id ?: call.calleeId
            callIsInitiator = true
            activeCall = call
            callVideo = kind == "video"
            callMuted = false
            callConnected = false
            callStartedAt = System.currentTimeMillis()
            callStatusText = "Calling…"
            startCallEngine(kind)
            loadCalls()
        } catch (e: Exception) { error = readableError(e) }
    }

    /* ---------------------------------------------------------- Search / discover */

    fun searchAll(query: String) = viewModelScope.launch {
        val clean = query.trim()
        if (clean.isBlank()) { globalSearchChats = emptyList(); globalSearchMessages = emptyList(); return@launch }
        if (isPreview) {
            globalSearchChats = chats.filter { it.name.contains(clean, true) || it.lastMessage.orEmpty().contains(clean, true) }
            globalSearchMessages = emptyList()
            return@launch
        }
        try {
            val raw = network.requestRaw("GET", "/api/search?q=${Uri.encode(clean)}")
            val result = gson.fromJson(raw, GlobalSearchResponse::class.java)
            globalSearchChats = result.chats
            globalSearchMessages = result.messages
        } catch (e: Exception) { error = e.message ?: "Search failed." }
    }

    fun openSearchResult(result: SearchMessage) = viewModelScope.launch {
        val chat = chats.firstOrNull { it.id == result.chatId }
            ?: Chat(id = result.chatId, kind = result.chatKind, name = result.chatName)
        openChat(chat)
    }

    fun searchDiscover(query: String = "") = viewModelScope.launch {
        if (isPreview) { discoverItems = emptyList(); return@launch }
        try {
            val path = if (query.isBlank()) "/api/discover" else "/api/discover?q=${Uri.encode(query.trim())}"
            discoverItems = gson.fromJson(network.requestRaw("GET", path), DiscoverResponse::class.java).items
        } catch (e: Exception) { error = e.message ?: "Couldn't load public communities." }
    }

    fun joinDiscover(item: DiscoverItem) = viewModelScope.launch {
        if (isPreview) { notice = "Join public communities when connected to your account."; return@launch }
        try {
            network.requestRaw("POST", "/api/chats/${item.id}/join")
            loadChatsInternal()
            searchDiscover()
            notice = "Joined ${item.name}."
        } catch (e: Exception) { error = e.message ?: "Couldn't join this community." }
    }

    fun searchPeople(query: String) = viewModelScope.launch {
        val clean = query.trim().removePrefix("@")
        if (clean.isBlank()) { userSearchResults = emptyList(); return@launch }
        if (isPreview) {
            userSearchResults = listOf(
                UserSearchItem("sara", "Sara", "sara", isContact = true),
                UserSearchItem("alex", "Alex Morgan", "alex_m")
            ).filter { it.username?.startsWith(clean, true) == true }
            return@launch
        }
        try {
            val encoded = java.net.URLEncoder.encode(clean, "UTF-8")
            val raw = network.requestRaw("GET", "/api/users/search?q=$encoded")
            userSearchResults = gson.fromJson(raw, UserSearchResponse::class.java).users
        } catch (e: Exception) { error = e.message ?: "Couldn't search for people." }
    }

    fun blockUser(userId: String) = viewModelScope.launch {
        if (isPreview) { notice = "Blocking is available when connected."; return@launch }
        try {
            val body = JsonObject().apply { addProperty("userId", userId) }
            network.requestRaw("POST", "/api/blocks", body.toString())
            userSearchResults = userSearchResults.filterNot { it.id == userId }
            blocks = gson.fromJson(network.requestRaw("GET", "/api/blocks"), BlocksResponse::class.java).blocks
            notice = "User blocked."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun unblockUser(userId: String) = viewModelScope.launch {
        if (isPreview) { notice = "Unblocking is available when connected."; return@launch }
        try {
            network.requestRaw("DELETE", "/api/blocks/$userId")
            blocks = blocks.filterNot { it.id == userId }
            notice = "User unblocked."
        } catch (e: Exception) { error = readableError(e) }
    }

    /* ---------------------------------------------------------- Profile / avatar */

    fun saveProfile(bio: String, emojiStatus: String) = viewModelScope.launch {
        if (isPreview) { user = user?.copy(bio = bio, emojiStatus = emojiStatus); notice = "Preview profile updated."; return@launch }
        isLoading = true; error = null
        try {
            val body = JsonObject().apply {
                addProperty("bio", bio.trim().takeIf { it.isNotBlank() })
                addProperty("emojiStatus", emojiStatus.trim().takeIf { it.isNotBlank() })
            }
            val raw = network.requestRaw("PATCH", "/api/profile", body.toString())
            user = gson.fromJson(raw, UserResponse::class.java).user
            cache.saveUser(user)
            notice = "Profile updated."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun updateUsername(username: String) = viewModelScope.launch {
        val clean = username.trim().removePrefix("@").lowercase()
        if (clean.isBlank()) { error = "Enter a username."; return@launch }
        if (isPreview) { user = user?.copy(username = clean); notice = "Preview username updated."; return@launch }
        isLoading = true; error = null
        try {
            val body = JsonObject().apply { addProperty("username", clean) }
            val raw = network.requestRaw("POST", "/api/auth/username", body.toString())
            user = gson.fromJson(raw, UserResponse::class.java).user
            cache.saveUser(user)
            notice = "Username updated."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun uploadAvatar(uri: Uri) = viewModelScope.launch {
        try {
            if (isPreview) {
                user = user?.copy(avatarUrl = uri.toString())
                notice = "Preview profile photo updated locally."
                return@launch
            }
            if (user?.displayName.isNullOrBlank()) throw IllegalStateException("Set your display name before uploading an avatar.")
            val resolver = getApplication<Application>().contentResolver
            val mime = resolver.getType(uri) ?: "image/jpeg"
            if (mime !in setOf("image/jpeg", "image/png", "image/webp")) throw IllegalArgumentException("Choose a JPEG, PNG or WebP image.")
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("Can't read selected image.")
            if (bytes.size > 5 * 1024 * 1024) throw IllegalArgumentException("Profile photos must be 5 MB or smaller.")
            isLoading = true
            val mediaId = uploadRawMedia(bytes, "avatar", mime, "avatar", null)
            val body = JsonObject().apply { addProperty("mediaId", mediaId) }
            network.requestRaw("POST", "/api/auth/avatar", body.toString())
            user = api.me().user
            cache.saveUser(user)
            loadChatsInternal()
            notice = "Profile photo updated."
        } catch (e: Exception) { error = e.message ?: "Couldn't update your profile photo." }
        finally { isLoading = false }
    }

    fun deleteAvatar() = viewModelScope.launch {
        if (isPreview) { user = user?.copy(avatarUrl = null); notice = "Preview profile photo removed."; return@launch }
        isLoading = true
        try {
            network.requestRaw("DELETE", "/api/auth/avatar")
            user = api.me().user
            cache.saveUser(user)
            loadChatsInternal()
            notice = "Profile photo removed."
        } catch (e: Exception) { error = e.message ?: "Couldn't remove your profile photo." }
        finally { isLoading = false }
    }

    /* ---------------------------------------------------------- Feature screens */

    fun openFeature(title: String) {
        selectedFeature = title
        screen = Screen.FEATURE
        tab = MainTab.EXPLORE
        loadFeature(title)
    }

    fun backToExplore() {
        selectedFeature = null
        screen = Screen.EXPLORE
        tab = MainTab.EXPLORE
    }

    private fun loadFeature(title: String) {
        if (isPreview) return
        viewModelScope.launch {
            featureLoading = true
            error = null
            try {
                when (title) {
                    "Account & Security" -> loadAccountInternal()
                    "People & Safety" -> { contacts = api.getContacts().contacts; loadBlocksInternal() }
                    "Chats, Groups & Channels" -> searchDiscover("")
                    "Media & Stickers" -> loadMediaInternal()
                    "Organization" -> folders = gson.fromJson(network.requestRaw("GET", "/api/folders"), FoldersResponse::class.java).folders
                    "Stories & Highlights" -> { loadStoriesInternal(); loadHighlightsInternal() }
                    "Social & Profiles" -> loadSocialFeedInternal()
                    "Voice & Video Calls" -> loadCallsInternal()
                    "Notes, Tasks & Events" -> loadProductivityInternal()
                    "Business Tools" -> loadBusinessInternal()
                    "Bots" -> bots = gson.fromJson(network.requestRaw("GET", "/api/bots"), BotsResponse::class.java).bots
                    "AI Assistant" -> {
                        aiStatus = gson.fromJson(network.requestRaw("GET", "/api/ai/status"), AiStatus::class.java)
                    }
                    "Privacy & Encryption" -> loadPrivacyInternal()
                }
            } catch (e: Exception) { error = readableError(e) }
            finally { featureLoading = false }
        }
    }

    private suspend fun loadAccountInternal() {
        sessions = gson.fromJson(network.requestRaw("GET", "/api/auth/sessions"), SessionsResponse::class.java).sessions
        securityEvents = gson.fromJson(network.requestRaw("GET", "/api/security/log"), SecurityLogResponse::class.java).events
    }

    private suspend fun loadBlocksInternal() {
        blocks = gson.fromJson(network.requestRaw("GET", "/api/blocks"), BlocksResponse::class.java).blocks
    }

    private suspend fun loadMediaInternal() {
        mediaUsage = gson.fromJson(network.requestRaw("GET", "/api/media/usage"), MediaUsage::class.java)
        stickerPacks = gson.fromJson(network.requestRaw("GET", "/api/sticker-packs/installed"), StickerPacksResponse::class.java).packs
    }

    private suspend fun loadHighlightsInternal() {
        highlights = gson.fromJson(network.requestRaw("GET", "/api/highlights"), HighlightsResponse::class.java).highlights
    }

    private suspend fun loadSocialFeedInternal() {
        socialPosts = gson.fromJson(network.requestRaw("GET", "/api/feed?limit=20"), FeedResponse::class.java).posts
    }

    private suspend fun loadCallsInternal() {
        callsActive = gson.fromJson(network.requestRaw("GET", "/api/calls/active"), CallsResponse::class.java).calls
        callsScheduled = gson.fromJson(network.requestRaw("GET", "/api/calls/scheduled"), CallsResponse::class.java).calls
        callsHistory = gson.fromJson(network.requestRaw("GET", "/api/calls/history"), CallsResponse::class.java).calls
    }

    private suspend fun loadProductivityInternal() {
        notes = gson.fromJson(network.requestRaw("GET", "/api/notes"), NotesResponse::class.java).notes
        taskLists = gson.fromJson(network.requestRaw("GET", "/api/lists"), ListsResponse::class.java).lists
        events = gson.fromJson(network.requestRaw("GET", "/api/events?upcoming=true"), EventsResponse::class.java).events
    }

    private suspend fun loadBusinessInternal() {
        autoReplies = gson.fromJson(network.requestRaw("GET", "/api/business/auto-replies"), AutoRepliesResponse::class.java).autoReplies
        businessLabels = gson.fromJson(network.requestRaw("GET", "/api/business/labels"), LabelsResponse::class.java).labels
    }

    private suspend fun loadPrivacyInternal() {
        privacy = gson.fromJson(network.requestRaw("GET", "/api/privacy"), PrivacyResponse::class.java).privacy
        e2eeStatus = gson.fromJson(network.requestRaw("GET", "/api/e2ee/status"), E2eeStatus::class.java)
    }

    fun revokeSession(id: String) = viewModelScope.launch {
        if (isPreview) { sessions = sessions.filterNot { it.id == id }; return@launch }
        try {
            network.requestRaw("DELETE", "/api/auth/sessions/$id")
            sessions = sessions.filterNot { it.id == id }
            notice = "Session signed out."
        } catch (e: Exception) { error = readableError(e) }
    }

    /* Notes */
    fun addNote(title: String, body: String) = viewModelScope.launch {
        if (title.isBlank() && body.isBlank()) { error = "Write a title or note text."; return@launch }
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty("title", title.trim()); addProperty("body", body.trim()); addProperty("pinned", false) }
            network.requestRaw("POST", "/api/notes", json.toString())
            notes = gson.fromJson(network.requestRaw("GET", "/api/notes"), NotesResponse::class.java).notes
            notice = "Note saved."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteNote(note: Note) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("DELETE", "/api/notes/${note.id}")
            notes = notes.filterNot { it.id == note.id }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun toggleNotePin(note: Note) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty("pinned", !note.pinned) }
            network.requestRaw("PATCH", "/api/notes/${note.id}", json.toString())
            notes = gson.fromJson(network.requestRaw("GET", "/api/notes"), NotesResponse::class.java).notes
        } catch (e: Exception) { error = readableError(e) }
    }

    /* Task lists */
    fun addTaskList(title: String) = viewModelScope.launch {
        if (title.trim().isBlank()) { error = "Enter a list title."; return@launch }
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty("title", title.trim()) }
            network.requestRaw("POST", "/api/lists", json.toString())
            taskLists = gson.fromJson(network.requestRaw("GET", "/api/lists"), ListsResponse::class.java).lists
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteTaskList(list: TaskList) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("DELETE", "/api/lists/${list.id}")
            taskLists = taskLists.filterNot { it.id == list.id }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun addTaskItem(list: TaskList, text: String) = viewModelScope.launch {
        if (text.trim().isBlank()) return@launch
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty("text", text.trim()) }
            network.requestRaw("POST", "/api/lists/${list.id}/items", json.toString())
            taskLists = gson.fromJson(network.requestRaw("GET", "/api/lists"), ListsResponse::class.java).lists
        } catch (e: Exception) { error = readableError(e) }
    }

    fun toggleTaskItem(list: TaskList, item: TaskItem) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty("done", !item.done) }
            network.requestRaw("PATCH", "/api/lists/${list.id}/items/${item.id}", json.toString())
            taskLists = gson.fromJson(network.requestRaw("GET", "/api/lists"), ListsResponse::class.java).lists
        } catch (e: Exception) { error = readableError(e) }
    }

    /* Events */
    fun addEvent(title: String, location: String) = viewModelScope.launch {
        if (title.trim().isBlank()) { error = "Enter an event title."; return@launch }
        if (isPreview) return@launch
        val startsAt = System.currentTimeMillis() + 3_600_000L
        try {
            val json = JsonObject().apply {
                addProperty("title", title.trim())
                addProperty("description", "")
                addProperty("location", location.trim())
                addProperty("startsAt", startsAt)
                addProperty("endsAt", startsAt + 3_600_000L)
            }
            network.requestRaw("POST", "/api/events", json.toString())
            events = gson.fromJson(network.requestRaw("GET", "/api/events?upcoming=true"), EventsResponse::class.java).events
            notice = "Event added."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteEvent(event: EventInfo) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("DELETE", "/api/events/${event.id}")
            events = events.filterNot { it.id == event.id }
        } catch (e: Exception) { error = readableError(e) }
    }

    /* Business */
    fun addAutoReply(keyword: String, reply: String) = viewModelScope.launch {
        if (keyword.trim().isBlank() || reply.trim().isBlank()) { error = "Enter a keyword and a reply."; return@launch }
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty("keyword", keyword.trim()); addProperty("reply", reply.trim()) }
            network.requestRaw("POST", "/api/business/auto-replies", json.toString())
            autoReplies = gson.fromJson(network.requestRaw("GET", "/api/business/auto-replies"), AutoRepliesResponse::class.java).autoReplies
            notice = "Auto reply added."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteAutoReply(reply: AutoReplyInfo) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("DELETE", "/api/business/auto-replies/${reply.id}")
            autoReplies = autoReplies.filterNot { it.id == reply.id }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun addBusinessLabel(name: String) = viewModelScope.launch {
        if (name.trim().isBlank()) { error = "Enter a label name."; return@launch }
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty("name", name.trim()) }
            network.requestRaw("POST", "/api/business/labels", json.toString())
            businessLabels = gson.fromJson(network.requestRaw("GET", "/api/business/labels"), LabelsResponse::class.java).labels
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteBusinessLabel(label: BusinessLabel) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("DELETE", "/api/business/labels/${label.id}")
            businessLabels = businessLabels.filterNot { it.id == label.id }
        } catch (e: Exception) { error = readableError(e) }
    }

    /* Bots */
    fun createBot(name: String, username: String, description: String) = viewModelScope.launch {
        val cleanName = name.trim()
        val cleanUser = username.trim().removePrefix("@").lowercase()
        if (cleanName.isBlank()) { error = "Enter a bot name."; return@launch }
        if (!Regex("^[a-z][a-z0-9_]{2,31}$").matches(cleanUser)) { error = "Username: 3–32 chars, start with a letter, use a–z, 0–9 and _."; return@launch }
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply {
                addProperty("name", cleanName)
                addProperty("username", cleanUser)
                addProperty("description", description.trim())
                addProperty("about", "")
                add("commands", JsonArray())
            }
            val raw = network.requestRaw("POST", "/api/bots", json.toString())
            val created = gson.fromJson(raw, BotCreateResponse::class.java)
            bots = gson.fromJson(network.requestRaw("GET", "/api/bots"), BotsResponse::class.java).bots
            notice = if (!created.token.isNullOrBlank()) "Bot created. Token (shown once): ${created.token}" else "Bot created."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteBot(bot: BotInfo) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("DELETE", "/api/bots/${bot.id}")
            bots = bots.filterNot { it.id == bot.id }
        } catch (e: Exception) { error = readableError(e) }
    }

    /* Folders */
    fun createFolder(name: String) = viewModelScope.launch {
        if (name.trim().isBlank()) { error = "Enter a folder name."; return@launch }
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty("name", name.trim()); addProperty("icon", "📁"); add("includeRule", JsonObject()) }
            network.requestRaw("POST", "/api/folders", json.toString())
            folders = gson.fromJson(network.requestRaw("GET", "/api/folders"), FoldersResponse::class.java).folders
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteFolder(folder: FolderInfo) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("DELETE", "/api/folders/${folder.id}")
            folders = folders.filterNot { it.id == folder.id }
        } catch (e: Exception) { error = readableError(e) }
    }

    /* AI */
    fun askAi(prompt: String) = viewModelScope.launch {
        val clean = prompt.trim()
        if (clean.isBlank() || aiBusy) return@launch
        if (isPreview) { notice = "AI Assistant needs a connected account."; return@launch }
        aiBusy = true; error = null
        try {
            val json = JsonObject().apply { addProperty("prompt", clean) }
            val answer = gson.fromJson(network.requestRaw("POST", "/api/ai/assistant", json.toString()), AiAnswer::class.java).answer
            aiTurns = aiTurns + AiTurn(clean, answer)
        } catch (e: Exception) { error = readableError(e) }
        finally { aiBusy = false }
    }

    /* Privacy */
    fun updatePrivacyBool(key: String, value: Boolean) = viewModelScope.launch {
        if (isPreview) { privacy = privacy?.copy(readReceipts = if (key == "readReceipts") value else privacy?.readReceipts ?: true); return@launch }
        try {
            val json = JsonObject().apply { addProperty(key, value) }
            privacy = gson.fromJson(network.requestRaw("PATCH", "/api/privacy", json.toString()), PrivacyResponse::class.java).privacy
        } catch (e: Exception) { error = readableError(e) }
    }

    fun updatePrivacyChoice(key: String, value: String) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty(key, value) }
            privacy = gson.fromJson(network.requestRaw("PATCH", "/api/privacy", json.toString()), PrivacyResponse::class.java).privacy
            e2eeStatus = gson.fromJson(network.requestRaw("GET", "/api/e2ee/status"), E2eeStatus::class.java)
        } catch (e: Exception) { error = readableError(e) }
    }

    fun setPrivateMode(enabled: Boolean) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            val json = JsonObject().apply { addProperty("enabled", enabled) }
            privacy = gson.fromJson(network.requestRaw("POST", "/api/privacy/private-mode", json.toString()), PrivacyResponse::class.java).privacy
            e2eeStatus = gson.fromJson(network.requestRaw("GET", "/api/e2ee/status"), E2eeStatus::class.java)
            notice = if (enabled) "Private mode is on." else "Private mode is off."
        } catch (e: Exception) { error = readableError(e) }
    }

    /* ---------------------------------------------------------- Realtime */

    private fun connectSocket() {
        if (isPreview || user?.displayName.isNullOrBlank()) return
        socket?.cancel()
        socket = network.openRealtime(object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                isConnected = true
                reconnectDelayMs = 1_000L
                reconnectJob?.cancel()
                viewModelScope.launch {
                    runCatching { registerE2eeKey() }
                    if (privacy == null) runCatching { loadPrivacyInternal() }
                    refreshAfterReconnect()
                }
            }
            override fun onMessage(webSocket: WebSocket, text: String) { handleSocketEvent(text) }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                isConnected = false
                if (code == 4001) viewModelScope.launch { logout() }
                else { if (code != 1000) isOffline = true; scheduleReconnect() }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                isConnected = false
                if (user != null) isOffline = true
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (isPreview || tokenStore.token().isNullOrBlank() || reconnectJob?.isActive == true) return
        reconnectJob = viewModelScope.launch {
            delay(reconnectDelayMs)
            reconnectJob = null
            reconnectDelayMs = min(reconnectDelayMs * 2, 30_000L)
            // Without saved data the app may still be on the login screen. Try the saved session again.
            if (user == null && screen == Screen.EMAIL) restoreSession() else connectSocket()
        }
    }

    private suspend fun refreshAfterReconnect() {
        runCatching {
            val fresh = api.me().user
            user = fresh
            cache.saveUser(fresh)
        }
        runCatching { loadChatsInternal() }
        runCatching { flushPendingSends() }
        val open = selectedChat ?: return
        runCatching {
            val page = api.getMessages(open.id, 50)
            selectedChat = page.chat ?: open
            val locals = messages.filter { it.id.startsWith("local-") }
            val hydrated = hydrateMessages(page.messages)
            val serverIds = hydrated.mapTo(mutableSetOf()) { it.id }
            messages = (hydrated + locals.filterNot { it.id.removePrefix("local-") in serverIds }).sortedBy { it.createdAt }
            hasMoreMessages = page.hasMore
            isOffline = false
            rememberMessages()
        }
    }

    private fun handleSocketEvent(raw: String) {
        runCatching {
            val json = JsonParser.parseString(raw).asJsonObject
            when (json.get("type")?.asString) {
                "message.new" -> {
                    val incoming = hydrateMessage(gson.fromJson(json.getAsJsonObject("message"), Message::class.java))
                    if (selectedChat?.id == incoming.chatId && messages.none { it.id == incoming.id }) {
                        messages = (messages.filterNot { it.clientId != null && it.clientId == incoming.clientId } + incoming).sortedBy { it.createdAt }
                        rememberMessages()
                        viewModelScope.launch { runCatching { api.markRead(incoming.chatId) } }
                        viewModelScope.launch { runCatching { loadSmartRepliesInternal(incoming.chatId) } }
                    } else {
                        cache.saveMessages(incoming.chatId, cache.messages(incoming.chatId).filterNot { it.id == incoming.id } + incoming)
                    }
                    viewModelScope.launch { runCatching { loadChatsInternal() } }
                }
                "message.updated", "poll.updated" -> {
                    val updated = hydrateMessage(gson.fromJson(json.getAsJsonObject("message"), Message::class.java))
                    if (selectedChat?.id == updated.chatId) { messages = messages.map { if (it.id == updated.id) updated else it }; rememberMessages() }
                    else cache.saveMessages(updated.chatId, cache.messages(updated.chatId).map { if (it.id == updated.id) updated else it })
                }
                "message.deleted" -> {
                    val chatId = json.get("chatId")?.asString
                    val messageId = json.get("messageId")?.asString
                    if (selectedChat?.id == chatId) {
                        messages = messages.map {
                            if (it.id == messageId) it.copy(body = "", deletedAt = System.currentTimeMillis(), media = null) else it
                        }
                        rememberMessages()
                    } else if (chatId != null && messageId != null) {
                        cache.saveMessages(chatId, cache.messages(chatId).map {
                            if (it.id == messageId) it.copy(body = "", deletedAt = System.currentTimeMillis(), media = null) else it
                        })
                    }
                }
                "chat.refresh" -> viewModelScope.launch { refreshAfterReconnect() }
                "chat.read" -> {
                    val chatId = json.get("chatId")?.asString
                    val peerId = json.get("userId")?.asString
                    val lastReadAt = json.get("lastReadAt")?.asLong
                    if (chatId == selectedChat?.id && peerId == selectedChat?.peer?.id && lastReadAt != null) {
                        selectedChat = selectedChat?.copy(peer = selectedChat?.peer?.copy(lastReadAt = lastReadAt))
                    }
                }
                "typing" -> {
                    val chatId = json.get("chatId")?.asString
                    if (chatId == selectedChat?.id) {
                        typingLabel = json.get("displayName")?.asString ?: "Someone"
                        typingClearJob?.cancel()
                        typingClearJob = viewModelScope.launch {
                            delay(5_000L)
                            typingLabel = null
                        }
                    }
                }
                "presence" -> {
                    val peerId = json.get("userId")?.asString
                    val online = json.get("online")?.asBoolean ?: false
                    val lastSeenAt = json.get("lastSeenAt")?.asLong
                    if (peerId != null) {
                        chats = chats.map { chat ->
                            if (chat.peer?.id == peerId) chat.copy(peer = chat.peer.copy(lastSeenAt = lastSeenAt ?: if (online) System.currentTimeMillis() else chat.peer.lastSeenAt)) else chat
                        }
                        if (selectedChat?.peer?.id == peerId) {
                            selectedChat = selectedChat?.copy(peer = selectedChat?.peer?.copy(lastSeenAt = lastSeenAt ?: if (online) System.currentTimeMillis() else selectedChat?.peer?.lastSeenAt))
                            isPeerOnline = online
                        }
                    }
                }
                "mention" -> {
                    val msg = json.getAsJsonObject("message")?.let { hydrateMessage(gson.fromJson(it, Message::class.java)) }
                    notice = "${msg?.senderName ?: "Someone"} mentioned you."
                    viewModelScope.launch { runCatching { loadChatsInternal() } }
                }
                "join.request" -> notice = "${json.get("displayName")?.asString ?: "A user"} asked to join a chat."
                "join.request.decided" -> notice = if (json.get("approved")?.asBoolean == true) "Your join request was approved." else "Your join request was declined."
                "member.joined" -> viewModelScope.launch { runCatching { refreshAfterReconnect() } }
                "member.restricted" -> notice = "You are restricted in this chat."
                "topic.updated" -> viewModelScope.launch {
                    val chatId = selectedChat?.id
                    if (chatId != null && chatId == json.get("chatId")?.asString) {
                        val page = api.getMessages(chatId, 50)
                        messages = hydrateMessages(page.messages)
                        rememberMessages()
                    }
                }
                "story.view", "story.reaction" -> viewModelScope.launch { runCatching { loadStoriesInternal() } }
                "security.login" -> notice = "New sign-in: ${json.get("userAgent")?.asString ?: "a device"}."
                "reminder" -> notice = "A message reminder is due."
                "call.incoming" -> {
                    val call = parseCall(json)
                    if (call != null && call.status == "active" && call.creatorId != user?.id && activeCall == null) {
                        incomingCall = call
                        notice = "Incoming ${call.kind} call."
                    }
                    viewModelScope.launch { runCatching { loadCallsInternal() } }
                }
                "call.scheduled", "call.cancelled" -> viewModelScope.launch { runCatching { loadCallsInternal() } }
                "call.joined" -> {
                    val call = parseCall(json)
                    if (call != null && call.id == activeCall?.id) {
                        activeCall = call
                        val joined = json.get("userId")?.asString
                        if (joined != null && joined != user?.id) {
                            callPeerId = joined
                            if (callIsInitiator) {
                                callStatusText = "Connecting…"
                                callManager?.startOffer()
                            }
                        }
                    }
                    viewModelScope.launch { runCatching { loadCallsInternal() } }
                }
                "call.state", "call.left" -> {
                    val call = parseCall(json)
                    if (call != null && call.id == activeCall?.id) activeCall = call
                    viewModelScope.launch { runCatching { loadCallsInternal() } }
                }
                "call.ended" -> {
                    val id = json.get("callId")?.asString
                    if (incomingCall?.id == id) incomingCall = null
                    if (activeCall?.id == id) { finishCall(); notice = "Call ended." }
                    viewModelScope.launch { runCatching { loadCallsInternal() } }
                }
                "call.signal" -> {
                    val callId = json.get("callId")?.asString
                    val payload = json.getAsJsonObject("payload")
                    if (callId != null && callId == activeCall?.id && payload != null) callManager?.handleSignal(payload)
                }
                "bot.callback.answer" -> notice = json.get("text")?.asString?.takeIf { it.isNotBlank() } ?: "The bot answered."
            }
        }
    }

    /* ---------------------------------------------------------- E2EE */

    fun isChatEncrypted(chat: Chat): Boolean =
        chat.kind == "direct" && (chat.id in e2eeChatIds || privacy?.e2eeDefault == true)

    fun toggleChatEncryption(chat: Chat) {
        val next = if (chat.id in e2eeChatIds) e2eeChatIds - chat.id else e2eeChatIds + chat.id
        e2eeChatIds = next
        cache.e2eeChats = next
        notice = if (chat.id in next) "Encryption is on for this chat." else "Encryption is off for this chat."
    }

    private fun hydrateMessage(message: Message): Message {
        val payload = message.e2ee
        if (payload == null || payload.isJsonNull) return message
        val plain = CryptoManager.decrypt(getApplication(), payload) ?: return message
        return message.copy(body = plain)
    }

    private fun hydrateMessages(list: List<Message>): List<Message> = list.map { hydrateMessage(it) }

    private suspend fun registerE2eeKey() {
        if (e2eeKeyRegistered || isPreview) return
        val body = JsonObject().apply {
            addProperty("deviceId", CryptoManager.deviceId(getApplication()))
            addProperty("label", "Android phone")
            addProperty("publicKey", CryptoManager.publicKey(getApplication()))
            CryptoManager.encryptedPrivateBackup(getApplication())?.let { addProperty("encryptedPrivateKey", it) }
        }
        network.requestRaw("PUT", "/api/e2ee/keys", body.toString())
        e2eeKeyRegistered = true
    }

    private suspend fun buildEncryptedPayload(chat: Chat, plaintext: String): com.google.gson.JsonElement? {
        val peerId = chat.peer?.id ?: return null
        return runCatching {
            registerE2eeKey()
            val own = gson.fromJson(network.requestRaw("GET", "/api/e2ee/keys"), E2eeKeysResponse::class.java).keys
            val peer = gson.fromJson(network.requestRaw("GET", "/api/e2ee/keys/user/$peerId"), E2eeKeysResponse::class.java).keys
            if (peer.none { it.publicKey.isNotBlank() }) return@runCatching null
            val myDevice = CryptoManager.deviceId(getApplication())
            val recipients = (own + peer).filter { it.publicKey.isNotBlank() }
                .map { it.deviceId to it.publicKey }.distinctBy { it.first }.toMutableList()
            if (recipients.none { it.first == myDevice }) recipients.add(myDevice to CryptoManager.publicKey(getApplication()))
            val cipher = CryptoManager.encrypt(getApplication(), plaintext, recipients) ?: return@runCatching null
            CryptoManager.wrapEnvelope(cipher)
        }.getOrNull()
    }

    /* ---------------------------------------------------------- Drafts / scheduled / quick replies */

    private suspend fun loadDraftInternal(chatId: String) {
        val response = gson.fromJson(network.requestRaw("GET", "/api/chats/$chatId/draft"), DraftResponse::class.java)
        val server = response.draft?.body.orEmpty()
        val local = cache.draft(chatId)
        if (selectedChat?.id == chatId) {
            draft = if (local.isNotBlank()) local else server
            if (local.isNotBlank() && local != server) runCatching { saveDraftFor(chatId, local) }
        }
    }

    fun onDraftChange(text: String) {
        draft = text.take(2000)
        sendTypingIndicator()
        if (isPreview) return
        selectedChat?.let { cache.saveDraft(it.id, draft) }
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            delay(700L)
            runCatching { saveDraftNow() }
        }
    }

    /** Saves the draft on the phone first, then on the server when the network is there. */
    private suspend fun saveDraftFor(chatId: String, text: String) {
        cache.saveDraft(chatId, text)
        if (text.isBlank()) {
            runCatching { network.requestRaw("DELETE", "/api/chats/$chatId/draft") }
        } else {
            val body = JsonObject().apply {
                addProperty("body", text)
                val reply = replyingTo?.id
                if (reply != null) addProperty("replyToId", reply) else add("replyToId", com.google.gson.JsonNull.INSTANCE)
            }
            runCatching { network.requestRaw("PUT", "/api/chats/$chatId/draft", body.toString()) }
        }
    }

    private suspend fun saveDraftNow() {
        val chat = selectedChat ?: return
        if (isPreview) return
        saveDraftFor(chat.id, draft)
    }

    private suspend fun loadScheduledInternal(chatId: String) {
        scheduledMessages = gson.fromJson(network.requestRaw("GET", "/api/chats/$chatId/scheduled"), ScheduledResponse::class.java).scheduled
    }

    fun scheduleMessage(text: String, minutesFromNow: Int) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        if (text.isBlank()) { error = "Type a message first."; return@launch }
        if (isPreview) { notice = "Scheduling works when connected."; return@launch }
        try {
            val body = JsonObject().apply {
                addProperty("kind", "text")
                addProperty("body", text.trim())
                addProperty("clientId", UUID.randomUUID().toString())
                addProperty("silent", false)
                addProperty("scheduledFor", System.currentTimeMillis() + minutesFromNow * 60_000L)
            }
            network.requestRaw("POST", "/api/chats/${chat.id}/scheduled", body.toString())
            draft = ""
            draftSaveJob?.cancel()
            runCatching { saveDraftNow() }
            runCatching { loadScheduledInternal(chat.id) }
            notice = "Message scheduled."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun cancelScheduled(item: ScheduledInfo) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("DELETE", "/api/scheduled/${item.id}")
            selectedChat?.let { runCatching { loadScheduledInternal(it.id) } }
            notice = "Scheduled message cancelled."
        } catch (e: Exception) { error = readableError(e) }
    }

    private suspend fun loadQuickRepliesInternal() {
        if (isPreview) return
        quickReplies = gson.fromJson(network.requestRaw("GET", "/api/quick-replies"), QuickRepliesResponse::class.java).quickReplies
    }

    fun addQuickReply(title: String, body: String) = viewModelScope.launch {
        if (title.isBlank() || body.isBlank()) { error = "Add a title and text."; return@launch }
        if (isPreview) { notice = "Quick replies work when connected."; return@launch }
        try {
            network.requestRaw("POST", "/api/quick-replies", JsonObject().apply { addProperty("title", title.trim()); addProperty("body", body.trim()) }.toString())
            runCatching { loadQuickRepliesInternal() }
            notice = "Quick reply saved."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun deleteQuickReply(item: QuickReply) = viewModelScope.launch {
        if (isPreview) return@launch
        try {
            network.requestRaw("DELETE", "/api/quick-replies/${item.id}")
            runCatching { loadQuickRepliesInternal() }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun useQuickReply(item: QuickReply) { draft = item.body }

    /* ---------------------------------------------------------- Chat search / members / media */

    fun searchInChat(query: String) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        val clean = query.trim()
        if (clean.isBlank()) { chatSearchResults = emptyList(); return@launch }
        if (isPreview) { chatSearchResults = emptyList(); return@launch }
        try {
            chatSearchResults = gson.fromJson(
                network.requestRaw("GET", "/api/messages/search?chatId=${chat.id}&q=${Uri.encode(clean)}&limit=50"),
                SearchResponse::class.java
            ).messages
        } catch (e: Exception) { error = readableError(e) }
    }

    private suspend fun loadChatMembersInternal(chatId: String) {
        chatMembers = gson.fromJson(network.requestRaw("GET", "/api/chats/$chatId/members"), MembersResponse::class.java).members
    }

    fun refreshChatMembers() = viewModelScope.launch { selectedChat?.let { runCatching { loadChatMembersInternal(it.id) } } }

    fun addChatMember(userId: String) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        try {
            network.requestRaw("POST", "/api/chats/${chat.id}/members", JsonObject().apply { addProperty("userId", userId) }.toString())
            runCatching { loadChatMembersInternal(chat.id) }
            runCatching { loadChatsInternal() }
            notice = "Member added."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun removeChatMember(userId: String) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        try {
            network.requestRaw("DELETE", "/api/chats/${chat.id}/members/$userId")
            runCatching { loadChatMembersInternal(chat.id) }
            notice = "Member removed."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun setChatMemberRole(userId: String, role: String) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        try {
            network.requestRaw("PATCH", "/api/chats/${chat.id}/members/$userId", JsonObject().apply { addProperty("role", role) }.toString())
            runCatching { loadChatMembersInternal(chat.id) }
            notice = if (role == "admin") "Member is now an admin." else "Admin rights removed."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun leaveChat(chat: Chat) = viewModelScope.launch {
        if (isPreview) { notice = "Leave works when connected."; return@launch }
        try {
            network.requestRaw("POST", "/api/chats/${chat.id}/leave", "{}")
            backToChats()
            runCatching { loadChatsInternal() }
            notice = "You left the chat."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun loadJoinRequests() = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        if (isPreview) return@launch
        runCatching {
            joinRequests = gson.fromJson(network.requestRaw("GET", "/api/chats/${chat.id}/join-requests"), JoinRequestsResponse::class.java).requests
        }
    }

    fun decideJoinRequest(request: JoinRequestItem, approve: Boolean) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        try {
            network.requestRaw("POST", "/api/chats/${chat.id}/join-requests/${request.id}", JsonObject().apply { addProperty("approve", approve) }.toString())
            runCatching { loadJoinRequests() }
            runCatching { loadChatMembersInternal(chat.id) }
            notice = if (approve) "Join request approved." else "Join request declined."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun createInviteLink() = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        if (isPreview) { notice = "Invite links work when connected."; return@launch }
        try {
            val raw = network.requestRaw("POST", "/api/chats/${chat.id}/invites", "{}")
            inviteCode = gson.fromJson(raw, InviteResponse::class.java).invite?.code
            if (inviteCode.isNullOrBlank()) error = "Could not create an invite link." else notice = "Invite link created."
        } catch (e: Exception) { error = readableError(e) }
    }

    fun loadChatMedia() = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        if (isPreview) return@launch
        runCatching {
            chatMediaItems = gson.fromJson(
                network.requestRaw("GET", "/api/chats/${chat.id}/media?type=media&limit=60"),
                ChatMediaResponse::class.java
            ).items.filter { it.media?.url != null }
        }
    }

    /* ---------------------------------------------------------- Stickers */

    fun loadStickers(force: Boolean = false) = viewModelScope.launch {
        if (isPreview || (stickerDetailsLoaded && !force)) return@launch
        runCatching {
            val packs = gson.fromJson(network.requestRaw("GET", "/api/sticker-packs/installed"), StickerPacksResponse::class.java).packs
            val items = mutableListOf<StickerItem>()
            packs.take(12).forEach { pack ->
                runCatching {
                    val detail = gson.fromJson(network.requestRaw("GET", "/api/sticker-packs/${pack.id}"), StickerPackDetailResponse::class.java).pack
                    detail?.stickers?.let { items.addAll(it) }
                }
            }
            stickers = items
            stickerDetailsLoaded = true
        }
    }

    fun sendSticker(sticker: StickerItem) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        val media = sticker.media ?: return@launch
        if (isPreview) { notice = "Stickers work when connected."; return@launch }
        val clientId = UUID.randomUUID().toString()
        try {
            val response = api.sendMessage(chat.id, MessageSendRequest("", clientId, kind = "sticker", mediaId = media.id))
            messages = (messages + response.message).sortedBy { it.createdAt }
            rememberMessages()
            runCatching { loadChatsInternal() }
        } catch (e: Exception) { error = readableError(e) }
    }

    /* ---------------------------------------------------------- AI in chat */

    private suspend fun loadSmartRepliesInternal(chatId: String) {
        if (isPreview) return
        runCatching {
            smartReplies = gson.fromJson(
                network.requestRaw("POST", "/api/ai/smart-replies", JsonObject().apply { addProperty("chatId", chatId); addProperty("count", 3) }.toString()),
                SmartRepliesResponse::class.java
            ).replies
        }
    }

    fun refreshSmartReplies() = viewModelScope.launch { selectedChat?.let { loadSmartRepliesInternal(it.id) } }

    fun clearSmartReplies() { smartReplies = emptyList() }

    fun transcribeMessage(message: Message) = viewModelScope.launch {
        val mediaId = message.media?.id ?: return@launch
        if (transcripts.containsKey(message.id)) return@launch
        if (isPreview) { notice = "Transcription works when connected."; return@launch }
        try {
            val raw = network.requestRaw("POST", "/api/ai/transcribe", JsonObject().apply { addProperty("mediaId", mediaId) }.toString())
            val text = gson.fromJson(raw, TranscribeResponse::class.java).text
            if (text.isNullOrBlank()) error = "No speech was found." else transcripts = transcripts + (message.id to text)
        } catch (e: Exception) { error = readableError(e) }
    }

    fun translateMessage(message: Message, targetLang: String) = viewModelScope.launch {
        if (isPreview) { notice = "Translation works when connected."; return@launch }
        try {
            val body = JsonObject().apply {
                addProperty("targetLang", targetLang)
                if (message.kind == "text" && message.body.isNotBlank()) addProperty("text", message.body) else addProperty("messageId", message.id)
            }
            val raw = network.requestRaw("POST", "/api/ai/translate", body.toString())
            val text = gson.fromJson(raw, AiTextResponse::class.java).translation
            if (text.isNullOrBlank()) error = "Could not translate this message." else { aiOutputTitle = "Translation"; aiOutputText = text }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun summarizeChat() = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        if (isPreview) { notice = "Summary works when connected."; return@launch }
        try {
            val raw = network.requestRaw("POST", "/api/ai/summarize", JsonObject().apply { addProperty("chatId", chat.id); addProperty("limit", 100) }.toString())
            val text = gson.fromJson(raw, AiTextResponse::class.java).summary
            if (text.isNullOrBlank()) error = "Could not summarize this chat." else { aiOutputTitle = "Chat summary"; aiOutputText = text }
        } catch (e: Exception) { error = readableError(e) }
    }

    fun closeAiOutput() { aiOutputTitle = null; aiOutputText = null }

    /* ---------------------------------------------------------- Media viewer / save */

    fun openViewer(url: String?) { viewerUrl = url }
    fun closeViewer() { viewerUrl = null }

    fun saveMedia(url: String, name: String) = viewModelScope.launch {
        try {
            val bytes = network.downloadBytes(url)
            val safeName = name.ifBlank { "fchat-${System.currentTimeMillis()}.jpg" }
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, if (safeName.endsWith(".png", true)) "image/png" else "image/jpeg")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/FChaT")
                }
                val uri = getApplication<Application>().contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create the file.")
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("Could not write the file.")
            } else {
                val dir = getApplication<Application>().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: getApplication<Application>().filesDir
                dir.mkdirs()
                File(dir, safeName).writeBytes(bytes)
            }
            notice = "Saved to Downloads/FChaT."
        } catch (e: Exception) { error = e.message ?: "Could not save this file." }
    }

    /* ---------------------------------------------------------- Calls */

    private fun parseCall(json: JsonObject): CallInfo? =
        runCatching { gson.fromJson(json.getAsJsonObject("call"), CallInfo::class.java) }.getOrNull()

    private fun startCallEngine(kind: String) {
        runCatching { callManager?.close() }
        val manager = CallManager(
            getApplication(),
            onSignal = { payload -> sendCallSignal(payload) },
            onConnected = {
                viewModelScope.launch {
                    callConnected = true
                    callStatusText = "Connected"
                }
            }
        )
        callManager = manager
        manager.start(kind, initiator = false)
    }

    private fun sendCallSignal(payload: JsonObject) {
        val call = activeCall ?: return
        val out = JsonObject().apply {
            addProperty("type", "call.signal")
            addProperty("callId", call.id)
            callPeerId?.let { addProperty("targetUserId", it) }
            add("payload", payload)
        }
        socket?.send(out.toString())
    }

    fun acceptIncomingCall() = viewModelScope.launch {
        val call = incomingCall ?: return@launch
        try {
            network.requestRaw("POST", "/api/calls/${call.id}/join", "{}")
            incomingCall = null
            activeCall = call.copy(status = "active")
            callVideo = call.kind == "video"
            callMuted = false
            callConnected = false
            callStartedAt = System.currentTimeMillis()
            callStatusText = "Connecting…"
            callIsInitiator = call.creatorId == user?.id
            val chat = chats.firstOrNull { it.id == call.chatId }
            callPeerId = chat?.peer?.id ?: call.creatorId?.takeIf { it != user?.id }
            startCallEngine(call.kind)
        } catch (e: Exception) { error = readableError(e); incomingCall = null }
    }

    fun declineIncomingCall() = viewModelScope.launch {
        val call = incomingCall ?: return@launch
        incomingCall = null
        runCatching { network.requestRaw("POST", "/api/calls/${call.id}/leave", "{}") }
    }

    fun endCall() = viewModelScope.launch {
        val call = activeCall
        runCatching { if (call != null) network.requestRaw("POST", "/api/calls/${call.id}/leave", "{}") }
        finishCall()
        runCatching { loadCallsInternal() }
    }

    private fun finishCall() {
        runCatching { callManager?.close() }
        callManager = null
        callPeerId = null
        callIsInitiator = false
        activeCall = null
        callConnected = false
        callMuted = false
        callVideo = false
        callStatusText = ""
        callStartedAt = 0L
    }

    private fun endCallSilently() {
        finishCall()
        incomingCall = null
    }

    fun toggleCallMute() {
        callMuted = !callMuted
        callManager?.setMuted(callMuted)
    }

    fun attachCallRenderer(renderer: SurfaceViewRenderer) { callManager?.attachRenderer(renderer) }
    fun detachCallRenderer() { callManager?.detachRenderer() }

    /* ---------------------------------------------------------- App lock / privacy */

    fun unlock(pin: String) {
        val saved = cache.lockPinHash
        if (saved != null && saved == hashPin(pin)) { isLocked = false; error = null } else error = "Wrong PIN. Try again."
    }

    fun setLockPin(pin: String) {
        if (pin.length != 4 || pin.any { !it.isDigit() }) { error = "Use a 4-digit PIN."; return }
        cache.lockPinHash = hashPin(pin)
        lockEnabled = true
        isLocked = false
        notice = "App lock is on."
    }

    fun disableLock(pin: String) {
        if (cache.lockPinHash == hashPin(pin)) {
            cache.lockPinHash = null
            lockEnabled = false
            notice = "App lock is off."
        } else error = "Wrong PIN."
    }

    fun onAppBackground() {
        if (lockEnabled && user != null && screen != Screen.EMAIL) isLocked = true
    }

    fun toggleHidePreview(value: Boolean) {
        hidePreview = value
        cache.hidePreview = value
    }

    private fun hashPin(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((pin + "fchat-lock").toByteArray()).joinToString("") { "%02x".format(it) }

    /* ---------------------------------------------------------- Folders / service */

    private fun startBackgroundService() {
        if (!isPreview) FChatService.start(getApplication())
    }

    private suspend fun loadFoldersInternal() {
        folders = gson.fromJson(network.requestRaw("GET", "/api/folders"), FoldersResponse::class.java).folders
    }

    fun loadFolders() = viewModelScope.launch {
        if (!isPreview) runCatching { loadFoldersInternal() }
    }

    fun openFolder(folder: FolderInfo?) = viewModelScope.launch {
        if (folder == null) { activeFolderId = null; folderChats = emptyList(); return@launch }
        activeFolderId = folder.id
        if (isPreview) { folderChats = chats; return@launch }
        try {
            folderChats = gson.fromJson(network.requestRaw("GET", "/api/folders/${folder.id}/chats"), FolderChatsResponse::class.java).chats
        } catch (e: Exception) { error = readableError(e) }
    }

    fun addChatToFolder(folderId: String, chatId: String) = viewModelScope.launch {
        if (isPreview) { notice = "Folders work when connected."; return@launch }
        try {
            val body = JsonObject().apply { add("chatIds", JsonArray().apply { add(chatId) }) }
            network.requestRaw("POST", "/api/folders/$folderId/chats", body.toString())
            notice = "Chat added to the folder."
            if (activeFolderId == folderId) folders.firstOrNull { it.id == folderId }?.let { openFolder(it) }
        } catch (e: Exception) { error = readableError(e) }
    }

    /* ---------------------------------------------------------- Errors */

    private fun apiError(throwable: Throwable): ApiError? {
        if (throwable !is HttpException) return null
        val body = runCatching { throwable.response()?.errorBody()?.string() }.getOrNull() ?: return null
        return runCatching { Gson().fromJson(body, ApiError::class.java) }.getOrNull()
    }

    private fun isApiGateFailure(throwable: Throwable): Boolean {
        val parsed = apiError(throwable)
        return parsed?.code in setOf("api_key_required", "client_not_allowed", "api_not_configured")
    }

    private fun readableError(throwable: Throwable, parsed: ApiError? = null): String {
        if (throwable is HttpException) {
            val api = parsed ?: apiError(throwable)
            if (api?.code in setOf("api_key_required", "client_not_allowed", "api_not_configured")) {
                return "The FChaT app connection is not configured correctly. Check the app API key and client settings."
            }
            if (!api?.error.isNullOrBlank()) return api?.error.orEmpty()
            return when (throwable.code()) {
                401 -> "Your session has expired. Please sign in again."
                403 -> "This action is not available for your account yet."
                429 -> "You're doing that too quickly. Please try again shortly."
                else -> "The server returned an error (${throwable.code()})."
            }
        }
        if (throwable is java.net.UnknownHostException || throwable is java.net.ConnectException || throwable is java.net.SocketTimeoutException) {
            return "You are offline. Check your internet connection."
        }
        return throwable.message?.takeIf { it.isNotBlank() } ?: "Couldn't connect. Check your internet connection and try again."
    }

    override fun onCleared() {
        runCatching { voiceRecorder?.stop() }
        runCatching { voiceRecorder?.release() }
        voiceRecorder = null
        voiceLimitJob?.cancel()
        stopMediaPlayback()
        runCatching { callManager?.close() }
        runCatching {
            getApplication<Application>().getSystemService(ConnectivityManager::class.java)
                ?.unregisterNetworkCallback(connectivityCallback)
        }
        socket?.close(1000, "app closed")
        reconnectJob?.cancel()
        super.onCleared()
    }

    /* ---------------------------------------------------------- Preview data */

    private fun previewChats() = listOf(
        Chat("preview-sara", "direct", "Sara", "That sounds perfect! ✨", lastMessageAt = System.currentTimeMillis() - 3 * 60_000, unreadCount = 2, peer = ChatPeer("sara", "Sara", lastSeenAt = System.currentTimeMillis() - 30_000)),
        Chat("preview-design", "group", "Design Circle", "Maya: I shared the new screens", lastMessageAt = System.currentTimeMillis() - 18 * 60_000, unreadCount = 4),
        Chat("preview-alex", "direct", "Alex Morgan", "Are we still meeting tomorrow?", lastMessageAt = System.currentTimeMillis() - 60 * 60_000, peer = ChatPeer("alex", "Alex Morgan", lastSeenAt = System.currentTimeMillis() - 5 * 60_000)),
        Chat("preview-fchat", "fchat", "FChat", "Welcome to FChaT. Your space, your people.", lastMessageAt = System.currentTimeMillis() - 4 * 60 * 60_000),
        Chat("preview-news", "channel", "FChaT Updates", "Introducing a more personal way to connect.", lastMessageAt = System.currentTimeMillis() - 8 * 60 * 60_000, unreadCount = 1),
        Chat("preview-saved", "saved", "Saved Messages", "A place for things worth keeping", lastMessageAt = System.currentTimeMillis() - 24 * 60 * 60_000)
    )

    private fun previewMessages(chatId: String): List<Message> {
        val now = System.currentTimeMillis()
        val other = if (chatId.contains("sara")) "Sara" else "Alex"
        return listOf(
            Message("p1-$chatId", chatId, "other", other, "Hey! How's your day going?", createdAt = now - 60 * 60_000),
            Message("p2-$chatId", chatId, user?.id ?: "preview-user", user?.displayName ?: "You", "Pretty good, thanks! Just working on something new.", createdAt = now - 58 * 60_000),
            Message("p3-$chatId", chatId, "other", other, "Oh nice! Tell me more 👀", createdAt = now - 55 * 60_000),
            Message("p4-$chatId", chatId, user?.id ?: "preview-user", user?.displayName ?: "You", "It's FChaT — a new chat app I'm building.", createdAt = now - 52 * 60_000),
            Message("p5-$chatId", chatId, "other", other, "That sounds perfect! ✨", createdAt = now - 49 * 60_000)
        )
    }
}

/** One question and answer in the local AI Assistant view. */
data class AiTurn(val question: String, val answer: String)
