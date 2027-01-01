package com.fchat.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.fchat.mobile.R
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.ChatMessage
import com.fchat.mobile.data.fetchContacts
import com.fchat.mobile.data.addContact
import kotlinx.coroutines.launch

/** Quick reactions shown on the top of every message menu. */
internal val QuickReactions = listOf("\uD83D\uDC4D", "\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDE2E", "\uD83D\uDE22", "\uD83D\uDD25")
internal val ServerReactions = listOf("\uD83D\uDC4D", "\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDE2E", "\uD83D\uDE22", "\uD83D\uDD25", "\uD83D\uDC4E", "\uD83C\uDF89")
private val ReactionLabels = mapOf(
    "\uD83D\uDC4D" to "Like", "\u2764\uFE0F" to "Love", "\uD83D\uDE02" to "Haha", "\uD83D\uDE2E" to "Wow",
    "\uD83D\uDE22" to "Sad", "\uD83D\uDD25" to "Fire", "\uD83D\uDC4E" to "Dislike", "\uD83C\uDF89" to "Party",
)

/**
 * Shows [content] in a popup at [anchor] (window pixels). The popup is clamped to the
 * screen, so it never leaves the window. It closes on a tap outside.
 */
@Composable
internal fun AnchoredPopup(
    anchor: Offset,
    onDismiss: () -> Unit,
    content: @Composable (dismiss: () -> Unit) -> Unit,
) {
    val provider = remember(anchor) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val margin = 12
                val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
                val maxY = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
                val x = anchor.x.toInt().coerceIn(margin, maxX)
                val y = anchor.y.toInt().coerceIn(margin, maxY)
                return IntOffset(x, y)
            }
        }
    }
    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        content(onDismiss)
    }
}

/** Remembers the pointer position in window pixels for a composable. */
internal class AnchorTracker {
    var windowPos: Offset = Offset.Zero

    fun at(local: Offset): Offset = windowPos + local
}

@Composable
internal fun trackAnchor(): Pair<AnchorTracker, Modifier> {
    val tracker = remember { AnchorTracker() }
    val modifier = Modifier.onGloballyPositioned { coords -> tracker.windowPos = coords.positionInWindow() }
    return tracker to modifier
}

@Composable
internal fun WideMenuCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .width(340.dp)
            .glassSurface(22.dp, borderAlpha = 0.42f)
            .padding(8.dp),
    ) {
        content()
    }
}

@Composable
internal fun WideMenuDivider() {
    Box(
        Modifier
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(0x16FFFFFF)),
    )
}

