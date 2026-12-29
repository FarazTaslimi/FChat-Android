package com.fchat.mobile.data

import com.google.gson.JsonElement

data class ApiError(val error: String? = null, val code: String? = null)
data class OkResponse(val ok: Boolean = false)

data class EmailRequest(
    val email: String,
    val delivery: String? = null,
    val password: String? = null
)
data class CodeRequest(val email: String, val code: String)
data class DisplayNameRequest(val displayName: String)
data class PasswordRequest(val password: String)
data class MessageSendRequest(
    val body: String,
    val clientId: String,
    val kind: String = "text",
    val replyToId: String? = null,
    val silent: Boolean = false,
    val mediaId: String? = null,
    val e2ee: JsonElement? = null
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
    /** The server can return JSON null for this field. JsonElement accepts null without a crash. */
    val e2ee: JsonElement? = null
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
    val avatarUrl: String? = null,
    val username: String? = null,
    val description: String? = null
)

/* ---------- Feature screens data ---------- */

data class SessionsResponse(val sessions: List<AuthSessionInfo> = emptyList())
data class AuthSessionInfo(
    val id: String,
    val createdAt: Long? = null,
    val expiresAt: Long? = null,
    val current: Boolean = false,
    val userAgent: String? = null
)

data class SecurityLogResponse(val events: List<SecurityEvent> = emptyList())
data class SecurityEvent(
    val id: String,
    val event: String,
    val ip: String? = null,
    val userAgent: String? = null,
    val createdAt: Long? = null
)

data class PrivacyResponse(val privacy: Privacy? = null)
data class Privacy(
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
    val e2eeDefault: Boolean = true,
    val privateMode: Boolean = false
)

data class E2eeStatus(
    val available: Boolean = true,
    val default: Boolean = false,
    val devices: Int = 0,
    val backup: Boolean = false,
    val algorithms: List<String> = emptyList()
)

data class NotesResponse(val notes: List<Note> = emptyList())
data class Note(
    val id: String,
    val title: String = "",
    val body: String = "",
    val pinned: Boolean = false,
    val updatedAt: Long? = null,
    val createdAt: Long? = null
)

data class ListsResponse(val lists: List<TaskList> = emptyList())
data class TaskList(
    val id: String,
    val title: String = "",
    val items: List<TaskItem> = emptyList(),
    val updatedAt: Long? = null
)
data class TaskItem(
    val id: String,
    val text: String = "",
    val done: Boolean = false,
    val position: Int = 0
)

data class EventsResponse(val events: List<EventInfo> = emptyList())
data class EventInfo(
    val id: String,
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val startsAt: Long? = null,
    val endsAt: Long? = null,
    val myStatus: String? = null,
    val going: Int = 0,
    val maybe: Int = 0,
    val notGoing: Int = 0
)

data class BotsResponse(val bots: List<BotInfo> = emptyList())
data class BotInfo(
    val id: String,
    val name: String = "",
    val username: String = "",
    val description: String = "",
    val about: String = "",
    val commands: List<BotCommand> = emptyList()
)
data class BotCommand(val command: String = "", val description: String = "")
data class BotCreateResponse(val bot: BotInfo? = null, val token: String? = null)

data class FoldersResponse(val folders: List<FolderInfo> = emptyList())
data class FolderInfo(
    val id: String,
    val name: String = "",
    val icon: String? = null,
    val position: Int = 0
)

data class BlocksResponse(val blocks: List<BlockItem> = emptyList())
data class BlockItem(
    val id: String,
    val displayName: String? = null,
    val username: String? = null,
    val email: String? = null,
    val avatarUrl: String? = null
)

data class MediaUsage(
    val usedBytes: Long = 0,
    val quotaBytes: Long = 0,
    val remainingBytes: Long = 0,
    val dailyUsedBytes: Long = 0,
    val dailyLimitBytes: Long = 0,
    val mediaTtlDays: Int = 0,
    val counts: Map<String, MediaKindUsage> = emptyMap()
)
data class MediaKindUsage(val count: Int = 0, val bytes: Long = 0)

data class StickerPacksResponse(val packs: List<StickerPackInfo> = emptyList())
data class StickerPackInfo(
    val id: String,
    val name: String = "",
    val title: String = "",
    val kind: String = "sticker"
)

