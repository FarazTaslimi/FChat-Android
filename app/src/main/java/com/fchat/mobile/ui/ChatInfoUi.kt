package com.fchat.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.ChatMember
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.addMember
import com.fchat.mobile.data.blockUser
import com.fchat.mobile.data.deleteChat
import com.fchat.mobile.data.fetchMembers
import com.fchat.mobile.data.fetchMessages
import com.fchat.mobile.data.leaveChat
import com.fchat.mobile.data.removeMember
import com.fchat.mobile.data.reportContent
import com.fchat.mobile.data.searchPeople
import com.fchat.mobile.data.setChatMuted
import com.fchat.mobile.data.setMemberRole
import com.fchat.mobile.data.updateChatInfo
import kotlinx.coroutines.launch

/** Full chat info screen with working actions and group/channel management. */
@Composable
internal fun ChatInfoPanel(
    token: String,
    chat: ChatItem,
    me: FcUser?,
    t: ChatStrings,
    font: FontFamily,
    onDismiss: () -> Unit,
    onChatUpdated: (ChatItem) -> Unit,
    onStartCall: (String) -> Unit,
    onSearch: () -> Unit,
    onToast: (String) -> Unit,
    onRemoved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var current by remember(chat.id) { mutableStateOf(chat) }
    var members by remember(chat.id) { mutableStateOf<List<ChatMember>>(emptyList()) }
    var mediaCount by remember(chat.id) { mutableStateOf(0) }
    var fileCount by remember(chat.id) { mutableStateOf(0) }
    var linkCount by remember(chat.id) { mutableStateOf(0) }
    var voiceCount by remember(chat.id) { mutableStateOf(0) }
    var membersOpen by remember(chat.id) { mutableStateOf(false) }
    var addOpen by remember(chat.id) { mutableStateOf(false) }
    var editOpen by remember(chat.id) { mutableStateOf(false) }
    var memberQuery by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ChatMember>>(emptyList()) }
    var editName by remember(chat.id) { mutableStateOf(chat.name) }
    var editVisibility by remember(chat.id) { mutableStateOf(chat.visibility ?: "private") }
    var busy by remember { mutableStateOf(false) }
    val isGroupOrChannel = current.kind == "group" || current.kind == "channel"
    val isAdmin = current.isOwner || current.role == "admin"

    fun errText(e: Throwable): String = if (e is FcException) e.serverMessage.ifBlank { t.genericError } else t.genericError

    LaunchedEffect(chat.id) {
        runCatching {
            val page = FcApi.fetchMessages(token, chat.id, limit = 100)
            mediaCount = page.messages.count { it.kind == "photo" || it.kind == "video" || it.kind == "video_note" }
            fileCount = page.messages.count { it.kind == "document" }
            voiceCount = page.messages.count { it.kind == "voice" || it.kind == "audio" }
            linkCount = page.messages.count { it.preview != null || it.body.contains("http://") || it.body.contains("https://") }
        }
        if (isGroupOrChannel) {
            runCatching { members = FcApi.fetchMembers(token, chat.id) }
        }
    }

    fun refreshMembers() {
        if (!isGroupOrChannel) return
        scope.launch {
            runCatching { members = FcApi.fetchMembers(token, chat.id) }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xF7070B19))) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ConversationIconButton(R.drawable.ic_chevron_left, ChatColors.Text, 22.dp, onClick = onDismiss)
                Text(
                    text = when {
                        editOpen -> t.editChatInfo
                        addOpen -> t.addMembers
                        membersOpen -> t.infoMembers
                        else -> t.chatInfo
                    },
                    color = ChatColors.Text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = font,
                    modifier = Modifier.weight(1f),
                )
                if (isGroupOrChannel && !addOpen && !editOpen) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isAdmin) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).clickable {
                                    addOpen = true
                                    membersOpen = true
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_plus),
                                    contentDescription = t.addMembers,
                                    colorFilter = ColorFilter.tint(ChatColors.Text),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                        if (current.isOwner) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).clickable { editOpen = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_edit),
                                    contentDescription = t.editChatInfo,
                                    colorFilter = ColorFilter.tint(ChatColors.Text),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (editOpen) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    GlassField(value = editName, onValueChange = { editName = it.take(60) }, placeholder = t.chatName)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChip(label = t.privateLabel, selected = editVisibility == "private", onClick = { editVisibility = "private" })
                        ChoiceChip(label = t.publicLabel, selected = editVisibility == "public", onClick = { editVisibility = "public" })
                    }
                    Spacer(Modifier.height(14.dp))
                    GlassButton(
                        text = t.save,
                        primary = true,
                        enabled = editName.isNotBlank(),
                        busy = busy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (busy) return@GlassButton
                            busy = true
                            scope.launch {
                                try {
                                    val updated = FcApi.updateChatInfo(token, current.id, name = editName.trim(), visibility = editVisibility)
                                    current = updated
                                    onChatUpdated(updated)
                                    editOpen = false
                                    onToast(t.chatUpdated)
                                } catch (e: FcException) {
                                    onToast(errText(e))
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    )
                }
            } else if (addOpen) {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    GlassField(value = memberQuery, onValueChange = { memberQuery = it }, placeholder = t.memberSearchHint)
                    Spacer(Modifier.height(8.dp))
                    GlassButton(
                        text = t.search,
                        primary = false,
                        enabled = memberQuery.isNotBlank(),
                        busy = busy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (busy) return@GlassButton
                            busy = true
                            scope.launch {
                                try {
                                    results = FcApi.searchPeople(token, memberQuery.trim())
                                    if (results.isEmpty()) onToast(t.noResults)
                                } catch (e: FcException) {
                                    onToast(errText(e))
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(results, key = { it.id }) { user ->
                            val already = members.any { it.id == user.id }
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AvatarImage(name = user.displayName, avatarUrl = user.avatarUrl, modifier = Modifier.size(38.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(text = user.displayName, color = ChatColors.Text, fontSize = 14.sp, fontFamily = font)
                                    if (!user.username.isNullOrBlank()) {
                                        Text(text = "@${user.username}", color = ChatColors.Faint, fontSize = 11.5.sp, fontFamily = font)
                                    }
                                }
                                if (already) {
                                    Text(text = t.members, color = ChatColors.Faint, fontSize = 11.sp, fontFamily = font)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(ChatColors.Accent)
                                            .clickable(enabled = !busy) {
                                                scope.launch {
                                                    busy = true
                                                    try {
                                                        FcApi.addMember(token, current.id, user.id)
                                                        refreshMembers()
                                                        onToast(t.memberAdded)
                                                    } catch (e: FcException) {
                                                        onToast(errText(e))
                                                    } finally {
                                                        busy = false
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(text = t.add, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (membersOpen && isGroupOrChannel) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(members, key = { it.id }) { member ->
                        var expanded by remember(member.id) { mutableStateOf(false) }
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x331A2040)).padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable(enabled = isAdmin && member.id != me?.id && member.role != "owner") {
                                    expanded = !expanded
                                }.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AvatarImage(name = member.displayName, avatarUrl = member.avatarUrl, modifier = Modifier.size(38.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(text = member.displayName, color = ChatColors.Text, fontSize = 14.sp, fontFamily = font, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = buildString {
                                            if (!member.username.isNullOrBlank()) append("@${member.username} · ")
                                            append(member.role)
                                        },
                                        color = ChatColors.Faint,
                                        fontSize = 11.5.sp,
                                        fontFamily = font,
                                    )
                                }
                            }
                            if (expanded) {
                                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (current.kind == "group" && current.isOwner) {
                                        ChoiceChip(
                                            label = if (member.role == "admin") t.removeAdmin else t.makeAdmin,
                                            selected = false,
                                            onClick = {
                                                scope.launch {
                                                    try {
                                                        FcApi.setMemberRole(token, current.id, member.id, if (member.role == "admin") "member" else "admin")
                                                        refreshMembers()
                                                        onToast(t.roleUpdated)
                                                    } catch (e: FcException) {
                                                        onToast(errText(e))
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    ChoiceChip(
                                        label = t.removeMember,
                                        selected = false,
                                        onClick = {
                                            scope.launch {
                                                try {
                                                    FcApi.removeMember(token, current.id, member.id)
                                                    refreshMembers()
                                                    onToast(t.memberRemoved)
                                                } catch (e: FcException) {
                                                    onToast(errText(e))
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!current.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = current.avatarUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(86.dp).clip(CircleShape),
                            )
                        } else {
                            ChatAvatar(current, 86.dp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(text = current.name, color = ChatColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = font)
                        val subtitle = when (current.kind) {
                            "direct" -> current.peer?.username?.let { "@$it" } ?: ""
                            "saved" -> ""
                            "fchat" -> t.officialChat
                            else -> "${current.memberCount} ${t.members}"
                        }
                        if (subtitle.isNotBlank()) {
                            Text(text = subtitle, color = ChatColors.Preview, fontSize = 12.5.sp, fontFamily = font, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfoAction(R.drawable.ic_call, t.voiceCall, Modifier.weight(1f)) { onStartCall("voice") }
                        InfoAction(R.drawable.ic_video, t.videoCall, Modifier.weight(1f)) { onStartCall("video") }
                        InfoAction(
                            if (current.muted) R.drawable.ic_bell_off else R.drawable.ic_bell,
                            if (current.muted) t.unmute else t.mute,
                            Modifier.weight(1f),
                        ) {
                            scope.launch {
                                try {
                                    val updated = FcApi.setChatMuted(token, current.id, !current.muted)
                                    current = updated
                                    onChatUpdated(updated)
                                } catch (e: FcException) {
                                    onToast(errText(e))
                                }
                            }
                        }
                        InfoAction(R.drawable.ic_search, t.search, Modifier.weight(1f)) {
                            onDismiss()
                            onSearch()
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Column(Modifier.fillMaxWidth().glassSurface(20.dp, borderAlpha = 0.26f).padding(vertical = 4.dp)) {
                        InfoRow(R.drawable.ic_camera, t.infoMedia, mediaCount.toString(), font)
                        InfoRow(R.drawable.ic_document, t.infoFiles, fileCount.toString(), font)
                        InfoRow(R.drawable.ic_external, t.infoLinks, linkCount.toString(), font)
                        InfoRow(R.drawable.ic_mic, t.infoVoice, voiceCount.toString(), font, onClick = { })
                        if (isGroupOrChannel) {
                            InfoRow(R.drawable.ic_user, t.infoMembers, members.size.toString(), font, onClick = { membersOpen = true })
                        }
                        InfoRow(
                            if (current.muted) R.drawable.ic_bell_off else R.drawable.ic_bell,
                            t.infoNotifications,
                            if (current.muted) t.infoOff else t.infoOn,
                            font,
                        ) {
                            scope.launch {
                                try {
                                    val updated = FcApi.setChatMuted(token, current.id, !current.muted)
                                    current = updated
                                    onChatUpdated(updated)
                                } catch (e: FcException) {
                                    onToast(errText(e))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Column(Modifier.fillMaxWidth().glassSurface(20.dp, borderAlpha = 0.26f).padding(vertical = 4.dp)) {
                        if (isGroupOrChannel) {
                            if (current.isOwner) {
                                WideMenuRow(R.drawable.ic_trash, t.deleteChat, font, danger = true) {
                                    scope.launch {
                                        try {
                                            FcApi.deleteChat(token, current.id)
                                            onRemoved()
                                        } catch (e: FcException) {
                                            onToast(errText(e))
                                        }
                                    }
                                }
                            } else {
                                WideMenuRow(R.drawable.ic_logout, t.leaveChat, font, danger = true) {
                                    scope.launch {
                                        try {
                                            FcApi.leaveChat(token, current.id)
                                            onRemoved()
                                        } catch (e: FcException) {
                                            onToast(errText(e))
                                        }
                                    }
                                }
                            }
                        }
                        val directPeer = current.peer
                        if (current.kind == "direct" && directPeer != null) {
                            WideMenuRow(R.drawable.ic_block, t.blockUser, font, danger = true) {
                                scope.launch {
                                    try {
                                        FcApi.blockUser(token, directPeer.id)
                                        onToast(t.blocked)
                                    } catch (e: FcException) {
                                        onToast(errText(e))
                                    }
                                }
                            }
                        }
                        if (current.kind != "fchat" && current.kind != "saved") {
                            WideMenuRow(R.drawable.ic_report, t.report, font) {
                                scope.launch {
                                    try {
                                        FcApi.reportContent(token, "chat", current.id)
                                        onToast(t.reported)
                                    } catch (e: FcException) {
                                        onToast(errText(e))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun InfoAction(iconRes: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xCC161331))
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = label,
            colorFilter = ColorFilter.tint(ChatColors.Accent),
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            color = ChatColors.Text,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun InfoRow(iconRes: Int, label: String, value: String, font: FontFamily, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF7A4DFF), Color(0xFF4E54FF)))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(15.dp),
            )
        }
        Text(text = label, color = ChatColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = font, modifier = Modifier.weight(1f))
        Text(text = value, color = ChatColors.Faint, fontSize = 12.5.sp, fontFamily = font)
        Image(
            painter = painterResource(R.drawable.ic_arrow_right),
            contentDescription = null,
            colorFilter = ColorFilter.tint(ChatColors.Faint),
            modifier = Modifier.size(13.dp),
        )
    }
}
