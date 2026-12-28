package com.fchat.mobile.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.data.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* --------------------------------------------------------------- Explore hub */

private val featureEntries = listOf(
    "Account & Security" to "Profile, username, password and active sessions",
    "People & Safety" to "Contacts, user search and blocked users",
    "Chats, Groups & Channels" to "Discover public communities and create groups",
    "Media & Stickers" to "Storage usage and installed sticker packs",
    "Organization" to "Folders that keep your chats tidy",
    "Stories & Highlights" to "Share moments and keep highlights",
    "Social & Profiles" to "Posts, likes and comments",
    "Voice & Video Calls" to "Call sessions and recent call history",
    "Notes, Tasks & Events" to "Private notes, lists and upcoming events",
    "Business Tools" to "Auto replies and inbox labels",
    "Bots" to "Create and manage your bots",
    "AI Assistant" to "Ask FChaT AI for help",
    "Privacy & Encryption" to "Privacy controls, private mode and E2EE status"
)

private fun featureIcon(title: String): ImageVector = when {
    title.contains("Account") -> Icons.Outlined.ManageAccounts
    title.contains("People") -> Icons.Outlined.PeopleAlt
    title.contains("Chats") -> Icons.Outlined.Forum
    title.contains("Media") -> Icons.Outlined.PermMedia
    title.contains("Organization") -> Icons.Outlined.FolderCopy
    title.contains("Stories") -> Icons.Outlined.AutoAwesomeMotion
    title.contains("Social") -> Icons.Outlined.DynamicFeed
    title.contains("Calls") -> Icons.Outlined.Call
    title.contains("Notes") -> Icons.Outlined.Checklist
    title.contains("Business") -> Icons.Outlined.Storefront
    title.contains("Bots") -> Icons.Outlined.SmartToy
    title.contains("AI") -> Icons.Outlined.AutoAwesome
    else -> Icons.Outlined.Shield
}

@Composable
fun ExploreScreen(vm: FChatViewModel) {
    var discoverQuery by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        if (!vm.isPreview) vm.searchDiscover("")
        vm.loadSocialFeed()
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Explore", color = FChatColors.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("Everything FChaT can do, in one place.", color = FChatColors.Muted, fontSize = 12.sp)
                }
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(FChatColors.Purple, Color(0xFF49317E)))), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = Color.White)
                }
            }
        }

        if (vm.isPreview || vm.user?.hasPassword == true) {
            item {
                GlassCard(Modifier.fillMaxWidth(), radius = 22.dp) { StoriesTray(vm) }
            }
        }

        item {
            GlassCard(Modifier.fillMaxWidth(), radius = 22.dp, innerPadding = 14.dp) {
                SectionLabel("Discover communities")
                Spacer(Modifier.height(4.dp))
                Text("Find public groups and channels to join.", color = FChatColors.Muted, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = discoverQuery,
                        onValueChange = { discoverQuery = it },
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.05f)).padding(horizontal = 12.dp, vertical = 11.dp),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = FChatColors.Text, fontSize = 12.sp),
                        cursorBrush = SolidColor(FChatColors.PurpleBright),
                        decorationBox = { inner -> Box { if (discoverQuery.isEmpty()) Text("Search public chats", color = FChatColors.Faint, fontSize = 12.sp); inner() } }
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = { vm.searchDiscover(discoverQuery) }) { Icon(Icons.Outlined.Search, "Search communities", tint = FChatColors.PurpleBright) }
                }
                if (vm.discoverItems.isEmpty()) {
                    Text(if (vm.isPreview) "Connect your account to discover communities." else "No public communities found.", color = FChatColors.Faint, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
                } else {
                    Spacer(Modifier.height(6.dp))
                    vm.discoverItems.take(6).forEach { item ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF6D4BBC).copy(alpha = 0.26f)), contentAlignment = Alignment.Center) {
                                Icon(if (item.kind == "channel") Icons.Outlined.Campaign else Icons.Outlined.Groups, null, tint = FChatColors.Lavender, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${item.memberCount} members · ${item.kind}", color = FChatColors.Muted, fontSize = 9.sp)
                            }
                            if (item.joined) Text("Joined", color = FChatColors.Green, fontSize = 10.sp)
                            else TextButton(onClick = { vm.joinDiscover(item) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                Text("Join", color = FChatColors.PurpleBright, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        if (vm.socialPosts.isNotEmpty()) {
            item {
                SectionLabel("From your feed", trailing = {
                    Text("See all", color = FChatColors.PurpleBright, fontSize = 11.sp, modifier = Modifier.clickable { vm.openFeature("Social & Profiles") })
                })
            }
            items(vm.socialPosts.take(3), key = { "explore-post-${it.id}" }) { post ->
                SocialPostCard(post, onLike = { vm.togglePostLike(post) }, onComment = { vm.openFeature("Social & Profiles") })
            }
        }

        item { SectionLabel("More in FChaT", modifier = Modifier.padding(top = 4.dp)) }
        items(featureEntries, key = { it.first }) { entry ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF25213A).copy(alpha = 0.90f), Color(0xFF181627).copy(alpha = 0.94f))))
                    .border(1.dp, Color.White.copy(alpha = 0.065f), RoundedCornerShape(19.dp))
                    .clickable { vm.openFeature(entry.first) }.padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Color(0xFF8A62E6).copy(alpha = 0.38f), Color(0xFF36245D).copy(alpha = 0.55f)))), contentAlignment = Alignment.Center) {
                    Icon(featureIcon(entry.first), null, tint = FChatColors.Lavender, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(entry.first, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(entry.second, color = FChatColors.Muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = FChatColors.Faint)
            }
        }
    }
}

