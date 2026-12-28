package com.fchat.mobile.ui

import android.app.Application
import android.net.Uri
import android.media.MediaRecorder
import android.media.MediaPlayer
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.OpenableColumns
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.fchat.mobile.BuildConfig
import com.fchat.mobile.data.*
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.JsonObject
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import retrofit2.HttpException
import java.util.UUID
import kotlin.math.min

class FChatViewModel(application: Application) : AndroidViewModel(application) {
    enum class Screen { EMAIL, CODE, DISPLAY_NAME, MAIN, CHAT, CALLS, PEOPLE, SETTINGS, FEATURES, FEATURE_MODULE }
    enum class MainTab { CHATS, CALLS, EXPLORE, PEOPLE, SETTINGS }

    private val tokenStore = SessionTokenStore(application)
    private val network = FChatNetwork(application, tokenStore)
    private val api = network.api
    private val gson = Gson()
    private var socket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var reconnectDelayMs = 1_000L
    private var typingClearJob: Job? = null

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
    var callOverview by mutableStateOf<String?>(null)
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
    var isPreview by mutableStateOf(BuildConfig.FCHAT_API_KEY.isBlank())
        private set
    var selectedFeatureModule by mutableStateOf<FeatureModule?>(null)
        private set
    var featureResponse by mutableStateOf<String?>(null)
        private set
    var featureRequestLoading by mutableStateOf(false)
        private set
    var isRecordingVoice by mutableStateOf(false)
        private set
    private var voiceRecorder: MediaRecorder? = null
    private var voiceFile: File? = null
    private var voiceStartedAt: Long = 0L
    private var voiceLimitJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    var playingMediaMessageId by mutableStateOf<String?>(null)
        private set

