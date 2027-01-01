# FChat Backend — Missing Features & Required Upgrades for Full Telegram Parity

Your current Node.js backend (`FCHAT_API.md`) is already very rich (chats, folders, topics, polls, stories, social feed, notes/lists/events, business profile/labels, bots, AI hooks, E2EE key storage, and WebRTC signaling).

Below is the exact list of **missing backend features, gaps, and server-side infrastructure** needed to achieve **100% full Telegram-class parity** with the redesigned Android app.

---

## 1. Infrastructure / Environment Configuration Required Right Now

These endpoints exist in the backend but stay off until configured in Railway:

| Env Variable | Feature Enabled | Current Behavior When Unset |
| --- | --- | --- |
| `API_KEY` & `API_SOURCE=android` | API gate for all requests & `/api/ws` | `503 api_not_configured` |
| `FCM_SERVICE_ACCOUNT` | Push notifications (`POST /api/push/tokens/test`, background message pushes) | `503 push_unavailable`; no background alerts |
| `AI_API_BASE`, `AI_API_KEY`, `AI_MODEL` | Summarize, Translate, Transcribe, Smart Replies, Rewrite, Correct, AI Search, Assistant | `503 ai_unavailable` |
| `TURN_URL`, `TURN_USERNAME`, `TURN_CREDENTIAL` | **Not in backend at all.** Required for WebRTC voice/video calls on mobile data / NAT | Calls only connect on same Wi-Fi/LAN |

### Action needed for TURN (`GET /api/calls/ice-servers`)
Add a backend endpoint returning ephemeral STUN/TURN credentials (e.g., coturn REST secret or Metered/Twilio NTS):
```json
GET /api/calls/ice-servers
Response 200:
{
  "iceServers": [
    { "urls": "stun:stun.l.google.com:19302" },
    {
      "urls": ["turn:turn.yourdomain.com:3478?transport=udp", "turns:turn.yourdomain.com:5349"],
      "username": "1766900000:user-id",
      "credential": "hmac-sha1-base64"
    }
  ]
}
```

---

## 2. Missing Messaging Features

### 2.1 Sending Stickers Directly in Messages
Currently `POST /api/chats/:id/messages` lists `sticker` as a message kind in the data model, **but §7.1 / §7.3 explicitly rejects sending `kind: "sticker"` via the send endpoint** (only `text`, `photo`, `voice`, `video_note`, `video`, `audio`, `document` are accepted).
- **Add:** Accept `kind: "sticker"` with `mediaId` (or `stickerId` from an installed pack) in `POST /api/chats/:id/messages`.
- **Add:** `POST /api/chats/:id/messages` field `emoji` for sticker reactions/rendering fallback.

### 2.2 Dedicated Per-User Read Receipt Privacy Enforcement & Group Read List
Currently `GET /api/chats/:id/messages` returns `reads` with `{ userId, lastReadAt }`, but:
- **Missing:** `GET /api/messages/:id/readers` returning the exact list of users (with `displayName` + `avatarUrl`) who read a specific group message (Telegram shows "Seen by 5" in groups).
- **Response:**
```json
{ "readers": [{ "userId": "uuid", "displayName": "Sara", "avatarUrl": "...", "readAt": 1766800000000 }] }
```

### 2.3 Clear Chat History (Without Deleting the Chat)
Direct chats cannot be deleted or cleared at all (`§6.1`).
- **Add:** `POST /api/chats/:id/clear`
- **Body:** `{ "forEveryone": false }`
- Deletes/hides messages prior to `now` for the caller (or both users in direct chat if `forEveryone: true`).

### 2.4 Custom Message Delivery Actions ("Recording Voice..." / "Sending Photo..." Status)
Currently WS `typing` only supports generic typing.
- **Upgrade WS `typing` event** to accept optional `action`:
  `"typing" | "record_voice" | "record_video" | "upload_photo" | "upload_document"`
- Server relays `{ "type": "typing", "chatId", "userId", "displayName", "action" }`.

### 2.5 Disappearing / Self-Destructing Messages (Per-Message Timer)
Currently `autoDeleteSeconds` only exists per-chat (`PATCH /api/chats/:id/settings`).
- **Add:** Optional `ttlSeconds` field on `POST /api/chats/:id/messages` (for secret/view-once photos and voice notes).
- **Add:** `viewOnce: true` boolean for media messages that auto-delete immediately after the peer views them (`POST /api/messages/:id/viewed`).

### 2.6 Rich Link Previews (Server-Side OpenGraph Scraper)
`Message.preview` exists, but document what triggers it and expose a preview endpoint so the composer can show a live preview card *before* sending:
- **Add:** `POST /api/links/preview` with `{ "url": "https://..." }` returning `{ "url", "title", "description", "imageUrl", "siteName" }`.

### 2.7 Global Media Upload Progress & Video Thumbnail Generation
- **Missing:** Automatic server-side thumbnail URLs (`thumbnailUrl`) on `MediaInfo` for `photo`, `video`, and `video_note` so chat bubbles render fast tiny previews instead of downloading multi-MB originals.
- **Missing:** `GET /api/media/:id/thumbnail` or `thumbnailUrl` inside `MediaInfo`.

