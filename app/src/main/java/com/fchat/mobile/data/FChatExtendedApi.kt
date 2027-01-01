package com.fchat.mobile.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

private fun JSONObject.s(name: String): String? =
    if (!has(name) || isNull(name)) null else optString(name).takeIf { it.isNotBlank() && it != "null" }

private fun JSONObject.l(name: String): Long? =
    if (!has(name) || isNull(name)) null else optLong(name)

// ---- Extended data models ----

data class SessionInfo(val id: String, val createdAt: Long, val expiresAt: Long, val current: Boolean, val userAgent: String?)
data class BlockItem(val id: String, val displayName: String, val username: String?, val blockedAt: Long)
data class DiscoverItem(val id: String, val kind: String, val name: String, val visibility: String, val memberCount: Int, val joined: Boolean, val avatarUrl: String?)
data class SearchMessageItem(val id: String, val chatId: String, val chatName: String, val chatKind: String, val senderName: String, val body: String, val kind: String, val createdAt: Long)
data class GlobalSearchResult(val chats: List<ChatItem>, val messages: List<SearchMessageItem>)
data class SecurityEventItem(val id: String, val event: String, val ip: String?, val userAgent: String?, val createdAt: Long)

data class PrivacySettings(
    val discoverable: Boolean = true,
    val dmPolicy: String = "everyone",
    val lastSeen: String = "everyone",
    val profilePhoto: String = "everyone",
    val callsPrivacy: String = "everyone",
    val groupInvitePrivacy: String = "everyone",
    val storyPrivacy: String = "contacts",
    val readReceipts: Boolean = true,
    val typingIndicator: Boolean = true,
    val autoArchiveNew: Boolean = false,
    val e2eeDefault: Boolean = false,
)

data class ForumTopic(
    val id: String,
    val name: String,
    val iconColor: String?,
    val closed: Boolean,
    val pinned: Boolean,
    val messageCount: Int,
    val lastMessageAt: Long?,
)

data class ChatInvite(val code: String, val expiresAt: Long?, val maxUses: Int?, val uses: Int, val requiresApproval: Boolean)
data class JoinRequestItem(val id: String, val userId: String, val displayName: String, val username: String?, val createdAt: Long)
data class BanItem(val userId: String, val displayName: String, val bannedAt: Long, val until: Long?, val reason: String?)
data class ChatStats(val memberCount: Int, val messageCount: Int, val messagesToday: Int, val messagesWeek: Int, val joinedWeek: Int, val activeMembers7d: Int, val bannedCount: Int)
data class ChatLinkItem(val messageId: String, val url: String, val body: String, val senderName: String, val createdAt: Long)
data class EditHistoryItem(val body: String, val editedAt: Long)
data class ScheduledMessageItem(val id: String, val body: String, val kind: String, val scheduledFor: Long)
data class MarkedMessageItem(val messageId: String, val chatId: String, val chatName: String, val senderName: String, val body: String, val kind: String, val bookmark: Boolean, val important: Boolean, val note: String?, val createdAt: Long)
data class QuickReplyItem(val id: String, val title: String, val body: String)
data class CollectionItem(val id: String, val name: String, val count: Int)
data class ChatDraft(val body: String, val replyToId: String?)

data class UserProfile(
    val id: String,
    val displayName: String,
    val username: String?,
    val bio: String?,
    val emojiStatus: String?,
    val avatarUrl: String?,
    val lastSeenAt: Long?,
    val isContact: Boolean,
    val isBlocked: Boolean,
    val isFollowing: Boolean,
    val followersCount: Int,
    val followingCount: Int,
)

data class PostItem(
    val id: String,
    val userId: String,
    val authorName: String,
    val authorUsername: String?,
    val authorAvatarUrl: String?,
    val body: String,
    val visibility: String,
    val mediaUrls: List<String>,
    val likesCount: Int,
    val liked: Boolean,
    val commentsCount: Int,
    val repostsCount: Int,
    val createdAt: Long,
)

data class PostCommentItem(val id: String, val userId: String, val authorName: String, val authorUsername: String?, val body: String, val createdAt: Long)
data class TrendingTopic(val tag: String, val count: Int)
data class SuggestedUser(val id: String, val displayName: String, val username: String?, val avatarUrl: String?, val isFollowing: Boolean)