/* --------------------------------------------------------------- Module shell */

@Composable
fun FeatureModuleScreen(vm: FChatViewModel) {
    val title = vm.selectedFeature ?: run {
        LaunchedEffect(Unit) { vm.backToExplore() }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.backToExplore() }) { Icon(Icons.Outlined.ArrowBack, "Back", tint = FChatColors.Text) }
            Column(Modifier.weight(1f)) {
                Text(title, color = FChatColors.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(featureEntries.firstOrNull { it.first == title }?.second ?: "FChaT", color = FChatColors.Muted, fontSize = 10.sp)
            }
            Icon(featureIcon(title), null, tint = FChatColors.PurpleBright, modifier = Modifier.size(23.dp))
        }
        if (vm.featureLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = FChatColors.PurpleBright, trackColor = Color.Transparent)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (title) {
                "Account & Security" -> AccountSecurityModule(vm)
                "People & Safety" -> PeopleSafetyModule(vm)
                "Chats, Groups & Channels" -> ChatsCommunitiesModule(vm)
                "Media & Stickers" -> MediaModule(vm)
                "Organization" -> OrganizationModule(vm)
                "Stories & Highlights" -> StoriesModule(vm)
                "Social & Profiles" -> SocialModule(vm)
                "Voice & Video Calls" -> CallsModule(vm)
                "Notes, Tasks & Events" -> ProductivityModule(vm)
                "Business Tools" -> BusinessModule(vm)
                "Bots" -> BotsModule(vm)
                "AI Assistant" -> AiModule(vm)
                "Privacy & Encryption" -> PrivacyModule(vm)
                else -> EmptyState(Icons.Outlined.Info, "Nothing here yet", "Go back and choose another section.")
            }
        }
    }
}

/* --------------------------------------------------------------- Shared bits */

@Composable
private fun ModuleCard(title: String, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), radius = 21.dp, innerPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (subtitle != null) Text(subtitle, color = FChatColors.Muted, fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SmallField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, minLines: Int = 1) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label, color = FChatColors.Muted, fontSize = 11.sp) },
        singleLine = minLines == 1,
        minLines = minLines,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = FChatColors.Text,
            unfocusedTextColor = FChatColors.Text,
            focusedBorderColor = FChatColors.PurpleBright,
            unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
            focusedContainerColor = Color.White.copy(alpha = 0.045f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.035f),
            cursorColor = FChatColors.PurpleBright
        )
    )
}

@Composable
private fun SmallButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = FChatColors.Purple, disabledContainerColor = FChatColors.Purple.copy(alpha = 0.45f)),
        contentPadding = PaddingValues(horizontal = 14.dp)
    ) { Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun MiniRow(icon: ImageVector, title: String, subtitle: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.04f)).padding(horizontal = 11.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(FChatColors.Purple.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) Text(subtitle, color = FChatColors.Muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
        }
        trailing()
    }
}

private fun timestampLabel(value: Long?): String {
    if (value == null || value <= 0L) return ""
    return runCatching { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(value)) }.getOrDefault("")
}

/* --------------------------------------------------------------- Account & Security */

