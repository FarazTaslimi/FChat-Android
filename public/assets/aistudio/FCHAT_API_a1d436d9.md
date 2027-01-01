# FChat Backend API — Full Documentation (for the Android App)

This document describes the complete FChat backend: HTTP API, WebSocket realtime protocol, media upload flow, permissions, limits, and client integration notes for a native Android app.

Source of truth: the Node.js backend in `src/server/`. Base URL in production is your Railway domain, for example:

```
https://your-app.up.railway.app
```

All REST routes start with `/api`. The WebSocket endpoint is `/api/ws`.

## Quick start for Android

Every API call and `/api/ws` needs these two headers:

```text
X-API-Key: 615af9a860ce2febc48bfc1a0cd4ea0b5ba3d68a94c1955dd5ec27fde59711af
X-Client-Source: android
```

- The server reads the key from env `API_KEY` and the source from env `API_SOURCE` (default `android`). Set both in Railway and redeploy. If `API_KEY` is empty, all API calls return `503 api_not_configured`.
- Do not send browser headers (`Origin`, `Referer`, `Sec-Fetch-*`). The server refuses them with `403 client_not_allowed`.
- Keep this key private. Do not commit this file to a public repository.
- Full gate behavior: §1.2. Error codes: §1.3. WebSocket: §9.1. Android setup: §20.

---

## 1. Basics

### 1.1 Format

- Request and response bodies are JSON (`Content-Type: application/json`), except file upload (PUT to a presigned URL).
- Timestamps are **Unix epoch milliseconds** (JSON `number`, Kotlin `Long`).
- IDs are UUID strings.
- Unknown fields in request bodies cause `400`. Send only the documented fields.
- Max JSON body size: 16 KB.

### 1.2 API gate and session authentication

**Layer 1 - API gate (every request).** Send on every HTTP request and WebSocket handshake:

| Header | Value | Notes |
| --- | --- | --- |
| `X-API-Key` | `615af9a860ce2febc48bfc1a0cd4ea0b5ba3d68a94c1955dd5ec27fde59711af` | Shared Android app key. Compare is timing-safe. |
| `X-Client-Source` | `android` | Must match server env `API_SOURCE` (default `android`, case-insensitive). |

The gate runs before all routes, including `/api/health`, `/api/auth/*` and `/api/session`. It also runs on the WebSocket upgrade.

- Missing or wrong key: `401 { "error": "API key is missing or not correct.", "code": "api_key_required" }`.
- Wrong/missing source or any browser header (`Origin`, `Referer`, `Sec-Fetch-Site`, `Sec-Fetch-Mode`, `Sec-Fetch-Dest` present): `403 { "error": "This API is only for the FChat Android app.", "code": "client_not_allowed" }`.
- Server `API_KEY` not set: `503 { "error": "API access is not configured.", "code": "api_not_configured" }`.
- Browser headers are checked first. A browser request gets `403` even with a correct key.

**Layer 2 - session token.** Login uses a 6-digit email code. After verify, the API returns a **session token**:

```
Authorization: Bearer <token>
```

Send this header on every authenticated REST call and on the WebSocket upgrade (or `?token=` for WebSocket). Sessions last **30 days**. Cookies are not used by the Android app. Send the Bearer header on every call after login. The old `APP_ORIGIN` cookie check for web browsers is superseded by the API gate; Android must not send `Origin`.

The API key is an app-level gate, not strong app attestation. A custom client that knows the key can fake `X-Client-Source: android`. Add Play Integrity later if the server needs stronger proof.

### 1.3 Error shape

Every error response is:

```json
{ "error": "Human readable message.", "code": "optional_machine_code" }
```

Known `code` values:

| code | HTTP | Meaning |
| --- | --- | --- |
| `api_not_configured` | 503 | Server has no `API_KEY`. API is closed. |
| `api_key_required` | 401 | `X-API-Key` is missing or wrong. |
| `client_not_allowed` | 403 | `X-Client-Source` is wrong, or a browser header (`Origin`, `Referer`, `Sec-Fetch-*`) is present. |
| `display_name_required` | 403 | User must set a display name first (`POST /api/auth/display-name`). |
| `password_required` | 403 | User must create a password first (`POST /api/auth/password`). |
| `rate_limited` | 429 | Slow down. Header `Retry-After` gives seconds. |
| `upload_limit` | 429 | Daily upload limit reached. |
| `quota_exceeded` | 403 | Total media storage full. |
| `media_expired` | 400 or 410 | The file expired and was removed. Upload again. |
| `ai_unavailable` | 503 | AI env is not configured on the server. |
| `ai_failed` | 502 | The AI service failed. Try again later. |
| `push_unavailable` | 503 | Push env (`FCM_SERVICE_ACCOUNT`) is not configured on the server. |

Common statuses: `400` bad input, `401` not signed in / bad token / bad API key, `403` not allowed / wrong client / missing display name or password, `404` not found, `409` conflict, `429` rate limited, `500` server error, `503` server feature not configured.

### 1.4 Account stages (very important)

A user account has three stages. The UI must follow them:

1. **Signed in, no display name** (`user.displayName == null`)
   - Allowed: view own account, set display name, set first password, manage sessions, set/delete avatar after uploading it, logout, delete account.
   - Everything else returns `403` with `code: "display_name_required"`.
   - The user cannot see any chat yet (not even FChat).
2. **Has display name, no password** (`user.hasPassword == false`)
   - Allowed: see **FChat only** (`GET /api/chats` returns only the FChat chat; FChat messages can be read and marked read).
   - Allowed: set username, upload avatar media, change privacy settings? No — settings need a password.
   - Every other chat feature (direct chats, groups, channels, saved messages, contacts, search, discover, blocks, reports, messages outside FChat, media upload except avatar) returns `403` with `code: "password_required"`.
3. **Has display name and password** — all features are available.

The password is **not** a login credential. Login is always by email code. The password only unlocks chat features and confirms sensitive actions (change password, delete account).

### 1.5 Rate limits

| Action | Limit |
| --- | --- |
| `POST /api/auth/start`, `/api/auth/resend`, `/api/auth/password/reset/start` | 20 per 10 min per IP |
| `POST /api/auth/password/reset/verify` | 30 per 10 min per IP |
| Code per email | 1 min cooldown, max 5 per hour |
| Code verification | max 5 wrong attempts per code, code lives 10 min |
| `POST /api/media` | 30 per minute per user |
| `POST /api/chats/direct` | 60 per minute per user |
| `POST /api/chats/:id/messages` | 60 per 10 seconds per user |
| `GET /api/chats/:id/messages` | 240 per minute per user |
| `GET /api/search`, `GET /api/users/search` | 60 per minute per user (shared) |
| `POST /api/messages/:id/forward` | 30 per minute per user |
| `POST /api/reports` | 10 per hour per user |
| `POST /api/auth/password/change` | 10 per 15 min per user |
| `POST /api/ai/*` | 30 per minute per user |
| `POST /api/posts` | 30 per minute per user |
| `POST /api/stories` | 30 per hour per user |
| `POST /api/calls`, `POST /api/calls/scheduled` | 30 per minute per user |
| `POST /api/messages/bulk-forward` | 30 per minute per user |
| `POST /api/messages/bulk-delete` | 60 per minute per user |
| `GET /api/messages/search` | 60 per minute per user (shared with regular search) |
| `GET /api/chats/:id/export` | 5 per hour per user |
| `GET /api/account/export` | 3 per hour per user |

Rate-limited responses use HTTP `429` with `code: "rate_limited"` and header `Retry-After` (seconds).

### 1.6 Health and current session

#### `GET /api/health` (API gate only, no session)

This endpoint is no longer public. Send `X-API-Key` and `X-Client-Source: android`; without them you get `401` or `403`. No Bearer token is needed.

```json
{ "ok": true, "database": true, "storage": "s3" }
```

`storage` is `"s3"` (production) or `"local"` (development).

#### `GET /api/session` (optional auth)

Returns the signed-in user or `null`:

```json
{ "user": { "...User" }, "mode": "accounts", "database": true }
```

or

```json
{ "user": null, "mode": "accounts", "database": true }
```

---

## 2. Data objects

### 2.1 User

```json
{
  "id": "uuid",
  "email": "ali@example.com",
  "createdAt": 1766800000000,
  "displayName": "Ali",
  "username": "ali",
  "bio": null,
  "emojiStatus": null,
  "hasPassword": true,
  "lastSeenAt": 1766800000000,
  "avatarUrl": "https://...presigned...",
  "discoverable": true,
  "dmPolicy": "everyone"
}
```

- `displayName`: 2–30 characters, required for chat features, not unique.
- `username`: optional, unique, 3–32 chars, starts with a letter, only `a-z`, `0-9`, `_`. Stored lowercase; leading `@` is removed on input.
- `bio`: profile text up to 500 chars, or `null`. Edit with `PATCH /api/profile` (§13.1).
- `emojiStatus`: short status up to 32 chars, or `null`. Edit with `PATCH /api/profile`.
- `avatarUrl`: short-lived URL (about 1 hour) or `null`. Re-fetch the user/chat/contact list to get a fresh one. If the URL is on the FChat host, load it with the API gate headers (§20.1).
- `dmPolicy`: `"everyone"` or `"contacts"`.
- `discoverable`: when `false`, the user does not appear in username search.

### 2.2 Chat

```json
{
  "id": "uuid",
  "kind": "direct",
  "name": "Sara",
  "visibility": null,
  "ownerId": "uuid",
  "isOwner": false,
  "role": "member",
  "memberCount": 2,
  "lastMessage": "Hello",
  "lastMessageKind": "text",
  "lastMessageAt": 1766800000000,
  "updatedAt": 1766800000000,
  "unreadCount": 1,
  "muted": false,
  "mutedUntil": null,
  "notifyLevel": "all",
  "archived": false,
  "pinned": false,
  "pinnedAt": null,
  "username": null,
  "description": null,
  "rules": null,
  "slowModeSeconds": 0,
  "isForum": false,
  "joinApproval": false,
  "autoDeleteSeconds": 0,
  "permissions": [],
  "customTitle": null,
  "peer": {
    "id": "uuid",
    "displayName": "Sara",
    "username": "sara",
    "lastSeenAt": 1766800000000,
    "lastReadAt": 1766800000000,
    "avatarUrl": null
  },
  "avatarUrl": null
}
```

- `kind`: `"fchat"` | `"direct"` | `"group"` | `"channel"` | `"saved"`.
- `visibility`: `"private"` | `"public"` for groups and channels; `null` otherwise.
- `role`: `"owner"` | `"admin"` | `"member"`. `admin` exists only in groups.
- `name`:
  - `fchat`: `"FChat"`
  - `saved`: `"Saved Messages"`
  - `direct`: the other user's display name (or `"User"`)
  - `group` / `channel`: chat title (1–60 characters)
- `peer`: non-null only for `direct` chats. `peer.lastReadAt` is the peer's read pointer (read receipt).
- `lastMessage`: text body of the newest message; may be `""` for media without caption; becomes `"This message was deleted."` when the newest message was deleted.
- `lastMessageKind`: kind of the newest message (`null` if newest is deleted or no messages).
- `unreadCount`: number of non-deleted messages from other users created after my `last_read_at`.
- `muted`, `mutedUntil`: true when muted. `mutedUntil` is the end time in ms, or `null` for a permanent mute (or no mute when `muted` is false).
- `notifyLevel`: `"all"` | `"mentions"` | `"none"`. Push and in-app notifications follow this.
- `archived`, `pinned`, `pinnedAt`: my archive/pin state in the chat list.
- `username`: public username of a group/channel, or `null`.
- `description`, `rules`: group/channel text, or `null`.
- `slowModeSeconds`: minimum seconds between messages for normal members; `0` means off.
- `isForum`: true when topics are on (groups only).
- `joinApproval`: true when public joins need approval.
- `autoDeleteSeconds`: messages in this chat expire after this many seconds; `0` means off.
- `permissions`: my extra management permissions (owner has all and gets `[]`). Values include `add_members`, `remove_members`, `pin`, `delete`, `manage_settings`, `manage_invites`, `manage_topics`, `manage_voice`, `ban`.
- `customTitle`: my custom title in this chat, or `null`.
- `isOwner`: true when `role == "owner"` (always true for `fchat` and `saved`, and for the creator of a group/channel).

### 2.3 Message

```json
{
  "id": "uuid",
  "chatId": "uuid",
  "senderId": "uuid",
  "senderName": "Ali",
  "body": "Hello",
  "kind": "text",
  "media": null,
  "createdAt": 1766800000000,
  "editedAt": null,
  "deletedAt": null,
  "replyTo": null,
  "reactions": [],
  "pinnedAt": null,
  "clientId": "c-123",
  "forwardedFromId": null,
  "expiresAt": null,
  "silent": false,
  "topicId": null,
  "poll": null,
  "preview": null,
  "replyMarkup": null,
  "discussionMessageId": null,
  "editsCount": 0,
  "e2ee": null
}
```

- `kind`: `"text"` | `"photo"` | `"voice"` | `"video_note"` | `"video"` | `"audio"` | `"document"` | `"sticker"` | `"poll"`.
- `body`: message text (1–2000 chars) for `text`; caption (0–2000 chars) for media messages. For a text message with an `e2ee` object, `body` may be empty.
- `senderId`: user UUID, or `"fchat"` for FChat system notices (`senderName` is then `"FChat"`).
- Deleted messages are returned in history as: `body: ""`, `kind: "text"`, `deletedAt: <ms>`, `media: null`, `replyTo: null`, `reactions: []`, `pinnedAt: null`, `poll: null`, `preview: null`, `replyMarkup: null`, `e2ee: null`.
- `replyTo`:

```json
{ "id": "uuid", "senderName": "Sara", "body": "Hi", "kind": "text", "deleted": false }
```

  If the replied message was deleted: `senderName: ""`, `body: "This message was deleted."`, `kind: "text"`, `deleted: true`.

- `reactions`: array of `{ "emoji": "👍", "count": 2, "mine": true }`. Allowed emojis (only these):

  `👍 ❤️ 😂 😮 😢 🔥 👎 🎉`

- `pinnedAt`: ms timestamp when pinned, else `null`.
- `clientId`: echoed client dedupe id, else `null`.
- `forwardedFromId`: id of the original source message when forwarded, else `null`.
- `expiresAt`: ms timestamp when an auto-delete or disappearing message expires, else `null`. Expired messages are no longer returned in history.
- `silent`: true when the message was sent with `silent: true` (no push notification).
- `topicId`: forum topic id when the message belongs to a topic, else `null`.
- `poll`: poll object when `kind == "poll"`, else `null` (see §11.8).
- `preview`: shared story/post preview object or link preview, else `null`.
- `replyMarkup`: bot inline keyboard/button object, else `null`.
- `discussionMessageId`: for a channel post with a discussion group, the id of the mirrored message there; else `null`.
- `editsCount`: number of edits made to the message.
- `e2ee`: the end-to-end encryption object sent by the app, or `null`. The server stores it as opaque JSON and cannot read it (§18.1).

### 2.4 MediaInfo (inside `message.media`)

```json
{
  "id": "uuid",
  "kind": "photo",
  "mimeType": "image/jpeg",
  "sizeBytes": 184320,
  "fileName": "IMG_001.jpg",
  "durationMs": null,
  "width": 1080,
  "height": 1920,
  "url": "https://...presigned...",
  "expired": false,
  "expiresAt": 1769392000000
}
```

- `url`: short-lived download URL (valid about **1 hour**); `null` when `expired` is true or the upload is not ready.
- `expired`: `true` after the media TTL passed or the file was deleted. The message stays; show "File expired".
- `expiresAt`: ms timestamp when the media expires; `null` for avatars (never expire).
- `durationMs`: present (required) for `voice`, `video_note`, `video`, `audio`; `null` otherwise.
- `fileName`: original name for `document`/`audio`/`video`; may be `null`.

### 2.5 Other objects

**ChatMember**

```json
{
  "id": "uuid",
  "displayName": "Ali",
  "username": "ali",
  "role": "owner",
  "avatarUrl": null,
  "customTitle": null,
  "permissions": [],
  "restrictedUntil": null,
  "isBot": false
}
```

- `permissions`: extra permissions for admins/members (owner gets all).
- `restrictedUntil`: ms timestamp while the member is restricted, else `null`.
- `isBot`: true for bot accounts.

**ChatRead** (read receipts in message pages)

```json
{ "userId": "uuid", "lastReadAt": 1766800000000 }
```

**Contact**

```json
{ "id": "uuid", "email": "sara@example.com", "displayName": "Sara", "username": "sara", "lastSeenAt": null, "avatarUrl": null }
```

**UserSearchItem**

```json
{ "id": "uuid", "displayName": "Sara", "username": "sara", "lastSeenAt": null, "avatarUrl": null, "isContact": false }
```

**DiscoverItem**

```json
{ "id": "uuid", "kind": "group", "name": "Football", "visibility": "public", "memberCount": 12, "joined": false, "avatarUrl": null }
```

**SearchMessage**

```json
{ "id": "uuid", "chatId": "uuid", "chatName": "Sara", "chatKind": "direct", "senderName": "Sara", "body": "hello", "kind": "text", "createdAt": 1766800000000 }
```