data class NoteItem(val id: String, val title: String, val body: String, val pinned: Boolean, val updatedAt: Long)
data class TaskItem(val id: String, val text: String, val done: Boolean)
data class TaskList(val id: String, val title: String, val items: List<TaskItem>)
data class EventItem(val id: String, val title: String, val description: String?, val location: String?, val startsAt: Long, val endsAt: Long, val myStatus: String?, val going: Int, val maybe: Int, val notGoing: Int)
data class BusinessProfile(val name: String?, val location: String?, val greeting: String?, val away: String?)
data class BusinessLabel(val id: String, val name: String, val color: String?)
data class BotItem(val id: String, val name: String, val username: String, val description: String?, val isOwner: Boolean)
data class StickerPackItem(val id: String, val name: String, val title: String, val kind: String, val installed: Boolean)
data class MediaUsage(val usedBytes: Long, val quotaBytes: Long, val dailyUsedBytes: Long, val dailyLimitBytes: Long, val mediaTtlDays: Int)
data class AiStatus(val available: Boolean, val model: String?)
data class E2eeStatus(val available: Boolean, val defaultEnabled: Boolean, val devices: Int, val backup: Boolean)
data class E2eeDeviceKey(val deviceId: String, val label: String?, val createdAt: Long)
data class CallHistoryItem(val call: CallInfo, val myState: String, val direction: String)
data class HighlightItem(val id: String, val title: String, val storyCount: Int, val coverUrl: String?)

// ---- Auth & Account ----

suspend fun FcApi.resetPasswordStart(email: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/auth/password/reset/start", JSONObject().put("email", email.trim()))
}

suspend fun FcApi.resetPasswordVerify(email: String, code: String, password: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/auth/password/reset/verify", JSONObject().put("email", email.trim()).put("code", code.trim()).put("password", password))
}

suspend fun FcApi.changePassword(token: String, currentPassword: String, newPassword: String): FcUser = withContext(Dispatchers.IO) {
    val json = execute("POST", "/api/auth/password/change", JSONObject().put("currentPassword", currentPassword).put("newPassword", newPassword), token)
    parseUser(json.optJSONObject("user") ?: JSONObject())
}

suspend fun FcApi.setUsername(token: String, username: String): FcUser = withContext(Dispatchers.IO) {
    val json = execute("POST", "/api/auth/username", JSONObject().put("username", username.trim().removePrefix("@")), token)
    parseUser(json.optJSONObject("user") ?: JSONObject())
}

suspend fun FcApi.updateProfile(token: String, bio: String?, emojiStatus: String?): FcUser = withContext(Dispatchers.IO) {
    val body = JSONObject()
        .put("bio", if (bio.isNullOrBlank()) JSONObject.NULL else bio.trim())
        .put("emojiStatus", if (emojiStatus.isNullOrBlank()) JSONObject.NULL else emojiStatus.trim())
    parseUser(execute("PATCH", "/api/profile", body, token).optJSONObject("user") ?: JSONObject())
}

suspend fun FcApi.setAvatar(token: String, mediaId: String): FcUser = withContext(Dispatchers.IO) {
    parseUser(execute("POST", "/api/auth/avatar", JSONObject().put("mediaId", mediaId), token).optJSONObject("user") ?: JSONObject())
}

suspend fun FcApi.deleteAvatar(token: String): FcUser = withContext(Dispatchers.IO) {
    parseUser(execute("DELETE", "/api/auth/avatar", token = token).optJSONObject("user") ?: JSONObject())
}

suspend fun FcApi.fetchSessions(token: String): List<SessionInfo> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/auth/sessions", token = token).optJSONArray("sessions") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        SessionInfo(o.optString("id"), o.optLong("createdAt"), o.optLong("expiresAt"), o.optBoolean("current"), o.s("userAgent"))
    }
}

suspend fun FcApi.revokeSession(token: String, sessionId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/auth/sessions/$sessionId", token = token)
}

suspend fun FcApi.logoutAll(token: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/auth/logout-all", JSONObject(), token)
}

suspend fun FcApi.deleteAccount(token: String, password: String?) = withContext(Dispatchers.IO) {
    val body = if (!password.isNullOrBlank()) JSONObject().put("password", password) else null
    execute("DELETE", "/api/auth/account", body, token)
}

// ---- Privacy & Security ----

suspend fun FcApi.fetchPrivacy(token: String): PrivacySettings = withContext(Dispatchers.IO) {
    val o = execute("GET", "/api/privacy", token = token).optJSONObject("privacy") ?: JSONObject()
    parsePrivacy(o)
}

suspend fun FcApi.updatePrivacy(token: String, patch: JSONObject): PrivacySettings = withContext(Dispatchers.IO) {
    val o = execute("PATCH", "/api/privacy", patch, token).optJSONObject("privacy") ?: JSONObject()
    parsePrivacy(o)
}

suspend fun FcApi.setPrivateMode(token: String, enabled: Boolean): PrivacySettings = withContext(Dispatchers.IO) {
    val o = execute("POST", "/api/privacy/private-mode", JSONObject().put("enabled", enabled), token).optJSONObject("privacy") ?: JSONObject()
    parsePrivacy(o)
}