    init {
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
            screen = Screen.MAIN
            notice = "Preview mode · add your API key to connect your account"
        } else {
            restoreSession()
        }
    }

    fun updateEmailInput(value: String) { email = value; error = null }
    fun updateCodeInput(value: String) { code = value.filter(Char::isDigit).take(6); error = null }
    fun clearNotice() { notice = null }
    fun clearFeatureResponse() { featureResponse = null }
    fun backToEmail() { screen = Screen.EMAIL; code = ""; error = null; notice = null }
    fun showNotice(message: String) { notice = message }

    private fun restoreSession() = viewModelScope.launch {
        val token = tokenStore.token()
        if (token.isNullOrBlank()) {
            screen = Screen.EMAIL
            return@launch
        }
        isLoading = true
        try {
            user = api.me().user
            loadChatsInternal()
            loadStoriesInternal()
            connectSocket()
            screen = Screen.MAIN
            tab = MainTab.CHATS
        } catch (e: Exception) {
            val gateFailure = isApiGateFailure(e)
            if (!gateFailure) tokenStore.clear()
            screen = Screen.EMAIL
            error = if (gateFailure) "The FChaT app connection is not configured correctly. Check the API key and client settings." else readableError(e)
        } finally { isLoading = false }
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
            notice = if (response.deliveredTo == "session") {
                "Your code was sent to an active FChaT session. Open FChaT there to read it."
            } else "We sent a 6-digit code to $normalized."
            screen = Screen.CODE
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun resendCode() = viewModelScope.launch {
        isLoading = true; error = null
        try {
            val response = api.resendCode(EmailRequest(email))
            notice = if (response.deliveredTo == "session") "The code was sent to your active FChaT session."
            else "A new code was sent to your email."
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
            code = ""
            if (response.user.displayName.isNullOrBlank()) {
                notice = "Welcome to FChaT. Choose the name people will see."
                screen = Screen.DISPLAY_NAME
                onboardingNameRequired = true
            } else {
                loadChatsInternal()
                loadStoriesInternal()
                connectSocket()
                screen = Screen.MAIN
                if (!response.user.hasPassword) notice = "Create a password in Settings to unlock all chats and features."
            }
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    var onboardingNameRequired by mutableStateOf(false)
        private set
    fun submitDisplayName(name: String) = viewModelScope.launch {
        val clean = name.trim()
        if (clean.length !in 2..30) { error = "Your display name must be 2–30 characters."; return@launch }
        isLoading = true; error = null
        try {
            user = api.setDisplayName(DisplayNameRequest(clean)).user
            onboardingNameRequired = false
            loadChatsInternal()
            loadStoriesInternal()
            connectSocket()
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
            loadChatsInternal()
            notice = "All FChaT features are now unlocked."
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun openTab(next: MainTab) {
        tab = next
        screen = when (next) {
            MainTab.CHATS -> Screen.MAIN
            MainTab.CALLS -> Screen.CALLS
            MainTab.EXPLORE -> Screen.FEATURES
            MainTab.PEOPLE -> Screen.PEOPLE
            MainTab.SETTINGS -> Screen.SETTINGS
        }
        if (next == MainTab.PEOPLE && !isPreview) loadContacts()
    }

    fun openChat(chat: Chat) = viewModelScope.launch {
        selectedChat = chat
        replyingTo = null
        screen = Screen.CHAT
        error = null
        typingLabel = null
        isPeerOnline = chat.peer?.lastSeenAt?.let { System.currentTimeMillis() - it < 120_000L } == true
        hasMoreMessages = false
        if (isPreview) {
            messages = previewMessages(chat.id)
            return@launch
        }
        isLoading = true
        try {
            val page = api.getMessages(chat.id, 50)
            selectedChat = page.chat ?: chat
            isPeerOnline = selectedChat?.peer?.lastSeenAt?.let { System.currentTimeMillis() - it < 120_000L } == true
            messages = page.messages
            hasMoreMessages = page.hasMore
            runCatching { api.markRead(chat.id) }
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun backToChats() {
        selectedChat = null
        replyingTo = null
        typingLabel = null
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
            messages = (page.messages.filterNot { it.id in knownIds } + messages).sortedBy { it.createdAt }
            hasMoreMessages = page.hasMore
        } catch (e: Exception) {
            error = readableError(e)
        } finally {
            isLoadingOlderMessages = false
        }
    }

    fun sendMessage(text: String, silent: Boolean = false) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        val clean = text.trim()
        if (clean.isBlank()) return@launch
        val localId = UUID.randomUUID().toString()
        val localMessage = Message(
            id = "local-$localId", chatId = chat.id, senderId = user?.id ?: "preview-user",
            senderName = user?.displayName ?: "You", body = clean, createdAt = System.currentTimeMillis(),
            clientId = localId,
            replyTo = replyingTo?.let { ReplyPreview(it.id, it.senderName, it.body, it.kind, it.deletedAt != null) }
        )
        messages = messages + localMessage
        if (isPreview) return@launch
        if (user?.hasPassword != true) {
            messages = messages.filterNot { it.id == localMessage.id }
            error = "Create a password in Settings to send messages."
            return@launch
        }
        try {
            val response = api.sendMessage(chat.id, MessageSendRequest(clean, localId, replyToId = replyingTo?.id, silent = silent))
            messages = messages.filterNot { it.clientId == localId || it.id == localMessage.id } + response.message
            messages = messages.sortedBy { it.createdAt }
            replyingTo = null
        } catch (e: Exception) {
            // Keep the draft visible with its clientId. The backend accepts a retry with the same id.
            error = readableError(e)
        }
    }

    fun retryMessage(message: Message) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        val clientId = message.clientId ?: UUID.randomUUID().toString()
        try {
            val response = api.sendMessage(chat.id, MessageSendRequest(message.body, clientId, replyToId = message.replyTo?.id))
            messages = messages.filterNot { it.clientId == clientId || it.id == message.id } + response.message
            messages = messages.sortedBy { it.createdAt }
            error = null
        } catch (e: Exception) { error = readableError(e) }
    }

    fun refreshChats() = viewModelScope.launch {
        if (isPreview) return@launch
        isLoading = true
        try { loadChatsInternal() } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    private suspend fun loadChatsInternal() {
        chats = api.getChats().chats
    }

    private fun loadContacts() = viewModelScope.launch {
        isLoading = true
        try { contacts = api.getContacts().contacts }
        catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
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
            refreshChats()
            openChat(chat)
        } catch (e: Exception) { error = readableError(e) }
        finally { isLoading = false }
    }

    fun logout() = viewModelScope.launch {
        if (!isPreview) runCatching { api.logout() }
        reconnectJob?.cancel()
        socket?.close(1000, "logout")
        socket = null
        tokenStore.clear()
        user = null; chats = emptyList(); messages = emptyList(); contacts = emptyList(); replyingTo = null
        notice = null; error = null; screen = Screen.EMAIL; tab = MainTab.CHATS
    }

    fun refreshStories() = viewModelScope.launch {
        if (isPreview) return@launch
        try { loadStoriesInternal() } catch (e: Exception) { error = e.message ?: "Couldn't load stories." }
    }

    private suspend fun loadStoriesInternal() {
        if (user?.hasPassword != true) return
        val raw = network.requestRaw("GET", "/api/stories")
        stories = gson.fromJson(JsonParser.parseString(raw).asJsonObject, StoriesResponse::class.java).stories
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
            loadChatsInternal()
            notice = "Profile photo removed."
        } catch (e: Exception) { error = e.message ?: "Couldn't remove your profile photo." }
        finally { isLoading = false }
    }

    fun uploadPickedStory(uri: Uri) = viewModelScope.launch {
        try {
            if (user?.hasPassword != true) throw IllegalStateException("Create your account password to publish stories.")
            val resolver = getApplication<Application>().contentResolver
            val mime = resolver.getType(uri) ?: "image/jpeg"
            val kind = when { mime.startsWith("image/") -> "photo"; mime.startsWith("video/") -> "video"; else -> throw IllegalArgumentException("Stories support photos and videos.") }
            var fileName = "story"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) fileName = c.getString(0) ?: fileName }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("Can't read selected media.")
            val maxBytes = if (kind == "photo") 10L * 1024L * 1024L else 25L * 1024L * 1024L
            if (bytes.size.toLong() > maxBytes) throw IllegalArgumentException("This ${kind} exceeds the documented ${if (kind == "photo") "10 MB" else "25 MB"} limit.")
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

    fun openFeatureModule(module: FeatureModule) {
        selectedFeatureModule = module
        featureResponse = null
        screen = Screen.FEATURE_MODULE
        tab = MainTab.EXPLORE
        val initialList = module.endpoints.firstOrNull { it.method == "GET" && !it.path.contains(":") && !it.path.contains("?") }
        if (initialList != null) runFeatureRequest(initialList.method, initialList.path)
        if (module.title == "Social & Profiles") loadSocialFeed()
        if (module.title == "Voice & Video Calls") loadCallOverview()
    }

    fun backToFeatures() {
        selectedFeatureModule = null
        featureResponse = null
        screen = Screen.FEATURES
        tab = MainTab.EXPLORE
    }

    fun runFeatureRequest(method: String, path: String, body: String = "") = viewModelScope.launch {
        if (isPreview) {
            featureResponse = "Preview mode is local-only. Add the FChaT API key in local.properties to execute backend requests.\n\n$method $path"
            return@launch
        }
        if (path.contains(Regex(":\\w+")) || path.contains(Regex("<[^>]+>"))) {
            error = "Replace every :parameter and <placeholder> in the endpoint path with its real value first."
            return@launch
        }
        if (body.isNotBlank()) {
            val validJson = runCatching { JsonParser.parseString(body) }.isSuccess
            if (!validJson) {
                error = "The request body must be valid JSON."
                return@launch
            }
        }
        featureRequestLoading = true
        error = null
        try {
            val response = network.requestRaw(method, path, body.takeIf { it.isNotBlank() })
            val formatted = runCatching {
                GsonBuilder().setPrettyPrinting().create().toJson(JsonParser.parseString(response))
            }.getOrDefault(response)
            featureResponse = "$method $path\n\n$formatted"
            if (path == "/api/chats" || path.startsWith("/api/chats/")) runCatching { loadChatsInternal() }
        } catch (e: Exception) {
            error = e.message ?: "The FChaT request failed."
            featureResponse = "$method $path\n\n${e.message ?: "Request failed"}"
        } finally { featureRequestLoading = false }
    }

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
            val result = gson.fromJson(JsonParser.parseString(raw), GlobalSearchResponse::class.java)
            globalSearchChats = result.chats
            globalSearchMessages = result.messages
        } catch (e: Exception) { error = e.message ?: "Search failed." }
    }

    fun openSearchResult(result: SearchMessage) = viewModelScope.launch {
        val chat = chats.firstOrNull { it.id == result.chatId }
            ?: Chat(id = result.chatId, kind = result.chatKind, name = result.chatName)
        openChat(chat)
        notice = "Search result · ${result.senderName} · ${java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(result.createdAt))}"
    }

    fun searchDiscover(query: String = "") = viewModelScope.launch {
        if (isPreview) { discoverItems = emptyList(); return@launch }
        try {
            val path = if (query.isBlank()) "/api/discover" else "/api/discover?q=${Uri.encode(query.trim())}"
            val raw = network.requestRaw("GET", path)
            discoverItems = gson.fromJson(JsonParser.parseString(raw), DiscoverResponse::class.java).items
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
            userSearchResults = gson.fromJson(JsonParser.parseString(raw).asJsonObject, UserSearchResponse::class.java).users
        } catch (e: Exception) { error = e.message ?: "Couldn't search for people." }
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
        } catch (e: Exception) { error = e.message ?: "Couldn't start this conversation." }
        finally { isLoading = false }
    }

    fun loadSocialFeed() = viewModelScope.launch {
        if (isPreview) {
            socialPosts = listOf(
                SocialPost("preview-post-1", "maya", "Maya Chen", "maya", body = "A little inspiration for today. Build something meaningful. ✨", likesCount = 24, liked = false, commentsCount = 4, createdAt = System.currentTimeMillis() - 3_600_000),
                SocialPost("preview-post-2", "alex", "Alex Morgan", "alex_m", body = "Weekend plans are coming together!", likesCount = 11, liked = true, commentsCount = 2, createdAt = System.currentTimeMillis() - 8_400_000)
            )
            return@launch
        }
        try {
            val raw = network.requestRaw("GET", "/api/feed?limit=20")
            socialPosts = gson.fromJson(JsonParser.parseString(raw).asJsonObject, FeedResponse::class.java).posts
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

    fun loadCallOverview() = viewModelScope.launch {
        if (isPreview) { callOverview = "Preview mode\nCalls are available after connecting your account."; return@launch }
        try {
            val active = network.requestRaw("GET", "/api/calls/active")
            val scheduled = network.requestRaw("GET", "/api/calls/scheduled")
            val history = network.requestRaw("GET", "/api/calls/history")
            callOverview = "ACTIVE CALLS\n$active\n\nSCHEDULED CALLS\n$scheduled\n\nRECENT CALLS\n$history"
        } catch (e: Exception) { callOverview = e.message ?: "Couldn't load calls." }
    }

    fun startCall(chatId: String, kind: String) = viewModelScope.launch {
        if (isPreview) { notice = "Connect to FChaT to start a real call."; return@launch }
        try {
            val body = JsonObject().apply { addProperty("chatId", chatId); addProperty("kind", kind); addProperty("e2ee", true) }
            val raw = network.requestRaw("POST", "/api/calls", body.toString())
            val id = JsonParser.parseString(raw).asJsonObject.getAsJsonObject("call").get("id").asString
            val join = network.requestRaw("POST", "/api/calls/$id/join", "{}")
            callOverview = "CALL CREATED\n$raw\n\nJOINED\n$join\n\nThe server call session is active. WebRTC media still needs device/network setup."
            notice = "Call session started."
        } catch (e: Exception) { error = e.message ?: "Couldn't start this call." }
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
        } catch (e: Exception) { error = e.message ?: "Couldn't update archive state." }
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
        } catch (e: Exception) { error = e.message ?: "Couldn't update pinned chat." }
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
        } catch (e: Exception) { error = e.message ?: "Couldn't update chat notifications." }
    }

    fun createGroupOrChannel(name: String, kind: String, visibility: String = "private") = viewModelScope.launch {
        val clean = name.trim()
        if (clean.isBlank()) { error = "Enter a name first."; return@launch }
        if (isPreview) { notice = "Connect your backend to create real communities."; return@launch }
        isLoading = true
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
        } catch (e: Exception) { error = e.message ?: "Couldn't create this chat." }
        finally { isLoading = false }
    }

    fun createPoll(question: String, rawOptions: String, anonymous: Boolean, multipleChoice: Boolean) = viewModelScope.launch {
        val chat = selectedChat ?: return@launch
        val options = rawOptions.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
        if (question.trim().isBlank() || options.size !in 2..10) {
            error = "A poll needs a question and at least two different options."
            return@launch
        }
        if (chat.kind == "fchat" || chat.kind == "channel" && chat.isOwner.not()) {
            error = "You cannot create a poll in this chat."
            return@launch
        }
        if (isPreview) { notice = "Poll creation is available when connected to your FChaT account."; return@launch }
        isLoading = true
        try {
            val body = JsonObject().apply {
                addProperty("question", question.trim())
                add("options", com.google.gson.JsonArray().apply { options.forEach { add(it) } })
                addProperty("anonymous", anonymous)
                addProperty("quiz", false)
                addProperty("multipleChoice", multipleChoice)
            }
            val raw = network.requestRaw("POST", "/api/chats/${chat.id}/polls", body.toString())
            val posted = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = (messages + posted).sortedBy { it.createdAt }
            notice = "Poll published."
        } catch (e: Exception) { error = e.message ?: "Couldn't create this poll." }
        finally { isLoading = false }
    }

    fun votePoll(message: Message, selectedOptionIds: List<String>) = viewModelScope.launch {
        val poll = message.poll ?: return@launch
        if (poll.closed || selectedOptionIds.isEmpty()) return@launch
        if (isPreview) { notice = "Poll voting is available when connected."; return@launch }
        try {
            val body = JsonObject().apply {
                add("optionIds", com.google.gson.JsonArray().apply { selectedOptionIds.forEach { add(it) } })
            }
            val raw = network.requestRaw("POST", "/api/polls/${poll.id}/vote", body.toString())
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = e.message ?: "Couldn't submit your vote." }
    }

    fun closePoll(message: Message) = viewModelScope.launch {
        val pollId = message.poll?.id ?: return@launch
        if (isPreview) { notice = "Poll management is available when connected."; return@launch }
        try {
            val raw = network.requestRaw("POST", "/api/polls/$pollId/close")
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = e.message ?: "Couldn't close this poll." }
    }

    fun editMessage(message: Message, newText: String) = viewModelScope.launch {
        if (isPreview) { messages = messages.map { if (it.id == message.id) it.copy(body = newText, editedAt = System.currentTimeMillis()) else it }; return@launch }
        try {
            val body = JsonObject().apply { addProperty("body", newText) }
            val raw = network.requestRaw("PATCH", "/api/messages/${message.id}", body.toString())
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = e.message ?: "Couldn't edit message." }
    }

    fun deleteMessage(message: Message) = viewModelScope.launch {
        if (isPreview) { messages = messages.map { if (it.id == message.id) it.copy(body = "", deletedAt = System.currentTimeMillis(), media = null) else it }; return@launch }
        try {
            network.requestRaw("DELETE", "/api/messages/${message.id}")
            messages = messages.map { if (it.id == message.id) it.copy(body = "", deletedAt = System.currentTimeMillis(), media = null) else it }
        } catch (e: Exception) { error = e.message ?: "Couldn't delete message." }
    }

    fun reactToMessage(message: Message, emoji: String) = viewModelScope.launch {
        if (isPreview) { notice = "Reactions are available when connected to your FChaT account."; return@launch }
        try {
            val body = JsonObject().apply { addProperty("emoji", emoji) }
            val raw = network.requestRaw("POST", "/api/messages/${message.id}/reactions", body.toString())
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = e.message ?: "Couldn't update reaction." }
    }

    fun pinMessage(message: Message, pin: Boolean) = viewModelScope.launch {
        if (isPreview) { notice = "Message pinning is available when connected."; return@launch }
        try {
            val method = if (pin) "POST" else "DELETE"
            val raw = network.requestRaw(method, "/api/messages/${message.id}/pin")
            val updated = gson.fromJson(JsonParser.parseString(raw).asJsonObject.getAsJsonObject("message"), Message::class.java)
            messages = messages.map { if (it.id == updated.id) updated else it }
        } catch (e: Exception) { error = e.message ?: "Couldn't update pinned message." }
    }

    fun forwardMessage(message: Message, targetChatIds: List<String>) = viewModelScope.launch {
        if (targetChatIds.isEmpty()) { error = "Enter at least one destination chat ID."; return@launch }
        if (isPreview) { notice = "Forwarding is available when connected to your account."; return@launch }
        try {
            val body = JsonObject().apply {
                val array = com.google.gson.JsonArray()
                targetChatIds.take(10).forEach { array.add(it.trim()) }
                add("toChatIds", array)
            }
            network.requestRaw("POST", "/api/messages/${message.id}/forward", body.toString())
            notice = "Message forwarded."
            refreshChats()
        } catch (e: Exception) { error = e.message ?: "Couldn't forward this message." }
    }

    fun sendTypingIndicator() {
        if (isPreview) return
        val chatId = selectedChat?.id ?: return
        val now = System.currentTimeMillis()
        if (now - lastTypingSentAt < 2_900L) return
        lastTypingSentAt = now
        socket?.send(JsonObject().apply { addProperty("type", "typing"); addProperty("chatId", chatId) }.toString())
    }
    private var lastTypingSentAt = 0L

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
            // The generic Android file picker may return images, audio or video too.
            // Preserve the API's distinction between uploaded audio/video and documents.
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
            "video", "audio", "document" -> 25L * 1024L * 1024L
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
            notice = "${kind.replaceFirstChar { it.uppercase() }} sent."
        } catch (e: Exception) { error = e.message ?: "Couldn't upload this file." }
        finally { isLoading = false }
    }

    fun playVoiceMessage(message: Message) {
        val media = message.media ?: return
        val url = media.url ?: run { error = if (media.expired) "This voice message has expired." else "This voice message is not available."; return }
        if (playingMediaMessageId == message.id) {
            stopMediaPlayback()
            return
        }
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
                it.start()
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

    private fun stopMediaPlayback() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.reset() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        playingMediaMessageId = null
    }

    private fun connectSocket() {
        if (isPreview || user?.displayName.isNullOrBlank()) return
        socket?.cancel()
        socket = network.openRealtime(object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                isConnected = true
                reconnectDelayMs = 1_000L
                reconnectJob?.cancel()
                viewModelScope.launch { refreshAfterReconnect() }
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                handleSocketEvent(text)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                isConnected = false
                if (code == 4001) viewModelScope.launch { logout() }
                else scheduleReconnect()
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                isConnected = false
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (isPreview || tokenStore.token().isNullOrBlank() || reconnectJob?.isActive == true) return
        reconnectJob = viewModelScope.launch {
            delay(reconnectDelayMs)
            reconnectDelayMs = min(reconnectDelayMs * 2, 30_000L)
            connectSocket()
        }
    }

    private suspend fun refreshAfterReconnect() {
        runCatching { loadChatsInternal() }
        val open = selectedChat ?: return
        runCatching {
            val page = api.getMessages(open.id, 50)
            selectedChat = page.chat ?: open
            messages = page.messages
            hasMoreMessages = page.hasMore
        }
    }

    private fun handleSocketEvent(raw: String) {
        runCatching {
            val json = JsonParser.parseString(raw).asJsonObject
            when (json.get("type")?.asString) {
                "message.new" -> {
                    val incoming = gson.fromJson(json.getAsJsonObject("message"), Message::class.java)
                    if (selectedChat?.id == incoming.chatId && messages.none { it.id == incoming.id }) {
                        messages = (messages.filterNot { it.clientId != null && it.clientId == incoming.clientId } + incoming).sortedBy { it.createdAt }
                    }
                    viewModelScope.launch { refreshChats() }
                }
                "message.updated" -> {
                    val updated = gson.fromJson(json.getAsJsonObject("message"), Message::class.java)
                    if (selectedChat?.id == updated.chatId) messages = messages.map { if (it.id == updated.id) updated else it }
                }
                "message.deleted" -> {
                    val chatId = json.get("chatId")?.asString
                    val messageId = json.get("messageId")?.asString
                    if (selectedChat?.id == chatId) messages = messages.map {
                        if (it.id == messageId) it.copy(body = "", deletedAt = System.currentTimeMillis(), media = null) else it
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
                "call.incoming" -> {
                    notice = "Incoming FChaT call · open Calls to review it."
                    viewModelScope.launch { loadCallOverview() }
                }
            }
        }
    }

    private fun isApiGateFailure(throwable: Throwable): Boolean {
        if (throwable !is HttpException) return false
        val body = runCatching { throwable.response()?.errorBody()?.string() }.getOrNull()
        val parsed = runCatching { Gson().fromJson(body, ApiError::class.java) }.getOrNull()
        return parsed?.code in setOf("api_key_required", "client_not_allowed", "api_not_configured")
    }

    private fun readableError(throwable: Throwable): String {
        if (throwable is HttpException) {
            val body = runCatching { throwable.response()?.errorBody()?.string() }.getOrNull()
            val parsed = runCatching { Gson().fromJson(body, ApiError::class.java) }.getOrNull()
            if (parsed?.code in setOf("api_key_required", "client_not_allowed", "api_not_configured")) {
                return "The FChaT app connection is not configured correctly. Check the app API key and client settings."
            }
            return parsed?.error ?: when (throwable.code()) {
                401 -> "Your session has expired. Please sign in again."
                403 -> "This action is not available for your account yet."
                429 -> "You're doing that too quickly. Please try again shortly."
                else -> "The server returned an error (${throwable.code()})."
            }
        }
        return throwable.message?.takeIf { it.isNotBlank() } ?: "Couldn't connect. Check your internet connection and try again."
    }

    override fun onCleared() {
        runCatching { voiceRecorder?.stop() }
        runCatching { voiceRecorder?.release() }
        voiceRecorder = null
        voiceLimitJob?.cancel()
        stopMediaPlayback()
        socket?.close(1000, "app closed")
        reconnectJob?.cancel()
        super.onCleared()
    }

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