data class CallsResponse(val calls: List<CallInfo> = emptyList())
data class CallInfo(
    val id: String,
    val chatId: String? = null,
    val creatorId: String? = null,
    val calleeId: String? = null,
    val e2ee: Boolean = true,
    val kind: String = "voice",
    val title: String? = null,
    val status: String = "",
    val startedAt: Long? = null,
    val endedAt: Long? = null,
    val durationMs: Long? = null,
    val myState: String? = null,
    val direction: String? = null,
    val participants: List<CallParticipant> = emptyList()
)
data class CallParticipant(
    val userId: String,
    val displayName: String? = null,
    val role: String? = null,
    val state: String? = null
)

data class AutoRepliesResponse(val autoReplies: List<AutoReplyInfo> = emptyList())
data class AutoReplyInfo(val id: String, val keyword: String = "", val reply: String = "")

data class LabelsResponse(val labels: List<BusinessLabel> = emptyList())
data class BusinessLabel(val id: String, val name: String = "", val color: String? = null)

data class HighlightsResponse(val highlights: List<HighlightInfo> = emptyList())
data class HighlightInfo(
    val id: String,
    val title: String = "",
    val storyCount: Int = 0,
    val coverUrl: String? = null
)

data class AiStatus(
    val available: Boolean = false,
    val model: String? = null,
    val free: Boolean = false,
    val features: List<String> = emptyList()
)
data class AiAnswer(val answer: String = "")

data class UserResponseLite(val user: User? = null)

/* ---------- Chat extras ---------- */

data class ChatMember(
    val id: String,
    val displayName: String? = null,
    val username: String? = null,
    val role: String? = null,
    val avatarUrl: String? = null,
    val restrictedUntil: Long? = null,
    val isBot: Boolean = false
)
data class MembersResponse(val members: List<ChatMember> = emptyList())

data class JoinRequestItem(val id: String, val userId: String = "", val displayName: String? = null, val username: String? = null, val createdAt: Long? = null)
data class JoinRequestsResponse(val requests: List<JoinRequestItem> = emptyList())

data class InviteInfo(val code: String = "", val chatId: String? = null, val expiresAt: Long? = null, val maxUses: Int? = null, val uses: Int = 0)
data class InviteResponse(val invite: InviteInfo? = null)

data class ChatMediaItem(
    val messageId: String = "",
    val senderName: String? = null,
    val body: String? = null,
    val createdAt: Long? = null,
    val media: MediaInfo? = null
)
data class ChatMediaResponse(val type: String? = null, val items: List<ChatMediaItem> = emptyList())

data class DraftInfo(val body: String = "", val replyToId: String? = null, val updatedAt: Long? = null)
data class DraftResponse(val draft: DraftInfo? = null)

data class ScheduledInfo(
    val id: String,
    val chatId: String? = null,
    val kind: String = "text",
    val body: String = "",
    val scheduledFor: Long = 0L,
    val createdAt: Long? = null,
    val sentAt: Long? = null
)
data class ScheduledResponse(val scheduled: List<ScheduledInfo> = emptyList())

data class QuickReply(val id: String, val title: String = "", val body: String = "")
data class QuickRepliesResponse(val quickReplies: List<QuickReply> = emptyList())

data class StickerItem(val id: String = "", val emoji: String? = null, val position: Int = 0, val media: MediaInfo? = null)
data class StickerPackDetail(
    val id: String = "",
    val name: String = "",
    val title: String = "",
    val stickers: List<StickerItem> = emptyList()
)
data class StickerPackDetailResponse(val pack: StickerPackDetail? = null)

data class E2eeKeyInfo(val id: String = "", val deviceId: String = "", val label: String? = null, val publicKey: String = "")
data class E2eeKeysResponse(val keys: List<E2eeKeyInfo> = emptyList())

data class AiTextResponse(
    val translation: String? = null,
    val summary: String? = null,
    val text: String? = null,
    val messageCount: Int? = null
)
data class SmartRepliesResponse(val replies: List<String> = emptyList())
data class TranscribeResponse(val text: String? = null, val lang: String? = null)
data class SearchResponse(val messages: List<SearchMessage> = emptyList())
data class FolderChatsResponse(val chats: List<Chat> = emptyList())

data class StickerPacksMineResponse(val packs: List<StickerPackInfo> = emptyList())