private fun parsePrivacy(o: JSONObject) = PrivacySettings(
    discoverable = o.optBoolean("discoverable", true),
    dmPolicy = o.s("dmPolicy") ?: "everyone",
    lastSeen = o.s("lastSeen") ?: "everyone",
    profilePhoto = o.s("profilePhoto") ?: "everyone",
    callsPrivacy = o.s("callsPrivacy") ?: "everyone",
    groupInvitePrivacy = o.s("groupInvitePrivacy") ?: "everyone",
    storyPrivacy = o.s("storyPrivacy") ?: "contacts",
    readReceipts = o.optBoolean("readReceipts", true),
    typingIndicator = o.optBoolean("typingIndicator", true),
    autoArchiveNew = o.optBoolean("autoArchiveNew", false),
    e2eeDefault = o.optBoolean("e2eeDefault", false),
)

suspend fun FcApi.fetchSecurityLog(token: String): List<SecurityEventItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/security/log", token = token).optJSONArray("events") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        SecurityEventItem(o.optString("id"), o.optString("event"), o.s("ip"), o.s("userAgent"), o.optLong("createdAt"))
    }
}

// ---- Contacts, Blocks, Profiles ----

suspend fun FcApi.deleteContact(token: String, userId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/contacts/$userId", token = token)
}

suspend fun FcApi.fetchBlocks(token: String): List<BlockItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/blocks", token = token).optJSONArray("blocks") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        BlockItem(o.optString("id"), o.s("displayName") ?: "User", o.s("username"), o.optLong("blockedAt"))
    }
}

suspend fun FcApi.unblockUser(token: String, userId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/blocks/$userId", token = token)
}

suspend fun FcApi.fetchUserProfile(token: String, userId: String): UserProfile = withContext(Dispatchers.IO) {
    val o = execute("GET", "/api/users/$userId", token = token).optJSONObject("user") ?: JSONObject()
    UserProfile(
        id = o.optString("id"),
        displayName = o.s("displayName") ?: "User",
        username = o.s("username"),
        bio = o.s("bio"),
        emojiStatus = o.s("emojiStatus"),
        avatarUrl = o.s("avatarUrl"),
        lastSeenAt = o.l("lastSeenAt"),
        isContact = o.optBoolean("isContact"),
        isBlocked = o.optBoolean("isBlocked"),
        isFollowing = o.optBoolean("isFollowing"),
        followersCount = o.optInt("followersCount"),
        followingCount = o.optInt("followingCount"),
    )
}

suspend fun FcApi.toggleFollow(token: String, userId: String, follow: Boolean) = withContext(Dispatchers.IO) {
    if (follow) execute("POST", "/api/users/$userId/follow", JSONObject(), token)
    else execute("DELETE", "/api/users/$userId/follow", token = token)
}

// ---- Chats, Discovery, Search ----

suspend fun FcApi.startDirectChat(token: String, userId: String): ChatItem = withContext(Dispatchers.IO) {
    chatFromResponse(execute("POST", "/api/chats/direct", JSONObject().put("userId", userId), token))
}

suspend fun FcApi.searchGlobal(token: String, query: String): GlobalSearchResult = withContext(Dispatchers.IO) {
    val json = execute("GET", "/api/search?q=${enc(query.trim())}", token = token)
    val cArr = json.optJSONArray("chats") ?: JSONArray()
    val mArr = json.optJSONArray("messages") ?: JSONArray()
    val chats = (0 until cArr.length()).mapNotNull { cArr.optJSONObject(it)?.let(::parseChat) }
    val msgs = (0 until mArr.length()).mapNotNull { i ->
        val o = mArr.optJSONObject(i) ?: return@mapNotNull null
        SearchMessageItem(o.optString("id"), o.optString("chatId"), o.s("chatName") ?: "", o.optString("chatKind"), o.s("senderName") ?: "", o.optString("body"), o.optString("kind", "text"), o.optLong("createdAt"))
    }
    GlobalSearchResult(chats, msgs)
}

suspend fun FcApi.discoverPublic(token: String, query: String): List<DiscoverItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/discover?q=${enc(query.trim())}", token = token).optJSONArray("items") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        DiscoverItem(o.optString("id"), o.optString("kind", "group"), o.s("name") ?: "", o.optString("visibility", "public"), o.optInt("memberCount"), o.optBoolean("joined"), o.s("avatarUrl"))
    }
}