### 2.8 Multi-Reaction & Custom Emoji Reactions
Currently reactions are locked to 8 emojis (`👍 ❤️ 😂 😮 😢 🔥 👎 🎉`).
- **Upgrade:** Allow any standard Unicode emoji (or custom emoji pack IDs) and optionally add a per-chat `allowedReactions` setting in `PATCH /api/chats/:id/settings`.

---

## 3. Missing Chat / Group / Channel Features

### 3.1 Secret Chats (True Double Ratchet / Session-Bound E2EE)
Currently E2EE is an opaque JSON blob (`message.e2ee`).
- **Add:** `chat.kind = "secret"` (single-device pair, no forwarding allowed, no cloud backup, screenshot notification WS event `security.screenshot`).

### 3.2 Group Permissions Matrix & Granular Admin Rights
`ChatItem.permissions` exists, **but there is no documented endpoint to update another admin's granular permissions or custom title!**
- **Add:** `PATCH /api/chats/:id/members/:userId` extended body:
```json
{
  "role": "admin",
  "customTitle": "Moderator",
  "permissions": ["add_members", "pin", "delete", "ban", "manage_topics", "manage_invites"]
}
```
- **Add:** Default group member permissions (`canSendMessages`, `canSendMedia`, `canSendPolls`, `canAddMembers`) inside `PATCH /api/chats/:id/settings`.

### 3.3 Channel Subscriber Count & View Counter per Post
Telegram channels display an eye icon with **view count** on every post.
- **Add:** `viewsCount` integer on `Message` (when `chat.kind == "channel"`).
- **Add:** `POST /api/chats/:id/messages/views` with `{ "messageIds": ["..."] }` to increment unique views in batch as the user scrolls.

### 3.4 Folder Reordering & Unread Count Inside Folder Endpoint
- **Add:** `POST /api/folders/reorder` with `{ "folderIds": ["id1", "id2", ...] }`.
- **Add:** `unreadCount` and `chatCount` returned directly inside `GET /api/folders`.

### 3.5 Nearby People / Location Messages (Optional)
- **Add:** `kind: "location"` on `POST /api/chats/:id/messages` with `{ "lat": 35.6892, "lng": 51.3890, "title": "Optional place", "liveUntil": null }`.

---

## 4. Missing Account & Auth Features

### 4.1 2-Step Verification (Cloud Password) During Email Login
Currently login uses email code + optional password prompt (`email_code_password_required`). Documented clearly in `FCHAT_API.md`, ensure these exact error codes are returned consistently:
- `email_code_password_required` (so the app reveals the password field seamlessly)
- `password_incorrect`

### 4.2 Phone-Style Contact Sync / QR Code Login
- **Add:** `POST /api/auth/qr/start` and `POST /api/auth/qr/approve` (lets users log into Desktop/Web instantly by scanning a QR code from the Android app, just like Telegram).

### 4.3 Animated / Video Avatars
- Allow `avatar` uploads in `POST /api/media` to optionally accept short `video/mp4` loops (<= 5s, <= 5 MB) for Telegram-style profile videos.

---

## 5. Missing Real-Time / WebSocket Improvements

### 5.1 Push-Free Background Sync (UnifiedPing / Missed Event Cursor)
Because FCM can be unreliable in some regions (as noted in §20.9), add an event sequence cursor so the Android app can recover missed updates in **one single HTTP call** instead of re-fetching every chat:
- **Add:** `GET /api/sync?since=<eventSeq>`
- **Response:**
```json
{
  "seq": 4821,
  "events": [ ...same shapes as WS events... ],
  "fullResetRequired": false
}
```
- Include `"seq"` on every WebSocket message pushed to clients.

### 5.2 Explicit Message Delivery Acknowledgements
Currently messages only track `lastReadAt`.
- **Add:** `deliveredAt` / `lastDeliveredAt` per chat member so outgoing messages show:
  - Clock = sending
  - Single check (`✓`) = saved on server
  - Double check (`✓✓` muted) = delivered to peer device
  - Double check (`✓✓` green/blue) = read by peer

### 5.3 Story Video Streaming & Background Story Alerts
- Include `hasNewStories` boolean and `storyRingColor` hint inside `GET /api/chats` for each `peer` so Telegram-style glowing story rings appear directly around user avatars inside the chat list without extra fetches.

---

## 6. Quick Priority Checklist for Your Backend Roadmap

1. **High Priority (Immediate UX Impact):**
   - Configure `FCM_SERVICE_ACCOUNT` for background push notifications
   - Add `GET /api/calls/ice-servers` (coturn/TURN credentials) so calls work on mobile data
   - Accept `kind: "sticker"` in `POST /api/chats/:id/messages`
   - Add `POST /api/chats/:id/clear` (clear history)
   - Add `thumbnailUrl` to `MediaInfo` for fast photo/video bubbles
2. **Medium Priority (Authentic Telegram Polish):**
   - Channel post `viewsCount` + batch view endpoint
   - Granular `customTitle` & `permissions` in `PATCH /api/chats/:id/members/:userId`
   - `action` field on WS `typing` ("recording voice...", "sending photo...")
   - `GET /api/messages/:id/readers` for group read receipts
   - `POST /api/links/preview` for live composer link previews
3. **Advanced / Nice-to-Have:**
   - `GET /api/sync?since=<seq>` delta sync for flaky networks
   - QR code desktop login (`/api/auth/qr/*`)
   - `kind: "location"` message type
   - `secret` chat kind with screenshot alert WS events
   - `viewOnce` disappearing media messages
