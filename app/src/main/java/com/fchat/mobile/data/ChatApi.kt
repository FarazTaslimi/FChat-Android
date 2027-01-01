package com.fchat.mobile.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ChatPeer(
    val id: String,
    val displayName: String?,
    val username: String?,
    val lastSeenAt: Long?,
    val lastReadAt: Long?,
    val avatarUrl: String?,
)

data class ChatItem(
    val id: String,
    val kind: String,
    val name: String,
    val visibility: String?,
    val ownerId: String,
    val isOwner: Boolean,
    val role: String,
    val memberCount: Int,
    val lastMessage: String?,
    val lastMessageKind: String?,
    val lastMessageAt: Long?,
    val updatedAt: Long,
    val unreadCount: Int,
    val muted: Boolean,
    val archived: Boolean,
    val pinned: Boolean,
    val pinnedAt: Long?,
    val peer: ChatPeer?,
    val avatarUrl: String?,
    val username: String? = null,
    val description: String? = null,
    val rules: String? = null,
    val slowModeSeconds: Int = 0,
    val isForum: Boolean = false,
    val joinApproval: Boolean = false,
    val autoDeleteSeconds: Int = 0,
    val notifyLevel: String = "all",
    val permissions: List<String> = emptyList(),
    val customTitle: String? = null,
)

data class StoryMedia(
    val id: String,
    val kind: String,
    val url: String?,
    val expired: Boolean,
)

data class StorySlideItem(
    val media: StoryMedia?,
    val kind: String,
    val caption: String,
)

data class Story(
    val id: String,
    val userId: String,
    val displayName: String?,
    val avatarUrl: String?,
    val caption: String,
    val kind: String,
    val items: List<StorySlideItem>,
    val createdAt: Long,
    val viewed: Boolean,
    val mine: Boolean,
    val viewsCount: Int = 0,
    val expiresAt: Long = 0L,
    val reactions: List<ChatReaction> = emptyList(),
)

data class FolderRule(
    val kind: String? = null,
    val unread: Boolean? = null,
    val muted: Boolean? = null,
    val contacts: Boolean? = null,
)

data class ChatFolder(
    val id: String,
    val name: String,
    val icon: String?,
    val includeRule: FolderRule?,
    val position: Int,
)

data class ChatMedia(
    val id: String,
    val kind: String,
    val mimeType: String?,
    val fileName: String?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val url: String?,
    val expired: Boolean,
)

data class ChatLinkPreview(
    val url: String,
    val title: String?,
    val description: String?,
    val imageUrl: String?,
    val siteName: String?,
)

data class ChatReply(
    val id: String,
    val senderName: String,
    val body: String,
    val kind: String,
    val deleted: Boolean,
)

data class ChatReaction(
    val emoji: String,
    val count: Int,
    val mine: Boolean,
)

data class ChatPollOption(
    val id: String,
    val text: String,
    val votes: Int,
    val voted: Boolean,
)

data class ChatPoll(
    val id: String = "",
    val question: String,
    val totalVotes: Int,
    val options: List<ChatPollOption>,
    val anonymous: Boolean = true,
    val multipleChoice: Boolean = false,
    val closed: Boolean = false,
    val correctOptionId: String? = null,
)

data class ChatMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val body: String,
    val kind: String,
    val media: ChatMedia?,
    val createdAt: Long,
    val editedAt: Long?,
    val deletedAt: Long?,
    val replyTo: ChatReply?,
    val reactions: List<ChatReaction>,
    val pinnedAt: Long?,
    val clientId: String?,
    val forwardedFromId: String?,
    val preview: ChatLinkPreview?,
    val poll: ChatPoll?,
    val pending: Boolean = false,
    val topicId: String? = null,
    val silent: Boolean = false,
    val expiresAt: Long? = null,
    val editsCount: Int = 0,
    val discussionMessageId: String? = null,
    val inlineButtons: List<List<BotButton>> = emptyList(),
    val isEncrypted: Boolean = false,
)

data class BotButton(
    val text: String,
    val callbackData: String? = null,
    val url: String? = null,
)

data class ChatRead(
    val userId: String,
    val lastReadAt: Long,
)

data class ChatMessagesPage(
    val chat: ChatItem,
    val messages: List<ChatMessage>,
    val reads: List<ChatRead>,
    val hasMore: Boolean,
)