suspend fun FcApi.joinPublicChat(token: String, chatId: String): ChatItem = withContext(Dispatchers.IO) {
    chatFromResponse(execute("POST", "/api/chats/$chatId/join", JSONObject(), token))
}

suspend fun FcApi.setChatNotifyLevel(token: String, chatId: String, level: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/chats/$chatId/notifications", JSONObject().put("level", level), token)
}

suspend fun FcApi.updateChatSettings(token: String, chatId: String, patch: JSONObject) = withContext(Dispatchers.IO) {
    execute("PATCH", "/api/chats/$chatId/settings", patch, token)
}

suspend fun FcApi.fetchInvites(token: String, chatId: String): List<ChatInvite> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/chats/$chatId/invites", token = token).optJSONArray("invites") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        ChatInvite(o.optString("code"), o.l("expiresAt"), if (o.has("maxUses") && !o.isNull("maxUses")) o.optInt("maxUses") else null, o.optInt("uses"), o.optBoolean("requiresApproval"))
    }
}

suspend fun FcApi.createInvite(token: String, chatId: String, requiresApproval: Boolean = false): ChatInvite = withContext(Dispatchers.IO) {
    val o = execute("POST", "/api/chats/$chatId/invites", JSONObject().put("requiresApproval", requiresApproval), token).optJSONObject("invite") ?: JSONObject()
    ChatInvite(o.optString("code"), o.l("expiresAt"), null, o.optInt("uses"), o.optBoolean("requiresApproval"))
}

suspend fun FcApi.deleteInvite(token: String, chatId: String, code: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/chats/$chatId/invites/$code", token = token)
}

suspend fun FcApi.joinByInvite(token: String, code: String): Pair<Boolean, ChatItem?> = withContext(Dispatchers.IO) {
    val json = execute("POST", "/api/invites/${enc(code.trim())}/join", JSONObject(), token)
    val joined = json.optBoolean("joined", false)
    val chat = json.optJSONObject("chat")?.let(::parseChat)
    joined to chat
}

suspend fun FcApi.fetchJoinRequests(token: String, chatId: String): List<JoinRequestItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/chats/$chatId/join-requests", token = token).optJSONArray("requests") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        JoinRequestItem(o.optString("id"), o.optString("userId"), o.s("displayName") ?: "User", o.s("username"), o.optLong("createdAt"))
    }
}

suspend fun FcApi.decideJoinRequest(token: String, chatId: String, requestId: String, approve: Boolean) = withContext(Dispatchers.IO) {
    execute("POST", "/api/chats/$chatId/join-requests/$requestId", JSONObject().put("approve", approve), token)
}

suspend fun FcApi.fetchBans(token: String, chatId: String): List<BanItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/chats/$chatId/bans", token = token).optJSONArray("bans") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        BanItem(o.optString("userId"), o.s("displayName") ?: "User", o.optLong("bannedAt"), o.l("until"), o.s("reason"))
    }
}

suspend fun FcApi.unbanMember(token: String, chatId: String, userId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/chats/$chatId/bans/$userId", token = token)
}

suspend fun FcApi.restrictMember(token: String, chatId: String, userId: String, seconds: Long = 3600) = withContext(Dispatchers.IO) {
    execute("POST", "/api/chats/$chatId/members/$userId/restrict", JSONObject().put("seconds", seconds), token)
}

suspend fun FcApi.fetchChatStats(token: String, chatId: String): ChatStats = withContext(Dispatchers.IO) {
    val o = execute("GET", "/api/chats/$chatId/stats", token = token)
    ChatStats(o.optInt("memberCount"), o.optInt("messageCount"), o.optInt("messagesToday"), o.optInt("messagesWeek"), o.optInt("joinedWeek"), o.optInt("activeMembers7d"), o.optInt("bannedCount"))
}

suspend fun FcApi.fetchChatMedia(token: String, chatId: String, type: String = "photo"): List<ChatMessage> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/chats/$chatId/media?type=${enc(type)}&limit=50", token = token).optJSONArray("items") ?: JSONArray()
    (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parseMessage) }
}

suspend fun FcApi.fetchChatLinks(token: String, chatId: String): List<ChatLinkItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/chats/$chatId/links", token = token).optJSONArray("links") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        ChatLinkItem(o.optString("messageId"), o.optString("url"), o.optString("body"), o.s("senderName") ?: "", o.optLong("createdAt"))
    }
}

suspend fun FcApi.exportChatText(token: String, chatId: String): String = withContext(Dispatchers.IO) {
    execute("GET", "/api/chats/$chatId/export?format=text", token = token).optString("text", "")
}

// ---- Topics, Polls, Comments ----