**Session**

```json
{ "id": "uuid", "createdAt": 1766800000000, "expiresAt": 1769392000000, "current": true, "userAgent": "okhttp/4.x" }
```

**BlockItem**

```json
{ "id": "uuid", "displayName": "Sara", "username": "sara", "blockedAt": 1766800000000 }
```

---

## 3. Authentication and account endpoints

### 3.1 Start signup/login — send code

#### `POST /api/auth/start` (API gate only, no session)

```json
{ "email": "ali@example.com" }
```

Single entry for signup and login:

- **New email**: server creates a signup code and sends it by **email**.
- **Existing email**: server creates a login code. If the account has any active session, the code is posted as a message in that user's **FChat** chat (all connected devices get WS `chat.refresh`), and **no email is sent**. Otherwise the code goes by email.
- If the current request already has a valid session for that same account: `409 { "error": "You are already logged in." }`.

Response `200`:

```json
{ "ok": true, "expiresIn": 600, "deliveredTo": "email" }
```

or

```json
{ "ok": true, "expiresIn": 600, "deliveredTo": "session" }
```

`deliveredTo: "session"` means: "We sent the code to your active device (FChat chat)". The user must read it there.

In development only (`APP_ORIGIN` not set), the response may include `"devCode": "123456"`. Never expect it in production.

Errors: `400` bad email, `409` already logged in, `429` cooldown (has `Retry-After`), `502` email send failed.

### 3.2 Resend code

#### `POST /api/auth/resend` (API gate only, no session)

Same body and response as `/api/auth/start`, but requires an unconsumed pending code for that email. If none exists: `400 { "error": "Request a code first." }`. Same rate limits.

### 3.3 Verify code (signup or login)

#### `POST /api/auth/verify` (API gate only, no session)

```json
{ "email": "ali@example.com", "code": "123456" }
```

`code` is exactly 6 digits (string; a number is also accepted and zero-padded).

Response for a **new account** `201`:

```json
{
  "user": { "...User with displayName null" },
  "token": "session-token",
  "expiresAt": 1769392000000,
  "created": true
}
```

The server also creates the user's FChat chat (with two welcome messages) and Saved Messages chat, and signs the user in.

Response for an **existing account** `200`:

```json
{
  "user": { "...User" },
  "token": "session-token",
  "expiresAt": 1769392000000,
  "created": false
}
```

Store `token` in secure storage (EncryptedSharedPreferences / DataStore + Keystore). Code is consumed after success.

Errors: `400` wrong/expired code ("The code is not correct." increments attempts; after 5 wrong attempts the code is dead), `400` if the code is a reset code ("Use this code on the password reset screen."), `409` account already exists for a signup code, `404` no account.

### 3.4 Set display name

#### `POST /api/auth/display-name` (signed in)

```json
{ "displayName": "Ali" }
```

2–30 characters after trim and whitespace collapse; control characters rejected. Display names are not unique. Response: `{ "user": User }`.

After this, FChat becomes visible. This is required before any chat call.

### 3.5 Set username

#### `POST /api/auth/username` (signed in + display name)

```json
{ "username": "ali" }
```

3–32 chars, starts with a letter, only `a-z`, `0-9`, `_` (lowercased, leading `@` removed). Optional feature. Response `{ "user": User }`. Errors: `400` invalid, `409` "This username is taken.".

### 3.6 Create first password

#### `POST /api/auth/password` (signed in)

```json
{ "password": "my secret 123" }
```

Password: 8–200 characters, not only whitespace. Only works while the account has no password: `409` "This account already has a password." otherwise.

Response `{ "user": User }` with `hasPassword: true`. All chat features unlock. The current session token stays valid.

### 3.7 Change password

#### `POST /api/auth/password/change` (signed in + display name)

```json
{ "currentPassword": "old password", "newPassword": "new password 456" }
```

Verifies the current password (`403` "The current password is not correct."), sets the new one, and **revokes all other sessions** (current token stays valid). Response: `{ "ok": true, "user": User }`.

### 3.8 Forgot password — reset by email code

#### `POST /api/auth/password/reset/start` (API gate only, no session)

```json
{ "email": "ali@example.com" }
```

Always answers `200` (so it does not reveal which emails exist):

```json
{ "ok": true, "expiresIn": 600, "deliveredTo": "email" }
```

If the account exists and has a password, a reset code is emailed. Unknown email or account without password: nothing is sent. Reset codes always go by email, never to FChat.

#### `POST /api/auth/password/reset/verify` (API gate only, no session)

```json
{ "email": "ali@example.com", "code": "123456", "password": "new password 456" }
```

Checks the reset code, sets the new password, consumes the code, **revokes all sessions**, closes all realtime sockets (close code `4001`), and clears the cookie. Response: `{ "ok": true }`. The app must send the user to the login screen afterward.

Errors: `400` invalid/expired code or bad password, `404` no account.

### 3.9 Current account

#### `GET /api/auth/me` (signed in)

Response: `{ "user": User }`. Works at every account stage (does not require display name or password).

### 3.10 Logout and sessions

#### `POST /api/auth/logout` (optional auth)

Revokes the token from the request. Always returns `{ "ok": true }`. The app should also delete the local token.

#### `POST /api/auth/logout-all` (signed in)

Revokes all sessions of the user and closes all open WebSockets with code `4001`. Response `{ "ok": true }`. Requires a new code login afterward.

#### `GET /api/auth/sessions` (signed in)

```json
{ "sessions": [ { "id": "uuid", "createdAt": 1766800000000, "expiresAt": 1769392000000, "current": true, "userAgent": "okhttp/4.x" } ] }
```

Active sessions only, newest first.

#### `DELETE /api/auth/sessions/:id` (signed in)

Revokes one session of the user. Response `{ "ok": true }`; `404` if not found / not yours. If it was the current session, the current token becomes invalid too.

### 3.11 Avatar

1. `POST /api/media` with `"kind": "avatar"` (see §5) — needs signed in + display name, **no password**.
2. PUT the image bytes to the returned `uploadUrl`.
3. `POST /api/auth/avatar` (signed in):

```json
{ "mediaId": "uuid" }
```

Response: `{ "user": User }` with `avatarUrl`. The old avatar file is deleted.
Errors: `404` avatar media not found / not yours / wrong kind, `400` file not uploaded yet.

#### `DELETE /api/auth/avatar` (signed in)

Removes the avatar. Response: `{ "user": User }` with `avatarUrl: null`.

### 3.12 Privacy settings

#### `PATCH /api/settings` (signed in + display name + password)

```json
{ "discoverable": true, "dmPolicy": "contacts" }
```

Send at least one field, only these two are allowed:

- `discoverable` (boolean): if `false`, the user is hidden from username search.
- `dmPolicy`: `"everyone"` or `"contacts"` — who may start a direct chat with this user.

Response: `{ "user": User }`.

### 3.13 Delete account

#### `DELETE /api/auth/account` (signed in)

Optional JSON body:

```json
{ "password": "my secret 123" }
```