private fun JSONObject.str(name: String): String? {
    if (!has(name) || isNull(name)) return null
    return optString(name).takeIf { it.isNotBlank() && it != "null" }
}

private fun JSONObject.longOrNull(name: String): Long? {
    if (!has(name) || isNull(name)) return null
    return optLong(name)
}

private fun JSONObject.intOrNull(name: String): Int? {
    if (!has(name) || isNull(name)) return null
    return optInt(name)
}

private fun JSONObject.boolOrNull(name: String): Boolean? {
    if (!has(name) || isNull(name)) return null
    return optBoolean(name)
}

private fun parsePeer(json: JSONObject?): ChatPeer? {
    if (json == null) return null
    return ChatPeer(
        id = json.optString("id"),
        displayName = json.str("displayName"),
        username = json.str("username"),
        lastSeenAt = json.longOrNull("lastSeenAt"),
        lastReadAt = json.longOrNull("lastReadAt"),
        avatarUrl = json.str("avatarUrl"),
    )
}

internal fun parseChat(json: JSONObject): ChatItem = ChatItem(
    id = json.optString("id"),
    kind = json.optString("kind", "direct"),
    name = json.str("name") ?: "",
    visibility = json.str("visibility"),
    ownerId = json.optString("ownerId"),
    isOwner = json.optBoolean("isOwner", false),
    role = json.optString("role", "member"),
    memberCount = json.optInt("memberCount", 0),
    lastMessage = if (json.has("lastMessage") && !json.isNull("lastMessage")) json.optString("lastMessage") else null,
    lastMessageKind = json.str("lastMessageKind"),
    lastMessageAt = json.longOrNull("lastMessageAt"),
    updatedAt = json.optLong("updatedAt", 0L),
    unreadCount = json.optInt("unreadCount", 0),
    muted = json.optBoolean("muted", false),
    archived = json.optBoolean("archived", false),
    pinned = json.optBoolean("pinned", false),
    pinnedAt = json.longOrNull("pinnedAt"),
    peer = parsePeer(json.optJSONObject("peer")),
    avatarUrl = json.str("avatarUrl"),
    username = json.str("username"),
    description = json.str("description"),
    rules = json.str("rules"),
    slowModeSeconds = json.optInt("slowModeSeconds", 0),
    isForum = json.optBoolean("isForum", false),
    joinApproval = json.optBoolean("joinApproval", false),
    autoDeleteSeconds = json.optInt("autoDeleteSeconds", 0),
    notifyLevel = json.str("notifyLevel") ?: "all",
    permissions = buildList {
        val pArr = json.optJSONArray("permissions")
        if (pArr != null) for (i in 0 until pArr.length()) pArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
    },
    customTitle = json.str("customTitle"),
)

private fun parseStoryMedia(json: JSONObject?): StoryMedia? {
    if (json == null) return null
    return StoryMedia(
        id = json.optString("id"),
        kind = json.optString("kind", "photo"),
        url = json.str("url"),
        expired = json.optBoolean("expired", false),
    )
}

internal fun parseStory(json: JSONObject): Story {
    val items = mutableListOf<StorySlideItem>()
    val arr = json.optJSONArray("items")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            items.add(
                StorySlideItem(
                    media = parseStoryMedia(item.optJSONObject("media")),
                    kind = item.optString("kind", "photo"),
                    caption = item.optString("caption", ""),
                ),
            )
        }
    }
    return Story(
        id = json.optString("id"),
        userId = json.optString("userId"),
        displayName = json.str("displayName"),
        avatarUrl = json.str("avatarUrl"),
        caption = json.optString("caption", ""),
        kind = json.optString("kind", "photo"),
        items = items,
        createdAt = json.optLong("createdAt", 0L),
        viewed = json.optBoolean("viewed", false),
        mine = json.optBoolean("mine", false),
        viewsCount = json.optInt("viewsCount", 0),
        expiresAt = json.optLong("expiresAt", 0L),
        reactions = parseReactions(json),
    )
}

private fun parseRule(json: JSONObject?): FolderRule? {
    if (json == null) return null
    return FolderRule(
        kind = json.str("kind"),
        unread = json.boolOrNull("unread"),
        muted = json.boolOrNull("muted"),
        contacts = json.boolOrNull("contacts"),
    )
}