suspend fun FcApi.fetchTopics(token: String, chatId: String): List<ForumTopic> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/chats/$chatId/topics", token = token).optJSONArray("topics") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        ForumTopic(o.optString("id"), o.s("name") ?: "Topic", o.s("iconColor"), o.optBoolean("closed"), o.optBoolean("pinned"), o.optInt("messageCount"), o.l("lastMessageAt"))
    }
}

suspend fun FcApi.createTopic(token: String, chatId: String, name: String, iconColor: String = "#3390EC"): ForumTopic = withContext(Dispatchers.IO) {
    val o = execute("POST", "/api/chats/$chatId/topics", JSONObject().put("name", name).put("iconColor", iconColor), token).optJSONObject("topic") ?: JSONObject()
    ForumTopic(o.optString("id"), o.s("name") ?: name, o.s("iconColor"), o.optBoolean("closed"), o.optBoolean("pinned"), 0, null)
}

suspend fun FcApi.closePoll(token: String, pollId: String): ChatMessage = withContext(Dispatchers.IO) {
    parseMessage(execute("POST", "/api/polls/$pollId/close", JSONObject(), token).optJSONObject("message") ?: JSONObject())
}

suspend fun FcApi.fetchMessageComments(token: String, messageId: String): Pair<Boolean, List<ChatMessage>> = withContext(Dispatchers.IO) {
    val json = execute("GET", "/api/messages/$messageId/comments", token = token)
    val joined = json.optBoolean("joined", false)
    val arr = json.optJSONArray("comments") ?: JSONArray()
    val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parseMessage) }
    joined to list
}

suspend fun FcApi.postMessageComment(token: String, messageId: String, body: String): ChatMessage = withContext(Dispatchers.IO) {
    parseMessage(execute("POST", "/api/messages/$messageId/comments", JSONObject().put("body", body), token).optJSONObject("message") ?: JSONObject())
}

// ---- Message Extras ----

suspend fun FcApi.fetchDraft(token: String, chatId: String): ChatDraft? = withContext(Dispatchers.IO) {
    val o = execute("GET", "/api/chats/$chatId/draft", token = token).optJSONObject("draft") ?: return@withContext null
    val body = o.optString("body", "")
    if (body.isBlank()) null else ChatDraft(body, o.s("replyToId"))
}

suspend fun FcApi.saveDraft(token: String, chatId: String, body: String, replyToId: String? = null) = withContext(Dispatchers.IO) {
    val payload = JSONObject().put("body", body)
    if (!replyToId.isNullOrBlank()) payload.put("replyToId", replyToId)
    runCatching { execute("PUT", "/api/chats/$chatId/draft", payload, token) }
}

suspend fun FcApi.fetchEditHistory(token: String, messageId: String): List<EditHistoryItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/messages/$messageId/edits", token = token).optJSONArray("edits") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        EditHistoryItem(o.optString("body"), o.optLong("editedAt"))
    }
}

suspend fun FcApi.scheduleMessage(token: String, chatId: String, body: String, scheduledFor: Long) = withContext(Dispatchers.IO) {
    execute("POST", "/api/chats/$chatId/scheduled", JSONObject().put("kind", "text").put("body", body).put("scheduledFor", scheduledFor), token)
}

suspend fun FcApi.fetchScheduled(token: String, chatId: String): List<ScheduledMessageItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/chats/$chatId/scheduled", token = token).optJSONArray("scheduled") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        ScheduledMessageItem(o.optString("id"), o.optString("body"), o.optString("kind", "text"), o.optLong("scheduledFor"))
    }
}

suspend fun FcApi.cancelScheduled(token: String, scheduledId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/scheduled/$scheduledId", token = token)
}

suspend fun FcApi.toggleBookmark(token: String, messageId: String, bookmark: Boolean) = withContext(Dispatchers.IO) {
    execute("PUT", "/api/messages/$messageId/mark", JSONObject().put("bookmark", bookmark), token)
}

suspend fun FcApi.fetchMarks(token: String): List<MarkedMessageItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/marks?type=all", token = token).optJSONArray("marks") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        MarkedMessageItem(o.optString("messageId"), o.optString("chatId"), o.s("chatName") ?: "", o.s("senderName") ?: "", o.optString("body"), o.optString("kind", "text"), o.optBoolean("bookmark"), o.optBoolean("important"), o.s("note"), o.optLong("createdAt"))
    }
}

suspend fun FcApi.fetchQuickReplies(token: String): List<QuickReplyItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/quick-replies", token = token).optJSONArray("quickReplies") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        QuickReplyItem(o.optString("id"), o.optString("title"), o.optString("body"))
    }
}

suspend fun FcApi.createQuickReply(token: String, title: String, body: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/quick-replies", JSONObject().put("title", title).put("body", body), token)
}

