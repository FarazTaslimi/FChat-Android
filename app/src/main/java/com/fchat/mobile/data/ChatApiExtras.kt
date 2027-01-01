package com.fchat.mobile.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ChatMember(
    val id: String,
    val displayName: String,
    val username: String?,
    val role: String,
    val avatarUrl: String?,
)

data class StoryViewer(
    val id: String,
    val displayName: String,
    val username: String?,
    val viewedAt: Long,
)

data class CallParticipant(
    val userId: String,
    val displayName: String,
    val state: String,
    val muted: Boolean,
    val video: Boolean,
    val screenShare: Boolean,
    val raisedHand: Boolean,
)

data class CallInfo(
    val id: String,
    val chatId: String?,
    val creatorId: String,
    val calleeId: String?,
    val kind: String,
    val title: String?,
    val status: String,
    val startedAt: Long?,
    val endedAt: Long?,
    val participants: List<CallParticipant>,
)

private fun JSONObject.strOrNull(name: String): String? {
    if (!has(name) || isNull(name)) return null
    return optString(name).takeIf { it.isNotBlank() && it != "null" }
}

private fun parseMember(json: JSONObject): ChatMember = ChatMember(
    id = json.optString("id"),
    displayName = json.strOrNull("displayName") ?: "User",
    username = json.strOrNull("username"),
    role = json.optString("role", "member"),
    avatarUrl = json.strOrNull("avatarUrl"),
)

internal fun parseCallInfo(json: JSONObject): CallInfo {
    val participants = mutableListOf<CallParticipant>()
    val arr = json.optJSONArray("participants")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            participants.add(
                CallParticipant(
                    userId = p.optString("userId"),
                    displayName = p.strOrNull("displayName") ?: "User",
                    state = p.optString("state", "invited"),
                    muted = p.optBoolean("muted", false),
                    video = p.optBoolean("video", false),
                    screenShare = p.optBoolean("screenShare", false),
                    raisedHand = p.optBoolean("raisedHand", false),
                ),
            )
        }
    }
    return CallInfo(
        id = json.optString("id"),
        chatId = json.strOrNull("chatId"),
        creatorId = json.optString("creatorId"),
        calleeId = json.strOrNull("calleeId"),
        kind = json.optString("kind", "voice"),
        title = json.strOrNull("title"),
        status = json.optString("status", "active"),
        startedAt = if (json.has("startedAt") && !json.isNull("startedAt")) json.optLong("startedAt") else null,
        endedAt = if (json.has("endedAt") && !json.isNull("endedAt")) json.optLong("endedAt") else null,
        participants = participants,
    )
}

private fun parseUpload(json: JSONObject): String = json.optString("id")

private fun parseStoryViewer(json: JSONObject): StoryViewer = StoryViewer(
    id = json.optString("id"),
    displayName = json.strOrNull("displayName") ?: "User",
    username = json.strOrNull("username"),
    viewedAt = json.optLong("viewedAt", 0L),
)

suspend fun FcApi.uploadMedia(
    token: String,
    kind: String,
    bytes: ByteArray,
    mimeType: String,
    fileName: String,
    durationMs: Long? = null,
    width: Int? = null,
    height: Int? = null,
): String = withContext(Dispatchers.IO) {
    val payload = JSONObject()
        .put("kind", kind)
        .put("mimeType", mimeType)
        .put("sizeBytes", bytes.size)
        .put("fileName", fileName.take(180))
    if (durationMs != null) payload.put("durationMs", durationMs)
    if (width != null) payload.put("width", width)
    if (height != null) payload.put("height", height)
    val media = execute("POST", "/api/media", payload, token).optJSONObject("media")
        ?: throw FcException(null, "Upload failed")
    val id = media.optString("id")
    val uploadUrl = media.strOrNull("uploadUrl") ?: throw FcException(null, "Upload failed")
    uploadBytes(uploadUrl, media.optJSONObject("uploadHeaders"), bytes, mimeType)
    id
}

suspend fun FcApi.sendMediaMessage(
    token: String,
    chatId: String,
    kind: String,
    mediaId: String,
    body: String,
    clientId: String,
    replyToId: String? = null,
): ChatMessage = withContext(Dispatchers.IO) {
    val payload = JSONObject()
        .put("kind", kind)
        .put("mediaId", mediaId)
        .put("body", body)
        .put("clientId", clientId)
    if (!replyToId.isNullOrBlank()) payload.put("replyToId", replyToId)
    parseMessage(
        execute("POST", "/api/chats/$chatId/messages", payload, token).optJSONObject("message") ?: JSONObject(),
    )
}

