package com.fchat.mobile.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.FChatImageLoader
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.MediaDownloader
import com.fchat.mobile.data.Story
import com.fchat.mobile.data.StoryViewer
import com.fchat.mobile.data.createStory
import com.fchat.mobile.data.deleteStory
import com.fchat.mobile.data.fetchStoryViewers
import com.fchat.mobile.data.reactStoryFull
import com.fchat.mobile.data.replyStory
import com.fchat.mobile.data.uploadMedia
import com.fchat.mobile.data.viewStory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TgStoryViewerDialog(
    token: String,
    initialStory: Story,
    allStories: List<Story>,
    onDismiss: () -> Unit,
    onStoriesChanged: () -> Unit,
    onToast: (String) -> Unit,
) {
    val font = LocalTgFont.current
    val tg = LocalTg.current
    val context = LocalContext.current
    val imageLoader = remember { FChatImageLoader.get(context) }
    val scope = rememberCoroutineScope()

    var storyIndex by remember(initialStory.id) {
        mutableIntStateOf(allStories.indexOfFirst { it.id == initialStory.id }.coerceAtLeast(0))
    }
    val story = allStories.getOrNull(storyIndex) ?: initialStory
    var slideIndex by remember(story.id) { mutableIntStateOf(0) }
    var replyText by remember { mutableStateOf("") }
    var viewers by remember { mutableStateOf<List<StoryViewer>?>(null) }

    val slides = story.items.ifEmpty { emptyList() }
    val currentSlide = slides.getOrNull(slideIndex)

    LaunchedEffect(story.id) {
        runCatching { FcApi.viewStory(token, story.id) }
    }

    LaunchedEffect(story.id, slideIndex) {
        delay(6000)
        if (slideIndex + 1 < slides.size) slideIndex += 1
        else if (storyIndex + 1 < allStories.size) storyIndex += 1
        else onDismiss()
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black).imePadding()) {
            val mediaUrl = currentSlide?.media?.url
            if (!mediaUrl.isNullOrBlank()) {
                AsyncImage(
                    model = MediaDownloader.absolute(mediaUrl),
                    imageLoader = imageLoader,
                    contentDescription = story.caption,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(story.caption.ifBlank { "Story" }, color = Color.White, fontSize = 20.sp, fontFamily = font)
                }
            }

            // Left/Right tap navigation zones
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxSize().clickable {
                    if (slideIndex > 0) slideIndex -= 1
                    else if (storyIndex > 0) storyIndex -= 1
                })
                Box(modifier = Modifier.weight(1f).fillMaxSize().clickable {
                    if (slideIndex + 1 < slides.size) slideIndex += 1
                    else if (storyIndex + 1 < allStories.size) storyIndex += 1
                    else onDismiss()
                })
            }

            // Top progress + author bar
            Column(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(slides.size.coerceAtLeast(1)) { idx ->
                        Box(modifier = Modifier.weight(1f).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(if (idx <= slideIndex) Color.White else Color(0x55FFFFFF)))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TgAvatar(story.userId, story.displayName ?: "User", story.avatarUrl, size = 38.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(story.displayName ?: "User", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                        Text(formatTgTime(story.createdAt), color = Color(0xCCFFFFFF), fontSize = 12.sp, fontFamily = font)
                    }
                    if (story.mine) {
                        IconButton(onClick = {
                            scope.launch {
                                runCatching { FcApi.deleteStory(token, story.id) }
                                    .onSuccess { onStoriesChanged(); onDismiss() }
                                    .onFailure { onToast(it.message ?: "Delete failed") }
                            }
                        }) {
                            Image(painter = painterResource(R.drawable.ic_trash), contentDescription = "Delete", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(21.dp))
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Image(painter = painterResource(R.drawable.ic_close), contentDescription = "Close", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(22.dp))
                    }
                }
            }

            // Bottom caption + reply / viewers bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0x66000000))
                    .navigationBarsPadding()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val cap = currentSlide?.caption?.ifBlank { story.caption } ?: story.caption
                if (cap.isNotBlank()) Text(cap, color = Color.White, fontSize = 14.5.sp, fontFamily = font)

                if (story.mine) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.clickable {
                            scope.launch { runCatching { viewers = FcApi.fetchStoryViewers(token, story.id) } }
                        }.padding(vertical = 6.dp),
                    ) {
                        Image(painter = painterResource(R.drawable.ic_eye), contentDescription = "Viewers", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(18.dp))
                        Text("${story.viewsCount} views • Tap to see viewers", color = Color.White, fontSize = 13.5.sp, fontFamily = font)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("❤️", "👍", "😂", "🔥", "😮", "🎉").forEach { emoji ->
                            Text(
                                text = emoji,
                                fontSize = 22.sp,
                                modifier = Modifier.clip(CircleShape).clickable {
                                    scope.launch {
                                        runCatching { FcApi.reactStoryFull(token, story.id, emoji) }
                                            .onSuccess { onToast("Reacted $emoji") }
                                    }
                                }.padding(4.dp),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0x44FFFFFF))
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (replyText.isEmpty()) Text("Reply to story...", color = Color(0xCCFFFFFF), fontSize = 14.sp, fontFamily = font)
                            BasicTextField(
                                value = replyText,
                                onValueChange = { replyText = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontFamily = font),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(tg.accent).clickable {
                                val t = replyText.trim()
                                if (t.isNotEmpty()) {
                                    replyText = ""
                                    scope.launch {
                                        runCatching { FcApi.replyStory(token, story.id, t) }
                                            .onSuccess { onToast("Reply sent") }
                                            .onFailure { onToast(it.message ?: "Failed") }
                                    }
                                }
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(painter = painterResource(R.drawable.ic_send), contentDescription = "Send", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    viewers?.let { list ->
        AlertDialog(
            onDismissRequest = { viewers = null },
            containerColor = tg.surface,
            title = { Text("Viewers (${list.size})", color = tg.text, fontFamily = font) },
            text = {
                if (list.isEmpty()) Text("No views yet.", color = tg.textSecondary, fontFamily = font)
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.forEach { v ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(v.displayName, color = tg.text, fontSize = 14.sp, fontFamily = font, modifier = Modifier.weight(1f))
                            Text(formatTgTime(v.viewedAt), color = tg.textSecondary, fontSize = 12.sp, fontFamily = font)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewers = null }) { Text("Close", color = tg.accent, fontFamily = font) } },
        )
    }
}

@Composable
fun TgStoryComposerDialog(
    token: String,
    onDismiss: () -> Unit,
    onCreated: () -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var caption by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("contacts") }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        pickedUri = uri
    }

    LaunchedEffect(Unit) {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = tg.surface,
        title = { Text("New Story", color = tg.text, fontFamily = font, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tg.chipBg)
                        .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (pickedUri != null) {
                        AsyncImage(model = pickedUri, contentDescription = "Story photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Text("Tap to pick a photo", color = tg.textSecondary, fontFamily = font)
                    }
                }
                TgOutlinedField(caption, { caption = it }, "Caption", "What's happening?")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("contacts" to "Contacts", "public" to "Public", "close_friends" to "Close").forEach { (id, label) ->
                        val sel = audience == id
                        Text(
                            text = label,
                            color = if (sel) Color.White else tg.text,
                            fontSize = 12.5.sp,
                            fontFamily = font,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (sel) tg.accent else tg.chipBg)
                                .clickable { audience = id }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = pickedUri != null && !busy, onClick = {
                val uri = pickedUri ?: return@TextButton
                busy = true
                scope.launch {
                    try {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                        val mediaId = FcApi.uploadMedia(token, "photo", bytes, mime, "story.jpg")
                        FcApi.createStory(token, listOf(mediaId), caption.trim(), audience)
                        onToast("Story published")
                        onCreated()
                    } catch (e: Exception) {
                        onToast(e.message ?: "Failed to post story")
                    } finally {
                        busy = false
                    }
                }
            }) {
                if (busy) CircularProgressIndicator(color = tg.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                else Text("Post Story", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
    )
}