suspend fun FcApi.deleteQuickReply(token: String, id: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/quick-replies/$id", token = token)
}

suspend fun FcApi.fetchCollections(token: String): List<CollectionItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/collections", token = token).optJSONArray("collections") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        CollectionItem(o.optString("id"), o.optString("name"), o.optInt("count"))
    }
}

suspend fun FcApi.sendBotCallback(token: String, messageId: String, data: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/messages/$messageId/callback", JSONObject().put("data", data), token)
}

// ---- Stories, Highlights ----

suspend fun FcApi.fetchHighlights(token: String): List<HighlightItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/highlights", token = token).optJSONArray("highlights") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        HighlightItem(o.optString("id"), o.optString("title"), o.optInt("storyCount"), o.s("coverUrl"))
    }
}

suspend fun FcApi.shareStoryToChats(token: String, storyId: String, chatIds: List<String>) = withContext(Dispatchers.IO) {
    execute("POST", "/api/stories/$storyId/share", JSONObject().put("chatIds", JSONArray(chatIds)), token)
}

// ---- Social Feed & Posts ----

private fun parsePost(o: JSONObject): PostItem {
    val mediaUrls = mutableListOf<String>()
    val mArr = o.optJSONArray("media")
    if (mArr != null) {
        for (i in 0 until mArr.length()) {
            mArr.optJSONObject(i)?.s("url")?.let(mediaUrls::add)
        }
    }
    return PostItem(
        id = o.optString("id"),
        userId = o.optString("userId"),
        authorName = o.s("authorName") ?: "User",
        authorUsername = o.s("authorUsername"),
        authorAvatarUrl = o.s("authorAvatarUrl"),
        body = o.optString("body"),
        visibility = o.optString("visibility", "public"),
        mediaUrls = mediaUrls,
        likesCount = o.optInt("likesCount"),
        liked = o.optBoolean("liked"),
        commentsCount = o.optInt("commentsCount"),
        repostsCount = o.optInt("repostsCount"),
        createdAt = o.optLong("createdAt"),
    )
}

suspend fun FcApi.fetchFeed(token: String, discover: Boolean = false): List<PostItem> = withContext(Dispatchers.IO) {
    val path = if (discover) "/api/feed/discover?limit=30" else "/api/feed?limit=30"
    val arr = execute("GET", path, token = token).optJSONArray("posts") ?: JSONArray()
    (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parsePost) }
}

suspend fun FcApi.createPost(token: String, body: String, mediaIds: List<String> = emptyList(), visibility: String = "public"): PostItem = withContext(Dispatchers.IO) {
    val payload = JSONObject().put("body", body).put("visibility", visibility)
    if (mediaIds.isNotEmpty()) payload.put("mediaIds", JSONArray(mediaIds))
    parsePost(execute("POST", "/api/posts", payload, token).optJSONObject("post") ?: JSONObject())
}

suspend fun FcApi.deletePost(token: String, postId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/posts/$postId", token = token)
}

suspend fun FcApi.togglePostLike(token: String, postId: String): Pair<Boolean, Int> = withContext(Dispatchers.IO) {
    val o = execute("POST", "/api/posts/$postId/like", JSONObject(), token)
    o.optBoolean("liked") to o.optInt("likesCount")
}

suspend fun FcApi.fetchPostComments(token: String, postId: String): List<PostCommentItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/posts/$postId/comments", token = token).optJSONArray("comments") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        PostCommentItem(o.optString("id"), o.optString("userId"), o.s("authorName") ?: "User", o.s("authorUsername"), o.optString("body"), o.optLong("createdAt"))
    }
}

suspend fun FcApi.addPostComment(token: String, postId: String, body: String): PostCommentItem = withContext(Dispatchers.IO) {
    val o = execute("POST", "/api/posts/$postId/comments", JSONObject().put("body", body), token).optJSONObject("comment") ?: JSONObject()
    PostCommentItem(o.optString("id"), o.optString("userId"), o.s("authorName") ?: "You", o.s("authorUsername"), o.optString("body"), o.optLong("createdAt"))
}

suspend fun FcApi.repostPost(token: String, postId: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/posts/$postId/repost", JSONObject().put("visibility", "public"), token)
}

suspend fun FcApi.fetchTrending(token: String): List<TrendingTopic> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/trending", token = token).optJSONArray("topics") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        TrendingTopic(o.optString("tag"), o.optInt("count"))
    }
}

suspend fun FcApi.fetchSuggestedUsers(token: String): List<SuggestedUser> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/suggested/users", token = token).optJSONArray("users") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        SuggestedUser(o.optString("id"), o.s("displayName") ?: "User", o.s("username"), o.s("avatarUrl"), o.optBoolean("isFollowing"))
    }
}