private fun parseFolder(json: JSONObject): ChatFolder = ChatFolder(
    id = json.optString("id"),
    name = json.str("name") ?: "",
    icon = json.str("icon"),
    includeRule = parseRule(json.optJSONObject("includeRule")),
    position = json.optInt("position", 0),
)

private fun ruleJson(rule: String): JSONObject = when (rule) {
    "group" -> JSONObject().put("kind", "group")
    "channel" -> JSONObject().put("kind", "channel")
    "unread" -> JSONObject().put("unread", true)
    else -> JSONObject().put("kind", "direct")
}

internal fun chatFromResponse(json: JSONObject): ChatItem =
    parseChat(json.optJSONObject("chat") ?: JSONObject())

private fun parseMedia(json: JSONObject?): ChatMedia? {
    if (json == null) return null
    return ChatMedia(
        id = json.optString("id"),
        kind = json.str("kind") ?: "photo",
        mimeType = json.str("mimeType"),
        fileName = json.str("fileName"),
        durationMs = json.longOrNull("durationMs"),
        width = json.intOrNull("width"),
        height = json.intOrNull("height"),
        url = json.str("url"),
        expired = json.optBoolean("expired", false),
    )
}

private fun parsePreview(json: JSONObject?): ChatLinkPreview? {
    if (json == null) return null
    val url = json.str("url") ?: return null
    return ChatLinkPreview(
        url = url,
        title = json.str("title"),
        description = json.str("description"),
        imageUrl = json.str("imageUrl"),
        siteName = json.str("siteName"),
    )
}

private fun parseReply(json: JSONObject?): ChatReply? {
    if (json == null) return null
    return ChatReply(
        id = json.optString("id"),
        senderName = json.optString("senderName"),
        body = json.optString("body"),
        kind = json.str("kind") ?: "text",
        deleted = json.optBoolean("deleted", false),
    )
}

private fun parseReactions(json: JSONObject): List<ChatReaction> {
    val arr = json.optJSONArray("reactions") ?: return emptyList()
    val list = mutableListOf<ChatReaction>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val emoji = item.str("emoji") ?: continue
        list.add(
            ChatReaction(
                emoji = emoji,
                count = item.optInt("count", 0),
                mine = item.optBoolean("mine", false),
            ),
        )
    }
    return list
}

fun parsePoll(json: JSONObject?): ChatPoll? {
    if (json == null) return null
    val options = mutableListOf<ChatPollOption>()
    val arr = json.optJSONArray("options")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            options.add(
                ChatPollOption(
                    id = item.optString("id"),
                    text = item.optString("text"),
                    votes = item.optInt("votes", 0),
                    voted = item.optBoolean("voted", false),
                ),
            )
        }
    }
    return ChatPoll(
        id = json.optString("id"),
        question = json.optString("question"),
        totalVotes = json.optInt("totalVotes", 0),
        options = options,
        anonymous = json.optBoolean("anonymous", true),
        multipleChoice = json.optBoolean("multipleChoice", false),
        closed = json.optBoolean("closed", false),
        correctOptionId = json.str("correctOptionId"),
    )
}

fun parseMessage(json: JSONObject): ChatMessage = ChatMessage(
    id = json.optString("id"),
    chatId = json.optString("chatId"),
    senderId = json.optString("senderId"),
    senderName = json.str("senderName") ?: "User",
    body = json.optString("body"),
    kind = json.str("kind") ?: "text",
    media = parseMedia(json.optJSONObject("media")),
    createdAt = json.optLong("createdAt", 0L),
    editedAt = json.longOrNull("editedAt"),
    deletedAt = json.longOrNull("deletedAt"),
    replyTo = parseReply(json.optJSONObject("replyTo")),
    reactions = parseReactions(json),
    pinnedAt = json.longOrNull("pinnedAt"),
    clientId = json.str("clientId"),
    forwardedFromId = json.str("forwardedFromId"),
    preview = parsePreview(json.optJSONObject("preview")),
    poll = parsePoll(json.optJSONObject("poll")),
    topicId = json.str("topicId"),
    silent = json.optBoolean("silent", false),
    expiresAt = json.longOrNull("expiresAt"),
    editsCount = json.optInt("editsCount", 0),
    discussionMessageId = json.str("discussionMessageId"),
    inlineButtons = parseInlineButtons(json.optJSONObject("replyMarkup")),
    isEncrypted = json.has("e2ee") && !json.isNull("e2ee"),
)