If the account has a password, `password` is required and checked (`403` "The password is not correct."). Deletes the account and all its data: owned chats (groups, channels, FChat, Saved, direct chats), own messages (messages in other people's chats become deleted placeholders), reactions, contacts, blocks, bans, sessions, pending codes, media files. All sockets are closed. Response `{ "ok": true }`.

---

## 4. Contacts, people, blocking, reports

### 4.1 Contacts (added by email; needs display name + password)

#### `GET /api/contacts`

```json
{ "contacts": [ Contact, ... ] }
```

Sorted by display name.

#### `POST /api/contacts`

```json
{ "email": "sara@example.com" }
```

Adds an existing user by exact email. Response `201`:

```json
{ "contact": { "id": "uuid", "email": "sara@example.com", "displayName": "Sara", "username": "sara", "lastSeenAt": null, "avatarUrl": null } }
```

Errors: `400` invalid email or adding yourself, `404` "No account with this email.", `409` "This person is already a contact."

#### `DELETE /api/contacts/:id`

`id` is the contact's **user id**. Response `{ "ok": true }` (idempotent).

### 4.2 Find people by username

#### `GET /api/users/search?q=<prefix>` (display name + password)

Searches usernames by **prefix** (`q` may include a leading `@`; lowercased). Returns up to 20 users who are `discoverable`, not you, and not in a block relationship with you. Empty `q` returns an empty list.

```json
{ "users": [ UserSearchItem, ... ] }
```

Errors: `400` if `q` is longer than 32 characters.

### 4.3 Blocks (display name + password)

Blocking is mutual for messaging and user search: if either side blocks the other, direct chat creation/messaging is refused and the user is hidden from username search. Existing chats are not removed.

#### `GET /api/blocks`

```json
{ "blocks": [ BlockItem, ... ] }
```

#### `POST /api/blocks`

```json
{ "userId": "uuid" }
```

Response `201 { "ok": true }`. Errors: `400` blocking yourself, `404` user not found. Idempotent.

#### `DELETE /api/blocks/:userId`

Response `{ "ok": true }`. Idempotent.

### 4.4 Report a message, chat, or user (display name + password)

#### `POST /api/reports`

```json
{ "targetType": "message", "targetId": "uuid", "reason": "spam", "note": "optional text" }
```

- `targetType`: `"message"` | `"chat"` | `"user"`.
- `reason`: `"spam"` | `"abuse"` | `"scam"` | `"impersonation"` | `"other"`.
- `note`: optional, max 500 chars.

Message reports require you to be a member of that message's chat; chat/user reports require the chat/user to exist. Response `201`:

```json
{ "ok": true, "id": "report-uuid" }
```

---

## 5. Media upload and download

### 5.1 Media kinds and limits

| kind | max size | max duration | allowed MIME types | how the app gets it |
| --- | --- | --- | --- | --- |
| `photo` | 10 MB | — | `image/jpeg`, `image/png`, `image/webp` | gallery / camera, compress first |
| `voice` | 10 MB | 5 min | `audio/ogg`, `audio/mp4`, `audio/webm`, `audio/mpeg`, `audio/aac` | **record live on device** |
| `video_note` | 25 MB | 60 s | `video/mp4`, `video/webm` | **record live on device** (round video message) |
| `video` | 25 MB | 3 min | `video/mp4`, `video/webm`, `video/quicktime` | pick an existing video file |
| `audio` | 25 MB | 60 min | `audio/mpeg`, `audio/mp4`, `audio/ogg`, `audio/aac`, `audio/flac`, `audio/wav`, `audio/webm` | pick an existing audio file |
| `document` | 25 MB | — | any MIME type | pick any file (can also be an audio/video file) |
| `avatar` | 5 MB | — | `image/jpeg`, `image/png`, `image/webp` | profile/chat picture, never expires |
| `sticker` | 2 MB | — | `image/webp`, `image/png`, `image/jpeg` | sticker pack image, never expires |

Important distinction (product requirement):

- **`voice` and `video_note` are recorded live inside the app** (microphone / camera), not picked from files.
- **`audio` and `video` are uploaded files** picked from the device.
- **`document`** is any file, including audio/video files. It is a different message kind.

Quotas (defaults, server env can change): total live media per user **1024 MB**; daily upload **200 MB** (avatars are excluded from the daily limit but count toward total storage). Message media expires after **30 days** (server env `MEDIA_TTL_DAYS`). Avatars never expire.

`durationMs` is **required** for `voice`, `video_note`, `video`, `audio`, must be > 0 and within the limit. Omit it for `photo`, `document`, `avatar`. `width`/`height` are optional integers (1–20000) for images/videos. `fileName` is optional, max 200 chars.

### 5.2 Upload flow (same for all kinds)

**Step 1 — register the file and get a presigned upload URL**

#### `POST /api/media`

- Auth: signed in + display name; password is required for every kind except `avatar`.
- Rate limit: 30/min.

```json
{
  "kind": "photo",
  "mimeType": "image/jpeg",
  "sizeBytes": 184320,
  "fileName": "IMG_001.jpg",
  "width": 1080,
  "height": 1920
}
```

(`durationMs` for voice/video_note/video/audio, for example `"durationMs": 12400`.)

Response `201`:

```json
{
  "media": {
    "id": "uuid",
    "kind": "photo",
    "uploadUrl": "https://...presigned-put-url...",
    "uploadMethod": "PUT",
    "uploadHeaders": { "Content-Type": "image/jpeg" },
    "expiresAt": 1769392000000
  }
}
```

- `uploadUrl` is valid for **15 minutes**. On the local development driver it is a relative path; in production (S3) it is absolute. Resolve relative URLs against the base URL.
- `expiresAt` here is the **media expiry** (30 days for message media, `null` for avatar), not the upload URL expiry.
- Errors: `400` invalid input or limit exceeded (`"The file is too large. The limit is 10 MB."`, `"The file type is not allowed for photo."`, `"The voice must be 300 seconds or shorter."`), `403 quota_exceeded`, `429 upload_limit`, `429 rate_limited`.

**Step 2 — upload the bytes**

Send the raw file bytes with HTTP `PUT` to `media.uploadUrl`, with every header from `media.uploadHeaders` (at least `Content-Type`). Send exactly `sizeBytes` bytes. Max body accepted is 30 MB.

Header rule:

- If the URL host is your FChat server (local storage driver: `uploadUrl` is `/api/media/upload?...` on the same host), also send `X-API-Key` and `X-Client-Source: android`. Do not send `Origin`, `Referer` or `Sec-Fetch-*`.
- If the URL host is the S3 bucket (production presigned URL), send the bytes directly to S3 with `media.uploadHeaders`. Do **not** send the FChat API key or the FChat `Authorization` header to S3. Do not send the session Bearer token to either upload URL.

Any 2xx response means success.

**Step 3 — attach the media**

Use `media.id` as `mediaId` in `POST /api/chats/:id/messages` (or in `POST /api/auth/avatar` / `PATCH /api/chats/:id` for avatars). For a message, the message `kind` must equal the media `kind`.

The server checks that the object exists in storage with the declared size before attaching; if not, you get `400 "Upload the file first."` — retry step 2 if the PUT failed. Unattached pending uploads are deleted after about 1 hour. Pending uploads count toward quota until they expire.

### 5.3 Downloading media

- Every message's `media.url` is a short-lived URL (valid about **1 hour**). Load it with an image/video/audio loader **without** the FChat session `Authorization` header. If the URL host is the FChat server, include `X-API-Key` and `X-Client-Source: android` (for example with an OkHttp interceptor that only adds headers for the FChat host). If it is an S3 URL, do not add FChat headers. Do not send `Origin`, `Referer` or `Sec-Fetch-*`.
- If a URL may be old (for example, the app stayed open a long time), fetch a fresh one:

#### `GET /api/media/:id/url` (signed in + display name)

- Access: the media owner, or a member of a chat that has a non-deleted message with this file. For non-FChat chats a password is also required.
- Response:

```json
{ "url": "https://...presigned-get-url...", "expiresAt": 1769392000000 }
```

- `expiresAt` is the media expiry timestamp; the URL itself lives about 1 hour.
- Errors: `404` not found / no access, `403 password_required`, `410` `code: "media_expired"` "This file has expired."

Avatar URLs are delivered inside `User.avatarUrl`, `Chat.avatarUrl`, `ChatPeer.avatarUrl`, `ChatMember.avatarUrl`, `Contact.avatarUrl`, and `DiscoverItem.avatarUrl`. They also expire in about 1 hour; re-fetch the list/endpoint to refresh them. (Avatars are not attached to messages, so `/api/media/:id/url` is not for other users' avatars.)

### 5.4 Expiry and deletion behavior

- Message media (photo, voice, video_note, video, audio, document) expires `MEDIA_TTL_DAYS` (default 30) days after upload. A cleanup job deletes the file and marks it deleted.
- The message itself stays. Its `media` becomes `{ "...same fields...", "url": null, "expired": true }`. Show a placeholder ("File expired").
- Deleting a message deletes its file only when no other non-deleted message still uses it (forwarded copies share the same media row).
- Forwarding a message with expired media fails with `400` `code: "media_expired"`.
- Sending an expired upload fails with `400` `code: "media_expired"` ("This file has expired. Upload it again.").

Storage endpoints: `PUT /api/media/upload` and `GET /api/media/file` exist only when the server uses the local disk driver; on S3 they return `404`. When the local driver is used, these endpoints are on the FChat host and need the API gate headers (`X-API-Key`, `X-Client-Source: android`).

---

## 6. Chats

### 6.1 Chat types and permission matrix

| kind | created by | who can post | notes |
| --- | --- | --- | --- |
| `fchat` | system at signup | nobody (read-only) | FChat notices and login codes. Every user has exactly one. Sending, editing, deleting, reacting, pinning are rejected with `403`. Members can read and mark read; mute works (with a password). Search excludes it. You cannot forward to or from it. |
| `saved` | system at signup | the user (it is a chat with self) | "Saved Messages". `unreadCount` is always 0. Works like a normal chat for messages, replies, pins, forwarding, search. |
| `direct` | any member via `POST /api/chats/direct` | both members | Exactly two members. One direct chat per pair. Blocked pairs cannot message. `peer` is the other user. Cannot be edited, deleted, or left; no members management, no admins. |
| `group` | signed-in user with password | all members | `private` or `public`. Owner + admins + members. Admins can add/remove non-admin members, pin, delete any message, post. Only owner edits/deletes the group or changes roles. |
| `channel` | signed-in user with password | **owner only** | `private` or `public`. No admins (only owner + members). Members read/react; only owner posts, pins, deletes any message, edits/deletes channel, manages members. |

Other rules:

- A group/channel member with role `admin` exists only in groups.
- The owner cannot leave the chat and cannot be removed or demoted.
- The owner can remove a member; in a **public** chat they can also ban them with `{ "ban": true }` or use the ban endpoints in §11.5. Bans can be permanent or temporary and prevent joining a public chat (`403 "You are banned from this chat."`). The owner or a member with `ban` permission can remove a ban.
- Without a password, `GET /api/chats` returns only the FChat chat, and messages/read/media-url endpoints reject non-FChat chats with `403 password_required`.
- Channel/group creation may include up to 200 initial members by user id; invalid ids give `400 "One or more members were not found."`.

### 6.2 List my chats

#### `GET /api/chats` (display name)

Response:

```json
{ "chats": [ Chat, ... ] }
```

Sorted by `updatedAt` descending (newest activity first). Always includes FChat and Saved Messages. With no password, only FChat is returned.

### 6.3 Start a direct chat

#### `POST /api/chats/direct` (display name + password)

```json
{ "userId": "uuid" }
```

Finds the existing 1:1 chat or creates it. Both users get WS `chat.refresh`. Response `201`:

```json
{ "chat": Chat }
```

Errors: `400` yourself, `404` user not found, `403` "You cannot message this person." (block between users), `403` "This person accepts messages from contacts only." (target `dmPolicy` is `contacts` and you are not their contact), `429` rate limited.

### 6.4 Create a group or channel

#### `POST /api/chats` (display name + password)

```json
{ "kind": "group", "name": "Weekend Trip", "visibility": "private", "memberIds": ["user-uuid-1", "user-uuid-2"] }
```

- `kind`: `"group"` | `"channel"`.
- `name`: 1–60 characters after trim (control chars rejected).
- `visibility`: `"private"` | `"public"`.
- `memberIds`: optional array of user ids (not including you), max 200.

Creator becomes `owner`. Added members get WS `chat.refresh`. Response `201`:

```json
{ "chat": Chat }
```

Errors: `400` invalid kind/name/visibility/member list or unknown member ids.

### 6.5 Edit a group or channel

#### `PATCH /api/chats/:id` (owner only)

Any subset of:

```json
{ "name": "New Name", "visibility": "public", "avatarMediaId": "media-uuid" }
```

- `avatarMediaId`: `"uuid"` of an `avatar` media you uploaded and own, or `null` to remove the avatar. The old avatar file is deleted.
- Response: `{ "chat": Chat }`. Members get WS `chat.refresh`.
- Errors: `404` not a member, `400` not a group/channel, `403` not owner, bad fields.

### 6.6 Delete a group or channel

#### `DELETE /api/chats/:id` (owner only)

Deletes the chat, its messages, members, bans and unreferenced media. Members get WS `chat.refresh`. Response `{ "ok": true }`.

### 6.7 Members

#### `GET /api/chats/:id/members` (display name + password)

```json
{ "members": [ ChatMember, ... ] }
```

Sorted: owner first, then admins, then members, then by name.

#### `POST /api/chats/:id/members` (display name + password)

```json
{ "userId": "uuid" }
```

Allowed: owner of a group/channel, or an admin of a group. Adds a member. Response `201 { "ok": true }`. Errors: `400` not group/channel, `403` not allowed, `404` user not found, `409` "This person is already in the chat.".

#### `DELETE /api/chats/:id/members/:userId` (display name + password)

Allowed: owner of a group/channel, or an admin of a group (admins cannot remove other admins). Cannot remove the owner or yourself (use leave).

Optional JSON body:

```json
{ "ban": true }
```

`ban` only applies to **public** chats: the removed member is banned from joining again. Response `{ "ok": true }`. All affected users get WS `chat.refresh`.

Errors: `400` target is owner / yourself, `403` not allowed, `404` member not found.

#### `PATCH /api/chats/:id/members/:userId` (owner of a group only)

```json
{ "role": "admin" }
```

`role`: `"admin"` or `"member"`. Groups only; the owner role cannot be changed; cannot target yourself. Response `{ "ok": true }`. Members get WS `chat.refresh`.

### 6.8 Join / leave public chats

#### `POST /api/chats/:id/join` (display name + password)

Joins a **public** group or channel. Idempotent. Members get WS `chat.refresh`. Response:

```json
{ "chat": Chat }
```

Errors: `404` not found / not group or channel, `403` "This chat is private." / "You are banned from this chat.".

#### `POST /api/chats/:id/leave` (display name + password)

Leaves a group or channel. Not allowed for the owner (`400 "The owner cannot leave the chat."`) or for direct/FChat/Saved (`400`). Response `{ "ok": true }`. Members get WS `chat.refresh`.

### 6.9 Read state

#### `POST /api/chats/:id/read` (display name)

Marks the chat read: sets `last_read_at` to now. Works for FChat without a password; other chat kinds need a password. Response:

```json
{ "ok": true, "lastReadAt": 1766800000000 }
```

Other members get WS `chat.read` (see §9).

#### `POST /api/chats/:id/unread` (display name + password)

Optional body:

```json
{ "messageId": "uuid" }
```

- With `messageId`: marks unread from that message (it and everything newer count as unread).
- Without body: marks unread from the last message.

FChat returns `{ "ok": true }` and changes nothing. Response otherwise:

```json
{ "ok": true, "chat": Chat }
```

(`unreadCount` in that `chat` is the updated value.)

### 6.10 Mute

#### `POST /api/chats/:id/mute` (display name + password)

```json
{ "muted": true }
```

Changes the notification preference stored in `chat.muted`. When FCM is configured on the server, muted chats do not send push notifications. Notification levels (`all`, `mentions`, `none`) are set with `POST /api/chats/:id/notifications` (§11.1). The app also uses `muted` to suppress local alerts. Response:

```json
{ "ok": true, "chat": Chat }
```

---

## 7. Messages

### 7.1 Message kinds recap

- `text`: send with `body` (1–2000 chars), no media. With `e2ee`, `body` may be empty.
- `photo`, `voice`, `video_note`, `video`, `audio`, `document`: send with `mediaId`; `body` is an optional caption (0–2000 chars).
- `poll`: created only with `POST /api/chats/:id/polls` (§11.8), not with the send endpoint.
- `sticker`: exists in the data model and sticker packs (§11.13); the send endpoint accepts the text and media kinds above.

Sending rules:
- FChat is read-only (`403 "FChat is a read-only chat."`).
- Channels: only the owner can post (`403 "Only the channel owner can post."`).
- Direct: rejected with `403 "You cannot message this person."` when either user blocked the other.
- Slow mode, closed topics, keyword filters and auto-delete apply to new messages (§11.6, §11.7, §11.11).

### 7.2 Get messages

#### `GET /api/chats/:id/messages` (display name; password needed for non-FChat)

Query parameters:

- `limit`: page size, 1–100, default **50**.
- `before`: message id — returns messages **older** than that message.
- `after`: message id — returns messages **newer** than that message.
- `topicId`: optional forum topic id (only for groups with `isForum: true`). Returns only messages in that topic.

Behavior:

- No `before`/`after`: returns the **newest** `limit` messages.
- `before`: returns up to `limit` older messages, ending just before that message.
- `after`: returns up to `limit` newer messages, starting just after that message.
- Messages are always returned in **ascending chronological order** (oldest first).
- `hasMore`: `true` when more messages exist in the requested direction (older for `before`/initial, newer for `after`).

Response:

```json
{
  "chat": Chat,
  "messages": [ Message, ... ],
  "reads": [ { "userId": "uuid", "lastReadAt": 1766800000000 }, ... ],
  "hasMore": false
}
```

- `reads` contains the read pointer of every member of the chat. For a direct chat, the peer's entry is the read receipt (compare it with your messages' `createdAt` to show "read").
- Deleted messages stay in the sequence with `deletedAt` set.
- FChat returns its notices (sender `"fchat"`, name `"FChat"`); the welcome messages are created at signup.
- Errors: `404` not found / not a member, `400` bad page size, `429` rate limited.

### 7.3 Send a message

#### `POST /api/chats/:id/messages` (display name + password)

Text message:

```json
{ "body": "Hello", "clientId": "local-uuid-1" }
```

Media message (after uploading the file):

```json
{ "kind": "photo", "mediaId": "media-uuid", "body": "Look at this", "replyToId": "message-uuid", "clientId": "local-uuid-2" }
```

Fields:
- `kind`: defaults to `"text"`. One of `text`, `photo`, `voice`, `video_note`, `video`, `audio`, `document`. Polls use `/polls`; sticker packs use `/sticker-packs`.
- `body`: text or caption, as above. May be empty for a text message when `e2ee` is present.
- `mediaId`: required for media kinds, forbidden for `text`. The media must be owned by you, have the **same kind** as the message, be uploaded (step 2 done), and not be expired.
- `replyToId`: optional id of a non-deleted message in the **same** chat.
- `clientId`: optional safe-resend id, pattern `^[A-Za-z0-9_.:-]{1,64}$`. Use a new random id (e.g. UUID) per message and reuse it when retrying the same send.
  - Resending the same `clientId` returns the already-created message with `201` and creates no duplicate.
  - The same `clientId` in a different chat returns `409 "This client id belongs to another chat."`.
- `silent`: optional boolean, default `false`. When `true`, the server sends no push notification for this message.
- `topicId`: optional forum topic id. The chat must be a group with `isForum: true`, and the topic must be open (closed topics only accept posts from members with `manage_topics` or the owner).
- `e2ee`: optional encrypted payload object with a string `ciphertext` field, total JSON max 64,000 chars. Stored and returned unchanged; the server cannot read it (§18.1).

Response `201`:

```json
{ "message": Message }
```

All chat members (including the sender's other devices) receive WS `message.new` with the same message.

Errors: `400` empty/too long text, caption too long, missing media, media kind mismatch, expired media (code `media_expired`), reply target invalid; `403` FChat / channel member / blocked direct peer / missing password; `404` wrong media owner or chat not found; `409` clientId reused in another chat; `429` rate limited.

### 7.4 Pinned messages

#### `GET /api/chats/:id/pinned` (display name + password)

Up to 20 non-deleted pinned messages, newest pin first:

```json
{ "messages": [ Message, ... ] }
```

Errors: `404` chat not found / not a member.

### 7.5 Edit a message

#### `PATCH /api/messages/:id` (display name + password)

```json
{ "body": "Edited text" }
```

Allowed only for your own, non-deleted message in a non-FChat chat. For a text message `body` must be 1–2000 chars; for a media message it is the new caption (0–2000 chars, may be empty). Sets `editedAt`. Response:

```json
{ "message": Message }
```

All members receive WS `message.updated`. Errors: `404`, `403` FChat or not your message, `400` deleted or bad body.

### 7.6 Delete a message

#### `DELETE /api/messages/:id` (display name + password)

Soft delete. Who can delete:
- Your own message, always.
- Group: owner or admin can delete any message.
- Channel: owner can delete any message.
- Direct / Saved: only your own message.
- FChat: nobody.

Response: `{ "ok": true }` (already deleted → also `{ "ok": true }`). All members receive WS `message.deleted` with `{ chatId, messageId }`. The message stays in history as a deleted placeholder (§2.3), reactions are removed, pin is cleared, and the media file is deleted when no other live message references it. If the message was pinned, members also get WS `chat.refresh`.

### 7.7 Reactions

#### `POST /api/messages/:id/reactions` (display name + password)

```json
{ "emoji": "👍" }
```

Toggles your reaction: adds it if you had not reacted with that emoji, removes it if you had. One user can add several different emojis to one message; the same emoji from the same user counts once. Allowed emojis: `👍 ❤️ 😂 😮 😢 🔥 👎 🎉`.

Not allowed in FChat; not allowed on deleted messages. Response `{ "message": Message }` (with updated `reactions`). All members get WS `message.updated`.

### 7.8 Pin / unpin a message

#### `POST /api/messages/:id/pin` and `DELETE /api/messages/:id/pin` (display name + password)

Who can pin:
- Group: owner or admin.
- Channel: owner.
- Direct and Saved: any member.
- FChat: nobody.

Both return `{ "message": Message }` with updated `pinnedAt`. Both require a non-deleted message. All members get WS `message.updated`.

### 7.9 Forward a message

#### `POST /api/messages/:id/forward` (display name + password)

```json
{ "toChatIds": ["chat-uuid-1", "chat-uuid-2"] }
```

- 1 to 10 target chats; all must be chats you belong to.
- The source must be in a chat you belong to and not FChat; the message must not be deleted; source media must not be expired (`400 media_expired`).
- Cannot forward **to** FChat; cannot forward to a channel unless you are its owner; cannot forward to a direct chat where a block exists.
- Copies `body`, `kind`, and the media reference (the same stored file is shared; it is deleted only when the last live copy is gone). `replyTo` is dropped. `forwardedFromId` points to the original root message id (chain collapse). Sends new messages (no `clientId`).
- Rate limit: 30/min.

Response `201`:

```json
{ "messages": [ Message, ... ] }
```

Target chat members get WS `message.new` for each created message.

---

## 8. Search and discover

### 8.1 Global search

#### `GET /api/search?q=<text>` (display name + password)

Searches chats you are in and their messages. `q` max 64 chars; empty → empty results. Rate limit 60/min (shared with user search).

```json
{
  "chats": [ Chat, ... ],
  "messages": [ SearchMessage, ... ]
}
```

- `chats`: up to 20 chats where the name or last message text contains `q` (FChat excluded).
- `messages`: up to 20 newest non-deleted messages whose `body` contains `q` (case-insensitive substring), newest first.

### 8.2 Discover public groups and channels

#### `GET /api/discover?q=<text>` (display name + password)

Lists **public** groups and channels, optional name filter `q` (max 60 chars, substring). Up to 30 items, most recently updated first.

```json
{ "items": [ DiscoverItem, ... ] }
```

Join one with `POST /api/chats/:id/join`.

---

## 9. WebSocket realtime

### 9.1 Connect

```
wss://<your-domain>/api/ws
```

Send both layers on the WebSocket handshake:

1. **API gate headers** (same as REST): `X-API-Key: <API_KEY>` and `X-Client-Source: android`. Without them the upgrade fails with HTTP `401` or `403`.
2. **Session token**, either as `Authorization: Bearer <token>` header or as query parameter `?token=<token>`:

```
wss://your-app.up.railway.app/api/ws?token=<session-token>
```

- Do **not** send `Origin`, `Referer` or `Sec-Fetch-*`. Browsers add these and cannot set custom WebSocket headers, so the WebSocket is for native clients only. Use OkHttp `Request.Builder().header(...)` (§20.6).
- During upgrade, the server rejects with HTTP `401` when the API key or token is missing/invalid, `403` when the client is not allowed or the user has no display name, `400` on a bad upgrade.
- Requires no password (a user without a password can still connect, but only FChat activity reaches them in practice).
- Close code `4001` ("Signed out"): the session was revoked (logout-all, password reset). Do not reconnect; go to login.
- The server sends WebSocket ping frames every 30 seconds and terminates dead sockets. Standard clients (OkHttp) answer pongs automatically. No app-level ping is needed.
- All state changes happen through REST; events tell clients what to refresh. The client sends `typing` and `call.signal` (below).
- **No initial snapshot is pushed on connect.** After connect/reconnect, load `GET /api/chats` and (for the open chat) `GET /api/chats/:id/messages` via REST to catch up.
- Multiple sockets per user are allowed (phone + tablet + web). Events go to all of them.

### 9.2 Client → server

Two message types are accepted.

**Typing**:

```json
{ "type": "typing", "chatId": "chat-uuid" }
```

- Server forwards it to all other members of that chat as a `typing` event.
- The server throttles to one `typing` broadcast per user per chat per **3 seconds**; send it at most that often while the user types.
- Ignored for FChat, for non-members, and when the user has `typingIndicator: false` or the chat is FChat.

**Call signal**:

```json
{ "type": "call.signal", "callId": "call-uuid", "targetUserId": "optional-user-uuid", "payload": { "kind": "offer", "sdp": "..." } }
```

- `payload`: any JSON object up to 40,000 characters (WebRTC offer, answer, ICE candidate, etc.).
- The sender must be a joined participant of an active call.
- With `targetUserId`, the server relays only to that joined participant. Without it, the server relays to every other joined participant.
- Other clients receive `{ "type": "call.signal", "callId", "fromUserId", "payload" }`.
- Invalid calls, non-participants, ended calls and too-large payloads are dropped or return a WS error/last error message; see §14.4.

### 9.3 Server → client events

All server events are JSON objects with a `type` field.

#### `message.new`

Sent to all members when a message is sent or forwarded.

```json
{ "type": "message.new", "chatId": "uuid", "message": Message }
```

The `message` is the full `Message` object (same shape as REST). It is hydrated for the recipient, so `reactions[].mine` is correct for the receiving user and `media.url` is present.

#### `message.updated`

Sent to all members when a message is edited, reacted to, pinned, or unpinned.

```json
{ "type": "message.updated", "chatId": "uuid", "message": Message }
```

Replace the message in local state by `message.id`.

#### `message.deleted`

Sent to all members when a message is deleted.

```json
{ "type": "message.deleted", "chatId": "uuid", "messageId": "uuid" }
```

Mark the message deleted locally (or refetch the page).

#### `chat.read`

Sent to the **other** members when someone marks a chat read (not sent back to the reader).

```json
{ "type": "chat.read", "chatId": "uuid", "userId": "uuid", "lastReadAt": 1766800000000 }
```

Use it for read receipts: if `userId` is the peer in a direct chat, update the read pointer (messages with `createdAt <= lastReadAt` are read by them). Also update `reads` in the open chat.

#### `chat.refresh`

Tells the client that chat metadata changed and should be re-fetched (`GET /api/chats` and, if open, `GET /api/chats/:id/messages`).

```json
{ "type": "chat.refresh", "chatId": "uuid" }
```

`chatId` is usually present (new direct chat, group/channel created, member added/removed/role changed, chat edited/deleted, join/leave, pin changes via delete). It is **omitted** in one case: a login code was posted into the user's FChat chat:

```json
{ "type": "chat.refresh" }
```

Handle a missing `chatId` by refreshing the chat list; the FChat chat will contain the new notice/code.

Sent for: direct chat created, group/channel created, chat edited, chat deleted, member added/removed, role changed, join, leave, message delete that unpinned a message, and FChat login code delivery.

#### `typing`

Sent to other members of a chat when a user is typing.

```json
{ "type": "typing", "chatId": "uuid", "userId": "uuid", "displayName": "Sara" }
```

There is no explicit "stopped typing" event. Show the indicator for about 5 seconds after the last `typing` event for that user+chat, then hide it. Hidden for FChat.

#### `presence`

Sent when a user goes online or offline, to users who are in a direct chat with them or who have them as a contact.

```json
{ "type": "presence", "userId": "uuid", "online": true, "lastSeenAt": 1766800000000 }
```

- `online: true` is sent when the user's first socket connects; `online: false` when their last socket closes (and `lastSeenAt` is updated).
- Presence is not pushed for a user's own connection. Use REST data (`ChatPeer.lastSeenAt`, `User.lastSeenAt`) as the initial value.

#### Additional events (feature modules)

- `mention`: `{ "type": "mention", "chatId", "messageId", "message": Message }`. Sent to each mentioned user in a chat message (except the sender). Show a mention alert or badge.
- `security.login`: `{ "type": "security.login", "sessionId", "userAgent", "ip", "createdAt" }`. Sent to the user's other open sockets when a new login session is created.
- `join.request`: `{ "type": "join.request", "chatId", "userId", "displayName" }`. Sent to chat managers when a user requests to join by invite link with approval.
- `join.request.decided`: `{ "type": "join.request.decided", "chatId", "approved": true|false }`. Sent to the requesting user after a manager decides.
- `member.joined`: `{ "type": "member.joined", "chatId", "userId" }`. Sent to chat members when someone joins by invite link.
- `member.restricted`: `{ "type": "member.restricted", "chatId", "restrictedUntil": ms|null, "reason": string|null }`. Sent to the restricted user; refresh chat permissions.
- `topic.updated`: `{ "type": "topic.updated", "chatId", "topicId"? }`. Topic created, edited/deleted; `topicId` may be omitted on delete. Refetch topics and messages.
- `poll.updated`: `{ "type": "poll.updated", "chatId", "messageId", "message": Message }`. Sent to chat members after a vote or poll close; replace the message by id.
- `story.view`: `{ "type": "story.view", "storyId", "userId", "displayName" }`. Sent to the story owner when someone views their story.
- `story.reaction`: `{ "type": "story.reaction", "storyId", "userId", "displayName", "emoji" }`. Sent to the story owner when someone reacts.
- `call.incoming`, `call.scheduled`, `call.joined`, `call.left`, `call.state`, `call.ended`, `call.cancelled`: `{ "type", "callId", "call": Call, ... }`. Extra fields: `call.joined` / `call.left` / `call.state` have `userId`; `call.incoming` can have `invitedBy`. Sent to call participants and chat members (§14.4).
- `call.signal`: `{ "type": "call.signal", "callId", "fromUserId", "payload" }`. WebRTC signaling relay (§14.4).
- `bot.callback.answer`: `{ "type": "bot.callback.answer", "callbackQueryId", "text": string|null }`. Sent to the bot owner when their bot answers an inline button callback.

### 9.4 Event summary

| Event | Recipients | Payload fields |
| --- | --- | --- |
| `message.new` | all chat members | `chatId`, `message` |
| `message.updated` | all chat members | `chatId`, `message` |
| `message.deleted` | all chat members | `chatId`, `messageId` |
| `chat.read` | other chat members | `chatId`, `userId`, `lastReadAt` |
| `chat.refresh` | affected users | `chatId` (optional) |
| `typing` | other chat members | `chatId`, `userId`, `displayName` |
| `presence` | direct-chat peers + contacts | `userId`, `online`, `lastSeenAt` |
| `mention` | mentioned users | `chatId`, `messageId`, `message` |
| `poll.updated` | chat members | `chatId`, `messageId`, `message` |
| `topic.updated` | chat members | `chatId`, `topicId` (optional) |
| `story.view` / `story.reaction` | story owner | `storyId`, `userId`, `displayName`, (`emoji`) |
| `join.request` | chat managers | `chatId`, `userId`, `displayName` |
| `join.request.decided` | requester | `chatId`, `approved` |
| `member.joined` | chat members | `chatId`, `userId` |
| `member.restricted` | restricted user | `chatId`, `restrictedUntil`, `reason` |
| `call.*` | call participants + chat members | `callId`, `call`, (`userId`/`invitedBy`) |
| `call.signal` | other joined participants | `callId`, `fromUserId`, `payload` |
| `security.login` | user's other sockets | `sessionId`, `userAgent`, `ip`, `createdAt` |
| `bot.callback.answer` | bot owner | `callbackQueryId`, `text` |

---

## 10. Message extras

All routes here need session auth and follow the account stage rules in §1.4. Most need display name + password. The server returns `{ "error": "...", "code": "..." }` on errors.

### 10.1 Edit history

#### `GET /api/messages/:id/edits`

Response:

```json
{
  "messageId": "uuid",
  "current": { "body": "Edited text", "editedAt": 1766800000000 },
  "edits": [ { "body": "First text", "editedAt": 1766790000000 } ]
}
```

FChat messages return `403`.

### 10.2 Bulk delete and bulk forward

#### `POST /api/messages/bulk-delete`

```json
{ "messageIds": ["uuid-1", "uuid-2"], "scope": "all" }
```

- `messageIds`: 1 to 100 ids.
- `scope`: `"all"` (default) deletes for everyone where allowed. `"me"` hides the messages only for the caller (bulk-delete hides are local to the user).
- Rate limit: 60 per minute per IP.

Response: `{ "ok": true, "deleted": 2 }`.

#### `POST /api/messages/bulk-forward`

```json
{ "messageIds": ["uuid-1"], "toChatIds": ["chat-uuid-1"] }
```

- `messageIds`: 1 to 50. `toChatIds`: 1 to 10.
- Same target and media rules as single forward (§7.9). Missing/deleted sources are skipped.
- Rate limit: 30 per minute per IP.

Response `201`: `{ "messages": [ Message, ... ], "skipped": 0 }`.

### 10.3 Drafts

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/chats/:id/draft` | Returns `{ "draft": { "body", "replyToId", "updatedAt" } }` or `{ "draft": null }`. |
| PUT | `/api/chats/:id/draft` | `{ "body": "text", "replyToId": "uuid or null" }`. `body` up to 2000 chars. Sending `body: ""` or `null` deletes the draft. |
| DELETE | `/api/chats/:id/draft` | Deletes the caller's draft. Returns `{ "ok": true }`. |

Drafts are private to the user in that chat.

### 10.4 Scheduled messages

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/chats/:id/scheduled` | Lists caller's pending scheduled messages in the chat. |
| POST | `/api/chats/:id/scheduled` | See fields below. Creates a scheduled message. |
| PATCH | `/api/scheduled/:id` | `{ "body": "new text", "scheduledFor": 1766800000000 }` (one or both). |
| DELETE | `/api/scheduled/:id` | Cancels a pending scheduled message. |

`POST /api/chats/:id/scheduled` body:

```json
{
  "kind": "text",
  "body": "Hello later",
  "mediaId": null,
  "replyToId": null,
  "clientId": "local-uuid",
  "silent": false,
  "topicId": null,
  "scheduledFor": 1766800000000
}
```

- `kind`: `text` or a media kind. Media must be uploaded first, owned by you, same kind and not expired.
- `scheduledFor`: Unix ms, must be in the future (up to 1 year). The server sends the message when due.
- FChat returns `403`; channels need post permission.
- Response `201`: `{ "scheduled": { "id", "chatId", "kind", "body", "mediaId", "replyToId", "silent", "scheduledFor", "createdAt", "sentAt", "messageId" } }`.
- Cannot schedule in FChat; cannot post in a channel without permission.

### 10.5 Message reminders

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/messages/:id/remind` | `{ "remindAt": 1766800000000 }` or `{ "inMinutes": 30 }` (1 minute to 1 year). |
| GET | `/api/reminders` | Returns `{ "reminders": [ { "id", "messageId", "chatId", "remindAt", "createdAt" } ] }`. |
| DELETE | `/api/reminders/:id` | Deletes a reminder. |

Not allowed for FChat messages.

### 10.6 Bookmarks, marks and tags

#### `PUT /api/messages/:id/mark`

Any subset of:

```json
{
  "bookmark": true,
  "important": true,
  "note": "Read this later",
  "tags": ["work", "todo"]
}
```

- `note`: up to 1000 chars. `tags`: up to 20 tags, each up to 32 chars; a leading `#` is removed and tags are stored lowercase.
- Response: `{ "mark": { "messageId", "bookmark", "important", "note", "tags" } }`.

#### `DELETE /api/messages/:id/mark`

Removes the caller's mark. Response `{ "ok": true }`.

#### `GET /api/marks?type=all|bookmark|important`

Returns up to 100 marked messages in chats you belong to. Each item has `messageId`, `chatId`, `chatName`, `chatKind`, `senderName`, `body`, `kind`, `createdAt`, `bookmark`, `important`, `note`, `tags`.

### 10.7 Collections

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/collections` | Returns `{ "collections": [ { "id", "name", "createdAt", "count" } ] }`. |
| POST | `/api/collections` | `{ "name": "Recipes" }` (1 to 60 chars). |
| GET | `/api/collections/:id` | Returns the collection and its messages (up to 200). |
| PATCH | `/api/collections/:id` | `{ "name": "New name" }`. |
| DELETE | `/api/collections/:id` | Deletes the collection (messages are not deleted). |
| PUT | `/api/collections/:id/messages/:messageId` | Adds a message from a chat you belong to. |
| DELETE | `/api/collections/:id/messages/:messageId` | Removes a message from the collection. |

Collections are private to the owner.

### 10.8 Quick replies

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/quick-replies` | Returns `{ "quickReplies": [ { "id", "title", "body", "createdAt", "updatedAt" } ] }`. |
| POST | `/api/quick-replies` | `{ "title": "Address", "body": "..." }`. Title 1 to 60 chars, body 1 to 2000 chars. Max 100 per user. |
| PATCH | `/api/quick-replies/:id` | Any of `title`, `body`. |
| DELETE | `/api/quick-replies/:id` | Deletes one. |

### 10.9 Advanced message search and hashtags

#### `GET /api/messages/search`

Query parameters (all optional except none):

- `q`: text to find (up to 100 chars, substring, case-insensitive).
- `chatId`: limit to one chat.
- `from`: sender user id.
- `kind`: message kind.
- `topicId`: forum topic id.
- `dateFrom`, `dateTo`: Unix ms bounds.
- `hasLink=true`: only messages with a link or preview.
- `pinned=true`: only pinned messages.
- `hashtag=tag`: messages with that hashtag.
- `before`: message id cursor.
- `limit`: 1 to 50, default 30.

Rate limit: 60 per minute per user (shared with regular search). Response `{ "messages": [ { "id", "chatId", "chatName", "chatKind", "senderId", "senderName", "body", "kind", "createdAt" } ] }`.

#### `GET /api/hashtags?q=prefix`

Returns up to 30 hashtags from chats you belong to: `{ "hashtags": [ { "tag": "work", "count": 12 } ] }`.

### 10.10 Export one chat

#### `GET /api/chats/:id/export`

Optional `format=text`. Rate limit: 5 per hour per user.

- Default: `{ "exportedAt", "chat": { id, kind, name, visibility }, "members": [ { id, name } ], "messages": [ { id, senderId, senderName, kind, body, createdAt, editedAt } ] }`.
- `format=text`: `{ "format": "text", "chat": "Name", "text": "[timestamp] Name: text\n..." }`.

Excludes deleted messages, expired media messages and messages hidden only for you.

---

## 11. Chat extras, folders, moderation and stickers

All routes here need session auth (normally display name + password). Some are owner/admin only.

### 11.1 Archive, pin chat, notification level

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/chats/:id/archive` | `{ "archived": true }`. Returns `{ "ok": true, "chat": Chat }`. |
| POST | `/api/chats/:id/pin` | `{ "pinned": true }`. Maximum 10 pinned chats per user. Returns `{ "ok": true, "chat": Chat }`. |
| POST | `/api/chats/:id/notifications` | `{ "level": "all" | "mentions" | "none" }`. Returns `{ "ok": true, "notifyLevel": "..." }`. |

### 11.2 Chat folders

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/folders` | List caller's folders. |
| POST | `/api/folders` | `{ "name": "Work", "icon": "💼", "includeRule": {...}, "excludeRule": {...} }`. Max 30. |
| PATCH | `/api/folders/:id` | Any of `name`, `icon`, `includeRule`, `excludeRule`, `position`. |
| DELETE | `/api/folders/:id` | Deletes one folder. |
| POST | `/api/folders/:id/chats` | `{ "chatIds": ["uuid-1"] }`. Adds chats explicitly (max 200). |
| DELETE | `/api/folders/:id/chats/:chatId` | Removes one chat (or adds it to the exclude list when a rule matches it). |
| GET | `/api/folders/:id/chats` | Returns `{ "folder": Folder, "chats": [ Chat, ... ] }` matching the folder. |
| POST | `/api/folders/:id/share` | Creates or returns a share token `{ "token": "..." }`. |
| GET | `/api/folders/share/:token` | Preview `{ "folder": { name, icon, rule }, "chats": [ { id, name, kind } ] }`. |
| POST | `/api/folders/share/:token/import` | Copies the folder and matching chats you belong to. |

A rule may contain only `kind` (`direct`, `group`, `channel`, `saved`), `unread` (boolean), `muted` (boolean), `contacts` (boolean). Folder chat lists leave out FChat.

### 11.3 Public chat username

#### `GET /api/chats/username/:username`

Finds a group or channel by its public username. Response:

```json
{
  "chat": Chat | null,
  "info": { "id", "kind", "name", "username", "description", "rules", "visibility", "memberCount", "joined", "joinApproval" }
}
```

`chat` is present only when the caller is a member. `404` when no chat has that username.

### 11.4 Invite links and join requests

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/chats/:id/invites` | Optional `{ "expiresInSeconds": 86400, "maxUses": 100, "requiresApproval": false }`. Needs `manage_invites` permission or owner. Groups/channels only. Returns `{ "invite": { "code", "chatId", "expiresAt", "maxUses", "uses", "requiresApproval", "createdAt" } }`. |
| GET | `/api/chats/:id/invites` | Lists active and old invite links. Needs `manage_invites` or owner. |
| DELETE | `/api/chats/:id/invites/:code` | Removes one invite link. |
| GET | `/api/invites/:code` | Preview `{ "invite": { "code", "chatId", "chatName", "chatKind", "visibility", "description", "memberCount", "requiresApproval", "expiresAt", "maxUses", "uses", "joinApproval" }, "joined": false }`. |
| POST | `/api/invites/:code/join` | Joins by invite. Returns `{ "joined": true, "chat": Chat }`, or `{ "joined": false, "pending": true }` when approval is needed. Banned users get `403`. |
| GET | `/api/chats/:id/join-requests` | Pending requests (needs `add_members` or owner). Returns `{ "requests": [ { id, userId, displayName, username, createdAt } ] }`. |
| POST | `/api/chats/:id/join-requests/:requestId` | `{ "approve": true }` or `false`. Approving adds the user and sends the welcome message if set. |

### 11.5 Restrict, bans, moderation log

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/chats/:id/members/:userId/restrict` | Groups only. Needs `ban` permission or owner. Optional `{ "seconds": 3600, "until": 1766800000000, "reason": "text" }`. Default 24 hours; `seconds: 0` removes the restriction. Returns `{ "ok": true, "restrictedUntil": 1766800000000 | null }`. |
| GET | `/api/chats/:id/bans` | Needs `ban` or owner. Returns `{ "bans": [ { userId, displayName, bannedAt, until, reason } ] }`. |
| POST | `/api/chats/:id/bans` | Public chats only. Body `{ "userId": "uuid", "until": 1766800000000, "seconds": 3600, "reason": "spam" }` (`until` or `seconds` optional; no time means permanent). Removes the user from the chat and adds a ban. Returns `201 { "ok": true, "until", "reason" }`. |
| DELETE | `/api/chats/:id/bans/:userId` | Removes a ban. |
| GET | `/api/chats/:id/moderation-log` | Needs `ban` or owner. Returns `{ "entries": [ { id, actorId, actorName, targetUserId, targetName, action, details, createdAt } ] }`. |

Moderation log actions include `ban`, `unban`, `restrict`, `unrestrict` and automatic moderation actions.

### 11.6 Advanced chat settings

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/chats/:id/settings` | Returns `chatId`, `canManage`, `visibility`, `username`, `description`, `rules`, `slowModeSeconds`, `joinApproval`, `isForum`, `discussionChatId`, `welcomeMessage` (only for managers), `autoDeleteSeconds`. |
| PATCH | `/api/chats/:id/settings` | Groups/channels. Needs owner or `manage_settings`. Any of the fields below. Response `{ "ok": true }`. |

Fields for `PATCH`:

- `description`: up to 1000 chars, or `null`.
- `rules`: up to 4000 chars, or `null`.
- `slowModeSeconds`: 0 to 86400.
- `joinApproval`: boolean (public joins may need approval).
- `isForum`: boolean (groups only; turns topics on).
- `discussionChatId`: `null` or a group id the owner belongs to (channels only).
- `welcomeMessage`: up to 500 chars, or `null` (sent when a user joins).
- `autoDeleteSeconds`: 0 to 31 days; messages in the chat get `expiresAt`.
- `username`: 4 to 32 chars, starts with a letter, `a-z`, `0-9`, `_`; or `null` to remove.
- `visibility`: `private` or `public`.

### 11.7 Forum topics

Groups with `isForum: true` can have topics.

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/chats/:id/topics` | Returns `{ "topics": [ { id, name, iconColor, closed, pinned, createdBy, createdAt, updatedAt, messageCount, lastMessageAt } ] }`. |
| POST | `/api/chats/:id/topics` | `{ "name": "News", "iconColor": "#00aaff" }`. Needs `manage_topics` or owner. |
| PATCH | `/api/chats/:id/topics/:topicId` | Any of `name`, `iconColor`, `closed`, `pinned`. Needs `manage_topics` or owner. |
| DELETE | `/api/chats/:id/topics/:topicId` | Deletes a topic. |

- Send a message to a topic with `topicId` in `POST /api/chats/:id/messages` (or scheduled messages).
- Read a topic with `GET /api/chats/:id/messages?topicId=<topic-uuid>`.
- Closed topics reject normal members (`403`); managers can still post.

### 11.8 Polls

#### `POST /api/chats/:id/polls`

```json
{
  "question": "Where should we meet?",
  "options": ["Cafe", "Park", "Home"],
  "anonymous": true,
  "quiz": false,
  "multipleChoice": false,
  "correctOptionIndex": null,
  "closesInSeconds": 3600
}
```

- `question`: 1 to 300 chars. `options`: 2 to 10 strings, each 1 to 100 chars.
- `anonymous`: default `true`. `quiz`: default `false`. `multipleChoice`: default `false`.
- A quiz cannot be multiple choice and needs `correctOptionIndex` (0-based).
- `closesInSeconds`: 5 seconds to 30 days; optional.
- Creates a normal message with `kind: "poll"` and a `poll` object. Rate/moderation rules of chat posting apply.

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/polls/:id/vote` | `{ "optionIds": ["option-uuid"] }`. One option unless `multipleChoice`. A quiz lets a user vote once (`409` after that). Re-voting in a normal poll replaces the old vote. Returns `{ "message": Message }`. |
| POST | `/api/polls/:id/close` | Creator, owner or a member with `delete` permission. Returns `{ "ok": true, "message": Message }`. |
| GET | `/api/polls/:id` | Returns `{ "poll": PollInfo }`. |

`PollInfo` inside `Message.poll`:

```json
{
  "id": "uuid",
  "question": "Where should we meet?",
  "anonymous": true,
  "quiz": false,
  "multipleChoice": false,
  "closed": false,
  "closesAt": 1766803600000,
  "totalVotes": 3,
  "options": [ { "id": "uuid", "text": "Cafe", "votes": 1, "voted": true } ],
  "correctOptionId": null
}
```

`correctOptionId` is only sent for quiz polls after the viewer votes or after the poll closes. Results for non-anonymous polls include counts; for anonymous polls, hide voter identity.

### 11.9 Channel comments

When a channel has `discussionChatId`, the server mirrors each new channel post into that discussion group as a message and sets `Message.discussionMessageId` on the channel post.

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/messages/:id/comments` | Channel post id. Returns `{ "comments": [ Message, ... ], "discussionChatId", "discussionName", "joined", "mirrorMessageId" }`. If the caller is not in the discussion group, `comments` is empty and `joined: false`. |
| POST | `/api/messages/:id/comments` | `{ "body": "comment text" }` (1 to 2000 chars). Must be a member of the discussion group. Creates a reply in the discussion group and returns `201 { "message": Message }`. |

### 11.10 Chat statistics

#### `GET /api/chats/:id/stats`

Owner or `manage_settings` only. Response:

```json
{
  "chatId": "uuid",
  "kind": "group",
  "createdAt": 1766800000000,
  "memberCount": 12,
  "messageCount": 340,
  "messagesToday": 12,
  "messagesWeek": 80,
  "joinedWeek": 3,
  "activeMembers7d": 7,
  "bannedCount": 1,
  "topPosters": [ { "userId": "uuid", "displayName": "Ali", "count": 42 } ]
}
```

### 11.11 Keyword filters

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/chats/:id/filters` | Owner or `manage_settings`. Returns `{ "filters": [ { "id", "keyword", "action", "createdAt" } ] }`. |
| POST | `/api/chats/:id/filters` | Groups only. `{ "keyword": "badword", "action": "delete" }`. `action`: `delete`, `flag`, `mute` or `ban`. Max 100. |
| DELETE | `/api/chats/:id/filters/:filterId` | Removes one filter. |

### 11.12 Media usage, shared media and links

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/media/usage` | Returns `usedBytes`, `quotaBytes`, `remainingBytes`, `dailyUsedBytes`, `dailyLimitBytes`, `mediaTtlDays`, and `counts` by kind. |
| GET | `/api/chats/:id/media?type=photo&before=<msgId>&limit=50` | Gallery of shared media. `type`: `all`, `media`, `photo`, `video`, `video_note`, `audio`, `voice`, `document`, `sticker` or `links`. `limit` 1 to 100. Returns `{ "type", "items", "nextBefore" }`. FChat returns `403`. |
| GET | `/api/chats/:id/links` | Returns `{ "links": [ { "messageId", "url", "preview", "body", "createdAt", "senderName" } ] }` (up to 100). |

### 11.13 Sticker and emoji packs

Upload each sticker image first with `POST /api/media` using `"kind": "sticker"` (WebP, PNG or JPEG, max 2 MB, never expires).

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/sticker-packs/mine` | Packs owned by the caller. |
| GET | `/api/sticker-packs/installed` | Packs installed by the caller. |
| GET | `/api/sticker-packs/search?q=` | Search packs by name/title. `q` up to 60 chars. |
| POST | `/api/sticker-packs` | `{ "name": "cats", "title": "Cats", "kind": "sticker" }`. `name` 3 to 32 chars, starts with letter, `a-z`, `0-9`, `_`. `kind`: `sticker` or `emoji`. Max 20 packs per user. |
| GET | `/api/sticker-packs/:id` | Pack with `stickers: [ { id, emoji, position, media } ]`. |
| PATCH | `/api/sticker-packs/:id` | Owner only: `{ "title": "New title" }`. |
| DELETE | `/api/sticker-packs/:id` | Owner only. Deletes stickers/installs and releases unused media. |
| POST | `/api/sticker-packs/:id/install` | Installs the pack. |
| DELETE | `/api/sticker-packs/:id/install` | Removes the install. |
| POST | `/api/sticker-packs/:id/stickers` | Owner only: `{ "mediaId": "sticker-media-uuid", "emoji": "😺" }`. Max 120 stickers per pack. |
| DELETE | `/api/sticker-packs/:id/stickers/:stickerId` | Owner only. |

---

## 12. Stories, highlights, close friends and cross-sharing

All routes need session auth (display name + password unless noted).

### 12.1 Close friends

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/close-friends` | Returns `{ "closeFriends": [ { id, displayName, username } ] }`. |
| PUT | `/api/close-friends` | `{ "userIds": ["uuid-1", "uuid-2"] }` replaces the whole list (max 500). |

### 12.2 Stories

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/stories` | Active stories visible to the caller (up to 300). Returns `{ "stories": [ Story, ... ] }`. |
| POST | `/api/stories` | Creates a story. Rate limit: 30 per hour. Fields below. |
| GET | `/api/stories/:id` | One visible story: `{ "story": Story }`. |
| POST | `/api/stories/:id/view` | Records a view. Returns `{ "ok": true }`; owner gets WS `story.view`. |
| GET | `/api/stories/:id/viewers` | Owner only. Returns `{ "viewers": [ { id, displayName, username, viewedAt } ] }`. |
| POST | `/api/stories/:id/reactions` | `{ "emoji": "❤️" }` with an allowed reaction emoji. Same emoji toggles off; another emoji replaces. Returns `{ "story": Story }`. Owner gets WS `story.reaction`. |
| POST | `/api/stories/:id/reply` | `{ "body": "Nice!" }` (1 to 1000 chars). Opens/uses a direct chat and sends a message `Reply to story: ...`. Returns `201 { "ok": true, "replyId", "message" }` (message omitted for own story). |
| POST | `/api/stories/:id/repost` | Optional `{ "caption", "audience", "expiresInSeconds" }`. Returns `201 { "story": Story }`. |
| DELETE | `/api/stories/:id` | Owner, or owner/admin of the channel that owns the story. |

`POST /api/stories` body:

```json
{
  "mediaId": "photo-or-video-media-uuid",
  "mediaIds": ["uuid-1", "uuid-2"],
  "caption": "Text",
  "audience": "contacts",
  "chatId": null,
  "hideFrom": ["user-uuid"],
  "allowUserIds": ["user-uuid"],
  "expiresInSeconds": 86400
}
```

- Give one `mediaId` or `mediaIds` (1 to 10). Media must be uploaded, owned by you, `photo` or `video`, and not expired.
- `caption`: 0 to 1000 chars. `audience`: `public`, `contacts` (default), `close_friends` or `selected`.
- `chatId`: optional channel id; only channel owner/admin can post a channel story.
- `hideFrom`: optional user ids hidden from this story. `allowUserIds`: optional user ids for `selected` audience.
- `expiresInSeconds`: 1 hour to 48 hours, default 24 hours.
- Response `201`: `{ "story": Story }`.

`Story` object:

```json
{
  "id": "uuid",
  "userId": "uuid",
  "displayName": "Ali",
  "avatarUrl": null,
  "chatId": null,
  "caption": "Text",
  "kind": "photo",
  "items": [ { "media": MediaInfo, "kind": "photo", "caption": "Text" } ],
  "audience": "contacts",
  "createdAt": 1766800000000,
  "expiresAt": 1766886400000,
  "viewed": false,
  "viewsCount": 0,
  "mine": false,
  "repostOf": null,
  "reactions": [ { "emoji": "❤️", "count": 1, "mine": false } ]
}
```

`viewsCount` is only filled for the owner's own story.

### 12.3 Highlights

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/highlights?userId=<uuid>` | Highlights for a user (default caller): `{ "highlights": [ { id, title, storyCount, coverUrl, createdAt } ] }`. |
| POST | `/api/highlights` | `{ "title": "Trip", "storyIds": ["uuid-1"], "coverMediaId": "media-uuid" }`. Title 1 to 60 chars, 1 to 100 stories, cover optional (own media). |
| GET | `/api/highlights/:id` | `{ "highlight": { id, userId, title, createdAt }, "stories": [ Story, ... ] }`. |
| PATCH | `/api/highlights/:id` | Owner only: any of `title`, `storyIds`, `coverMediaId`. |
| DELETE | `/api/highlights/:id` | Owner only. |

### 12.4 Share a story or post to chats

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/stories/:id/share` | `{ "chatIds": ["chat-uuid"], "comment": "optional" }`. 1 to 10 chats (not FChat). |
| POST | `/api/posts/:id/share` | Same body. Sends a message with a `post` preview. |
| POST | `/api/posts/:id/discuss` | `{ "chatId": "chat-uuid", "comment": "optional" }`. Sends one message and returns `{ "message": Message, "chatId": "..." }`. |

Shared story messages contain a preview `{ type: "story", storyId, userId, username, caption, expiresAt }`. Shared post messages contain `{ type: "post", postId, userId, username, excerpt }`. Both return `201 { "messages": [ Message, ... ] }` (or `{ "message", "chatId" }` for discuss).

---

## 13. Social: profiles, follows, posts and feed

All routes need session auth (display name + password).

### 13.1 Profiles

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/profile/:username` | Profile by username (leading `@` accepted). Returns `{ "profile": Profile, "activeStories": 2 }`. |
| GET | `/api/users/:id` | Profile by user id: `{ "user": Profile }`. |
| PATCH | `/api/profile` | Any of `bio` (up to 500 chars, `null` to clear), `emojiStatus` (up to 32 chars, `null` to clear). Returns `{ "user": User }`. |

`Profile` fields: `id`, `displayName`, `username`, `bio`, `emojiStatus`, `avatarUrl` (hidden by privacy), `lastSeenAt` (hidden by privacy), `createdAt`, `isContact`, `isBlocked`, `isFollowing`, `followersCount`, `followingCount`.

### 13.2 Privacy, private mode, preferences, security log

#### `GET /api/privacy` / `PATCH /api/privacy`

`GET` returns `{ "privacy": Privacy }`. `PATCH` accepts any non-empty subset of:

| Field | Values | Default / meaning |
| --- | --- | --- |
| `discoverable` | boolean | Appear in username search. |
| `dmPolicy` | `everyone`, `contacts` | Who may start a direct chat. |
| `lastSeen` | `everyone`, `contacts`, `nobody` | Who sees last seen. |
| `profilePhoto` | `everyone`, `contacts`, `nobody` | Who sees your avatar. |
| `callsPrivacy` | `everyone`, `contacts`, `nobody` | Who may call you. |
| `groupInvitePrivacy` | `everyone`, `contacts`, `nobody` | Who may add you to groups. |
| `storyPrivacy` | `public`, `contacts`, `close_friends`, `selected` | Default story audience. |
| `readReceipts` | boolean | Send read receipts. |
| `typingIndicator` | boolean | Send typing events. |
| `autoArchiveNew` | boolean | Archive new chats. |
| `e2eeDefault` | boolean | Encrypt new messages by default. |
| `defaultFolderId` | folder uuid or `null` | Default folder. |

Response `{ "privacy": Privacy }`.

#### `POST /api/privacy/private-mode`

Body optional; `{ "enabled": true }` (default) or `{ "enabled": false }`. Enabling sets discoverable false, DMs contacts only, last seen/photo nobody, read receipts/typing off, stories close friends, calls/groups contacts, auto archive on and E2EE default on. Disabling resets to open defaults (does not change `e2eeDefault` or `privateMode` except as noted). Response `{ "ok": true, "privacy": Privacy }`.

#### `GET /api/preferences` / `PATCH /api/preferences`

Preferences are a free-form JSON object per user, returned as `{ "preferences": {...} }`. `PATCH` merges keys, `null` deletes a key. Allowed keys:

`theme` (`system`, `light`, `dark`), `language`, `fontSize` (12 to 30), `chatBackground`, `bubbleColor`, `appIcon`, `notificationSound`, `reducedMotion`, `dataSaving`, `oneHanded`, `screenReader`, `rtl`, `keyboardShortcuts`, `autoDownload`, `mediaQuality`, `timeFormat`. Boolean keys: `reducedMotion`, `dataSaving`, `oneHanded`, `screenReader`, `rtl`, `keyboardShortcuts`. Total JSON max 4000 chars.

#### `GET /api/security/log`

Returns the last 100 login/security events: `{ "events": [ { "id", "event", "ip", "userAgent", "details", "createdAt" } ] }`.

### 13.3 Follows

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/users/:id/follow` | Follow a user. Returns `201 { "ok": true, "following": true }`. Cannot follow yourself or a blocked user. |
| DELETE | `/api/users/:id/follow` | Unfollow: `{ "ok": true, "following": false }`. |
| GET | `/api/users/:id/followers` | `{ "users": [ { id, displayName, username, avatarUrl } ] }` (up to 100). |
| GET | `/api/users/:id/following` | Same list for users this user follows. |

### 13.4 Posts, feed, comments, likes

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/posts` | `{ "body": "text", "mediaIds": ["media-uuid"], "visibility": "public", "repostOf": null }`. Body up to 4000 chars; up to 10 photos/videos; need text, media or repost. Rate limit: 30 per minute per user. |
| GET | `/api/posts/:id` | One visible post: `{ "post": Post }`. |
| DELETE | `/api/posts/:id` | Author only. Soft delete; releases unused media. |
| GET | `/api/feed?limit=20&before=<postId>` | Posts from you and people you follow. Limit 1 to 50. Returns `{ "posts": [ Post, ... ] }`. |
| GET | `/api/feed/discover?limit=20&before=<postId>` | Public posts from everyone (blocks hidden). |
| POST | `/api/posts/:id/like` | Toggles like. Returns `{ "liked": true, "likesCount": 5 }`. |
| GET | `/api/posts/:id/comments` | `{ "comments": [ { id, userId, authorName, authorUsername, body, createdAt } ] }` (up to 200). |
| POST | `/api/posts/:id/comments` | `{ "body": "comment" }` (1 to 1000 chars). Returns `201 { "comment": {...} }`. |
| DELETE | `/api/post-comments/:id` | Comment author or post author. |
| POST | `/api/posts/:id/repost` | Optional `{ "body": "caption", "visibility": "public" }`. Returns `201 { "post": Post }`. |
| GET | `/api/trending` | Top 30 hashtags in public posts and public groups/channels from the last 7 days: `{ "topics": [ { "tag", "count" } ] }`. |
| GET | `/api/suggested/users` | Up to 20 discoverable users you do not follow: `{ "users": [...] }`. |

`Post` object fields: `id`, `userId`, `authorName`, `authorUsername`, `authorAvatarUrl`, `body`, `visibility` (`public`, `contacts`, `private`), `media: [MediaInfo]`, `likesCount`, `liked`, `commentsCount`, `repostsCount`, `repostOf`, `original` (nested Post or null), `createdAt`.

Visibility: `public` = everyone, `contacts` = users who have you as a contact, `private` = only you. Blocks hide posts both ways.

### 13.5 Export account data

#### `GET /api/account/export`

Rate limit: 3 per hour per user. Returns a JSON snapshot:

```json
{
  "exportedAt": 1766800000000,
  "user": { "...profile and preferences..." },
  "chats": [...],
  "contacts": [...],
  "blocks": [...],
  "stories": [...],
  "posts": [...],
  "marks": [...],
  "notes": [...],
  "lists": [...],
  "events": [...]
}
```

---

## 14. Calls and WebRTC signaling

All call routes need session auth (display name + password). The server does **not** carry call audio/video and does **not** provide a TURN server. The app does WebRTC media and uses FChat only for call state and signaling.

### 14.1 Call object

```json
{
  "id": "uuid",
  "chatId": "uuid or null",
  "creatorId": "uuid",
  "calleeId": "uuid or null",
  "kind": "voice",
  "title": "Team sync",
  "scheduledFor": null,
  "startedAt": 1766800000000,
  "endedAt": null,
  "status": "active",
  "linkToken": null,
  "e2ee": true,
  "createdAt": 1766800000000,
  "durationMs": null,
  "participants": [
    {
      "userId": "uuid",
      "displayName": "Ali",
      "role": "owner",
      "state": "joined",
      "muted": false,
      "video": false,
      "screenShare": false,
      "raisedHand": false,
      "joinedAt": 1766800000000,
      "leftAt": null
    }
  ]
}
```

- `kind`: `voice` or `video`.
- `status`: `active`, `scheduled`, `ended` or `cancelled`.
- Participant `state`: `invited`, `joined`, `left`, `missed`.
- `e2ee`: default `true`; means the app should use end-to-end encryption for the call media. The server only stores the flag.

### 14.2 Start, schedule and list calls

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/calls` | Start a call. Body below. Rate limit: 30 per minute per user. |
| POST | `/api/calls/scheduled` | Schedule in a group or channel: `{ "chatId": "uuid", "kind": "voice", "title": "optional", "scheduledFor": 1766800000000 }`. Time must be at least 10 seconds ahead and within 1 year. |
| GET | `/api/calls/active` | Active calls in chats/calls you belong to: `{ "calls": [ Call, ... ] }`. |
| GET | `/api/calls/scheduled` | Future scheduled calls you can access. |
| GET | `/api/calls/history` | Ended calls you joined, up to 100, with `myState` and `direction` (`outgoing`, `incoming`, `missed`). |
| GET | `/api/calls/:id` | One call you can access. |

`POST /api/calls` body:

```json
{ "chatId": "uuid", "userId": null, "kind": "video", "title": "optional", "e2ee": true }
```

Send either `chatId` or `userId` (direct call):

- `userId`: rings one user. Respects blocks and the target's `callsPrivacy` (`everyone`, `contacts`, `nobody`). Creates/uses a direct chat.
- `chatId`: rings members of a group, channel or direct chat. Not allowed for FChat/Saved. Private channel calls need the owner. In a direct chat the other user's call privacy is checked.
- Response `201`: `{ "call": Call }`.

### 14.3 Join, leave, state and links

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/calls/:id/join` | Join a call you can access. A scheduled call becomes active on first join. Returns `{ "call": Call }`. `410` if ended. |
| POST | `/api/calls/:id/leave` | Leave. If nobody joined remains, the call ends. Returns `{ "ok": true }`. |
| POST | `/api/calls/:id/end` | End an active call or cancel a scheduled one. Creator, owner or member with `manage_voice`. Returns `{ "ok": true }`. |
| PATCH | `/api/calls/:id/me` | Any of `muted`, `video`, `screenShare`, `raisedHand` (booleans). Returns `{ "participant": {...} }`. |
| POST | `/api/calls/:id/invite` | `{ "userIds": ["uuid-1"] }` (1 to 50). Joined participants or managers can invite. Returns `{ "ok": true, "invited": ["uuid-1"] }`. |
| POST | `/api/calls/:id/link` | Returns `{ "token": "link-token" }` (creates the token once). |
| GET | `/api/call-links/:token` | Preview `{ "call": Call }`. |
| POST | `/api/call-links/:token/join` | Join by link. Returns `{ "call": Call }`. `410` if over. |

### 14.4 Real-time call events and signaling

Call events go to call participants and chat members. Each event has `{ "type", "callId", "call": Call, ... }`:

- `call.incoming`: new call or invited users.
- `call.scheduled`: scheduled call created.
- `call.joined`: user joined; also has `userId`.
- `call.left`: user left; also has `userId`.
- `call.state`: participant state changed; also has `userId`.
- `call.ended`: call ended.
- `call.cancelled`: scheduled call cancelled.

WebRTC signaling uses the WebSocket (§9.1):

Client to server:

```json
{
  "type": "call.signal",
  "callId": "call-uuid",
  "targetUserId": "optional-user-uuid",
  "payload": { "kind": "offer", "sdp": "..." }
}
```

- `payload` is any JSON object up to 40,000 characters (offer, answer, ICE candidate, hangup, etc.).
- Sender must be a joined participant of an active call.
- If `targetUserId` is given, the server relays only to that joined participant; otherwise it relays to every other joined participant.
- Server to client: `{ "type": "call.signal", "callId", "fromUserId", "payload" }`.

---

## 15. Productivity: notes, lists, events, business

All routes need session auth (display name + password). If `chatId` is given, the space is that chat: members can read; writing needs post permission (FChat members cannot write; channel members need post permission). Without `chatId`, items are private to the creator.

### 15.1 Notes

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/notes?chatId=<uuid>` | Notes in a chat, or caller's private notes. Max 200; pinned first. |
| POST | `/api/notes` | `{ "title": "text", "body": "text", "chatId": null, "pinned": false }`. Title up to 120, body up to 20000; at least one non-empty. |
| GET | `/api/notes/:id` | One note plus `canWrite`. |
| PATCH | `/api/notes/:id` | Any of `title`, `body`, `pinned`. |
| DELETE | `/api/notes/:id` | Deletes a note. |

Note fields: `id`, `ownerId`, `chatId`, `title`, `body`, `pinned`, `createdAt`, `updatedAt`.

### 15.2 Lists and tasks

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/lists?chatId=<uuid>` | Lists with items (private or chat). |
| POST | `/api/lists` | `{ "title": "Shopping", "chatId": null }` (title 1 to 120). |
| GET | `/api/lists/:id` | One list with items. |
| PATCH | `/api/lists/:id` | `{ "title": "..." }`. |
| DELETE | `/api/lists/:id` | Deletes list and items. |
| POST | `/api/lists/:id/items` | `{ "text": "Milk", "assignedTo": "user-uuid", "dueAt": 1766800000000 }`. Text 1 to 500; assignee must be a chat member; `dueAt` optional ms. |
| PATCH | `/api/lists/:id/items/:itemId` | Any of `text`, `done`, `assignedTo`, `dueAt`, `position`. |
| DELETE | `/api/lists/:id/items/:itemId` | Deletes one item. |

List fields: `id`, `ownerId`, `chatId`, `title`, `createdAt`, `updatedAt`, `items: [ { id, listId, text, done, assignedTo, dueAt, position, createdAt } ]`.

### 15.3 Events

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/events?chatId=<uuid>&upcoming=true` | Events; `upcoming=false` includes past events. |
| POST | `/api/events` | `{ "title": "Party", "description": "text", "location": "Place", "startsAt": 1766800000000, "endsAt": 1766803600000, "chatId": null }`. Title 1 to 120; description up to 5000; location up to 200; `endsAt` must be after `startsAt`. |
| GET | `/api/events/:id` | One event. |
| PATCH | `/api/events/:id` | Creator or chat writer can edit fields. |
| DELETE | `/api/events/:id` | Creator or chat writer. |
| POST | `/api/events/:id/rsvp` | `{ "status": "going" | "maybe" | "not_going" }`. Returns `{ "event": Event }`. |
| GET | `/api/events/:id/rsvps` | `{ "rsvps": [ { userId, displayName, username, status } ] }`. |

Event fields: `id`, `chatId`, `creatorId`, `title`, `description`, `location`, `startsAt`, `endsAt`, `createdAt`, `myStatus`, `going`, `maybe`, `notGoing`.

### 15.4 Business profile, catalog and auto replies

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/business` | Returns `{ "business": { name, hours, location, greeting, away } }`. |
| PATCH | `/api/business` | Any of `name` (≤120), `hours` (JSON object or list, ≤2000 chars, or `null`), `location` (≤200), `greeting` (≤500), `away` (≤500). |
| GET | `/api/business/catalog?userId=<uuid>` | Catalog for a user (default caller): `{ "items": [ { id, ownerId, name, description, priceText, mediaId, imageUrl, createdAt } ] }`. |
| POST | `/api/business/catalog` | `{ "name": "Coffee", "description": "text", "priceText": "$3", "mediaId": "photo-media-uuid" }`. Max 200 items. |
| DELETE | `/api/business/catalog/:id` | Owner only. |
| GET | `/api/business/auto-replies` | `{ "autoReplies": [ { id, keyword, reply, createdAt } ] }`. |
| POST | `/api/business/auto-replies` | `{ "keyword": "price", "reply": "Our prices are ..." }`. Keyword ≤100, reply ≤1000, max 100 rules. |
| DELETE | `/api/business/auto-replies/:id` | Owner only. |

Automatic direct-chat replies: when another user starts a direct chat with a business account, the server can send the `greeting` for the first message, an auto reply when the incoming text contains a keyword, or the `away` text when the owner has no open WebSocket and has not sent it in the last 8 hours. These replies come from the business user and are rate-limited by the same chat rules.

### 15.5 Business labels and inbox

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/business/labels` | `{ "labels": [ { id, name, color, createdAt } ] }`. |
| POST | `/api/business/labels` | `{ "name": "VIP", "color": "#ff0000" }` (name 1 to 30, color short optional). Max 50 labels. |
| PATCH | `/api/business/labels/:id` | Any of `name`, `color` (`null` clears). |
| DELETE | `/api/business/labels/:id` | Deletes the label and removes it from chats. |
| GET | `/api/business/chats/:chatId/labels` | Labels assigned by the caller in a chat they belong to. |
| PUT | `/api/business/chats/:chatId/labels` | `{ "labelIds": ["label-uuid"] }` replaces the caller's labels on that chat (max 50). |
| GET | `/api/business/inbox?archived=exclude` | Direct chats with labels, unread count, last message and archive/pin state. `archived`: `exclude` (default), `only` or `include`. Returns `{ "items": [...] }`. |

---

## 16. Bots

Bots are accounts that can be added to chats and use a bot token to send messages, receive updates and answer button callbacks.

### 16.1 Manage bots (user session, display name + password)

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/bots` | `{ "name": "Helper", "username": "helper_bot", "description": "", "about": "", "webhookUrl": null, "menuUrl": null, "commands": [ { "command": "start", "description": "Start" } ] }`. Returns `201 { "bot": Bot, "token": "..." }`. **Save the token; it is shown only here and on rotation.** Max 20 bots per user. |
| GET | `/api/bots` | Bots owned by caller. |
| GET | `/api/bots/search?q=` | Public bot search: `{ "bots": [ BotWithIsOwner ] }`, up to 30. |
| GET | `/api/bots/:id` | One owned bot. |
| PATCH | `/api/bots/:id` | Any of `name`, `description`, `about`, `webhookUrl`, `menuUrl`, `commands`. Username cannot change. |
| POST | `/api/bots/:id/token` | Rotates token. Returns `{ "token": "..." }`; old token stops working. |
| DELETE | `/api/bots/:id` | Deletes bot, removes it from chats and deletes its updates. |

Bot fields: `id`, `ownerId` (hidden in search/public), `name`, `username`, `description`, `about`, `webhookUrl`, `menuUrl`, `commands: [ { command, description } ]`, `createdAt`, `updatedAt`.

- Webhook and menu URLs must be `http` or `https`, max 500 chars, and not localhost/private IP hosts.
- Commands: max 100; command 1 to 32 chars, `a-z`, `0-9`, `_`, leading `/` removed; description up to 256.

### 16.2 Bot API (bot token)

Send the bot token as `Authorization: Bearer <bot-token>` or `X-Bot-Token: <bot-token>`. The FChat API gate headers are still required.

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/bot/getMe` | Returns `{ "bot": Bot }`. |
| POST | `/api/bot/sendMessage` | `{ "chatId": "uuid", "text": "Hello", "replyMarkup": {...}, "silent": false, "replyToId": "uuid" }`. Bot must be a member of the chat; cannot post in FChat. Returns `201 { "message": Message }`. |
| POST | `/api/bot/editMessageText` | `{ "messageId": "uuid", "text": "New text", "replyMarkup": {...} }`. Only bot's own message. Returns `{ "message": Message }`. |
| POST | `/api/bot/deleteMessage` | `{ "messageId": "uuid" }`. Only bot's own message. Returns `{ "ok": true }`. |
| POST | `/api/bot/setWebhook` | `{ "url": "https://example.com/hook" }`. Returns `{ "ok": true, "webhookUrl": "..." }`. |
| DELETE | `/api/bot/setWebhook` | Clears webhook. |
| GET | `/api/bot/getUpdates?offset=0&limit=50` | Returns `{ "updates": [ { "update_id", ...update } ], "nextOffset": 6 }`. `offset` is the next `update_id`; updates below it are deleted. `limit` 1 to 100. |
| POST | `/api/bot/answerCallbackQuery` | `{ "callbackQueryId": "uuid", "text": "Done" }`. Delivers an answer to the bot owner's open socket as WS `bot.callback.answer`. |

`replyMarkup` is any JSON object up to 4000 chars. Inline buttons use the common shape:

```json
{ "inline_keyboard": [ [ { "text": "Yes", "callback_data": "yes" } ] ] }
```

### 16.3 User button callbacks

#### `POST /api/messages/:id/callback` (user session + password)

```json
{ "data": "yes" }
```

- The message must contain a `replyMarkup.inline_keyboard` button with this `callback_data`.
- The server queues a bot update `{ "type": "callback_query", "callbackQueryId": "uuid", "from": { "id", "displayName" }, "chatId", "data", "message": Message }` and delivers it through the bot's webhook or `getUpdates`.
- Response `201`: `{ "ok": true, "callbackQueryId": "uuid" }`.

Bot updates also include normal message updates `{ "type": "message", "chatId", "message", "senderName", "updateId" }`. Bots can be added to chats as members with the normal member APIs (use the bot id as `userId`).

---

## 17. AI features (optional)

AI is off until the server has `AI_API_BASE`, `AI_API_KEY` and `AI_MODEL`. When it is off these endpoints return `503` with `code: "ai_unavailable"`. Upstream failures return `502` with `code: "ai_failed"`. Rate limit: 30 requests per minute per user. Transcription needs the server storage to be able to read the file (`Storage.download`); S3 and local drivers support it.

| Method | Path | Body / response |
| --- | --- | --- |
| GET | `/api/ai/status` | Session auth. `{ "available": true, "model": "...", "free": true, "features": [...] }`. |
| POST | `/api/ai/summarize` | `{ "chatId": "uuid", "limit": 100, "topicId": null }` (limit 1 to 500). Returns `{ "summary", "messageCount", "chatId" }`. |
| POST | `/api/ai/translate` | `{ "targetLang": "fa", "text": "..." }`, or `{ "targetLang": "fa", "messageId": "uuid" }`, or `{ "targetLang": "fa", "chatId": "uuid", "limit": 10 }` (limit 1 to 20). Returns `{ "translation", "targetLang" }`, or `{ "messageId", "translation", "targetLang" }`, or `{ "chatId", "targetLang", "items": [ { "messageId", "text" } ] }`. |
| POST | `/api/ai/transcribe` | `{ "mediaId": "uuid", "lang": "fa" }`. Media must be `voice`, `video_note`, `audio` or `video` that you own or can access in a chat. Returns `{ "mediaId", "text", "lang" }`. Result is cached. |
| GET | `/api/media/:id/transcript` | Returns cached `{ "mediaId", "text", "lang", "createdAt" }`; `404` if none. |
| POST | `/api/ai/smart-replies` | `{ "chatId": "uuid", "count": 3 }` (count 1 to 5). Returns `{ "replies": ["...", "..."] }`. |
| POST | `/api/ai/rewrite` | `{ "text": "...", "tone": "friendly" }` (text 1 to 5000, tone up to 30 letters/spaces). Returns `{ "text" }`. |
| POST | `/api/ai/correct` | `{ "text": "..." }` (1 to 5000). Returns `{ "text" }`. |
| POST | `/api/ai/search` | `{ "q": "where is the meeting?" }` (1 to 300). AI turns it into keywords, then searches your chats. Returns `{ "query", "keywords", "chats", "messages" }`. |
| POST | `/api/ai/assistant` | `{ "prompt": "question", "chatId": "optional", "limit": 50 }` (prompt 1 to 2000, limit 1 to 200). Returns `{ "answer" }`. |

`GET /api/about` and `GET /api/features` also report whether AI is available.

---

## 18. E2EE, meta endpoints, FChat stream and push

### 18.1 End-to-end encryption (server-side storage)

The server stores E2EE data; the app does all encryption and decryption.

- **Encrypted message**: add `e2ee` to `POST /api/chats/:id/messages`. It must be an object with a string `ciphertext` field; total JSON max 64,000 chars. For a text message with `e2ee`, `body` may be empty. The server stores the JSON unchanged and returns it as `message.e2ee`. The server does not encrypt, decrypt or read it.
- **Message fields**: `Message.e2ee` is `unknown` (the object you sent), `undefined`/absent on normal messages.
- **Default**: privacy setting `e2eeDefault` is the user's default; private mode turns it on.
- **Calls**: `POST /api/calls` accepts `e2ee` boolean (default `true`) and calls return it.

| Method | Path | Body / notes |
| --- | --- | --- |
| GET | `/api/e2ee/status` | `{ "available": true, "default": true, "devices": 1, "backup": true, "algorithms": ["x25519-aes256-gcm", "x25519-chacha20-poly1305"] }`. |
| GET | `/api/e2ee/keys?includePrivate=1` | Own device keys. Return `{ "keys": [ { id, userId, deviceId, label, publicKey, createdAt, updatedAt } ] }`; private key included only when `includePrivate` is `1`/`true`. |
| PUT | `/api/e2ee/keys` | Register/update a device: `{ "deviceId": "android-1", "label": "Phone", "publicKey": "base64...", "encryptedPrivateKey": "optional base64..." }`. Public key 16 to 8000 chars; encrypted private key up to 48,000 chars. Max 20 devices. Response `201` or `200`: `{ "key": {...} }`. |
| DELETE | `/api/e2ee/keys/:deviceId` | Remove a device key. |
| GET | `/api/e2ee/keys/user/:userId` | Public keys of a user (empty if blocked). Same key shape without private key. |
| GET | `/api/e2ee/backup` | `{ "backup": { payload, salt, iv, version, updatedAt } }` or `{ "backup": null }`. |
| PUT | `/api/e2ee/backup` | `{ "payload": "encrypted-base64", "salt": "...", "iv": "...", "version": 1 }`. Payload max 200,000 chars. |
| DELETE | `/api/e2ee/backup` | Deletes the encrypted backup. |

`deviceId` pattern: `A-Za-z0-9_.:-`, 1 to 100 chars.

### 18.2 Meta endpoints (all require the API gate)

| Method | Path | Response |
| --- | --- | --- |
| GET | `/api/about` | Server name, `phoneRequired: false`, `emailOnly: true`, `e2ee: true`, `e2eeDefault: true`, `freeFeatures: true`, `openExport: true`, `privacyMode: true`, `businessInbox: true`, `supportedAuth: ["email"]`, AI/push availability, E2EE algorithms. |
| GET | `/api/features` | `{ "features": About }`. |
| GET | `/api/auth/options` | `{ "methods": ["email"], "phoneRequired": false, "emailOnly": true }`. |
| GET | `/api/fchat/stream?limit=20&before=<ms>` | Mixed FChat notices and public posts: `{ "items": [ { "id", "type": "fchat" | "post", "body", "createdAt", ... } ], "nextBefore" }`. `limit` 1 to 50. |

### 18.3 Push notifications (FCM HTTP v1, optional)

The server sends Firebase Cloud Messaging notifications when `FCM_SERVICE_ACCOUNT` is set to the service account JSON string. Without it, tokens are stored but no notifications are sent, and the test endpoint returns `503` with `code: "push_unavailable"`.

| Method | Path | Body / notes |
| --- | --- | --- |
| POST | `/api/push/tokens` | `{ "token": "fcm-device-token", "platform": "android", "deviceId": "optional" }`. Platform default `android`; allowed `android`, `ios`, `web`. Token 10 to 4096 chars. Returns `201 { "ok": true }`. |
| GET | `/api/push/tokens` | `{ "devices": [ { "platform", "deviceId", "createdAt", "lastUsedAt" } ] }`. |
| DELETE | `/api/push/tokens` | `{ "token": "..." }` removes that device token for the caller. |
| POST | `/api/push/tokens/test` | Requires display name + password. Sends a test notification to all caller's tokens. Returns `{ "ok": true, "devices": 2 }`. |

Server-side rules for message pushes:

- Sent only for new messages (`message.new`), not for edits/deletes.
- Skip the sender; skip members with an open WebSocket; skip `silent: true` messages.
- Skip muted chats (until `mutedUntil` passes) and chats/members with notification level `none`; level `mentions` pushes only when the user is mentioned.
- Notification title is chat name (or sender name in direct chats); body is message text or `[kind]` for media without caption.
- Data payload: `{ "type": "message", "chatId": "uuid" }`.
- Invalid FCM tokens (400/404) are removed. Push is best effort and never fails the send.

---

## 19. Complete endpoint index

Every HTTP route below requires the API gate headers `X-API-Key` and `X-Client-Source: android` (§1.2). Session and account-stage requirements are described in §§3–19. `GET /api/ws` in this table is the WebSocket upgrade path (§9). `PUT /api/media/upload` and `GET /api/media/file` exist only when the server uses the local disk storage driver; on S3 they return `404`.

| Method | Path |
| --- | --- |
| GET | `/api/health` |
| POST | `/api/auth/start` |
| POST | `/api/auth/resend` |
| POST | `/api/auth/verify` |
| POST | `/api/auth/password/reset/start` |
| POST | `/api/auth/password/reset/verify` |
| POST | `/api/auth/display-name` |
| POST | `/api/auth/username` |
| POST | `/api/auth/password` |
| POST | `/api/auth/password/change` |
| GET | `/api/auth/me` |
| GET | `/api/session` |
| POST | `/api/auth/logout` |
| POST | `/api/auth/logout-all` |
| GET | `/api/auth/sessions` |
| DELETE | `/api/auth/sessions/:id` |
| POST | `/api/auth/avatar` |
| DELETE | `/api/auth/avatar` |
| PATCH | `/api/settings` |
| DELETE | `/api/auth/account` |
| GET | `/api/ws` |
| POST | `/api/media` |
| PUT | `/api/media/upload` |
| GET | `/api/media/file` |
| GET | `/api/media/:id/url` |
| GET | `/api/contacts` |
| POST | `/api/contacts` |
| DELETE | `/api/contacts/:id` |
| GET | `/api/users/search` |
| GET | `/api/blocks` |
| POST | `/api/blocks` |
| DELETE | `/api/blocks/:userId` |
| POST | `/api/reports` |
| GET | `/api/chats` |
| POST | `/api/chats/direct` |
| POST | `/api/chats` |
| PATCH | `/api/chats/:id` |
| DELETE | `/api/chats/:id` |
| GET | `/api/chats/:id/members` |
| POST | `/api/chats/:id/members` |
| DELETE | `/api/chats/:id/members/:userId` |
| PATCH | `/api/chats/:id/members/:userId` |
| POST | `/api/chats/:id/join` |
| POST | `/api/chats/:id/leave` |
| POST | `/api/chats/:id/read` |
| POST | `/api/chats/:id/unread` |
| POST | `/api/chats/:id/mute` |
| GET | `/api/chats/:id/messages` |
| POST | `/api/chats/:id/messages` |
| GET | `/api/chats/:id/pinned` |
| PATCH | `/api/messages/:id` |
| DELETE | `/api/messages/:id` |
| POST | `/api/messages/:id/reactions` |
| POST | `/api/messages/:id/pin` |
| DELETE | `/api/messages/:id/pin` |
| POST | `/api/messages/:id/forward` |
| GET | `/api/search` |
| GET | `/api/discover` |
| GET | `/api/about` |
| GET | `/api/features` |
| GET | `/api/auth/options` |
| GET | `/api/e2ee/status` |
| GET | `/api/e2ee/keys` |
| PUT | `/api/e2ee/keys` |
| DELETE | `/api/e2ee/keys/:deviceId` |
| GET | `/api/e2ee/keys/user/:userId` |
| GET | `/api/e2ee/backup` |
| PUT | `/api/e2ee/backup` |
| DELETE | `/api/e2ee/backup` |
| GET | `/api/ai/status` |
| GET | `/api/business/labels` |
| POST | `/api/business/labels` |
| PATCH | `/api/business/labels/:id` |
| DELETE | `/api/business/labels/:id` |
| GET | `/api/business/chats/:chatId/labels` |
| PUT | `/api/business/chats/:chatId/labels` |
| GET | `/api/business/inbox` |
| POST | `/api/stories/:id/share` |
| POST | `/api/posts/:id/share` |
| POST | `/api/posts/:id/discuss` |
| GET | `/api/fchat/stream` |
| POST | `/api/ai/summarize` |
| POST | `/api/ai/translate` |
| POST | `/api/ai/transcribe` |
| GET | `/api/media/:id/transcript` |
| POST | `/api/ai/smart-replies` |
| POST | `/api/ai/rewrite` |
| POST | `/api/ai/correct` |
| POST | `/api/ai/search` |
| POST | `/api/ai/assistant` |
| POST | `/api/bots` |
| GET | `/api/bots` |
| GET | `/api/bots/search` |
| GET | `/api/bots/:id` |
| PATCH | `/api/bots/:id` |
| POST | `/api/bots/:id/token` |
| DELETE | `/api/bots/:id` |
| GET | `/api/bot/getMe` |
| POST | `/api/bot/sendMessage` |
| POST | `/api/bot/editMessageText` |
| POST | `/api/bot/deleteMessage` |
| POST | `/api/bot/setWebhook` |
| DELETE | `/api/bot/setWebhook` |
| GET | `/api/bot/getUpdates` |
| POST | `/api/bot/answerCallbackQuery` |
| POST | `/api/messages/:id/callback` |
| POST | `/api/calls` |
| POST | `/api/calls/scheduled` |
| GET | `/api/calls/active` |
| GET | `/api/calls/scheduled` |
| GET | `/api/calls/history` |
| GET | `/api/calls/:id` |
| POST | `/api/calls/:id/join` |
| POST | `/api/calls/:id/leave` |
| POST | `/api/calls/:id/end` |
| PATCH | `/api/calls/:id/me` |
| POST | `/api/calls/:id/invite` |
| POST | `/api/calls/:id/link` |
| GET | `/api/call-links/:token` |
| POST | `/api/call-links/:token/join` |
| POST | `/api/chats/:id/archive` |
| POST | `/api/chats/:id/pin` |
| POST | `/api/chats/:id/notifications` |
| GET | `/api/folders` |
| POST | `/api/folders` |
| PATCH | `/api/folders/:id` |
| DELETE | `/api/folders/:id` |
| POST | `/api/folders/:id/chats` |
| DELETE | `/api/folders/:id/chats/:chatId` |
| GET | `/api/folders/:id/chats` |
| POST | `/api/folders/:id/share` |
| GET | `/api/folders/share/:token` |
| POST | `/api/folders/share/:token/import` |
| GET | `/api/chats/username/:username` |
| POST | `/api/chats/:id/invites` |
| GET | `/api/chats/:id/invites` |
| DELETE | `/api/chats/:id/invites/:code` |
| GET | `/api/invites/:code` |
| POST | `/api/invites/:code/join` |
| GET | `/api/chats/:id/join-requests` |
| POST | `/api/chats/:id/join-requests/:requestId` |
| POST | `/api/chats/:id/members/:userId/restrict` |
| GET | `/api/chats/:id/bans` |
| POST | `/api/chats/:id/bans` |
| DELETE | `/api/chats/:id/bans/:userId` |
| GET | `/api/chats/:id/moderation-log` |
| GET | `/api/chats/:id/settings` |
| PATCH | `/api/chats/:id/settings` |
| GET | `/api/chats/:id/topics` |
| POST | `/api/chats/:id/topics` |
| PATCH | `/api/chats/:id/topics/:topicId` |
| DELETE | `/api/chats/:id/topics/:topicId` |
| POST | `/api/chats/:id/polls` |
| POST | `/api/polls/:id/vote` |
| POST | `/api/polls/:id/close` |
| GET | `/api/polls/:id` |
| GET | `/api/messages/:id/comments` |
| POST | `/api/messages/:id/comments` |
| GET | `/api/chats/:id/stats` |
| GET | `/api/chats/:id/filters` |
| POST | `/api/chats/:id/filters` |
| DELETE | `/api/chats/:id/filters/:filterId` |
| GET | `/api/media/usage` |
| GET | `/api/chats/:id/media` |
| GET | `/api/chats/:id/links` |
| GET | `/api/sticker-packs/mine` |
| GET | `/api/sticker-packs/installed` |
| GET | `/api/sticker-packs/search` |
| POST | `/api/sticker-packs` |
| POST | `/api/sticker-packs/:id/install` |
| DELETE | `/api/sticker-packs/:id/install` |
| GET | `/api/sticker-packs/:id` |
| PATCH | `/api/sticker-packs/:id` |
| POST | `/api/sticker-packs/:id/stickers` |
| DELETE | `/api/sticker-packs/:id/stickers/:stickerId` |
| DELETE | `/api/sticker-packs/:id` |
| GET | `/api/messages/:id/edits` |
| POST | `/api/messages/bulk-delete` |
| POST | `/api/messages/bulk-forward` |
| GET | `/api/chats/:id/draft` |
| PUT | `/api/chats/:id/draft` |
| DELETE | `/api/chats/:id/draft` |
| GET | `/api/chats/:id/scheduled` |
| POST | `/api/chats/:id/scheduled` |
| PATCH | `/api/scheduled/:id` |
| DELETE | `/api/scheduled/:id` |
| POST | `/api/messages/:id/remind` |
| GET | `/api/reminders` |
| DELETE | `/api/reminders/:id` |
| PUT | `/api/messages/:id/mark` |
| DELETE | `/api/messages/:id/mark` |
| GET | `/api/marks` |
| GET | `/api/collections` |
| POST | `/api/collections` |
| GET | `/api/collections/:id` |
| PATCH | `/api/collections/:id` |
| DELETE | `/api/collections/:id` |
| PUT | `/api/collections/:id/messages/:messageId` |
| DELETE | `/api/collections/:id/messages/:messageId` |
| GET | `/api/quick-replies` |
| POST | `/api/quick-replies` |
| PATCH | `/api/quick-replies/:id` |
| DELETE | `/api/quick-replies/:id` |
| GET | `/api/messages/search` |
| GET | `/api/hashtags` |
| GET | `/api/chats/:id/export` |
| GET | `/api/notes` |
| POST | `/api/notes` |
| GET | `/api/notes/:id` |
| PATCH | `/api/notes/:id` |
| DELETE | `/api/notes/:id` |
| GET | `/api/lists` |
| POST | `/api/lists` |
| GET | `/api/lists/:id` |
| PATCH | `/api/lists/:id` |
| DELETE | `/api/lists/:id` |
| POST | `/api/lists/:id/items` |
| PATCH | `/api/lists/:id/items/:itemId` |
| DELETE | `/api/lists/:id/items/:itemId` |
| GET | `/api/events` |
| POST | `/api/events` |
| GET | `/api/events/:id` |
| PATCH | `/api/events/:id` |
| DELETE | `/api/events/:id` |
| POST | `/api/events/:id/rsvp` |
| GET | `/api/events/:id/rsvps` |
| GET | `/api/business` |
| PATCH | `/api/business` |
| GET | `/api/business/catalog` |
| POST | `/api/business/catalog` |
| DELETE | `/api/business/catalog/:id` |
| GET | `/api/business/auto-replies` |
| POST | `/api/business/auto-replies` |
| DELETE | `/api/business/auto-replies/:id` |
| POST | `/api/push/tokens` |
| GET | `/api/push/tokens` |
| DELETE | `/api/push/tokens` |
| POST | `/api/push/tokens/test` |
| GET | `/api/profile/:username` |
| GET | `/api/users/:id` |
| PATCH | `/api/profile` |
| GET | `/api/privacy` |
| PATCH | `/api/privacy` |
| POST | `/api/privacy/private-mode` |
| GET | `/api/preferences` |
| PATCH | `/api/preferences` |
| GET | `/api/security/log` |
| POST | `/api/users/:id/follow` |
| DELETE | `/api/users/:id/follow` |
| GET | `/api/users/:id/followers` |
| GET | `/api/users/:id/following` |
| POST | `/api/posts` |
| GET | `/api/posts/:id` |
| DELETE | `/api/posts/:id` |
| GET | `/api/feed` |
| GET | `/api/feed/discover` |
| POST | `/api/posts/:id/like` |
| GET | `/api/posts/:id/comments` |
| POST | `/api/posts/:id/comments` |
| DELETE | `/api/post-comments/:id` |
| POST | `/api/posts/:id/repost` |
| GET | `/api/trending` |
| GET | `/api/suggested/users` |
| GET | `/api/account/export` |
| GET | `/api/close-friends` |
| PUT | `/api/close-friends` |
| GET | `/api/stories` |
| POST | `/api/stories` |
| GET | `/api/stories/:id` |
| POST | `/api/stories/:id/view` |
| GET | `/api/stories/:id/viewers` |
| POST | `/api/stories/:id/reactions` |
| POST | `/api/stories/:id/reply` |
| POST | `/api/stories/:id/repost` |
| DELETE | `/api/stories/:id` |
| GET | `/api/highlights` |
| POST | `/api/highlights` |
| GET | `/api/highlights/:id` |
| PATCH | `/api/highlights/:id` |
| DELETE | `/api/highlights/:id` |

---

## 20. Android implementation notes

### 20.1 Network setup and API gate headers

- Use HTTPS and a native HTTP client (OkHttp/Retrofit or Ktor). Do **not** call the API from a WebView or browser page: browsers add `Origin`, `Referer` and `Sec-Fetch-*` headers and the server refuses them with `403`.
- Add these headers to every HTTP request and WebSocket handshake to the FChat host:

```text
X-API-Key: 615af9a860ce2febc48bfc1a0cd4ea0b5ba3d68a94c1955dd5ec27fde59711af
X-Client-Source: android
```

- The server reads `API_KEY` and `API_SOURCE` from env. A missing server key makes every API call return `503` (`api_not_configured`). A wrong/missing key returns `401` (`api_key_required`). A wrong source or any browser header returns `403` (`client_not_allowed`).
- The API key is shared by all app installs. Put it in `BuildConfig` or encrypted storage, not in logs. Remember that a key inside an APK can be extracted by a skilled person. The source header and browser-header check stop normal web use, not a custom script with the key. For stronger app proof, add Play Integrity or another attestation check on the server later.
- If the key leaks or you rotate it, change `API_KEY` in Railway and release an app update with the new key. Old app builds will get `401`.
- Use one OkHttp interceptor for the gate headers:

```kotlin
class ApiAccessInterceptor(
    private val apiKey: String,
    private val source: String = "android"
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("X-API-Key", apiKey)
            .header("X-Client-Source", source)
            .build()
        return chain.proceed(request)
    }
}
```

Add it to the OkHttp client used by Retrofit and by WebSocket. Do **not** add `Origin`, `Referer`, `Sec-Fetch-Site`, `Sec-Fetch-Mode` or `Sec-Fetch-Dest`. Do not use browser cookies; send session tokens with `Authorization: Bearer <token>`.

Quick server check with curl:

```sh
curl https://your-app.up.railway.app/api/health \
  -H "X-API-Key: <API_KEY>" \
  -H "X-Client-Source: android"
```

Without those headers the request returns `401`. A browser page gets `403`.

### 20.2 Token storage and app flow

1. **Welcome / Email screen** → `POST /api/auth/start` (with gate headers).
   - `deliveredTo == "email"`: show the 6-digit code screen and resend timer (60 s cooldown; use `Retry-After` on 429).
   - `deliveredTo == "session"`: explain that the code was sent to the active device on FChat.
2. **Code screen** → `POST /api/auth/verify`. Store `token` and `expiresAt` in EncryptedSharedPreferences or DataStore + Keystore. Save the user.
3. `user.displayName == null` → **Display name** screen → `POST /api/auth/display-name`.
4. `!user.hasPassword` → show FChat (read-only) and a **Create password** button → `POST /api/auth/password`. Explain that other chat features need a password.
5. Main app after display name and password exist.
6. Forgot password: `POST /api/auth/password/reset/start` → code + new password → `POST /api/auth/password/reset/verify` → login screen.
7. On `401` from a session route, clear the token and go to login. On `401` with `code: "api_key_required"` or `403` with `code: "client_not_allowed"`, it is an app/key problem, not a session problem: do not log the user out; log the error for the developer.
8. WebSocket close code `4001` means the session ended: clear token, go to login.

### 20.3 Sending a message (optimistic UI)

1. Create a local message with a random `clientId` (UUID with only hex and `-` fits the allowed pattern).
2. Show it as "sending".
3. For media: compress/record first, then `POST /api/media`, `PUT` the bytes, then `POST /api/chats/:id/messages` with `mediaId`, `kind`, and the same `clientId`.
4. For E2EE: encrypt on the device, then send `{ "body": "", "e2ee": { "ciphertext": "...", ... }, "clientId": "..." }` (see §20.7).
5. Replace the local message with the returned `Message`. If a WS `message.new` with the same `message.id` or `clientId` arrives first, dedupe by `id` and `clientId`.
6. On network failure, retry with the **same** `clientId`; the server returns the first message if it was saved.
7. Optional fields: `silent` (no push), `topicId` (forum group), `replyToId`, `e2ee`. Supported `kind`s on send: `text`, `photo`, `voice`, `video_note`, `video`, `audio`, `document`. Polls use `POST /api/chats/:id/polls`; sticker images use `/api/media` with kind `sticker` for packs.

### 20.4 Media recording, upload and download

- `voice`: record with the microphone (AAC in `.m4a`/`audio/mp4` or OGG/Opus). Max 5 minutes and 10 MB. Send `durationMs`.
- `video_note`: record with the front camera, short round video. Max 60 seconds and 25 MB. Send `durationMs`, `width`, `height` if known.
- `video`: pick from the device. Max 3 minutes and 25 MB. Read the real duration with `MediaMetadataRetriever` and send `durationMs`.
- `audio`: pick an audio file. Max 60 minutes and 25 MB. Send `durationMs`.
- `document`: pick any file with the system file picker. Any MIME type, max 25 MB. Send `fileName`.
- `photo`: pick or take a photo, compress to JPEG/PNG/WebP ≤ 10 MB, optionally send `width`/`height`.
- `avatar`: square image, compress to ≤ 5 MB, `POST /api/media` with `kind: "avatar"`, PUT, then `POST /api/auth/avatar`. For group/channel avatars use `PATCH /api/chats/:id` with `avatarMediaId`.
- `sticker`: WebP/PNG/JPEG ≤ 2 MB, `POST /api/media` with `kind: "sticker"`, then use `mediaId` in a sticker pack.
- Read the MIME type from the content resolver; reject types not listed in §5.1 before upload to avoid a `400`.
- Check size and duration locally before calling `POST /api/media` to save quota and avoid errors.

Upload/download URL headers:

- If the URL host is your FChat server (local storage driver or `/api/media/...` path), include the gate headers `X-API-Key` and `X-Client-Source` and every header in `media.uploadHeaders`. The OkHttp interceptor does this automatically for the FChat host.
- If the URL host is the S3 bucket (production presigned URL), send the bytes directly to S3 with `media.uploadHeaders` (`Content-Type`). Do **not** send the FChat API key or the session `Authorization` header to S3.
- For downloads, load `media.url` / `avatarUrl` directly. If the URL is on the FChat host, include the gate headers; if it is an S3 URL, do not add FChat headers. Do not send the session Bearer token to either media URL.
- Media URLs live about 1 hour. If a media URL is old, call `GET /api/media/:id/url` with session auth and gate headers to get a fresh one. If `media.expired` is true or `media.url` is null, show a placeholder ("File expired").

### 20.5 Pagination and read receipts

- Open a chat: `GET /api/chats/:id/messages?limit=50` (optional `topicId` for forum groups). Keep the returned order (oldest → newest) and `hasMore`.
- Scroll up: `GET /api/chats/:id/messages?limit=50&before=<oldest message id>`; prepend older messages; stop when `hasMore` is false.
- After reconnect, catch up with `?after=<newest message id>` in a loop until `hasMore` is false, or reload the newest page.
- After loading and whenever new messages arrive while the chat is visible: `POST /api/chats/:id/read`. This clears `unreadCount` on the next chat list fetch and sends `chat.read` to the peer.
- Read receipt in a direct chat: show "read" on your outgoing messages whose `createdAt <= peer.lastReadAt` (from `Chat.peer.lastReadAt` or the peer's entry in `reads`, updated by WS `chat.read`). If the user disabled `readReceipts`, the app should not show read status for them; the server also stops sending their read receipts.
- Typing indicator: show from WS `typing` for about 5 seconds after the last event. Send `{ "type": "typing", "chatId": "..." }` at most once per ~3 seconds. Hidden if the user disabled `typingIndicator`.

### 20.6 WebSocket lifecycle

- Connect when signed in with a display name: `wss://<domain>/api/ws`. Send `Authorization: Bearer <token>` (or `?token=<token>`) **and** gate headers `X-API-Key` and `X-Client-Source: android` on the handshake. Do not connect from a browser/WebView (Origin header → 403).
- Example handshake request:

```kotlin
val request = Request.Builder()
    .url("wss://your-app.up.railway.app/api/ws")
    .header("Authorization", "Bearer $token")
    .header("X-API-Key", apiKey)
    .header("X-Client-Source", "android")
    .build()
```

- On `onOpen` / `onReconnect`: refetch `GET /api/chats` and the open chat's messages (no snapshot is pushed).
- On failure: reconnect with exponential backoff (1 s, 2 s, 4 s, max 30 s). Update presence locally ("offline" for peers) while disconnected.
- On close code `4001`: stop reconnecting, clear token, go to login.
- Client can send `typing` and `call.signal`. Handle at least: `message.new`, `message.updated`, `message.deleted`, `message.updated` (also for polls/topics), `poll.updated`, `chat.read`, `chat.refresh` (with or without `chatId`), `typing`, `presence`, `mention`, `call.incoming`, `call.scheduled`, `call.joined`, `call.left`, `call.state`, `call.ended`, `call.cancelled`, `call.signal`, `story.view`, `story.reaction`, `topic.updated`, `join.request`, `join.request.decided`, `member.joined`, `member.restricted`, `security.login`, `bot.callback.answer`.
- Use a single app-scoped socket in a repository, not inside one screen. OkHttp answers server ping frames automatically.

### 20.7 E2EE implementation

- Generate an X25519 key pair per Android device. Store the private key encrypted with Android Keystore (or encrypt it with a Keystore key); register the public key with `PUT /api/e2ee/keys`.
- Fetch recipients' public keys with `GET /api/e2ee/keys/user/:userId`. Use them to derive a shared secret and encrypt each message with AES-256-GCM or ChaCha20-Poly1305. The server cannot help with key exchange; it only stores public keys.
- Send the encrypted result as `e2ee: { ciphertext: "...", nonce: "...", ... }` (any JSON object with a string `ciphertext`, max 64,000 chars). For an encrypted text message, `body` may be empty. Normal clients that do not support E2EE cannot read it; for mixed devices, keep a readable `body` or show "Encrypted message".
- The server echoes the same `e2ee` object to all members. Decrypt locally before display. Never send plaintext when `e2eeDefault` or the chat setting requires encryption.
- Store an encrypted key backup with `PUT /api/e2ee/backup` if the user wants to restore keys on a new device. The server cannot recover a lost backup password.
- Calls also have `e2ee: true`; call media encryption (for example WebRTC insertable streams or frame encryption) is app-side and must be compatible with all participants.
- The advertised algorithms are `x25519-aes256-gcm` and `x25519-chacha20-poly1305`.

### 20.8 Calls and TURN

1. Start a call with `POST /api/calls` (or join a scheduled/incoming call).
2. Listen for WS `call.incoming`, show accept/decline, then `POST /api/calls/:id/join`.
3. Use WS `call.signal` to exchange SDP offer/answer and ICE candidates. The server only relays objects up to 40,000 chars between joined participants.
4. Use `PATCH /api/calls/:id/me` for mute, camera, screen share and raised hand. Use `POST /api/calls/:id/leave` or `/end`.
5. WebRTC needs STUN and usually TURN for mobile networks behind carrier NAT. Your server does not include a TURN service. Add a TURN server (for example coturn) in your infrastructure and put its URL, username and credential in the app/build config. Without TURN, calls may connect on Wi-Fi but fail on mobile data.
6. The app controls Android permissions (`RECORD_AUDIO`, `CAMERA`), foreground service and audio routing.

### 20.9 Push notifications (FCM)

- The server supports Firebase Cloud Messaging HTTP v1 when `FCM_SERVICE_ACCOUNT` is set. Without it, push is off.
- Add Firebase Messaging to the Android app. On login, fetch the FCM token and call `POST /api/push/tokens` with `{ "token": "...", "platform": "android", "deviceId": "..." }`.
- Send the new token whenever `onNewToken` fires. Delete it on logout with `DELETE /api/push/tokens` `{ "token": "..." }`.
- Create a notification channel and show notifications for FCM messages. Read `data.type` (`message`) and `data.chatId` to open the right chat.
- The server skips users who have an open WebSocket, respects muted chats, notification levels and `silent` messages. Use `POST /api/push/tokens/test` (password required) to test after setting the server env.
- FCM may not work reliably inside Iran without a proxy/outside service. The app must still work by WebSocket + refresh on open when push is unavailable.

### 20.10 Avatars, cache and expiry

- Avatar URLs and message media URLs expire after about 1 hour. Image loaders (Coil/Glide) can cache the bytes. If a request fails with 403/expired, refresh the owning object (chat list, contact list, member list, or `GET /api/media/:id/url`) and retry once with the new URL.
- Remember to add gate headers only to requests on the FChat host; S3 URLs do not need them.
- Media on old messages can be expired: if `media.expired` is true or `media.url` is null, show a placeholder instead of loading.
- Downloading/saving a document should use `media.url` and `media.fileName`.

### 20.11 New feature UI mapping

- **Chat extras**: archive/pin/mute levels in chat menu; folders screen using `/api/folders`; invite links and join requests in group/channel admin; topics in forum groups; polls in composer; comments under channel posts; stats, filters, bans and moderation log in admin tools.
- **Stories**: tray from `GET /api/stories`; viewer uses `POST /api/stories/:id/view`; owner viewers/reactions; reply opens direct chat; highlights in profile; close friends list in story privacy.
- **Social feed**: profile, follow/unfollow, `/api/feed` and `/api/feed/discover`, post detail, likes, comments, reposts, trending tags, shared posts in chats.
- **Calls**: call button in direct chat/group/channel; incoming call dialog from WS; in-call controls with REST state + WebRTC signaling; scheduled calls in group/channel; call links.
- **Productivity**: notes, lists with checkboxes/assignees/due dates, events with RSVP, business profile/catalog/auto-replies/labels/inbox.
- **Bots**: bot management screen, commands, inline buttons (`callback_data`) using `POST /api/messages/:id/callback`; bot owners receive updates via webhook or polling (server-side bot, not the Android user app).
- **AI**: optional buttons for summarize, translate, transcribe, smart replies, rewrite, correct, search and assistant; hide them when `/api/ai/status` says `available: false` or when the endpoint returns `ai_unavailable`.
- **E2EE**: key setup on first login, device list, backup/restore, lock icons on encrypted chats, encryption toggle from privacy settings.
- **Push**: notification settings screen; register/unregister FCM token; test button.
- **Export**: chat export JSON/text; account export JSON.

### 20.12 Server variables the app depends on

| Variable | Use |
| --- | --- |
| `API_KEY` | Shared Android app key. Must match `X-API-Key`. Restart after change. |
| `API_SOURCE` | Must match `X-Client-Source`; default `android`. |
| `APP_ORIGIN` | Public origin for the old browser checks; Android needs no Origin header. |
| `FCM_SERVICE_ACCOUNT` | Firebase service account JSON for push. Empty = push off. |
| `AI_API_BASE`, `AI_API_KEY`, `AI_MODEL` | OpenAI-compatible AI service. Empty = AI returns 503. |
| `SAMVA_API_KEY`, `SAMVA_FROM` | Email codes. Empty in local dev returns `devCode`. |
| `DATABASE_URL`, `S3_*` | Database and media storage. |

Keep this document and the API key private. Do not commit it to a public repository or paste it into public chat groups.
