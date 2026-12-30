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

private fun parseChat(json: JSONObject): ChatItem = ChatItem(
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

private fun parseStory(json: JSONObject): Story {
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

private fun chatFromResponse(json: JSONObject): ChatItem =
    parseChat(json.optJSONObject("chat") ?: JSONObject())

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