private fun parseInlineButtons(markup: JSONObject?): List<List<BotButton>> {
    val rows = markup?.optJSONArray("inline_keyboard") ?: return emptyList()
    val result = mutableListOf<List<BotButton>>()
    for (i in 0 until rows.length()) {
        val rowArr = rows.optJSONArray(i) ?: continue
        val row = mutableListOf<BotButton>()
        for (j in 0 until rowArr.length()) {
            val btn = rowArr.optJSONObject(j) ?: continue
            val text = btn.str("text") ?: continue
            row.add(BotButton(text = text, callbackData = btn.str("callback_data"), url = btn.str("url")))
        }
        if (row.isNotEmpty()) result.add(row)
    }
    return result
}

private fun parseReads(json: JSONObject): List<ChatRead> {
    val arr = json.optJSONArray("reads") ?: return emptyList()
    val list = mutableListOf<ChatRead>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        list.add(ChatRead(userId = item.optString("userId"), lastReadAt = item.optLong("lastReadAt", 0L)))
    }
    return list
}

private fun messageFromResponse(json: JSONObject): ChatMessage =
    parseMessage(json.optJSONObject("message") ?: JSONObject())

suspend fun FcApi.fetchMessages(
    token: String,
    chatId: String,
    limit: Int = 50,
    before: String? = null,
    after: String? = null,
    topicId: String? = null,
): ChatMessagesPage = withContext(Dispatchers.IO) {
    val query = buildString {
        append("?limit=").append(limit)
        if (!before.isNullOrBlank()) append("&before=").append(before)
        if (!after.isNullOrBlank()) append("&after=").append(after)
        if (!topicId.isNullOrBlank()) append("&topicId=").append(topicId)
    }
    val json = execute("GET", "/api/chats/$chatId/messages$query", token = token)
    val arr = json.optJSONArray("messages") ?: JSONArray()
    val list = mutableListOf<ChatMessage>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        list.add(parseMessage(item))
    }
    ChatMessagesPage(
        chat = parseChat(json.optJSONObject("chat") ?: JSONObject()),
        messages = list,
        reads = parseReads(json),
        hasMore = json.optBoolean("hasMore", false),
    )
}

suspend fun FcApi.fetchPinnedMessages(token: String, chatId: String): List<ChatMessage> =
    withContext(Dispatchers.IO) {
        val arr = execute("GET", "/api/chats/$chatId/pinned", token = token).optJSONArray("messages") ?: JSONArray()
        val list = mutableListOf<ChatMessage>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            list.add(parseMessage(item))
        }
        list
    }

suspend fun FcApi.sendMessage(
    token: String,
    chatId: String,
    body: String,
    clientId: String,
    replyToId: String? = null,
    topicId: String? = null,
    silent: Boolean = false,
): ChatMessage = withContext(Dispatchers.IO) {
    val payload = JSONObject().put("body", body).put("clientId", clientId)
    if (!replyToId.isNullOrBlank()) payload.put("replyToId", replyToId)
    if (!topicId.isNullOrBlank()) payload.put("topicId", topicId)
    if (silent) payload.put("silent", true)
    messageFromResponse(execute("POST", "/api/chats/$chatId/messages", payload, token))
}

suspend fun FcApi.reactMessage(token: String, messageId: String, emoji: String): ChatMessage =
    withContext(Dispatchers.IO) {
        val payload = JSONObject().put("emoji", emoji)
        messageFromResponse(execute("POST", "/api/messages/$messageId/reactions", payload, token))
    }

suspend fun FcApi.setMessagePinned(token: String, messageId: String, pinned: Boolean): ChatMessage =
    withContext(Dispatchers.IO) {
        val method = if (pinned) "POST" else "DELETE"
        messageFromResponse(execute(method, "/api/messages/$messageId/pin", token = token))
    }

suspend fun FcApi.deleteMessage(token: String, messageId: String) {
    withContext(Dispatchers.IO) {
        execute("DELETE", "/api/messages/$messageId", token = token)
    }
}

suspend fun FcApi.fetchChats(token: String): List<ChatItem> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/chats", token = token).optJSONArray("chats") ?: JSONArray()
    (0 until arr.length()).mapNotNull { index -> arr.optJSONObject(index)?.let(::parseChat) }
}