// ---- Calls Extras ----

suspend fun FcApi.fetchCallHistory(token: String): List<CallHistoryItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/calls/history", token = token).optJSONArray("calls") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        CallHistoryItem(parseCallInfo(o), o.optString("myState", "missed"), o.optString("direction", "incoming"))
    }
}

suspend fun FcApi.fetchScheduledCalls(token: String): List<CallInfo> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/calls/scheduled", token = token).optJSONArray("calls") ?: JSONArray()
    (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parseCallInfo) }
}

suspend fun FcApi.joinCallByLink(token: String, linkToken: String): CallInfo = withContext(Dispatchers.IO) {
    parseCallInfo(execute("POST", "/api/call-links/${enc(linkToken.trim())}/join", JSONObject(), token).optJSONObject("call") ?: JSONObject())
}

// ---- Productivity & Business ----

suspend fun FcApi.fetchNotes(token: String): List<NoteItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/notes", token = token).optJSONArray("notes") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        NoteItem(o.optString("id"), o.optString("title"), o.optString("body"), o.optBoolean("pinned"), o.optLong("updatedAt"))
    }
}

suspend fun FcApi.createNote(token: String, title: String, body: String, pinned: Boolean = false): NoteItem = withContext(Dispatchers.IO) {
    val o = execute("POST", "/api/notes", JSONObject().put("title", title).put("body", body).put("pinned", pinned), token).optJSONObject("note") ?: JSONObject()
    NoteItem(o.optString("id"), o.optString("title"), o.optString("body"), o.optBoolean("pinned"), o.optLong("updatedAt"))
}

suspend fun FcApi.deleteNote(token: String, noteId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/notes/$noteId", token = token)
}

suspend fun FcApi.fetchLists(token: String): List<TaskList> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/lists", token = token).optJSONArray("lists") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val iArr = o.optJSONArray("items") ?: JSONArray()
        val items = (0 until iArr.length()).mapNotNull { j ->
            val itObj = iArr.optJSONObject(j) ?: return@mapNotNull null
            TaskItem(itObj.optString("id"), itObj.optString("text"), itObj.optBoolean("done"))
        }
        TaskList(o.optString("id"), o.optString("title"), items)
    }
}

suspend fun FcApi.createList(token: String, title: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/lists", JSONObject().put("title", title), token)
}

suspend fun FcApi.addListItem(token: String, listId: String, text: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/lists/$listId/items", JSONObject().put("text", text), token)
}

suspend fun FcApi.toggleListItem(token: String, listId: String, itemId: String, done: Boolean) = withContext(Dispatchers.IO) {
    execute("PATCH", "/api/lists/$listId/items/$itemId", JSONObject().put("done", done), token)
}

suspend fun FcApi.deleteList(token: String, listId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/lists/$listId", token = token)
}

suspend fun FcApi.fetchEvents(token: String): List<EventItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/events?upcoming=false", token = token).optJSONArray("events") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        EventItem(o.optString("id"), o.optString("title"), o.s("description"), o.s("location"), o.optLong("startsAt"), o.optLong("endsAt"), o.s("myStatus"), o.optInt("going"), o.optInt("maybe"), o.optInt("notGoing"))
    }
}

suspend fun FcApi.createEvent(token: String, title: String, location: String, startsAt: Long, endsAt: Long) = withContext(Dispatchers.IO) {
    val body = JSONObject().put("title", title).put("startsAt", startsAt).put("endsAt", endsAt)
    if (location.isNotBlank()) body.put("location", location)
    execute("POST", "/api/events", body, token)
}

suspend fun FcApi.rsvpEvent(token: String, eventId: String, status: String) = withContext(Dispatchers.IO) {
    execute("POST", "/api/events/$eventId/rsvp", JSONObject().put("status", status), token)
}

suspend fun FcApi.fetchBusiness(token: String): BusinessProfile = withContext(Dispatchers.IO) {
    val o = execute("GET", "/api/business", token = token).optJSONObject("business") ?: JSONObject()
    BusinessProfile(o.s("name"), o.s("location"), o.s("greeting"), o.s("away"))
}

suspend fun FcApi.fetchBusinessLabels(token: String): List<BusinessLabel> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/business/labels", token = token).optJSONArray("labels") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        BusinessLabel(o.optString("id"), o.optString("name"), o.s("color"))
    }
}

suspend fun FcApi.createBusinessLabel(token: String, name: String, color: String = "#3390EC") = withContext(Dispatchers.IO) {
    execute("POST", "/api/business/labels", JSONObject().put("name", name).put("color", color), token)
}

