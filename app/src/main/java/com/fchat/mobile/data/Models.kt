package com.fchat.mobile.data

import com.google.gson.annotations.SerializedName

data class ApiError(val error: String? = null, val code: String? = null)
data class OkResponse(val ok: Boolean = false)

data class EmailRequest(val email: String)
data class CodeRequest(val email: String, val code: String)
data class DisplayNameRequest(val displayName: String)
data class PasswordRequest(val password: String)
data class MessageSendRequest(
    val body: String,
    val clientId: String,
    val kind: String = "text",
    val replyToId: String? = null,
    val silent: Boolean = false
)

data class AuthStartResponse(
    val ok: Boolean = false,
    val expiresIn: Int? = null,
    val deliveredTo: String? = null,
    val devCode: String? = null
)

data class AuthVerifyResponse(
    val user: User,
    val token: String,
    val expiresAt: Long,
    val created: Boolean = false
)

data class User(
    val id: String,
    val email: String,
    val createdAt: Long? = null,
    val displayName: String? = null,
    val username: String? = null,
    val bio: String? = null,
    val emojiStatus: String? = null,
    val hasPassword: Boolean = false,
    val lastSeenAt: Long? = null,
    val avatarUrl: String? = null,
    val discoverable: Boolean = true,
    val dmPolicy: String = "everyone"
)

data class MeResponse(val user: User)
data class UserResponse(val user: User)
data class ChatsResponse(val chats: List<Chat> = emptyList())

data class Chat(
    val id: String,
    val kind: String,
    val name: String,
    val lastMessage: String? = null,
    val lastMessageKind: String? = null,
    val lastMessageAt: Long? = null,
    val updatedAt: Long? = null,
    val unreadCount: Int = 0,
    val muted: Boolean = false,
    val archived: Boolean = false,
    val pinned: Boolean = false,
    val peer: ChatPeer? = null,
    val avatarUrl: String? = null,
    val isOwner: Boolean = false,
    val role: String? = null
)

data class ChatPeer(
    val id: String,
    val displayName: String? = null,
    val username: String? = null,
    val lastSeenAt: Long? = null,
    val lastReadAt: Long? = null,
    val avatarUrl: String? = null
)

data class MessagesResponse(
    val chat: Chat? = null,
    val messages: List<Message> = emptyList(),
    val reads: List<ChatRead> = emptyList(),
    val hasMore: Boolean = false
)

data class ChatRead(val userId: String, val lastReadAt: Long)

data class Message(
    val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String? = null,
    val body: String = "",
    val kind: String = "text",
    val media: MediaInfo? = null,
    val createdAt: Long,
    val editedAt: Long? = null,
    val deletedAt: Long? = null,
    val clientId: String? = null,
    val replyTo: ReplyPreview? = null,
    val pinnedAt: Long? = null,
    val forwardedFromId: String? = null,
    val reactions: List<MessageReaction> = emptyList(),
    val poll: PollInfo? = null,
    val expiresAt: Long? = null,
    val topicId: String? = null,
    val e2ee: com.google.gson.JsonObject? = null
)

data class MediaInfo(
    val id: String,
    val kind: String,
    val mimeType: String,
    val sizeBytes: Long,
    val fileName: String? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val url: String? = null,
    val expired: Boolean = false,
    val expiresAt: Long? = null
)

data class MessageReaction(val emoji: String, val count: Int = 0, val mine: Boolean = false)

data class PollInfo(
    val id: String,
    val question: String,
    val anonymous: Boolean = true,
    val quiz: Boolean = false,
    val multipleChoice: Boolean = false,
    val closed: Boolean = false,
    val closesAt: Long? = null,
    val totalVotes: Int = 0,
    val options: List<PollOption> = emptyList(),
    val correctOptionId: String? = null
)

data class PollOption(
    val id: String,
    val text: String,
    val votes: Int = 0,
    val voted: Boolean = false
)

data class ReplyPreview(
    val id: String,
    val senderName: String? = null,
    val body: String? = null,
    val kind: String? = null,
    val deleted: Boolean = false
)

data class ContactsResponse(val contacts: List<Contact> = emptyList())
data class Contact(
    val id: String,
    val email: String,
    val displayName: String,
    val username: String? = null,
    val lastSeenAt: Long? = null,
    val avatarUrl: String? = null
)

data class AddContactRequest(val email: String)
data class AddContactResponse(val contact: Contact)
data class DirectChatRequest(val userId: String)
data class ChatResponse(val chat: Chat)


data class StoriesResponse(val stories: List<Story> = emptyList())

data class Story(
    val id: String,
    val userId: String? = null,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val chatId: String? = null,
    val caption: String? = null,
    val kind: String = "photo",
    val items: List<StoryMediaItem> = emptyList(),
    val audience: String? = null,
    val createdAt: Long? = null,
    val expiresAt: Long? = null,
    val viewed: Boolean = false,
    val viewsCount: Int = 0,
    val mine: Boolean = false,
    val reactions: List<MessageReaction> = emptyList()
)

data class StoryMediaItem(
    val media: MediaInfo? = null,
    val kind: String = "photo",
    val caption: String? = null
)

data class SocialPost(
    val id: String,
    val userId: String? = null,
    val authorName: String? = null,
    val authorUsername: String? = null,
    val authorAvatarUrl: String? = null,
    val body: String? = null,
    val visibility: String? = null,
    val media: List<MediaInfo> = emptyList(),
    val likesCount: Int = 0,
    val liked: Boolean = false,
    val commentsCount: Int = 0,
    val repostsCount: Int = 0,
    val createdAt: Long? = null
)


data class FeedResponse(val posts: List<SocialPost> = emptyList())
data class UserSearchResponse(val users: List<UserSearchItem> = emptyList())
data class UserSearchItem(
    val id: String,
    val displayName: String,
    val username: String? = null,
    val lastSeenAt: Long? = null,
    val avatarUrl: String? = null,
    val isContact: Boolean = false
)


data class GlobalSearchResponse(
    val chats: List<Chat> = emptyList(),
    val messages: List<SearchMessage> = emptyList()
)

data class SearchMessage(
    val id: String,
    val chatId: String,
    val chatName: String,
    val chatKind: String,
    val senderName: String,
    val body: String,
    val kind: String,
    val createdAt: Long
)

data class DiscoverResponse(val items: List<DiscoverItem> = emptyList())
data class DiscoverItem(
    val id: String,
    val kind: String,
    val name: String,
    val visibility: String? = null,
    val memberCount: Int = 0,
    val joined: Boolean = false,
    val avatarUrl: String? = null
)