suspend fun FcApi.editMessage(token: String, messageId: String, body: String): ChatMessage =
    withContext(Dispatchers.IO) {
        val payload = JSONObject().put("body", body)
        parseMessage(
            execute("PATCH", "/api/messages/$messageId", payload, token).optJSONObject("message") ?: JSONObject(),
        )
    }

suspend fun FcApi.forwardMessages(token: String, messageIds: List<String>, toChatIds: List<String>): List<ChatMessage> =
    withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("messageIds", JSONArray(messageIds))
            .put("toChatIds", JSONArray(toChatIds))
        val json = execute("POST", "/api/messages/bulk-forward", payload, token)
        val arr = json.optJSONArray("messages") ?: JSONArray()
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parseMessage) }
    }

suspend fun FcApi.bulkDeleteMessages(token: String, messageIds: List<String>) {
    withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("messageIds", JSONArray(messageIds))
            .put("scope", "all")
        execute("POST", "/api/messages/bulk-delete", payload, token)
    }
}

suspend fun FcApi.createPoll(
    token: String,
    chatId: String,
    question: String,
    options: List<String>,
    anonymous: Boolean,
    multipleChoice: Boolean = false,
): ChatMessage = withContext(Dispatchers.IO) {
    val payload = JSONObject()
        .put("question", question)
        .put("options", JSONArray(options))
        .put("anonymous", anonymous)
        .put("multipleChoice", multipleChoice)
    parseMessage(
        execute("POST", "/api/chats/$chatId/polls", payload, token).optJSONObject("message") ?: JSONObject(),
    )
}

suspend fun FcApi.votePoll(token: String, pollId: String, optionIds: List<String>): ChatMessage =
    withContext(Dispatchers.IO) {
        val payload = JSONObject().put("optionIds", JSONArray(optionIds))
        parseMessage(
            execute("POST", "/api/polls/$pollId/vote", payload, token).optJSONObject("message") ?: JSONObject(),
        )
    }

suspend fun FcApi.reportContent(token: String, targetType: String, targetId: String, reason: String = "spam", note: String = "") {
    withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("targetType", targetType)
            .put("targetId", targetId)
            .put("reason", reason)
        if (note.isNotBlank()) payload.put("note", note)
        execute("POST", "/api/reports", payload, token)
    }
}

suspend fun FcApi.fetchMembers(token: String, chatId: String): List<ChatMember> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/chats/$chatId/members", token = token).optJSONArray("members") ?: JSONArray()
    (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parseMember) }
}

suspend fun FcApi.addMember(token: String, chatId: String, userId: String) {
    withContext(Dispatchers.IO) {
        execute("POST", "/api/chats/$chatId/members", JSONObject().put("userId", userId), token)
    }
}

suspend fun FcApi.removeMember(token: String, chatId: String, userId: String, ban: Boolean = false) {
    withContext(Dispatchers.IO) {
        execute("DELETE", "/api/chats/$chatId/members/$userId", JSONObject().put("ban", ban), token)
    }
}

suspend fun FcApi.setMemberRole(token: String, chatId: String, userId: String, role: String) {
    withContext(Dispatchers.IO) {
        execute("PATCH", "/api/chats/$chatId/members/$userId", JSONObject().put("role", role), token)
    }
}

suspend fun FcApi.updateChatInfo(
    token: String,
    chatId: String,
    name: String? = null,
    visibility: String? = null,
    avatarMediaId: String? = null,
): ChatItem = withContext(Dispatchers.IO) {
    val payload = JSONObject()
    if (name != null) payload.put("name", name)
    if (visibility != null) payload.put("visibility", visibility)
    if (avatarMediaId != null) payload.put("avatarMediaId", avatarMediaId)
    chatFromResponse(execute("PATCH", "/api/chats/$chatId", payload, token))
}

suspend fun FcApi.searchPeople(token: String, query: String): List<ChatMember> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/users/search?q=" + java.net.URLEncoder.encode(query, "UTF-8"), token = token)
        .optJSONArray("users") ?: JSONArray()
    (0 until arr.length()).mapNotNull { index ->
        val o = arr.optJSONObject(index) ?: return@mapNotNull null
        ChatMember(
            id = o.optString("id"),
            displayName = o.strOrNull("displayName") ?: "User",
            username = o.strOrNull("username"),
            role = "member",
            avatarUrl = o.strOrNull("avatarUrl"),
        )
    }
}