@Composable
private fun AccountSecurityModule(vm: FChatViewModel) {
    val user = vm.user
    var bio by remember(user?.id, user?.bio) { mutableStateOf(user?.bio.orEmpty()) }
    var emoji by remember(user?.id, user?.emojiStatus) { mutableStateOf(user?.emojiStatus.orEmpty()) }
    var username by remember(user?.id, user?.username) { mutableStateOf(user?.username.orEmpty()) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Profile", "Name, username, bio and emoji status.") {
                SmallField(bio, { bio = it.take(500) }, "Bio", minLines = 2)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallField(emoji, { emoji = it.take(32) }, "Emoji status", modifier = Modifier.width(130.dp))
                    Spacer(Modifier.width(8.dp))
                    SmallButton("Save profile", enabled = !vm.isLoading) { vm.saveProfile(bio, emoji) }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallField(username, { username = it }, "Username", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    SmallButton("Set", enabled = username.isNotBlank() && !vm.isLoading) { vm.updateUsername(username) }
                }
            }
        }
        if (vm.isPreview || user?.hasPassword == true) {
            item {
                ModuleCard("Change password", "Other devices are signed out after a change.") {
                    SmallField(currentPassword, { currentPassword = it }, "Current password")
                    Spacer(Modifier.height(8.dp))
                    SmallField(newPassword, { newPassword = it }, "New password (8+ characters)")
                    Spacer(Modifier.height(8.dp))
                    SmallButton("Change password", enabled = currentPassword.isNotBlank() && newPassword.length >= 8 && !vm.isLoading) {
                        vm.changePassword(currentPassword, newPassword)
                        currentPassword = ""; newPassword = ""
                    }
                }
            }
        }
        item {
            ModuleCard("Active sessions", "Signed-in devices. Revoke a session you do not use.") {
                if (vm.sessions.isEmpty()) Text(if (vm.isPreview) "Preview mode has no session list." else "No active sessions.", color = FChatColors.Faint, fontSize = 11.sp)
                vm.sessions.forEach { session ->
                    MiniRow(Icons.Outlined.Devices, session.userAgent?.take(48) ?: "FChaT device", buildString {
                        append(if (session.current) "This device" else "Session")
                        append(" · started ${timestampLabel(session.createdAt)}")
                    }) {
                        if (!session.current) TextButton(onClick = { vm.revokeSession(session.id) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("Revoke", color = Color(0xFFFF9DAE), fontSize = 11.sp)
                        } else Text("Active", color = FChatColors.Green, fontSize = 10.sp)
                    }
                    Spacer(Modifier.height(5.dp))
                }
                Spacer(Modifier.height(4.dp))
                SmallButton("Log out everywhere", enabled = !vm.isLoading) { vm.logoutAll() }
            }
        }
        item {
            ModuleCard("Security activity", "Last sign-ins and security events.") {
                if (vm.securityEvents.isEmpty()) Text(if (vm.isPreview) "Preview mode has no activity." else "No security events yet.", color = FChatColors.Faint, fontSize = 11.sp)
                vm.securityEvents.take(12).forEach { event ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Security, null, tint = FChatColors.Lavender, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(event.event.replace(".", " · ").replaceFirstChar { it.uppercase() }, color = FChatColors.Text, fontSize = 11.sp)
                            Text(listOfNotNull(event.ip, timestampLabel(event.createdAt)).joinToString(" · "), color = FChatColors.Muted, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

/* --------------------------------------------------------------- People & Safety */

@Composable
private fun PeopleSafetyModule(vm: FChatViewModel) {
    var email by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Add a contact", "Use the exact email of an existing FChaT account.") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallField(email, { email = it }, "Email address", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    SmallButton("Add", enabled = email.isNotBlank() && !vm.isLoading) { vm.addContactByEmail(email); email = "" }
                }
            }
        }
        item {
            ModuleCard("Find people", "Search by username.") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallField(query, { query = it }, "@username", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    SmallButton("Search") { vm.searchPeople(query) }
                }
                if (vm.isLoading) CircularProgressIndicator(Modifier.padding(top = 10.dp).size(18.dp), color = FChatColors.PurpleBright, strokeWidth = 2.dp)
                vm.userSearchResults.forEach { result ->
                    Spacer(Modifier.height(6.dp))
                    MiniRow(Icons.Outlined.Person, result.displayName, result.username?.let { "@$it" } ?: "FChaT user") {
                        TextButton(onClick = { vm.startConversation(result) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("Message", color = FChatColors.PurpleBright, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        item {
            SectionLabel("Contacts")
            Spacer(Modifier.height(5.dp))
            if (vm.contacts.isEmpty()) Text("No contacts yet.", color = FChatColors.Faint, fontSize = 11.sp)
            vm.contacts.forEach { contact ->
                MiniRow(Icons.Outlined.Person, contact.displayName, contact.username?.let { "@$it" } ?: contact.email) {
                    TextButton(onClick = { vm.startConversation(contact) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                        Text("Chat", color = FChatColors.PurpleBright, fontSize = 11.sp)
                    }
                    IconButton(onClick = { vm.removeContact(contact) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Outlined.Close, "Remove contact", tint = FChatColors.Faint, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
        }
        item {
            SectionLabel("Blocked users")
            Spacer(Modifier.height(5.dp))
            if (vm.blocks.isEmpty()) Text("Nobody is blocked.", color = FChatColors.Faint, fontSize = 11.sp)
            vm.blocks.forEach { blocked ->
                MiniRow(Icons.Outlined.Block, blocked.displayName ?: "Blocked user", blocked.username?.let { "@$it" } ?: "Blocked") {
                    TextButton(onClick = { vm.unblockUser(blocked.id) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                        Text("Unblock", color = FChatColors.PurpleBright, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
        }
    }
}

/* --------------------------------------------------------------- Chats / communities */

@Composable
private fun ChatsCommunitiesModule(vm: FChatViewModel) {
    var query by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("group") }
    var visibility by remember { mutableStateOf("private") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Create a new chat", "Start a private or public group or channel.") {
                SmallField(name, { name = it.take(60) }, "Name")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip("Group", kind == "group") { kind = "group" }
                    FilterChip("Channel", kind == "channel") { kind = "channel" }
                    FilterChip("Private", visibility == "private") { visibility = "private" }
                    FilterChip("Public", visibility == "public") { visibility = "public" }
                }
                Spacer(Modifier.height(8.dp))
                SmallButton("Create", enabled = name.isNotBlank() && !vm.isLoading) {
                    vm.createGroupOrChannel(name, kind, visibility)
                    name = ""
                }
            }
        }
        item {
            ModuleCard("Discover public communities", "Search and join groups and channels.") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallField(query, { query = it }, "Search public chats", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    SmallButton("Search") { vm.searchDiscover(query) }
                }
                if (vm.discoverItems.isEmpty()) Text(if (vm.isPreview) "Connect your account to discover communities." else "No public communities found.", color = FChatColors.Faint, fontSize = 11.sp, modifier = Modifier.padding(top = 9.dp))
                vm.discoverItems.forEach { item ->
                    Spacer(Modifier.height(6.dp))
                    MiniRow(if (item.kind == "channel") Icons.Outlined.Campaign else Icons.Outlined.Groups, item.name, "${item.memberCount} members · ${item.visibility ?: "public"}") {
                        if (item.joined) Text("Joined", color = FChatColors.Green, fontSize = 10.sp)
                        else TextButton(onClick = { vm.joinDiscover(item) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("Join", color = FChatColors.PurpleBright, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/* --------------------------------------------------------------- Media & Stickers */

@Composable
private fun MediaModule(vm: FChatViewModel) {
    val usage = vm.mediaUsage
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Storage", "Space used by your uploaded media.") {
                if (usage == null) {
                    Text(if (vm.isPreview) "Connect your account to see storage usage." else "Storage data is not available.", color = FChatColors.Faint, fontSize = 11.sp)
                } else {
                    val ratio = if (usage.quotaBytes > 0) (usage.usedBytes.toFloat() / usage.quotaBytes).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), color = FChatColors.PurpleBright, trackColor = Color.White.copy(alpha = 0.08f))
                    Spacer(Modifier.height(8.dp))
                    Text("${formatBytes(usage.usedBytes)} of ${formatBytes(usage.quotaBytes)} used", color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("Today: ${formatBytes(usage.dailyUsedBytes)} of ${formatBytes(usage.dailyLimitBytes)} · Files expire after ${usage.mediaTtlDays} days", color = FChatColors.Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 3.dp))
                    if (usage.counts.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        usage.counts.forEach { (kind, count) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(kind.replaceFirstChar { it.uppercase() }, color = FChatColors.Text, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                Text("${count.count} files · ${formatBytes(count.bytes)}", color = FChatColors.Muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionLabel("Installed sticker packs")
            Spacer(Modifier.height(5.dp))
            if (vm.stickerPacks.isEmpty()) Text("No sticker packs installed.", color = FChatColors.Faint, fontSize = 11.sp)
            vm.stickerPacks.forEach { pack ->
                MiniRow(Icons.Outlined.EmojiEmotions, pack.title.ifBlank { pack.name }, "@${pack.name} · ${pack.kind}")
                Spacer(Modifier.height(5.dp))
            }
        }
    }
}

/* --------------------------------------------------------------- Organization */

@Composable
private fun OrganizationModule(vm: FChatViewModel) {
    var name by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Chat folders", "Group chats into folders that fit your day.") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallField(name, { name = it.take(60) }, "Folder name", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    SmallButton("Create", enabled = name.isNotBlank() && !vm.isLoading) { vm.createFolder(name); name = "" }
                }
            }
        }
        item {
            if (vm.folders.isEmpty()) EmptyState(Icons.Outlined.FolderCopy, "No folders yet", "Create a folder above to organize your chats.")
        }
        items(vm.folders, key = { "folder-${it.id}" }) { folder ->
            MiniRow(Icons.Outlined.Folder, "${folder.icon ?: "📁"} ${folder.name}", "Folder") {
                IconButton(onClick = { vm.deleteFolder(folder) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete folder", tint = Color(0xFFFF9DAE), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/* --------------------------------------------------------------- Stories & Highlights */

@Composable
private fun StoriesModule(vm: FChatViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadPickedStory(uri)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Share a moment", "Photos and videos stay for 24 hours.") {
                SmallButton("Add to your story", enabled = !vm.isLoading) { picker.launch("*/*") }
            }
        }
        item {
            SectionLabel("Active stories")
            Spacer(Modifier.height(5.dp))
            if (vm.stories.isEmpty()) Text("No active stories right now.", color = FChatColors.Faint, fontSize = 11.sp)
        }
        items(vm.stories, key = { "story-${it.id}" }) { story ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Color.White.copy(alpha = 0.045f)).clickable { vm.openStory(story) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(story.displayName ?: "Story", 42.dp, imageUrl = story.avatarUrl)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(story.displayName ?: "FChaT member", color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(story.caption?.takeIf { it.isNotBlank() } ?: "Tap to view story", color = FChatColors.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (story.mine) {
                    IconButton(onClick = { vm.deleteStory(story) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete story", tint = Color(0xFFFF9DAE), modifier = Modifier.size(18.dp))
                    }
                } else if (!story.viewed) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(FChatColors.PurpleBright))
                }
            }
        }
        item {
            SectionLabel("Highlights", modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(5.dp))
            if (vm.highlights.isEmpty()) Text("No highlights yet.", color = FChatColors.Faint, fontSize = 11.sp)
            vm.highlights.forEach { highlight ->
                MiniRow(Icons.Outlined.Collections, highlight.title, "${highlight.storyCount} stories")
                Spacer(Modifier.height(5.dp))
            }
        }
    }
}

/* --------------------------------------------------------------- Social */

@Composable
private fun SocialModule(vm: FChatViewModel) {
    var composer by remember { mutableStateOf("") }
    var selectedPost by remember { mutableStateOf<SocialPost?>(null) }
    var comment by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Share an update", "Public posts appear in feeds and discovery.") {
                SmallField(composer, { composer = it.take(4000) }, "What's happening?", minLines = 3)
                Spacer(Modifier.height(8.dp))
                SmallButton("Publish", enabled = composer.isNotBlank() && !vm.isLoading) { vm.createSocialPost(composer); composer = "" }
            }
        }
        item {
            SectionLabel("Your feed", trailing = {
                Text("Refresh", color = FChatColors.PurpleBright, fontSize = 11.sp, modifier = Modifier.clickable { vm.loadSocialFeed() })
            })
        }
        if (vm.socialPosts.isEmpty()) {
            item { EmptyState(Icons.Outlined.DynamicFeed, "No posts yet", "Follow people or write the first update above.") }
        }
        items(vm.socialPosts, key = { "post-${it.id}" }) { post ->
            SocialPostCard(post, onLike = { vm.togglePostLike(post) }, onComment = { selectedPost = post })
        }
    }
    selectedPost?.let { post ->
        AlertDialog(
            onDismissRequest = { selectedPost = null; comment = "" },
            containerColor = Color(0xFF211D35),
            shape = RoundedCornerShape(24.dp),
            title = { Text("Comments", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("${post.commentsCount} comments on ${post.authorName ?: "this post"}'s update.", color = FChatColors.Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(10.dp))
                    SmallField(comment, { comment = it.take(1000) }, "Write a comment…", minLines = 2)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.addPostComment(post, comment); selectedPost = null; comment = "" }, enabled = comment.isNotBlank()) {
                    Text("Send", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { selectedPost = null; comment = "" }) { Text("Close", color = FChatColors.Muted) } }
        )
    }
}

@Composable
private fun SocialPostCard(post: SocialPost, onLike: () -> Unit, onComment: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Color(0xFF201C32)).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(19.dp)).padding(13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(post.authorName ?: "F", 36.dp, imageUrl = post.authorAvatarUrl)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(post.authorName ?: "FChaT member", color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(listOfNotNull(post.authorUsername?.let { "@$it" }, timestampLabel(post.createdAt).takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { "FChaT" }, color = FChatColors.Faint, fontSize = 9.sp)
            }
            Text(post.visibility ?: "public", color = FChatColors.Faint, fontSize = 9.sp)
        }
        if (!post.body.isNullOrBlank()) Text(post.body.orEmpty(), color = FChatColors.Text, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
        post.media.firstOrNull()?.url?.let { mediaUrl ->
            FChatImage(mediaUrl, contentDescription = "Post media", modifier = Modifier.fillMaxWidth().heightIn(max = 230.dp).clip(RoundedCornerShape(13.dp)))
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 7.dp)) {
            Row(
                Modifier.clip(CircleShape).clickable(onClick = onLike).padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (post.liked) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder, "Like", tint = if (post.liked) Color(0xFFFF8FA8) else FChatColors.Muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(post.likesCount.toString(), color = if (post.liked) Color(0xFFFF8FA8) else FChatColors.Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier.clip(CircleShape).clickable(onClick = onComment).padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, "Comments", tint = FChatColors.Muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(post.commentsCount.toString(), color = FChatColors.Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("${post.repostsCount} reposts", color = FChatColors.Faint, fontSize = 9.sp)
        }
    }
}

/* --------------------------------------------------------------- Calls */

@Composable
private fun CallsModule(vm: FChatViewModel) {
    LaunchedEffect(Unit) { vm.loadCalls() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Start a call", "Choose a chat in the Calls tab and ring its members.") {
                SmallButton("Open Calls") { vm.openTab(FChatViewModel.MainTab.CALLS) }
            }
        }
        val sections = listOf("Active" to vm.callsActive, "Scheduled" to vm.callsScheduled, "Recent" to vm.callsHistory)
        sections.forEach { (label, calls) ->
            item {
                SectionLabel(label, modifier = Modifier.padding(top = 4.dp), trailing = {
                    if (label == "Recent") Text("Refresh", color = FChatColors.PurpleBright, fontSize = 11.sp, modifier = Modifier.clickable { vm.loadCalls() })
                })
            }
            if (calls.isEmpty()) {
                item { Text(if (vm.isPreview) "Connect your account to see calls." else "No $label calls.", color = FChatColors.Faint, fontSize = 11.sp) }
            }
            items(calls, key = { "$label-${it.id}" }) { call ->
                val missed = call.direction == "missed"
                MiniRow(
                    if (call.kind == "video") Icons.Outlined.Videocam else if (missed) Icons.Outlined.CallMissed else Icons.Outlined.Call,
                    call.title?.takeIf { it.isNotBlank() } ?: call.participants.firstOrNull { !it.displayName.isNullOrBlank() }?.displayName ?: "Call",
                    listOfNotNull(
                        call.kind.replaceFirstChar { it.uppercase() },
                        call.direction?.replaceFirstChar { it.uppercase() },
                        timestampLabel(call.endedAt ?: call.startedAt).takeIf { it.isNotBlank() },
                        call.durationMs?.takeIf { it > 0 }?.let { "${it / 1000}s" }
                    ).joinToString(" · ")
                )
            }
        }
    }
}

/* --------------------------------------------------------------- Productivity */

@Composable
private fun ProductivityModule(vm: FChatViewModel) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip("Notes", tab == 0) { tab = 0 }
            FilterChip("Lists", tab == 1) { tab = 1 }
            FilterChip("Events", tab == 2) { tab = 2 }
        }
        when (tab) {
            0 -> NotesTab(vm)
            1 -> ListsTab(vm)
            else -> EventsTab(vm)
        }
    }
}

@Composable
private fun NotesTab(vm: FChatViewModel) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            ModuleCard("New note", "Private notes are visible only to you.") {
                SmallField(title, { title = it.take(120) }, "Title")
                Spacer(Modifier.height(7.dp))
                SmallField(body, { body = it.take(20000) }, "Note text", minLines = 3)
                Spacer(Modifier.height(8.dp))
                SmallButton("Save note", enabled = (title.isNotBlank() || body.isNotBlank()) && !vm.isLoading) {
                    vm.addNote(title, body); title = ""; body = ""
                }
            }
        }
        if (vm.notes.isEmpty()) item { EmptyState(Icons.Outlined.StickyNote2, "No notes yet", "Write a note above to keep it here.") }
        items(vm.notes, key = { "note-${it.id}" }) { note ->
            GlassCard(Modifier.fillMaxWidth(), radius = 18.dp, innerPadding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(note.title.ifBlank { "Note" }, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { vm.toggleNotePin(note) }, modifier = Modifier.size(30.dp)) {
                        Icon(if (note.pinned) Icons.Outlined.PushPin else Icons.Outlined.PushPin, "Pin note", tint = if (note.pinned) FChatColors.PurpleBright else FChatColors.Faint, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { vm.deleteNote(note) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete note", tint = Color(0xFFFF9DAE), modifier = Modifier.size(17.dp))
                    }
                }
                if (note.body.isNotBlank()) Text(note.body, color = FChatColors.Muted, fontSize = 11.sp, lineHeight = 16.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                Text(timestampLabel(note.updatedAt ?: note.createdAt), color = FChatColors.Faint, fontSize = 9.sp, modifier = Modifier.padding(top = 5.dp))
            }
        }
    }
}

@Composable
private fun ListsTab(vm: FChatViewModel) {
    var title by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            ModuleCard("New list", "Make a simple checklist.") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallField(title, { title = it.take(120) }, "List title", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    SmallButton("Create", enabled = title.isNotBlank() && !vm.isLoading) { vm.addTaskList(title); title = "" }
                }
            }
        }
        if (vm.taskLists.isEmpty()) item { EmptyState(Icons.Outlined.Checklist, "No lists yet", "Create a list above and add tasks to it.") }
        items(vm.taskLists, key = { "list-${it.id}" }) { list ->
            TaskListCard(vm, list)
        }
    }
}

@Composable
private fun TaskListCard(vm: FChatViewModel, list: TaskList) {
    var itemText by remember(list.id) { mutableStateOf("") }
    GlassCard(Modifier.fillMaxWidth(), radius = 18.dp, innerPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(list.title.ifBlank { "List" }, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.deleteTaskList(list) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Outlined.DeleteOutline, "Delete list", tint = Color(0xFFFF9DAE), modifier = Modifier.size(17.dp))
            }
        }
        list.items.forEach { item ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).clickable { vm.toggleTaskItem(list, item) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (item.done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, "Toggle task", tint = if (item.done) FChatColors.Green else FChatColors.Muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(item.text, color = if (item.done) FChatColors.Faint else FChatColors.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
            }
        }
        if (list.items.isEmpty()) Text("No tasks yet.", color = FChatColors.Faint, fontSize = 10.sp)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallField(itemText, { itemText = it.take(500) }, "Add a task", modifier = Modifier.weight(1f))
            Spacer(Modifier.width(6.dp))
            SmallButton("Add", enabled = itemText.isNotBlank()) { vm.addTaskItem(list, itemText); itemText = "" }
        }
    }
}

@Composable
private fun EventsTab(vm: FChatViewModel) {
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            ModuleCard("New event", "Saved one hour from now. You can edit details later in the API plan.") {
                SmallField(title, { title = it.take(120) }, "Event title")
                Spacer(Modifier.height(7.dp))
                SmallField(location, { location = it.take(200) }, "Location (optional)")
                Spacer(Modifier.height(8.dp))
                SmallButton("Add event", enabled = title.isNotBlank() && !vm.isLoading) { vm.addEvent(title, location); title = ""; location = "" }
            }
        }
        if (vm.events.isEmpty()) item { EmptyState(Icons.Outlined.Event, "No upcoming events", "Add an event above to see it here.") }
        items(vm.events, key = { "event-${it.id}" }) { event ->
            GlassCard(Modifier.fillMaxWidth(), radius = 18.dp, innerPadding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(FChatColors.Purple.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Event, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(event.title, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(timestampLabel(event.startsAt).takeIf { it.isNotBlank() }, event.location.takeIf { it.isNotBlank() }).joinToString(" · "), color = FChatColors.Muted, fontSize = 10.sp)
                        if (event.going > 0 || event.maybe > 0) Text("${event.going} going · ${event.maybe} maybe", color = FChatColors.Faint, fontSize = 9.sp)
                    }
                    IconButton(onClick = { vm.deleteEvent(event) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete event", tint = Color(0xFFFF9DAE), modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

/* --------------------------------------------------------------- Business */

@Composable
private fun BusinessModule(vm: FChatViewModel) {
    var keyword by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Auto replies", "Automatic replies for direct chats when a message contains a keyword.") {
                SmallField(keyword, { keyword = it.take(100) }, "Keyword")
                Spacer(Modifier.height(7.dp))
                SmallField(reply, { reply = it.take(1000) }, "Reply", minLines = 2)
                Spacer(Modifier.height(8.dp))
                SmallButton("Add auto reply", enabled = keyword.isNotBlank() && reply.isNotBlank() && !vm.isLoading) {
                    vm.addAutoReply(keyword, reply); keyword = ""; reply = ""
                }
            }
        }
        if (vm.autoReplies.isEmpty()) item { Text(if (vm.isPreview) "Connect your account to manage business tools." else "No auto replies yet.", color = FChatColors.Faint, fontSize = 11.sp) }
        items(vm.autoReplies, key = { "reply-${it.id}" }) { item ->
            MiniRow(Icons.Outlined.Bolt, item.keyword, item.reply) {
                IconButton(onClick = { vm.deleteAutoReply(item) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete reply", tint = Color(0xFFFF9DAE), modifier = Modifier.size(17.dp))
                }
            }
        }
        item {
            ModuleCard("Inbox labels", "Labels help you sort business conversations.") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallField(label, { label = it.take(30) }, "Label name", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    SmallButton("Add", enabled = label.isNotBlank() && !vm.isLoading) { vm.addBusinessLabel(label); label = "" }
                }
            }
        }
        if (vm.businessLabels.isEmpty()) item { Text("No labels yet.", color = FChatColors.Faint, fontSize = 11.sp) }
        items(vm.businessLabels, key = { "label-${it.id}" }) { item ->
            MiniRow(Icons.Outlined.Label, item.name, item.color ?: "Label") {
                IconButton(onClick = { vm.deleteBusinessLabel(item) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete label", tint = Color(0xFFFF9DAE), modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

/* --------------------------------------------------------------- Bots */

@Composable
private fun BotsModule(vm: FChatViewModel) {
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Create a bot", "Bots can join chats and reply with a bot token.") {
                SmallField(name, { name = it.take(60) }, "Bot name")
                Spacer(Modifier.height(7.dp))
                SmallField(username, { username = it.take(32) }, "Username (e.g. helper_bot)")
                Spacer(Modifier.height(7.dp))
                SmallField(description, { description = it.take(500) }, "Description (optional)")
                Spacer(Modifier.height(8.dp))
                SmallButton("Create bot", enabled = name.isNotBlank() && username.isNotBlank() && !vm.isLoading) {
                    vm.createBot(name, username, description); name = ""; username = ""; description = ""
                }
            }
        }
        item { SectionLabel("My bots") }
        if (vm.bots.isEmpty()) item { EmptyState(Icons.Outlined.SmartToy, "No bots yet", "Create a bot above to get its token.") }
        items(vm.bots, key = { "bot-${it.id}" }) { bot ->
            MiniRow(Icons.Outlined.SmartToy, bot.name, listOfNotNull("@${bot.username}", bot.description.takeIf { it.isNotBlank() }).joinToString(" · ")) {
                IconButton(onClick = { vm.deleteBot(bot) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete bot", tint = Color(0xFFFF9DAE), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/* --------------------------------------------------------------- AI Assistant */

@Composable
private fun AiModule(vm: FChatViewModel) {
    var prompt by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(vm.aiTurns.size) {
        if (vm.aiTurns.isNotEmpty()) runCatching { listState.animateScrollToItem(vm.aiTurns.lastIndex) }
    }
    Column(Modifier.fillMaxSize()) {
        val status = vm.aiStatus
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            GlassCard(Modifier.fillMaxWidth(), radius = 16.dp, innerPadding = 11.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (status?.available == true) FChatColors.Green else Color(0xFFFFC36D)))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            vm.isPreview -> "AI is available after you connect your account."
                            status == null -> "Checking AI availability…"
                            status.available -> "FChaT AI is ready${status.model?.let { " · $it" } ?: ""}"
                            else -> "AI is off. The server needs AI settings."
                        },
                        color = FChatColors.Muted, fontSize = 11.sp
                    )
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            if (vm.aiTurns.isEmpty()) {
                item { EmptyState(Icons.Outlined.AutoAwesome, "Ask FChaT AI", "Summaries, ideas, writing help and answers about your chats.") }
            }
            items(vm.aiTurns) { turn ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Box(Modifier.clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)).background(Brush.linearGradient(listOf(Color(0xFF7650D5), Color(0xFF4F399F)))).padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(turn.question, color = Color.White, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(FChatColors.Purple.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.AutoAwesome, null, tint = FChatColors.Lavender, modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)).background(Color(0xFF25213A)).padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(turn.answer, color = FChatColors.Text, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            }
            if (vm.aiBusy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = FChatColors.PurpleBright, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("FChaT AI is thinking…", color = FChatColors.Muted, fontSize = 11.sp)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp)
                .clip(RoundedCornerShape(24.dp)).background(Color(0xFF211B39)).border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                .padding(start = 14.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = prompt, onValueChange = { prompt = it.take(2000) },
                modifier = Modifier.weight(1f).padding(vertical = 9.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = FChatColors.Text, fontSize = 13.sp),
                cursorBrush = SolidColor(FChatColors.PurpleBright),
                maxLines = 4,
                decorationBox = { inner -> Box { if (prompt.isEmpty()) Text("Ask anything…", color = FChatColors.Faint, fontSize = 13.sp); inner() } }
            )
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(if (prompt.isBlank() || vm.aiBusy) Color.White.copy(alpha = 0.08f) else FChatColors.Purple)
                    .clickable(enabled = prompt.isNotBlank() && !vm.aiBusy) { vm.askAi(prompt); prompt = "" },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Send, "Send prompt", tint = Color.White, modifier = Modifier.size(18.dp)) }
        }
    }
}

/* --------------------------------------------------------------- Privacy & E2EE */

@Composable
private fun PrivacyModule(vm: FChatViewModel) {
    val privacy = vm.privacy
    if (privacy == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(if (vm.isPreview) "Connect your account to change privacy." else if (vm.featureLoading) "Loading privacy settings…" else "Privacy settings are not available.", color = FChatColors.Muted, fontSize = 12.sp)
        }
        return
    }
    val choices = listOf("everyone", "contacts", "nobody")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ModuleCard("Private mode", if (privacy.privateMode) "On. Profile is hidden and chats are locked down." else "Off. Turn it on to hide your profile and restrict contact.") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (privacy.privateMode) "Enabled" else "Disabled", color = FChatColors.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Switch(checked = privacy.privateMode, onCheckedChange = { vm.setPrivateMode(it) }, colors = switchColors())
                }
            }
        }
        item {
            ModuleCard("Who can see or contact you", "Choose everyone, contacts or nobody.") {
                ChoiceSetting("Last seen", "lastSeen", privacy.lastSeen, choices, vm)
                ChoiceSetting("Profile photo", "profilePhoto", privacy.profilePhoto, choices, vm)
                ChoiceSetting("Calls", "callsPrivacy", privacy.callsPrivacy, choices, vm)
                ChoiceSetting("Group invites", "groupInvitePrivacy", privacy.groupInvitePrivacy, choices, vm)
                ChoiceSetting("Direct messages", "dmPolicy", privacy.dmPolicy, listOf("everyone", "contacts"), vm)
            }
        }
        item {
            ModuleCard("Switches", "Control your presence and default protection.") {
                SwitchSetting("Read receipts", privacy.readReceipts) { vm.updatePrivacyBool("readReceipts", it) }
                SwitchSetting("Typing indicator", privacy.typingIndicator) { vm.updatePrivacyBool("typingIndicator", it) }
                SwitchSetting("Discoverable in search", privacy.discoverable) { vm.updatePrivacyBool("discoverable", it) }
                SwitchSetting("Auto archive new chats", privacy.autoArchiveNew) { vm.updatePrivacyBool("autoArchiveNew", it) }
                SwitchSetting("Encrypt new messages by default", privacy.e2eeDefault) { vm.updatePrivacyBool("e2eeDefault", it) }
            }
        }
        item {
            ModuleCard("Encryption (E2EE)", "The server stores public keys and encrypted backups. The app encrypts messages.") {
                val status = vm.e2eeStatus
                if (status == null) Text("Encryption status is not available.", color = FChatColors.Faint, fontSize = 11.sp)
                else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (status.available) FChatColors.Green else Color(0xFFFFC36D)))
                        Spacer(Modifier.width(8.dp))
                        Text(if (status.available) "Encryption storage is ready" else "Encryption storage is off", color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Text("${status.devices} registered device(s) · backup ${if (status.backup) "enabled" else "off"} · default ${if (status.default) "on" else "off"}", color = FChatColors.Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                    if (status.algorithms.isNotEmpty()) Text("Algorithms: ${status.algorithms.joinToString(", ")}", color = FChatColors.Faint, fontSize = 10.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = FChatColors.Purple,
    uncheckedThumbColor = FChatColors.Muted,
    uncheckedTrackColor = Color.White.copy(alpha = 0.10f)
)

@Composable
private fun ChoiceSetting(label: String, key: String, current: String, choices: List<String>, vm: FChatViewModel) {
    Column(Modifier.padding(vertical = 5.dp)) {
        Text(label, color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(5.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            choices.forEach { choice ->
                FilterChip(choice.replaceFirstChar { it.uppercase() }, current == choice) {
                    if (current != choice) vm.updatePrivacyChoice(key, choice)
                }
            }
        }
    }
}

@Composable
private fun SwitchSetting(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = FChatColors.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = switchColors())
    }
}