@Composable
internal fun WideMenuRow(
    iconRes: Int,
    label: String,
    font: FontFamily,
    danger: Boolean = false,
    selected: Boolean = false,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    val color = if (danger) ChatColors.Danger else Color(0xFFE9E7FB)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(if (danger) ChatColors.Danger else Color(0xFFC9C6EA)),
            modifier = Modifier.size(19.dp),
        )
        Text(
            text = label,
            color = color,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = font,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(text = trailing, color = ChatColors.Faint, fontSize = 11.5.sp, fontFamily = font)
        }
        if (selected) {
            Image(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                colorFilter = ColorFilter.tint(ChatColors.Accent),
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/** Wide message context menu: quick reactions, expandable reaction panel and actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WideMessageMenu(
    message: ChatMessage,
    mine: Boolean,
    canDelete: Boolean,
    canPin: Boolean,
    readOnly: Boolean,
    t: ChatStrings,
    font: FontFamily,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onPin: () -> Unit,
    onEdit: (() -> Unit)?,
    onReport: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onSelect: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    val canReact = !readOnly && message.deletedAt == null && !message.id.startsWith("local-")
    WideMenuCard {
        if (picker) {
            EmojiPickerPanel(
                title = t.addReaction,
                font = font,
                onClose = { picker = false },
                onPick = { emoji ->
                    picker = false
                    onReact(emoji)
                },
            )
        } else {
            if (canReact) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickReactions.forEach { emoji ->
                        val active = message.reactions.firstOrNull { it.emoji == emoji }?.mine == true
                        ReactionChip(emoji = emoji, active = active, size = 38.dp, onClick = { onReact(emoji) })
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x331A2040))
                            .clickable { expanded = !expanded },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_caret_down),
                            contentDescription = t.moreReactions,
                            colorFilter = ColorFilter.tint(ChatColors.Text),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                if (expanded) {
                    WideMenuDivider()
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        maxItemsInEachRow = 5,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ServerReactions.forEach { emoji ->
                            val active = message.reactions.firstOrNull { it.emoji == emoji }?.mine == true
                            Column(
                                modifier = Modifier
                                    .width(60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onReact(emoji) }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (active) Color(0x668B5CF6) else Color(0x221A2040)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = emoji, fontSize = 21.sp)
                                }
                                Text(
                                    text = ReactionLabels[emoji] ?: "",
                                    color = ChatColors.Preview,
                                    fontSize = 10.sp,
                                    fontFamily = font,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .width(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { picker = true }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x447B5CFF))
                                    .border(1.dp, Color(0x669B7BFF), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_plus),
                                    contentDescription = t.addReaction,
                                    colorFilter = ColorFilter.tint(ChatColors.Text),
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Text(
                                text = t.addReaction,
                                color = ChatColors.Preview,
                                fontSize = 10.sp,
                                fontFamily = font,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                }
                WideMenuDivider()
            }
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (!readOnly && message.deletedAt == null) {
                    WideMenuRow(R.drawable.ic_reply, t.reply, font, onClick = onReply)
                }
                if (message.body.isNotBlank() && message.deletedAt == null) {
                    WideMenuRow(R.drawable.ic_copy, t.copy, font, onClick = onCopy)
                }
                if (!readOnly && message.deletedAt == null && !message.id.startsWith("local-")) {
                    WideMenuRow(R.drawable.ic_forward, t.forward, font, onClick = onForward)
                }
                if (canPin) {
                    WideMenuRow(
                        R.drawable.ic_pin,
                        if (message.pinnedAt != null) t.unpin else t.pin,
                        font,
                        onClick = onPin,
                    )
                }
                if (onEdit != null) {
                    WideMenuRow(R.drawable.ic_edit, t.editMessage, font, onClick = onEdit)
                }
                if (onReport != null) {
                    WideMenuRow(R.drawable.ic_report, t.report, font, onClick = onReport)
                }
                if (onDelete != null) {
                    WideMenuRow(R.drawable.ic_trash, t.deleteMessage, font, danger = true, onClick = onDelete)
                }
                if (!readOnly && message.deletedAt == null && !message.id.startsWith("local-")) {
                    WideMenuRow(R.drawable.ic_check_double, t.select, font, onClick = onSelect)
                }
            }
        }
    }
}

@Composable
internal fun ReactionChip(emoji: String, active: Boolean, size: Dp = 38.dp, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) Color(0x668B5CF6) else Color(0x331A2040))
            .border(1.dp, if (active) Color(0xAA9B7BFF) else Color(0x22FFFFFF), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = emoji, fontSize = 20.sp)
    }
}

/** Full emoji picker with categories. Used for the composer, reactions and stories. */
@Composable
internal fun EmojiPickerPanel(
    title: String,
    font: FontFamily,
    onPick: (String) -> Unit,
    onClose: (() -> Unit)? = null,
    height: Dp = 300.dp,
) {
    var categoryIndex by remember { mutableStateOf(0) }
    val category = EmojiCatalog.categories.getOrNull(categoryIndex) ?: EmojiCatalog.categories.first()
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = ChatColors.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = font,
                modifier = Modifier.weight(1f),
            )
            if (onClose != null) {
                Box(
                    modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Close",
                        colorFilter = ColorFilter.tint(ChatColors.Preview),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EmojiCatalog.categories.forEachIndexed { index, cat ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (index == categoryIndex) Color(0x668B5CF6) else Color(0x221A2040))
                        .clickable { categoryIndex = index }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = cat.emojis.firstOrNull() ?: "",
                        fontSize = 15.sp,
                    )
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(8),
            modifier = Modifier.fillMaxWidth().height(height),
        ) {
            items(category.emojis) { emoji ->
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPick(emoji) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = emoji, fontSize = 22.sp)
                }
            }
        }
    }
}