// ---- Bots, Stickers, AI, E2EE, Media Usage, Export ----

suspend fun FcApi.fetchMyBots(token: String): List<BotItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/bots", token = token).optJSONArray("bots") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        BotItem(o.optString("id"), o.optString("name"), o.optString("username"), o.s("description"), true)
    }
}

suspend fun FcApi.createBot(token: String, name: String, username: String, description: String): Pair<BotItem, String> = withContext(Dispatchers.IO) {
    val body = JSONObject().put("name", name).put("username", username.trim().removePrefix("@")).put("description", description)
    val json = execute("POST", "/api/bots", body, token)
    val o = json.optJSONObject("bot") ?: JSONObject()
    BotItem(o.optString("id"), o.optString("name"), o.optString("username"), o.s("description"), true) to json.optString("token")
}

suspend fun FcApi.deleteBot(token: String, botId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/bots/$botId", token = token)
}

suspend fun FcApi.fetchStickerPacks(token: String): List<StickerPackItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/sticker-packs/search?q=", token = token).optJSONArray("packs") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        StickerPackItem(o.optString("id"), o.optString("name"), o.optString("title"), o.optString("kind", "sticker"), o.optBoolean("installed"))
    }
}

suspend fun FcApi.installStickerPack(token: String, packId: String, install: Boolean) = withContext(Dispatchers.IO) {
    if (install) execute("POST", "/api/sticker-packs/$packId/install", JSONObject(), token)
    else execute("DELETE", "/api/sticker-packs/$packId/install", token = token)
}

suspend fun FcApi.fetchAiStatus(token: String): AiStatus = withContext(Dispatchers.IO) {
    val o = execute("GET", "/api/ai/status", token = token)
    AiStatus(o.optBoolean("available", false), o.s("model"))
}

suspend fun FcApi.aiSummarize(token: String, chatId: String): String = withContext(Dispatchers.IO) {
    execute("POST", "/api/ai/summarize", JSONObject().put("chatId", chatId).put("limit", 80), token).optString("summary", "")
}

suspend fun FcApi.aiTranslate(token: String, messageId: String, targetLang: String): String = withContext(Dispatchers.IO) {
    execute("POST", "/api/ai/translate", JSONObject().put("messageId", messageId).put("targetLang", targetLang), token).optString("translation", "")
}

suspend fun FcApi.aiSmartReplies(token: String, chatId: String): List<String> = withContext(Dispatchers.IO) {
    val arr = execute("POST", "/api/ai/smart-replies", JSONObject().put("chatId", chatId).put("count", 3), token).optJSONArray("replies") ?: JSONArray()
    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
}

suspend fun FcApi.aiAssistant(token: String, prompt: String, chatId: String? = null): String = withContext(Dispatchers.IO) {
    val body = JSONObject().put("prompt", prompt)
    if (!chatId.isNullOrBlank()) body.put("chatId", chatId)
    execute("POST", "/api/ai/assistant", body, token).optString("answer", "")
}

suspend fun FcApi.fetchE2eeStatus(token: String): E2eeStatus = withContext(Dispatchers.IO) {
    val o = execute("GET", "/api/e2ee/status", token = token)
    E2eeStatus(o.optBoolean("available", true), o.optBoolean("default", false), o.optInt("devices", 0), o.optBoolean("backup", false))
}

suspend fun FcApi.fetchE2eeKeys(token: String): List<E2eeDeviceKey> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/e2ee/keys", token = token).optJSONArray("keys") ?: JSONArray()
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        E2eeDeviceKey(o.optString("deviceId"), o.s("label"), o.optLong("createdAt"))
    }
}

suspend fun FcApi.deleteE2eeKey(token: String, deviceId: String) = withContext(Dispatchers.IO) {
    execute("DELETE", "/api/e2ee/keys/${enc(deviceId)}", token = token)
}

suspend fun FcApi.fetchMediaUsage(token: String): MediaUsage = withContext(Dispatchers.IO) {
    val o = execute("GET", "/api/media/usage", token = token)
    MediaUsage(o.optLong("usedBytes"), o.optLong("quotaBytes", 1024L * 1024L * 1024L), o.optLong("dailyUsedBytes"), o.optLong("dailyLimitBytes", 200L * 1024L * 1024L), o.optInt("mediaTtlDays", 30))
}

suspend fun FcApi.exportAccountJson(token: String): String = withContext(Dispatchers.IO) {
    execute("GET", "/api/account/export", token = token).toString(2)
}

suspend fun FcApi.fetchAboutInfo(): String = withContext(Dispatchers.IO) {
    execute("GET", "/api/about").toString(2)
}
