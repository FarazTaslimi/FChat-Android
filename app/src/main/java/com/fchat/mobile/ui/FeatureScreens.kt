package com.fchat.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.data.ApiEndpoint
import com.fchat.mobile.data.FeatureCatalog
import com.fchat.mobile.data.FeatureModule
import com.fchat.mobile.data.SocialPost

@Composable
fun FeatureHubScreen(vm: FChatViewModel) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 20.dp, top = 23.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Explore FChaT", color = FChatColors.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("One app. Every part of your world.", color = FChatColors.Muted, fontSize = 12.sp)
            }
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(FChatColors.Purple, Color(0xFF49317E)))), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = Color.White)
            }
        }
        Row(Modifier.padding(horizontal = 22.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ALL FEATURES", color = FChatColors.Faint, fontSize = 9.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${FeatureCatalog.endpointCount} route entries", color = FChatColors.PurpleBright, fontSize = 10.sp)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FeatureHeroCard(
                    title = "Your FChaT universe",
                    subtitle = "Communities, stories, social feeds, calls, AI, productivity and more — powered by your existing backend.",
                    onClick = { vm.openFeatureModule(FeatureCatalog.modules.first()) }
                )
            }
            items(FeatureCatalog.modules, key = { it.title }) { module ->
                FeatureModuleCard(module) { vm.openFeatureModule(module) }
            }
        }
    }
}

@Composable
private fun FeatureHeroCard(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF49327B), Color(0xFF241D3F), Color(0xFF171426))))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(25.dp))
            .clickable(onClick = onClick).padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Forum, null, tint = FChatColors.Lavender)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("FULL FEATURE CLIENT", color = FChatColors.Lavender, fontSize = 8.sp, letterSpacing = 1.5.sp)
            }
            Icon(Icons.Outlined.ArrowForward, null, tint = FChatColors.Lavender)
        }
        Spacer(Modifier.height(13.dp))
        Text(subtitle, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun FeatureModuleCard(module: FeatureModule, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF25213A).copy(alpha = 0.90f), Color(0xFF181627).copy(alpha = 0.94f))))
            .border(1.dp, Color.White.copy(alpha = 0.065f), RoundedCornerShape(21.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val icon = featureIcon(module.title)
        Box(Modifier.size(45.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(Color(0xFF8A62E6).copy(alpha = 0.38f), Color(0xFF36245D).copy(alpha = 0.55f)))), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = FChatColors.Lavender, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(module.title, color = FChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(module.subtitle, color = FChatColors.Muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
        }
        Spacer(Modifier.width(7.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text("${module.endpoints.size}", color = FChatColors.PurpleBright, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("routes", color = FChatColors.Faint, fontSize = 8.sp)
        }
        Spacer(Modifier.width(7.dp))
        Icon(Icons.Outlined.ChevronRight, null, tint = FChatColors.Faint)
    }
}

@Composable
fun FeatureModuleScreen(vm: FChatViewModel) {
    val module = vm.selectedFeatureModule ?: run { vm.backToFeatures(); return }
    var search by remember(module.title) { mutableStateOf("") }
    var activeEndpoint by remember { mutableStateOf<ApiEndpoint?>(null) }
    val filtered = module.endpoints.filter { search.isBlank() || it.path.contains(search, true) || it.method.contains(search, true) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.backToFeatures() }) { Icon(Icons.Outlined.ArrowBack, "Back", tint = FChatColors.Text) }
            Column(Modifier.weight(1f)) {
                Text(module.title, color = FChatColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("${module.endpoints.size} documented API routes", color = FChatColors.Faint, fontSize = 10.sp)
            }
            Icon(featureIcon(module.title), null, tint = FChatColors.PurpleBright, modifier = Modifier.size(24.dp))
        }
        Text(module.subtitle, color = FChatColors.Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 21.dp, vertical = 3.dp))
        if (module.title == "Chats, Groups & Channels") DiscoverPublicChatsPanel(vm)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 17.dp),
            placeholder = { Text("Filter endpoints…", color = FChatColors.Faint, fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Outlined.Search, null, tint = FChatColors.Faint) },
            singleLine = true,
            shape = RoundedCornerShape(17.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text,
                focusedBorderColor = FChatColors.PurpleBright, unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                focusedContainerColor = Color.White.copy(alpha = 0.045f), unfocusedContainerColor = Color.White.copy(alpha = 0.035f)
            )
        )
        FeatureQuickActions(module, vm)
        if (module.title == "Stories & Highlights") StoriesQuickPanel(vm)
        if (module.title == "Social & Profiles") SocialFeedPanel(vm)
        if (vm.featureResponse != null) {
            Column(Modifier.padding(horizontal = 17.dp, vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF171527)).border(1.dp, FChatColors.Border, RoundedCornerShape(18.dp)).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("LAST RESPONSE", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.clearFeatureResponse() }) { Text("Clear", color = FChatColors.Muted, fontSize = 10.sp) }
                }
                Text(vm.featureResponse.orEmpty(), color = FChatColors.Muted, fontSize = 9.sp, lineHeight = 13.sp, modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()))
            }
        }
        Row(Modifier.padding(horizontal = 21.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ENDPOINTS", color = FChatColors.Faint, fontSize = 9.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("Tap a route to run it", color = FChatColors.Faint, fontSize = 9.sp)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 15.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(filtered, key = { it.method + it.path }) { endpoint ->
                EndpointRow(endpoint) { activeEndpoint = endpoint }
            }
        }
    }
    if (activeEndpoint != null) {
        FeatureRequestDialog(
            endpoint = activeEndpoint!!,
            loading = vm.featureRequestLoading,
            onDismiss = { if (!vm.featureRequestLoading) activeEndpoint = null },
            onRun = { path, body -> vm.runFeatureRequest(activeEndpoint!!.method, path, body); activeEndpoint = null }
        )
    }
}