/** Bottom panel opened by the plus button in the composer. */
@Composable
internal fun AttachmentPanel(
    t: ChatStrings,
    font: FontFamily,
    readOnly: Boolean,
    onPick: (String) -> Unit,
) {
    val entries = listOf(
        Triple("photo", R.drawable.ic_camera, t.attachPhoto),
        Triple("file", R.drawable.ic_document, t.attachFile),
        Triple("music", R.drawable.ic_music, t.attachMusic),
        Triple("poll", R.drawable.ic_star, t.attachPoll),
        Triple("contact", R.drawable.ic_user, t.attachContact),
    )
    Column(
        Modifier.fillMaxWidth().padding(bottom = 6.dp).glassSurface(20.dp, borderAlpha = 0.3f).padding(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = t.attach, color = ChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            entries.forEach { (key, icon, label) ->
                Column(
                    modifier = Modifier
                        .width(74.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xCC161331))
                        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(16.dp))
                        .clickable(enabled = !readOnly) { onPick(key) }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(Color(0xFF8F5BFF), Color(0xFF4E54FF)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(icon),
                            contentDescription = label,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = label,
                        color = ChatColors.Text,
                        fontSize = 10.5.sp,
                        fontFamily = font,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

/** Wide context menu for a chat row (long-press or right-click). */
@Composable
internal fun WideChatMenu(
    chat: ChatItem,
    t: ChatStrings,
    font: FontFamily,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onInfo: () -> Unit,
    onPin: () -> Unit,
    onMute: () -> Unit,
    onRead: () -> Unit,
    onArchive: () -> Unit,
    onLeaveOrDelete: () -> Unit,
    canDelete: Boolean,
) {
    WideMenuCard {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onDismiss(); onOpen() }.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChatAvatar(chat, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = chat.name,
                    color = ChatColors.Text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = font,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = chat.lastMessage ?: "",
                    color = ChatColors.Preview,
                    fontSize = 12.sp,
                    fontFamily = font,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        WideMenuDivider()
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
            if (chat.kind != "fchat") {
                WideMenuRow(R.drawable.ic_chat_bubble, t.chatInfo, font, onClick = { onDismiss(); onInfo() })
            }
            WideMenuRow(R.drawable.ic_pin, if (chat.pinned) t.unpin else t.pin, font, onClick = { onDismiss(); onPin() })
            WideMenuRow(
                if (chat.muted) R.drawable.ic_bell else R.drawable.ic_bell_off,
                if (chat.muted) t.unmute else t.mute,
                font,
                onClick = { onDismiss(); onMute() },
            )
            WideMenuRow(
                R.drawable.ic_check_double,
                if (chat.unreadCount > 0) t.markRead else t.markUnread,
                font,
                onClick = { onDismiss(); onRead() },
            )
            WideMenuRow(
                R.drawable.ic_archive,
                if (chat.archived) t.unarchive else t.archive,
                font,
                onClick = { onDismiss(); onArchive() },
            )
            if (chat.kind == "group" || chat.kind == "channel") {
                WideMenuRow(
                    if (canDelete) R.drawable.ic_trash else R.drawable.ic_logout,
                    if (canDelete) t.deleteChat else t.leaveChat,
                    font,
                    danger = true,
                    onClick = { onDismiss(); onLeaveOrDelete() },
                )
            }
        }
    }
}

internal data class PickedFile(val bytes: ByteArray, val mimeType: String, val fileName: String)

/** Dialog to pick one or more target chats for forwarding. */
@Composable
internal fun ForwardDialog(
    chats: List<ChatItem>,
    t: ChatStrings,
    font: FontFamily,
    busy: Boolean,
    onDismiss: () -> Unit,
    onForward: (List<ChatItem>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(setOf<String>()) }
    val targets = chats.filter { it.kind != "fchat" && it.id != "saved" && it.name.contains(query, ignoreCase = true) }
    GlassDialog(onDismiss = { if (!busy) onDismiss() }) {
        Text(text = t.forwardTo, color = ChatColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = font)
        Spacer(Modifier.height(10.dp))
        GlassField(value = query, onValueChange = { query = it }, placeholder = t.searchChats)
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
            targets.forEach { chat ->
                val isChosen = chosen.contains(chat.id)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            chosen = if (isChosen) chosen - chat.id else chosen + chat.id
                        }
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ChatAvatar(chat, 38.dp)
                    Text(
                        text = chat.name,
                        color = ChatColors.Text,
                        fontSize = 14.sp,
                        fontFamily = font,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isChosen) ChatColors.Accent else Color(0x331A2040))
                            .border(1.dp, Color(0x44FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isChosen) {
                            Image(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(text = t.cancel, primary = false, enabled = !busy, busy = false, onClick = onDismiss, modifier = Modifier.weight(1f))
            GlassButton(
                text = if (chosen.isEmpty()) t.forward else "${t.forward} (${chosen.size})",
                primary = true,
                enabled = chosen.isNotEmpty(),
                busy = busy,
                modifier = Modifier.weight(1f),
                onClick = { onForward(chats.filter { chosen.contains(it.id) }) },
            )
        }
    }
}

/** Dialog to edit a message text or caption. */
@Composable
internal fun EditMessageDialog(
    initial: String,
    title: String,
    t: ChatStrings,
    font: FontFamily,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    GlassDialog(onDismiss = { if (!busy) onDismiss() }) {
        Text(text = title, color = ChatColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = font)
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 90.dp, max = 200.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xCC161331))
                .border(1.dp, Color(0xFF35315E), RoundedCornerShape(14.dp))
                .padding(12.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = { value = it.take(2000) },
                textStyle = TextStyle(color = Color(0xFFECEBFF), fontSize = 14.sp, fontFamily = LocalTextStyle.current.fontFamily),
                cursorBrush = SolidColor(Color(0xFFA98CFF)),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(text = t.cancel, primary = false, enabled = !busy, busy = false, onClick = onDismiss, modifier = Modifier.weight(1f))
            GlassButton(text = t.save, primary = true, enabled = value.isNotBlank(), busy = busy, onClick = { onSave(value.trim()) }, modifier = Modifier.weight(1f))
        }
    }
}

/** Dialog to create a poll with question, options and settings. */
@Composable
internal fun PollDialog(
    t: ChatStrings,
    font: FontFamily,
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (question: String, options: List<String>, anonymous: Boolean, multiple: Boolean) -> Unit,
) {
    var question by remember { mutableStateOf("") }
    var options by remember { mutableStateOf(listOf("", "")) }
    var anonymous by remember { mutableStateOf(true) }
    var multiple by remember { mutableStateOf(false) }
    GlassDialog(onDismiss = { if (!busy) onDismiss() }) {
        Text(text = t.attachPoll, color = ChatColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = font)
        Spacer(Modifier.height(10.dp))
        GlassField(value = question, onValueChange = { question = it.take(300) }, placeholder = t.pollQuestion)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
            options.forEachIndexed { index, value ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                    GlassField(
                        value = value,
                        onValueChange = { next ->
                            options = options.mapIndexed { i, old -> if (i == index) next.take(100) else old }
                        },
                        placeholder = "${t.pollOption} ${index + 1}",
                        modifier = Modifier.weight(1f),
                    )
                    if (options.size > 2) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).clickable(enabled = !busy) {
                                options = options.filterIndexed { i, _ -> i != index }
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = t.delete,
                                colorFilter = ColorFilter.tint(ChatColors.Danger),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }
        if (options.size < 10) {
            Text(
                text = "+ ${t.pollAddOption}",
                color = ChatColors.Accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = font,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !busy) { options = options + "" }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(label = t.pollAnonymous, selected = anonymous, onClick = { anonymous = !anonymous })
            ChoiceChip(label = t.pollMultiple, selected = multiple, onClick = { multiple = !multiple })
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(text = t.cancel, primary = false, enabled = !busy, busy = false, onClick = onDismiss, modifier = Modifier.weight(1f))
            GlassButton(
                text = t.pollCreate,
                primary = true,
                enabled = question.isNotBlank() && options.count { it.isNotBlank() } >= 2,
                busy = busy,
                modifier = Modifier.weight(1f),
                onClick = {
                    onCreate(question.trim(), options.map { it.trim() }.filter { it.isNotBlank() }, anonymous, multiple)
                },
            )
        }
    }
}

/** Dialog that lists the user's contacts and sends the picked contact as a message. */
@Composable
internal fun ContactPickerDialog(
    token: String,
    t: ChatStrings,
    font: FontFamily,
    onDismiss: () -> Unit,
    onPick: (String, String?) -> Unit,
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var contacts by remember { mutableStateOf<List<com.fchat.mobile.data.ContactInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var addBusy by remember { mutableStateOf(false) }
    var addError by remember { mutableStateOf<String?>(null) }
    var addOk by remember { mutableStateOf(false) }

    suspend fun loadContacts() {
        loading = true
        contacts = runCatching { FcApi.fetchContacts(token) }.getOrDefault(emptyList())
        loading = false
    }

    androidx.compose.runtime.LaunchedEffect(Unit) { loadContacts() }

    GlassDialog(onDismiss = onDismiss) {
        Text(text = t.attachContact, color = ChatColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = font)
        Spacer(Modifier.height(10.dp))

        Text(text = t.addContactByEmail, color = ChatColors.Preview, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
        Spacer(Modifier.height(8.dp))
        GlassField(value = email, onValueChange = { email = it; addError = null; addOk = false }, placeholder = t.emailAddress)
        if (addError != null) {
            Spacer(Modifier.height(6.dp))
            Text(text = addError ?: "", color = ChatColors.Danger, fontSize = 12.sp, fontFamily = font)
        }
        if (addOk) {
            Spacer(Modifier.height(6.dp))
            Text(text = t.contactAdded, color = ChatColors.Accent, fontSize = 12.sp, fontFamily = font)
        }
        Spacer(Modifier.height(8.dp))
        GlassButton(
            text = t.add,
            primary = true,
            enabled = email.isNotBlank() && !addBusy,
            busy = addBusy,
            onClick = {
                val clean = email.trim()
                if (!clean.contains("@") || !clean.contains(".")) {
                    addError = t.invalidEmail
                    return@GlassButton
                }
                addBusy = true
                addError = null
                scope.launch {
                    val result = runCatching { FcApi.addContact(token, clean) }
                    addBusy = false
                    if (result.isSuccess) {
                        email = ""
                        addOk = true
                        loadContacts()
                    } else {
                        val e = result.exceptionOrNull()
                        addError = (e as? com.fchat.mobile.data.FcException)?.serverMessage?.ifBlank { t.genericError } ?: t.genericError
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(14.dp))
        if (loading) {
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                ChatSpinner(color = ChatColors.Accent, size = 24.dp)
            }
        } else if (contacts.isEmpty()) {
            Text(text = t.noResults, color = ChatColors.Faint, fontSize = 13.sp, fontFamily = font)
        } else {
            Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                contacts.forEach { contact ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(contact.displayName, contact.username) }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AvatarImage(name = contact.displayName, avatarUrl = null, modifier = Modifier.size(36.dp))
                        Column(Modifier.weight(1f)) {
                            Text(text = contact.displayName, color = ChatColors.Text, fontSize = 14.sp, fontFamily = font)
                            val sub = contact.username?.let { "@$it" } ?: contact.email
                            if (!sub.isNullOrBlank()) {
                                Text(text = sub, color = ChatColors.Faint, fontSize = 11.5.sp, fontFamily = font)
                            }
                        }
                    }
                }
            }
        }
    }
}
