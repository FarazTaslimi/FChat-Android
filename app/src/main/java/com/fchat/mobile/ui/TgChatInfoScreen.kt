package com.fchat.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.BanItem
import com.fchat.mobile.data.ChatInvite
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.ChatLinkItem
import com.fchat.mobile.data.ChatMember
import com.fchat.mobile.data.ChatMessage
import com.fchat.mobile.data.ChatStats
import com.fchat.mobile.data.FChatImageLoader
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.JoinRequestItem
import com.fchat.mobile.data.MediaDownloader
import com.fchat.mobile.data.createInvite
import com.fchat.mobile.data.decideJoinRequest
import com.fchat.mobile.data.deleteChat
import com.fchat.mobile.data.deleteInvite
import com.fchat.mobile.data.fetchBans
import com.fchat.mobile.data.fetchChatLinks
import com.fchat.mobile.data.fetchChatMedia
import com.fchat.mobile.data.fetchChatStats
import com.fchat.mobile.data.fetchInvites
import com.fchat.mobile.data.fetchJoinRequests
import com.fchat.mobile.data.fetchMembers
import com.fchat.mobile.data.leaveChat
import com.fchat.mobile.data.removeMember
import com.fchat.mobile.data.setChatMuted
import com.fchat.mobile.data.setMemberRole
import com.fchat.mobile.data.unbanMember
import com.fchat.mobile.data.updateChatInfo
import com.fchat.mobile.data.updateChatSettings
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun TgChatInfoScreen(
    token: String,
    initialChat: ChatItem,
    onBack: () -> Unit,
    onChatDeletedOrLeft: () -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageLoader = remember { FChatImageLoader.get(context) }

    var chat by remember { mutableStateOf(initialChat) }
    var members by remember { mutableStateOf<List<ChatMember>>(emptyList()) }
    var media by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var links by remember { mutableStateOf<List<ChatLinkItem>>(emptyList()) }
    var invites by remember { mutableStateOf<List<ChatInvite>>(emptyList()) }
    var requests by remember { mutableStateOf<List<JoinRequestItem>>(emptyList()) }
    var bans by remember { mutableStateOf<List<BanItem>>(emptyList()) }
    var stats by remember { mutableStateOf<ChatStats?>(null) }
    var tab by remember { mutableStateOf("members") }
    var showEditDialog by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    LaunchedEffect(chat.id) {
        if (chat.kind == "group" || chat.kind == "channel") {
            runCatching { members = FcApi.fetchMembers(token, chat.id) }
            if (chat.isOwner || chat.role == "admin") {
                runCatching { invites = FcApi.fetchInvites(token, chat.id) }
                runCatching { requests = FcApi.fetchJoinRequests(token, chat.id) }
                runCatching { bans = FcApi.fetchBans(token, chat.id) }
                runCatching { stats = FcApi.fetchChatStats(token, chat.id) }
            }
        } else {
            tab = "media"
        }
        runCatching { media = FcApi.fetchChatMedia(token, chat.id, "photo") }
        runCatching { links = FcApi.fetchChatLinks(token, chat.id) }
    }

    Column(modifier = Modifier.fillMaxSize().background(tg.bgGrouped)) {
        TgTopBar(
            title = if (chat.kind == "direct") "Info" else chat.kind.replaceFirstChar { it.uppercase() } + " Info",
            onNavClick = onBack,
            actions = {
                if ((chat.kind == "group" || chat.kind == "channel") && chat.isOwner) {
                    Text(
                        text = "Edit",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        fontFamily = font,
                        modifier = Modifier.clickable { showEditDialog = true }.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            },
        )

        LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding()) {
            // Hero Header Card
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().background(tg.surface).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TgAvatar(chat.id, chat.name, chat.avatarUrl ?: chat.peer?.avatarUrl, size = 84.dp, kind = chat.kind)
                    Spacer(Modifier.height(12.dp))
                    Text(chat.name, color = tg.text, fontSize = 21.sp, fontWeight = FontWeight.Bold, fontFamily = font)
                    Text(
                        text = when (chat.kind) {
                            "group" -> "${chat.memberCount} members • ${chat.visibility ?: "private"}"
                            "channel" -> "${chat.memberCount} subscribers • ${chat.visibility ?: "private"}"
                            else -> chat.peer?.username?.let { "@$it" } ?: "Direct chat"
                        },
                        color = tg.textSecondary,
                        fontSize = 13.5.sp,
                        fontFamily = font,
                    )
                    if (!chat.description.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(chat.description.orEmpty(), color = tg.text, fontSize = 14.sp, fontFamily = font)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        InfoActionChip(if (chat.muted) R.drawable.ic_bell else R.drawable.ic_bell_off, if (chat.muted) "Unmute" else "Mute") {
                            scope.launch {
                                runCatching { chat = FcApi.setChatMuted(token, chat.id, !chat.muted) }
                            }
                        }
                        if (chat.kind == "group" || chat.kind == "channel") {
                            InfoActionChip(R.drawable.ic_logout, if (chat.isOwner) "Delete" else "Leave", danger = true) {
                                scope.launch {
                                    runCatching {
                                        if (chat.isOwner) FcApi.deleteChat(token, chat.id) else FcApi.leaveChat(token, chat.id)
                                    }.onSuccess { onChatDeletedOrLeft() }.onFailure { onToast(it.message ?: "Failed") }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Admin Stats Banner
            stats?.let { st ->
                item {
                    SectionHeader("Statistics")
                    Row(
                        modifier = Modifier.fillMaxWidth().background(tg.surface).padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatCell("Messages", st.messageCount.toString())
                        StatCell("Today", st.messagesToday.toString())
                        StatCell("Active 7d", st.activeMembers7d.toString())
                        StatCell("Banned", st.bannedCount.toString())
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            // Invites & Join Requests for managers
            if ((chat.kind == "group" || chat.kind == "channel") && (chat.isOwner || chat.role == "admin")) {
                item {
                    SectionHeader("Invite Links")
                    Column(modifier = Modifier.fillMaxWidth().background(tg.surface)) {
                        TgRowItem(R.drawable.ic_plus, "Create Invite Link", iconTint = tg.accent) {
                            scope.launch {
                                runCatching { FcApi.createInvite(token, chat.id) }
                                    .onSuccess { invites = listOf(it) + invites; onToast("Invite created") }
                                    .onFailure { onToast(it.message ?: "Failed") }
                            }
                        }
                        invites.take(5).forEach { inv ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inv.code, color = tg.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                    Text("${inv.uses} uses", color = tg.textSecondary, fontSize = 12.sp, fontFamily = font)
                                }
                                Text("Copy", color = tg.accent, fontSize = 13.sp, modifier = Modifier.clickable {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cb.setPrimaryClip(ClipData.newPlainText("Invite", inv.code))
                                    onToast("Invite copied")
                                }.padding(8.dp))
                                Text("Revoke", color = tg.danger, fontSize = 13.sp, modifier = Modifier.clickable {
                                    scope.launch {
                                        runCatching { FcApi.deleteInvite(token, chat.id, inv.code) }
                                            .onSuccess { invites = invites.filterNot { it.code == inv.code } }
                                    }
                                }.padding(8.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (requests.isNotEmpty()) {
                    item {
                        SectionHeader("Pending Join Requests")
                        Column(modifier = Modifier.fillMaxWidth().background(tg.surface)) {
                            requests.forEach { req ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(req.displayName, color = tg.text, fontSize = 14.5.sp, fontFamily = font, modifier = Modifier.weight(1f))
                                    Text("Approve", color = tg.success, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                                        scope.launch {
                                            runCatching { FcApi.decideJoinRequest(token, chat.id, req.id, true) }
                                                .onSuccess { requests = requests.filterNot { it.id == req.id } }
                                        }
                                    }.padding(6.dp))
                                    Text("Deny", color = tg.danger, modifier = Modifier.clickable {
                                        scope.launch {
                                            runCatching { FcApi.decideJoinRequest(token, chat.id, req.id, false) }
                                                .onSuccess { requests = requests.filterNot { it.id == req.id } }
                                        }
                                    }.padding(6.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }

            // Tabbed bottom section: Members / Media / Links / Bans
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (chat.kind == "group" || chat.kind == "channel") InfoTab("Members", tab == "members") { tab = "members" }
                    InfoTab("Media (${media.size})", tab == "media") { tab = "media" }
                    InfoTab("Links (${links.size})", tab == "links") { tab = "links" }
                    if (bans.isNotEmpty()) InfoTab("Bans", tab == "bans") { tab = "bans" }
                }
                HorizontalDivider(color = tg.divider)
            }

            when (tab) {
                "members" -> items(members, key = { it.id }) { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TgAvatar(m.id, m.displayName, m.avatarUrl, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.displayName, color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFamily = font)
                            Text(m.role.replaceFirstChar { it.uppercase() } + (m.username?.let { " • @$it" } ?: ""), color = if (m.role == "owner" || m.role == "admin") tg.accent else tg.textSecondary, fontSize = 12.5.sp, fontFamily = font)
                        }
                        if (chat.isOwner && m.role != "owner") {
                            if (chat.kind == "group") {
                                Text(
                                    text = if (m.role == "admin") "Demote" else "Admin",
                                    color = tg.accent,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.clickable {
                                        val nextRole = if (m.role == "admin") "member" else "admin"
                                        scope.launch {
                                            runCatching { FcApi.setMemberRole(token, chat.id, m.id, nextRole) }
                                                .onSuccess { members = FcApi.fetchMembers(token, chat.id) }
                                        }
                                    }.padding(6.dp),
                                )
                            }
                            Text(
                                text = "Remove",
                                color = tg.danger,
                                fontSize = 12.5.sp,
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        runCatching { FcApi.removeMember(token, chat.id, m.id, ban = false) }
                                            .onSuccess { members = members.filterNot { it.id == m.id } }
                                    }
                                }.padding(6.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = tg.divider, thickness = 0.6.dp, modifier = Modifier.padding(start = 72.dp))
                }
                "media" -> {
                    val rows = media.chunked(3)
                    items(rows) { row ->
                        Row(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            row.forEach { msg ->
                                val u = msg.media?.url
                                Box(modifier = Modifier.weight(1f).aspectRatio(1f).background(tg.chipBg)) {
                                    if (u != null && !msg.media.expired) {
                                        AsyncImage(
                                            model = MediaDownloader.absolute(u),
                                            imageLoader = imageLoader,
                                            contentDescription = "Shared photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                "links" -> items(links, key = { it.messageId + it.url }) { link ->
                    Column(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(link.url, color = tg.accent, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = font)
                        Text("${link.senderName}: ${link.body}", color = tg.textSecondary, fontSize = 12.5.sp, maxLines = 2, fontFamily = font)
                    }
                    HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
                }
                "bans" -> items(bans, key = { it.userId }) { b ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(b.displayName, color = tg.text, fontSize = 14.5.sp, fontFamily = font, modifier = Modifier.weight(1f))
                        Text("Unban", color = tg.accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                            scope.launch {
                                runCatching { FcApi.unbanMember(token, chat.id, b.userId) }
                                    .onSuccess { bans = bans.filterNot { it.userId == b.userId } }
                            }
                        }.padding(8.dp))
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showEditDialog) {
        var newName by remember { mutableStateOf(chat.name) }
        var newDesc by remember { mutableStateOf(chat.description.orEmpty()) }
        var forum by remember { mutableStateOf(chat.isForum) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = tg.surface,
            title = { Text("Edit ${chat.kind}", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TgOutlinedField(newName, { newName = it }, "Name")
                    TgOutlinedField(newDesc, { newDesc = it }, "Description", "About this ${chat.kind}")
                    if (chat.kind == "group") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { forum = !forum }.padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)).background(if (forum) tg.accent else tg.chipBg), contentAlignment = Alignment.Center) {
                                if (forum) Image(painter = painterResource(R.drawable.ic_check), contentDescription = null, colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(13.dp))
                            }
                            Text("Enable Forum Topics", color = tg.text, fontSize = 14.sp, fontFamily = font)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showEditDialog = false
                    scope.launch {
                        runCatching {
                            chat = FcApi.updateChatInfo(token, chat.id, name = newName.trim().ifBlank { null })
                            val patch = JSONObject().put("description", newDesc.trim().ifBlank { JSONObject.NULL })
                            if (chat.kind == "group") patch.put("isForum", forum)
                            FcApi.updateChatSettings(token, chat.id, patch)
                            onToast("Updated")
                        }.onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Save", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }
}

@Composable
private fun InfoActionChip(icon: Int, label: String, danger: Boolean = false, onClick: () -> Unit) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val c = if (danger) tg.danger else tg.accent
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(6.dp)) {
        Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(c.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Image(painter = painterResource(icon), contentDescription = label, colorFilter = ColorFilter.tint(c), modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = c, fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = font)
    }
}

@Composable
private fun InfoTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 10.dp)) {
        Spacer(Modifier.height(11.dp))
        Text(label, color = if (selected) tg.accent else tg.textSecondary, fontSize = 13.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, fontFamily = font)
        Spacer(Modifier.height(9.dp))
        Box(modifier = Modifier.width(if (selected) 36.dp else 0.dp).height(2.5.dp).background(if (selected) tg.accent else Color.Transparent))
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = tg.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = font)
        Text(label, color = tg.textSecondary, fontSize = 12.sp, fontFamily = font)
    }
}