suspend fun FcApi.fetchStories(token: String): List<Story> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/stories", token = token).optJSONArray("stories") ?: JSONArray()
    (0 until arr.length()).mapNotNull { index -> arr.optJSONObject(index)?.let(::parseStory) }
}

suspend fun FcApi.fetchFolders(token: String): List<ChatFolder> = withContext(Dispatchers.IO) {
    val arr = execute("GET", "/api/folders", token = token).optJSONArray("folders") ?: JSONArray()
    (0 until arr.length()).mapNotNull { index -> arr.optJSONObject(index)?.let(::parseFolder) }
}

suspend fun FcApi.createFolder(token: String, name: String, icon: String, rule: String): ChatFolder =
    withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("name", name)
            .put("icon", icon)
            .put("includeRule", ruleJson(rule))
        val json = execute("POST", "/api/folders", body, token)
        parseFolder(json.optJSONObject("folder") ?: JSONObject())
    }

suspend fun FcApi.updateFolder(
    token: String,
    id: String,
    name: String,
    icon: String,
    rule: String?,
): ChatFolder = withContext(Dispatchers.IO) {
    val body = JSONObject().put("name", name).put("icon", icon)
    if (rule != null) body.put("includeRule", ruleJson(rule))
    val json = execute("PATCH", "/api/folders/$id", body, token)
    parseFolder(json.optJSONObject("folder") ?: JSONObject())
}

suspend fun FcApi.deleteFolder(token: String, id: String) {
    withContext(Dispatchers.IO) {
        execute("DELETE", "/api/folders/$id", token = token)
    }
}

suspend fun FcApi.setChatPinned(token: String, id: String, pinned: Boolean): ChatItem =
    withContext(Dispatchers.IO) {
        val json = execute("POST", "/api/chats/$id/pin", JSONObject().put("pinned", pinned), token)
        chatFromResponse(json)
    }

suspend fun FcApi.setChatArchived(token: String, id: String, archived: Boolean): ChatItem =
    withContext(Dispatchers.IO) {
        val json = execute("POST", "/api/chats/$id/archive", JSONObject().put("archived", archived), token)
        chatFromResponse(json)
    }

suspend fun FcApi.setChatMuted(token: String, id: String, muted: Boolean): ChatItem =
    withContext(Dispatchers.IO) {
        val json = execute("POST", "/api/chats/$id/mute", JSONObject().put("muted", muted), token)
        chatFromResponse(json)
    }

suspend fun FcApi.markChatRead(token: String, id: String) {
    withContext(Dispatchers.IO) {
        execute("POST", "/api/chats/$id/read", JSONObject(), token)
    }
}

suspend fun FcApi.markChatUnread(token: String, id: String): ChatItem =
    withContext(Dispatchers.IO) {
        val json = execute("POST", "/api/chats/$id/unread", JSONObject(), token)
        chatFromResponse(json)
    }

suspend fun FcApi.createChat(token: String, kind: String, name: String, visibility: String): ChatItem =
    withContext(Dispatchers.IO) {
        val body = JSONObject().put("kind", kind).put("name", name).put("visibility", visibility)
        val json = execute("POST", "/api/chats", body, token)
        chatFromResponse(json)
    }

suspend fun FcApi.deleteChat(token: String, id: String) {
    withContext(Dispatchers.IO) {
        execute("DELETE", "/api/chats/$id", token = token)
    }
}

suspend fun FcApi.leaveChat(token: String, id: String) {
    withContext(Dispatchers.IO) {
        execute("POST", "/api/chats/$id/leave", JSONObject(), token)
    }
}

suspend fun FcApi.viewStory(token: String, id: String) {
    withContext(Dispatchers.IO) {
        execute("POST", "/api/stories/$id/view", JSONObject(), token)
    }
}

suspend fun FcApi.reactStory(token: String, id: String, emoji: String) {
    withContext(Dispatchers.IO) {
        execute("POST", "/api/stories/$id/reactions", JSONObject().put("emoji", emoji), token)
    }
}

suspend fun FcApi.replyStory(token: String, id: String, body: String) {
    withContext(Dispatchers.IO) {
        execute("POST", "/api/stories/$id/reply", JSONObject().put("body", body), token)
    }
}