suspend fun FcApi.createStory(
    token: String,
    mediaIds: List<String>,
    caption: String,
    audience: String,
    expiresInSeconds: Long? = null,
): Story = withContext(Dispatchers.IO) {
    val payload = JSONObject()
        .put("mediaIds", JSONArray(mediaIds))
        .put("caption", caption.take(1000))
        .put("audience", audience)
    if (expiresInSeconds != null) payload.put("expiresInSeconds", expiresInSeconds)
    parseStory(execute("POST", "/api/stories", payload, token).optJSONObject("story") ?: JSONObject())
}

suspend fun FcApi.deleteStory(token: String, storyId: String) {
    withContext(Dispatchers.IO) {
        execute("DELETE", "/api/stories/$storyId", token = token)
    }
}

suspend fun FcApi.fetchStoryViewers(token: String, storyId: String): List<StoryViewer> =
    withContext(Dispatchers.IO) {
        val arr = execute("GET", "/api/stories/$storyId/viewers", token = token).optJSONArray("viewers") ?: JSONArray()
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parseStoryViewer) }
    }

suspend fun FcApi.reactStoryFull(token: String, storyId: String, emoji: String): Story =
    withContext(Dispatchers.IO) {
        val payload = JSONObject().put("emoji", emoji)
        parseStory(execute("POST", "/api/stories/$storyId/reactions", payload, token).optJSONObject("story") ?: JSONObject())
    }

suspend fun FcApi.startCall(
    token: String,
    chatId: String? = null,
    userId: String? = null,
    kind: String = "voice",
    title: String? = null,
): CallInfo = withContext(Dispatchers.IO) {
    val payload = JSONObject().put("kind", kind)
    if (!chatId.isNullOrBlank()) payload.put("chatId", chatId)
    if (!userId.isNullOrBlank()) payload.put("userId", userId)
    if (!title.isNullOrBlank()) payload.put("title", title)
    parseCallInfo(execute("POST", "/api/calls", payload, token).optJSONObject("call") ?: JSONObject())
}

suspend fun FcApi.joinCall(token: String, callId: String): CallInfo = withContext(Dispatchers.IO) {
    parseCallInfo(execute("POST", "/api/calls/$callId/join", JSONObject(), token).optJSONObject("call") ?: JSONObject())
}

suspend fun FcApi.leaveCall(token: String, callId: String) {
    withContext(Dispatchers.IO) {
        runCatching { execute("POST", "/api/calls/$callId/leave", JSONObject(), token) }
    }
}

suspend fun FcApi.endCall(token: String, callId: String) {
    withContext(Dispatchers.IO) {
        runCatching { execute("POST", "/api/calls/$callId/end", JSONObject(), token) }
    }
}

suspend fun FcApi.setCallState(
    token: String,
    callId: String,
    muted: Boolean? = null,
    video: Boolean? = null,
    screenShare: Boolean? = null,
    raisedHand: Boolean? = null,
) {
    withContext(Dispatchers.IO) {
        val payload = JSONObject()
        if (muted != null) payload.put("muted", muted)
        if (video != null) payload.put("video", video)
        if (screenShare != null) payload.put("screenShare", screenShare)
        if (raisedHand != null) payload.put("raisedHand", raisedHand)
        execute("PATCH", "/api/calls/$callId/me", payload, token)
    }
}

suspend fun FcApi.fetchActiveCalls(token: String): List<CallInfo> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/calls/active", token = token).optJSONArray("calls") ?: JSONArray()
    (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parseCallInfo) }
}

suspend fun FcApi.blockUser(token: String, userId: String) {
    withContext(Dispatchers.IO) {
        execute("POST", "/api/blocks", JSONObject().put("userId", userId), token)
    }
}

data class ContactInfo(val id: String, val displayName: String, val username: String?, val email: String? = null)

suspend fun FcApi.fetchContacts(token: String): List<ContactInfo> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/contacts", token = token).optJSONArray("contacts") ?: JSONArray()
    (0 until arr.length()).mapNotNull { index ->
        val o = arr.optJSONObject(index) ?: return@mapNotNull null
        ContactInfo(
            id = o.optString("id"),
            displayName = o.strOrNull("displayName") ?: "User",
            username = o.strOrNull("username"),
            email = o.strOrNull("email"),
        )
    }
}

suspend fun FcApi.addContact(token: String, email: String): ContactInfo = withContext(Dispatchers.IO) {
    val o = execute("POST", "/api/contacts", JSONObject().put("email", email.trim()), token)
        .optJSONObject("contact") ?: JSONObject()
    ContactInfo(
        id = o.optString("id"),
        displayName = o.strOrNull("displayName") ?: "User",
        username = o.strOrNull("username"),
        email = o.strOrNull("email"),
    )
}