private data class FeatureQuickAction(
    val label: String,
    val method: String,
    val path: String,
    val body: String = ""
)

@Composable
private fun FeatureQuickActions(module: FeatureModule, vm: FChatViewModel) {
    val actions = remember(module.title) {
        when (module.title) {
            "Account & Security" -> listOf(
                FeatureQuickAction("My account", "GET", "/api/auth/me"),
                FeatureQuickAction("Active sessions", "GET", "/api/auth/sessions"),
                FeatureQuickAction("Security activity", "GET", "/api/security/log"),
                FeatureQuickAction("Export my data", "GET", "/api/account/export")
            )
            "Chats, Groups & Channels" -> listOf(
                FeatureQuickAction("My chats", "GET", "/api/chats"),
                FeatureQuickAction("Discover communities", "GET", "/api/discover"),
                FeatureQuickAction("Search chats and messages", "GET", "/api/search?q=hello")
            )
            "People & Safety" -> listOf(
                FeatureQuickAction("My contacts", "GET", "/api/contacts"),
                FeatureQuickAction("Suggested people", "GET", "/api/suggested/users"),
                FeatureQuickAction("Blocked users", "GET", "/api/blocks")
            )
            "Media & Stickers" -> listOf(
                FeatureQuickAction("Storage usage", "GET", "/api/media/usage"),
                FeatureQuickAction("Installed sticker packs", "GET", "/api/sticker-packs/installed"),
                FeatureQuickAction("My sticker packs", "GET", "/api/sticker-packs/mine")
            )
            "Organization & Message Tools" -> listOf(
                FeatureQuickAction("Chat folders", "GET", "/api/folders"),
                FeatureQuickAction("Reminders", "GET", "/api/reminders"),
                FeatureQuickAction("Saved collections", "GET", "/api/collections"),
                FeatureQuickAction("Marked messages", "GET", "/api/marks")
            )
            "Stories & Highlights" -> listOf(
                FeatureQuickAction("Stories", "GET", "/api/stories"),
                FeatureQuickAction("My highlights", "GET", "/api/highlights"),
                FeatureQuickAction("Close friends", "GET", "/api/close-friends")
            )
            "Social & Profiles" -> listOf(
                FeatureQuickAction("Following feed", "GET", "/api/feed?limit=20"),
                FeatureQuickAction("Discover posts", "GET", "/api/feed/discover?limit=20"),
                FeatureQuickAction("Trending topics", "GET", "/api/trending"),
                FeatureQuickAction("Suggested people", "GET", "/api/suggested/users")
            )
            "Voice & Video Calls" -> listOf(
                FeatureQuickAction("Active calls", "GET", "/api/calls/active"),
                FeatureQuickAction("Scheduled calls", "GET", "/api/calls/scheduled"),
                FeatureQuickAction("Call history", "GET", "/api/calls/history")
            )
            "Notes, Tasks & Events" -> listOf(
                FeatureQuickAction("My notes", "GET", "/api/notes"),
                FeatureQuickAction("My lists", "GET", "/api/lists"),
                FeatureQuickAction("Upcoming events", "GET", "/api/events?upcoming=true")
            )
            "Business Tools" -> listOf(
                FeatureQuickAction("Business profile", "GET", "/api/business"),
                FeatureQuickAction("Product catalog", "GET", "/api/business/catalog"),
                FeatureQuickAction("Auto replies", "GET", "/api/business/auto-replies"),
                FeatureQuickAction("Inbox labels", "GET", "/api/business/labels"),
                FeatureQuickAction("Business inbox", "GET", "/api/business/inbox")
            )
            "Bots" -> listOf(
                FeatureQuickAction("My bots", "GET", "/api/bots"),
                FeatureQuickAction("Bot account info", "GET", "/api/bot/getMe"),
                FeatureQuickAction("Create a bot", "POST", "/api/bots", """{
  "name": "Helper bot",
  "username": "helper_bot",
  "description": "A helpful FChaT bot"
}""")
            )
            "AI Assistant" -> listOf(
                FeatureQuickAction("AI availability", "GET", "/api/ai/status"),
                FeatureQuickAction("Ask FChaT AI", "POST", "/api/ai/assistant", """{
  "prompt": "Help me organize my day."
}"""),
                FeatureQuickAction("Smart replies", "POST", "/api/ai/smart-replies", """{
  "chatId": "CHAT_UUID",
  "count": 3
}""")
            )
            "Privacy, Encryption & Platform" -> listOf(
                FeatureQuickAction("Privacy settings", "GET", "/api/privacy"),
                FeatureQuickAction("App preferences", "GET", "/api/preferences"),
                FeatureQuickAction("Encryption status", "GET", "/api/e2ee/status"),
                FeatureQuickAction("Available features", "GET", "/api/features")
            )
            else -> listOf(
                FeatureQuickAction("Server health", "GET", "/api/health"),
                FeatureQuickAction("About FChaT", "GET", "/api/about")
            )
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("QUICK ACCESS", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Spacer(Modifier.weight(1f))
            Text("Live backend actions", color = FChatColors.Faint, fontSize = 9.sp)
        }
        Spacer(Modifier.height(8.dp))
        actions.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp)) {
                pair.forEach { action ->
                    OutlinedButton(
                        onClick = { vm.runFeatureRequest(action.method, action.path, action.body) },
                        enabled = !vm.featureRequestLoading,
                        modifier = Modifier.weight(1f).heightIn(min = 45.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, FChatColors.Border),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(action.label, color = FChatColors.Text, fontSize = 9.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Text(action.method, color = FChatColors.PurpleBright, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StoriesQuickPanel(vm: FChatViewModel) {
    var userId by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF201C32)).border(1.dp, FChatColors.Border, RoundedCornerShape(18.dp)).padding(12.dp)) {
        Text("HIGHLIGHTS & AUDIENCE", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Text("Open a profile's highlights or manage close friends from the route actions below.", color = FChatColors.Muted, fontSize = 9.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 5.dp, bottom = 9.dp))
        OutlinedTextField(
            value = userId,
            onValueChange = { userId = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("User ID for highlights", color = FChatColors.Muted, fontSize = 9.sp) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright, unfocusedBorderColor = FChatColors.Border)
        )
        TextButton(onClick = { if (userId.isNotBlank()) vm.runFeatureRequest("GET", "/api/highlights?userId=${android.net.Uri.encode(userId)}") }) {
            Text("Load this user's highlights", color = FChatColors.PurpleBright, fontSize = 10.sp)
        }
    }
}

@Composable
private fun EndpointRow(endpoint: ApiEndpoint, onClick: () -> Unit) {
    val methodColor = when (endpoint.method) {
        "GET" -> Color(0xFF69D8B1)
        "POST" -> FChatColors.PurpleBright
        "PUT" -> Color(0xFF78B7FF)
        "PATCH" -> Color(0xFFFFC36D)
        else -> Color(0xFFFF91A6)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.035f)).border(1.dp, Color.White.copy(alpha = 0.055f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(55.dp).clip(RoundedCornerShape(7.dp)).background(methodColor.copy(alpha = 0.14f)).padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
            Text(endpoint.method, color = methodColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Text(endpoint.path, color = FChatColors.Text, fontSize = 10.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Outlined.PlayArrow, null, tint = FChatColors.Faint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun FeatureRequestDialog(
    endpoint: ApiEndpoint,
    loading: Boolean,
    onDismiss: () -> Unit,
    onRun: (String, String) -> Unit
) {
    val pathTokens = remember(endpoint) {
        val routeValues = Regex(":([A-Za-z][A-Za-z0-9_]*)|<([^>]+)>")
            .findAll(endpoint.path)
            .map { it.groupValues[1].ifBlank { it.groupValues[2] } }
            .toList()
        val emptyQueryValues = Regex("[?&]([A-Za-z][A-Za-z0-9_]*)=(?=&|$)")
            .findAll(endpoint.path)
            .map { "query:${it.groupValues[1]}" }
            .toList()
        (routeValues + emptyQueryValues).distinct()
    }
    val pathValues = remember(endpoint) { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    var body by remember(endpoint) { mutableStateOf(requestTemplate(endpoint)) }
    val resolvedPath = remember(endpoint, pathValues.toMap()) {
        var result = endpoint.path
        pathTokens.forEach { token ->
            val value = pathValues[token]?.trim().orEmpty()
            val encoded = android.net.Uri.encode(value)
            if (token.startsWith("query:")) {
                val queryKey = token.removePrefix("query:")
                result = result.replace(Regex("([?&])${Regex.escape(queryKey)}=(?=&|$)")) { match -> "${match.groupValues[1]}$queryKey=$encoded" }
            } else {
                result = result.replace(":$token", encoded).replace("<$token>", encoded)
            }
        }
        result
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF211D35),
        title = {
            Column {
                Text("FChaT action", color = FChatColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("${endpoint.method} · ${endpoint.path}", color = FChatColors.PurpleBright, fontSize = 10.sp)
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState())) {
                if (pathTokens.isNotEmpty()) {
                    Text("REQUIRED PATH VALUES", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Spacer(Modifier.height(6.dp))
                    pathTokens.forEach { token ->
                        OutlinedTextField(
                            value = pathValues[token].orEmpty(),
                            onValueChange = { pathValues[token] = it },
                            modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp),
                            label = { Text(token, color = FChatColors.Muted) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = FChatColors.Text,
                                unfocusedTextColor = FChatColors.Text,
                                focusedBorderColor = FChatColors.PurpleBright,
                                unfocusedBorderColor = FChatColors.Border
                            )
                        )
                    }
                }
                Text("REQUEST PATH", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(resolvedPath, color = FChatColors.Muted, fontSize = 9.sp, modifier = Modifier.padding(vertical = 6.dp))
                if (endpoint.method != "GET" && endpoint.method != "DELETE") {
                    Spacer(Modifier.height(7.dp))
                    Text("JSON BODY", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp, max = 230.dp),
                        minLines = 5,
                        maxLines = 12,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = FChatColors.Text,
                            unfocusedTextColor = FChatColors.Text,
                            focusedBorderColor = FChatColors.PurpleBright,
                            unfocusedBorderColor = FChatColors.Border
                        )
                    )
                }
                Text(
                    "This sends the request to your existing FChaT backend using your signed-in session.",
                    color = FChatColors.Faint,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            val missingPathValue = pathTokens.any { pathValues[it].isNullOrBlank() }
            Button(
                onClick = { onRun(resolvedPath, body) },
                enabled = !loading && !missingPathValue && resolvedPath.startsWith("/api/"),
                colors = ButtonDefaults.buttonColors(containerColor = FChatColors.Purple)
            ) {
                if (loading) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Run action", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !loading) { Text("Cancel", color = FChatColors.Muted) }
        }
    )
}

private fun requestTemplate(endpoint: ApiEndpoint): String {
    if (endpoint.method == "GET" || endpoint.method == "DELETE") return ""
    return when (endpoint.path) {
        "/api/chats" -> """{
  "kind": "group",
  "name": "New group",
  "visibility": "private"
}"""
        "/api/chats/direct" -> """{
  "userId": "user-uuid"
}"""
        "/api/stories" -> """{
  "mediaId": "uploaded-photo-or-video-media-id",
  "caption": "A moment to share",
  "audience": "contacts",
  "expiresInSeconds": 86400
}"""
        "/api/posts" -> """{
  "body": "Share an update…",
  "mediaIds": [],
  "visibility": "public"
}"""
        "/api/calls" -> """{
  "chatId": "chat-uuid",
  "kind": "voice",
  "e2ee": true
}"""
        "/api/calls/scheduled" -> """{
  "chatId": "chat-uuid",
  "kind": "voice",
  "title": "Team call",
  "scheduledFor": 0
}"""
        "/api/notes" -> """{
  "title": "New note",
  "body": "Write something…",
  "pinned": false
}"""
        "/api/lists" -> """{
  "title": "My list"
}"""
        "/api/events" -> """{
  "title": "New event",
  "description": "",
  "location": "",
  "startsAt": 0,
  "endsAt": 0
}"""
        "/api/business/auto-replies" -> """{
  "keyword": "hello",
  "reply": "Thanks for reaching out!"
}"""
        "/api/business/labels" -> """{
  "name": "VIP",
  "color": "#A77BFF"
}"""
        "/api/bots" -> """{
  "name": "Helper bot",
  "username": "helper_bot",
  "description": "A helpful FChaT bot",
  "commands": []
}"""
        "/api/ai/assistant" -> """{
  "prompt": "Summarize what I need to do today."
}"""
        "/api/chats/:id/polls" -> """{
  "question": "Where should we meet?",
  "options": ["Cafe", "Park"],
  "anonymous": true,
  "quiz": false,
  "multipleChoice": false
}"""
        "/api/messages/:id/reactions" -> """{
  "emoji": "❤️"
}"""
        "/api/messages/:id" -> """{
  "body": "Updated message text"
}"""
        "/api/contacts" -> """{
  "email": "person@example.com"
}"""
        "/api/chats/:id/messages" -> """{
  "body": "Hello from FChaT",
  "clientId": "replace-with-unique-id"
}"""
        "/api/profile" -> """{
  "bio": "A little about me",
  "emojiStatus": "✨"
}"""
        "/api/settings" -> """{
  "discoverable": true,
  "dmPolicy": "everyone"
}"""
        "/api/chats/:id/archive" -> """{
  "archived": true
}"""
        "/api/chats/:id/pin" -> """{
  "pinned": true
}"""
        "/api/chats/:id/notifications" -> """{
  "level": "all"
}"""
        "/api/chats/:id/mute" -> """{
  "muted": true
}"""
        "/api/chats/:id/unread" -> """{
  "messageId": "message-uuid"
}"""
        "/api/chats/:id/members" -> """{
  "userId": "user-uuid"
}"""
        "/api/chats/:id/members/:userId" -> """{
  "role": "admin"
}"""
        "/api/chats/:id/invites" -> """{
  "expiresInSeconds": 86400,
  "maxUses": 100,
  "requiresApproval": false
}"""
        "/api/chats/:id/join-requests/:requestId" -> """{
  "approve": true
}"""
        "/api/chats/:id/topics" -> """{
  "name": "General",
  "iconColor": "#A77BFF"
}"""
        "/api/chats/:id/settings" -> """{
  "description": "A place to talk",
  "slowModeSeconds": 0,
  "joinApproval": false,
  "isForum": false,
  "autoDeleteSeconds": 0
}"""
        "/api/chats/:id/filters" -> """{
  "keyword": "spam",
  "action": "delete"
}"""
        "/api/polls/:id/vote" -> """{
  "optionIds": ["option-uuid"]
}"""
        "/api/messages/bulk-delete" -> """{
  "messageIds": ["message-uuid"]
}"""
        "/api/messages/bulk-forward" -> """{
  "messageIds": ["message-uuid"],
  "toChatIds": ["chat-uuid"]
}"""
        "/api/folders" -> """{
  "name": "Work",
  "icon": "💼",
  "includeRule": {"kind": ["group"]},
  "excludeRule": {}
}"""
        "/api/stories/:id/reactions" -> """{
  "emoji": "❤️"
}"""
        "/api/stories/:id/reply" -> """{
  "body": "Nice story!"
}"""
        "/api/close-friends" -> """{
  "userIds": ["user-uuid"]
}"""
        "/api/privacy" -> """{
  "lastSeen": "contacts",
  "profilePhoto": "everyone",
  "readReceipts": true,
  "typingIndicator": true
}"""
        "/api/privacy/private-mode" -> """{
  "enabled": true
}"""
        "/api/e2ee/keys" -> """{
  "publicKey": "base64-public-key",
  "algorithm": "x25519-aes256-gcm"
}"""
        "/api/ai/translate" -> """{
  "text": "Hello",
  "targetLanguage": "de"
}"""
        "/api/push/tokens" -> """{
  "token": "fcm-registration-token",
  "platform": "android",
  "deviceId": "android-device"
}"""
        else -> "{}"
    }
}

private fun featureIcon(title: String) = when {
    title.contains("Account") -> Icons.Outlined.AccountCircle
    title.contains("Chats") -> Icons.Outlined.Forum
    title.contains("People") -> Icons.Outlined.PeopleAlt
    title.contains("Media") -> Icons.Outlined.PermMedia
    title.contains("Organization") -> Icons.Outlined.FolderCopy
    title.contains("Stories") -> Icons.Outlined.AutoAwesomeMotion
    title.contains("Social") -> Icons.Outlined.DynamicFeed
    title.contains("Calls") -> Icons.Outlined.Call
    title.contains("Notes") -> Icons.Outlined.Checklist
    title.contains("Business") -> Icons.Outlined.Storefront
    title.contains("Bots") -> Icons.Outlined.SmartToy
    title.contains("AI") -> Icons.Outlined.AutoAwesome
    title.contains("Privacy") -> Icons.Outlined.Shield
    else -> Icons.Outlined.SettingsSuggest
}


@Composable
private fun SocialFeedPanel(vm: FChatViewModel) {
    var composer by remember { mutableStateOf("") }
    var selectedPost by remember { mutableStateOf<SocialPost?>(null) }
    var comment by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp)) {
        Text("YOUR FEED", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
        Spacer(Modifier.height(7.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF211D35)).border(1.dp, FChatColors.Border, RoundedCornerShape(18.dp)).padding(11.dp)) {
            OutlinedTextField(
                value = composer, onValueChange = { composer = it.take(4000) }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("What's happening?", color = FChatColors.Faint, fontSize = 11.sp) },
                minLines = 2, maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright, unfocusedBorderColor = FChatColors.Border)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(onClick = { vm.createSocialPost(composer); composer = "" }, enabled = composer.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = FChatColors.Purple)) { Text("Publish", color = Color.White, fontSize = 11.sp) }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (vm.socialPosts.isEmpty()) {
            Text("No posts yet. Follow people or explore public posts to build your feed.", color = FChatColors.Muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
        }
        vm.socialPosts.take(5).forEach { post ->
            SocialPostCard(post, onLike = { vm.togglePostLike(post) }, onComment = { selectedPost = post })
            Spacer(Modifier.height(8.dp))
        }
        TextButton(onClick = { vm.loadSocialFeed() }) { Text("Refresh feed", color = FChatColors.PurpleBright, fontSize = 10.sp) }
    }
    selectedPost?.let { post ->
        AlertDialog(
            onDismissRequest = { selectedPost = null; comment = "" },
            containerColor = Color(0xFF211D35),
            title = { Text("Comments", color = FChatColors.Text) },
            text = {
                Column {
                    Text("${post.commentsCount} comments on ${post.authorName ?: "this post"}'s update.", color = FChatColors.Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = comment, onValueChange = { comment = it.take(1000) }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Write a comment…") }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text))
                }
            },
            confirmButton = { TextButton(onClick = { vm.addPostComment(post, comment); selectedPost = null; comment = "" }) { Text("Send", color = FChatColors.PurpleBright) } },
            dismissButton = { TextButton(onClick = { selectedPost = null; comment = "" }) { Text("Close", color = FChatColors.Muted) } }
        )
    }
}

@Composable
private fun SocialPostCard(post: SocialPost, onLike: () -> Unit, onComment: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF201C32)).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(Brush.linearGradient(listOf(FChatColors.PurpleBright, Color(0xFF3C2A67)))), contentAlignment = Alignment.Center) {
                Text(post.authorName?.firstOrNull()?.uppercase() ?: "F", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(post.authorName ?: "FChaT member", color = FChatColors.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(post.authorUsername?.let { "@$it" } ?: "FChaT", color = FChatColors.Faint, fontSize = 9.sp)
            }
            Text(post.visibility ?: "public", color = FChatColors.Faint, fontSize = 8.sp)
        }
        if (!post.body.isNullOrBlank()) Text(post.body.orEmpty(), color = FChatColors.Text, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 11.dp, bottom = 9.dp))
        post.media.firstOrNull()?.url?.let { mediaUrl -> FChatImage(mediaUrl, contentDescription = "Post media", modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(12.dp))) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            TextButton(onClick = onLike, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(if (post.liked) "♥ ${post.likesCount}" else "♡ ${post.likesCount}", color = if (post.liked) Color(0xFFFF8FA8) else FChatColors.Muted, fontSize = 10.sp) }
            TextButton(onClick = onComment, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Comments ${post.commentsCount}", color = FChatColors.Muted, fontSize = 10.sp) }
            Spacer(Modifier.weight(1f))
            Text("${post.repostsCount} reposts", color = FChatColors.Faint, fontSize = 9.sp)
        }
    }
}


@Composable
private fun DiscoverPublicChatsPanel(vm: FChatViewModel) {
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF201C32)).border(1.dp, FChatColors.Border, RoundedCornerShape(18.dp)).padding(11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("DISCOVER PUBLIC COMMUNITIES", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.15.sp)
                Text("Find groups and channels to join.", color = FChatColors.Muted, fontSize = 9.sp)
            }
            TextButton(onClick = { expanded = !expanded; if (expanded) vm.searchDiscover() }) {
                Text(if (expanded) "Hide" else "Explore", color = FChatColors.PurpleBright, fontSize = 10.sp)
            }
        }
        if (expanded) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Search communities", fontSize = 10.sp, color = FChatColors.Faint) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright, unfocusedBorderColor = FChatColors.Border)
                )
                IconButton(onClick = { vm.searchDiscover(query) }) { Icon(Icons.Outlined.Search, "Search communities", tint = FChatColors.PurpleBright) }
            }
            vm.discoverItems.take(8).forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF6D4BBC).copy(alpha = 0.26f)), contentAlignment = Alignment.Center) {
                        Icon(if (item.kind == "channel") Icons.Outlined.Campaign else Icons.Outlined.Groups, null, tint = FChatColors.Lavender, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.name, color = FChatColors.Text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        Text("${item.memberCount} members · ${item.kind}", color = FChatColors.Muted, fontSize = 8.sp)
                    }
                    if (item.joined) Text("Joined", color = FChatColors.Green, fontSize = 9.sp)
                    else TextButton(onClick = { vm.joinDiscover(item) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)) { Text("Join", color = FChatColors.PurpleBright, fontSize = 10.sp) }
                }
            }
            if (vm.discoverItems.isEmpty()) Text("No public communities found yet.", color = FChatColors.Faint, fontSize = 9.sp, modifier = Modifier.padding(vertical = 6.dp))
        }
    }
}
