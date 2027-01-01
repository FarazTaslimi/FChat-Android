package com.fchat.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.FChatImageLoader
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.MediaDownloader
import com.fchat.mobile.data.PostCommentItem
import com.fchat.mobile.data.PostItem
import com.fchat.mobile.data.SuggestedUser
import com.fchat.mobile.data.TrendingTopic
import com.fchat.mobile.data.addPostComment
import com.fchat.mobile.data.createPost
import com.fchat.mobile.data.deletePost
import com.fchat.mobile.data.fetchFeed
import com.fchat.mobile.data.fetchPostComments
import com.fchat.mobile.data.fetchSuggestedUsers
import com.fchat.mobile.data.fetchTrending
import com.fchat.mobile.data.repostPost
import com.fchat.mobile.data.toggleFollow
import com.fchat.mobile.data.togglePostLike
import kotlinx.coroutines.launch

@Composable
fun TgSocialScreen(
    token: String,
    me: FcUser?,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val context = LocalContext.current
    val imageLoader = remember { FChatImageLoader.get(context) }
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf("discover") } // "following" | "discover" | "trending"
    var posts by remember { mutableStateOf<List<PostItem>>(emptyList()) }
    var trending by remember { mutableStateOf<List<TrendingTopic>>(emptyList()) }
    var suggested by remember { mutableStateOf<List<SuggestedUser>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var showNewPost by remember { mutableStateOf(false) }
    var commentPost by remember { mutableStateOf<PostItem?>(null) }

    BackHandler { onBack() }

    suspend fun load() {
        loading = true
        try {
            if (tab == "trending") {
                trending = runCatching { FcApi.fetchTrending(token) }.getOrDefault(emptyList())
                suggested = runCatching { FcApi.fetchSuggestedUsers(token) }.getOrDefault(emptyList())
            } else {
                posts = runCatching { FcApi.fetchFeed(token, discover = tab == "discover") }.getOrDefault(emptyList())
            }
        } finally {
            loading = false
        }
    }

    LaunchedEffect(tab) { load() }

    Box(modifier = Modifier.fillMaxSize().background(tg.bgGrouped)) {
        Column(modifier = Modifier.fillMaxSize()) {
            TgTopBar(title = "Social Feed", onNavClick = onBack)
            Row(
                modifier = Modifier.fillMaxWidth().background(tg.headerBg).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                listOf("discover" to "Discover", "following" to "Following", "trending" to "Trending").forEach { (id, label) ->
                    val sel = tab == id
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { tab = id }.padding(horizontal = 8.dp)) {
                        Spacer(Modifier.height(10.dp))
                        Text(label, color = if (sel) Color.White else Color(0xCCDAE8F5), fontSize = 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, fontFamily = font)
                        Spacer(Modifier.height(9.dp))
                        Box(modifier = Modifier.width(if (sel) 36.dp else 0.dp).height(3.dp).background(if (sel) tg.tabIndicator else Color.Transparent))
                    }
                }
            }

            if (loading) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = tg.accent)
                }
            } else if (tab == "trending") {
                LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding()) {
                    item { SectionHeader("Trending Topics") }
                    if (trending.isEmpty()) item { Text("No trending topics yet.", color = tg.textSecondary, modifier = Modifier.padding(20.dp), fontFamily = font) }
                    else item {
                        Row(modifier = Modifier.fillMaxWidth().background(tg.surface).horizontalScroll(rememberScrollState()).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            trending.forEach { t ->
                                Text("#${t.tag} (${t.count})", color = tg.accent, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, fontFamily = font, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(tg.accentSoft).padding(horizontal = 12.dp, vertical = 7.dp))
                            }
                        }
                    }
                    item { SectionHeader("Suggested People") }
                    items(suggested, key = { it.id }) { u ->
                        Row(
                            modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TgAvatar(u.id, u.displayName, u.avatarUrl, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.displayName, color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                Text(u.username?.let { "@$it" } ?: "", color = tg.textSecondary, fontSize = 13.sp, fontFamily = font)
                            }
                            Text(
                                text = if (u.isFollowing) "Following" else "Follow",
                                color = if (u.isFollowing) tg.textSecondary else Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = font,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (u.isFollowing) tg.chipBg else tg.accent)
                                    .clickable {
                                        scope.launch {
                                            runCatching { FcApi.toggleFollow(token, u.id, !u.isFollowing) }
                                                .onSuccess { load() }
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                        HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (posts.isEmpty()) {
                        item { Text("No posts yet. Tap + to share your first post!", color = tg.textSecondary, modifier = Modifier.padding(28.dp), fontFamily = font) }
                    }
                    items(posts, key = { it.id }) { post ->
                        Column(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TgAvatar(post.userId, post.authorName, post.authorAvatarUrl, size = 42.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(post.authorName, color = tg.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                    Text((post.authorUsername?.let { "@$it • " } ?: "") + formatTgTime(post.createdAt), color = tg.textSecondary, fontSize = 12.sp, fontFamily = font)
                                }
                                if (post.userId == me?.id) {
                                    Text("Delete", color = tg.danger, fontSize = 12.5.sp, modifier = Modifier.clickable {
                                        scope.launch { runCatching { FcApi.deletePost(token, post.id) }.onSuccess { posts = posts.filterNot { it.id == post.id } } }
                                    }.padding(6.dp))
                                }
                            }
                            if (post.body.isNotBlank()) Text(post.body, color = tg.text, fontSize = 15.sp, lineHeight = 21.sp, fontFamily = font)
                            post.mediaUrls.firstOrNull()?.let { url ->
                                AsyncImage(
                                    model = MediaDownloader.absolute(url),
                                    imageLoader = imageLoader,
                                    contentDescription = "Post media",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1.4f).clip(RoundedCornerShape(10.dp)),
                                )
                            }
                            HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
                            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.clickable {
                                    scope.launch {
                                        runCatching { FcApi.togglePostLike(token, post.id) }
                                            .onSuccess { (liked, count) ->
                                                posts = posts.map { if (it.id == post.id) it.copy(liked = liked, likesCount = count) else it }
                                            }
                                    }
                                }.padding(vertical = 4.dp)) {
                                    Image(painter = painterResource(if (post.liked) R.drawable.ic_heart_fill else R.drawable.ic_heart), contentDescription = "Like", colorFilter = ColorFilter.tint(if (post.liked) tg.danger else tg.textSecondary), modifier = Modifier.size(19.dp))
                                    Text(post.likesCount.toString(), color = tg.textSecondary, fontSize = 13.sp, fontFamily = font)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.clickable { commentPost = post }.padding(vertical = 4.dp)) {
                                    Image(painter = painterResource(R.drawable.ic_chat_bubble), contentDescription = "Comments", colorFilter = ColorFilter.tint(tg.textSecondary), modifier = Modifier.size(18.dp))
                                    Text(post.commentsCount.toString(), color = tg.textSecondary, fontSize = 13.sp, fontFamily = font)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.clickable {
                                    scope.launch {
                                        runCatching { FcApi.repostPost(token, post.id) }
                                            .onSuccess { onToast("Reposted!"); load() }
                                    }
                                }.padding(vertical = 4.dp)) {
                                    Image(painter = painterResource(R.drawable.ic_forward), contentDescription = "Repost", colorFilter = ColorFilter.tint(tg.textSecondary), modifier = Modifier.size(18.dp))
                                    Text(post.repostsCount.toString(), color = tg.textSecondary, fontSize = 13.sp, fontFamily = font)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewPost = true },
            containerColor = tg.fabBg,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(18.dp).size(54.dp),
        ) {
            Image(painter = painterResource(R.drawable.ic_plus), contentDescription = "New post", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(24.dp))
        }
    }

    if (showNewPost) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPost = false },
            containerColor = tg.surface,
            title = { Text("New Post", color = tg.text, fontFamily = font) },
            text = { TgOutlinedField(text, { text = it }, "Share something", "Write your post...", singleLine = false) },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = {
                    val body = text.trim()
                    showNewPost = false
                    scope.launch {
                        runCatching { FcApi.createPost(token, body) }
                            .onSuccess { posts = listOf(it) + posts; onToast("Posted") }
                            .onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Publish", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showNewPost = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }

    commentPost?.let { post ->
        var list by remember { mutableStateOf<List<PostCommentItem>>(emptyList()) }
        var text by remember { mutableStateOf("") }
        LaunchedEffect(post.id) { runCatching { list = FcApi.fetchPostComments(token, post.id) } }
        AlertDialog(
            onDismissRequest = { commentPost = null },
            containerColor = tg.surface,
            title = { Text("Comments", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.takeLast(10).forEach { c ->
                        Column {
                            Text(c.authorName, color = tg.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                            Text(c.body, color = tg.text, fontSize = 13.5.sp, fontFamily = font)
                        }
                    }
                    TgOutlinedField(text, { text = it }, "Add comment", "Write a reply...")
                }
            },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = {
                    val body = text.trim()
                    text = ""
                    scope.launch {
                        runCatching { FcApi.addPostComment(token, post.id, body) }
                            .onSuccess { list = list + it; load() }
                    }
                }) { Text("Send", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { commentPost = null }) { Text("Close", color = tg.textSecondary, fontFamily = font) } },
        )
    }
}
