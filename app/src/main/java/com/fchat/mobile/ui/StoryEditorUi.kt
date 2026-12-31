package com.fchat.mobile.ui

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.R
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.Story
import com.fchat.mobile.data.createStory
import com.fchat.mobile.data.uploadMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private data class StoryDraft(
    val id: String,
    val bytes: ByteArray,
    val mimeType: String,
    val fileName: String,
    val isVideo: Boolean,
    val durationMs: Long,
    val caption: String = "",
)

private suspend fun readDraft(context: android.content.Context, uri: Uri): StoryDraft? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val isVideo = mime.startsWith("video/")
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
        if (bytes.isEmpty()) return@withContext null
        var duration = 0L
        if (isVideo) {
            val tmp = File(context.cacheDir, "story_${UUID.randomUUID()}.tmp")
            runCatching {
                tmp.writeBytes(bytes)
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(tmp.absolutePath)
                duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                retriever.release()
            }
            tmp.delete()
            if (duration <= 0L) duration = 1000L
        }
        StoryDraft(
            id = UUID.randomUUID().toString(),
            bytes = bytes,
            mimeType = mime,
            fileName = if (isVideo) "story.mp4" else "story.jpg",
            isVideo = isVideo,
            durationMs = duration,
        )
    } catch (_: Exception) {
        null
    }
}

/** Full story editor: multiple photos/videos, captions, audience and real upload. */
@Composable
internal fun StoryEditorScreen(
    token: String,
    t: ChatStrings,
    font: FontFamily,
    onDismiss: () -> Unit,
    onPosted: (Story) -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var slides by remember { mutableStateOf(listOf<StoryDraft>()) }
    var sharedCaption by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("contacts") }
    var posting by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }

    fun addUri(uri: Uri?) {
        if (uri == null) return
        reading = true
        scope.launch {
            val draft = readDraft(context, uri)
            reading = false
            if (draft == null) {
                onToast(t.uploadFailed)
            } else if (slides.size >= 10) {
                onToast(t.storyEmpty)
            } else {
                slides = slides + draft
            }
        }
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> addUri(uri) }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> addUri(uri) }

    fun post() {
        if (posting) return
        if (slides.isEmpty()) {
            onToast(t.storyEmpty)
            return
        }
        posting = true
        scope.launch {
            try {
                val ids = mutableListOf<String>()
                for (slide in slides) {
                    val kind = if (slide.isVideo) "video" else "photo"
                    val id = FcApi.uploadMedia(
                        token = token,
                        kind = kind,
                        bytes = slide.bytes,
                        mimeType = slide.mimeType,
                        fileName = slide.fileName,
                        durationMs = if (slide.isVideo) slide.durationMs else null,
                    )
                    ids.add(id)
                }
                val caption = slides.map { it.caption.trim() }.filter { it.isNotBlank() }.joinToString("\n")
                    .ifBlank { sharedCaption.trim() }
                val story = FcApi.createStory(token, ids, caption, audience, expiresInSeconds = 86400L)
                posting = false
                onToast(t.storyPosted)
                onPosted(story)
            } catch (e: FcException) {
                posting = false
                onToast(if (e.status == 401) t.sessionExpired else e.serverMessage.ifBlank { t.uploadFailed })
            } catch (e: Exception) {
                posting = false
                onToast(t.uploadFailed)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF070B19))) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ConversationIconButton(R.drawable.ic_close, ChatColors.Text, 19.dp, onClick = { if (!posting) onDismiss() })
                Text(
                    text = t.storyEditorTitle,
                    color = ChatColors.Text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = font,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF9A5CFF), Color(0xFF5B6BFF))))
                        .clickable(enabled = !posting && slides.isNotEmpty()) { post() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (posting) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ChatSpinner(color = Color.White, size = 15.dp)
                            Text(text = t.storyPosting, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                        }
                    } else {
                        Text(text = t.storyPost, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                    }
                }
            }

            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                if (slides.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xCC11162E))
                            .border(1.dp, Color(0x339B7BFF), RoundedCornerShape(22.dp))
                            .clickable(enabled = !reading) { pickPhoto.launch("image/*") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (reading) {
                                ChatSpinner(color = ChatColors.Accent, size = 26.dp)
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.ic_camera),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(ChatColors.Accent),
                                    modifier = Modifier.size(38.dp),
                                )
                                Text(text = t.storyPickMedia, color = ChatColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = font)
                            }
                        }
                    }
                } else {
                    slides.forEachIndexed { index, slide ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xCC11162E))
                                .border(1.dp, Color(0x269B7BFF), RoundedCornerShape(20.dp))
                                .padding(8.dp),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF0B0F22)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (slide.isVideo) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Image(
                                            painter = painterResource(R.drawable.ic_play),
                                            contentDescription = null,
                                            colorFilter = ColorFilter.tint(Color.White),
                                            modifier = Modifier.size(46.dp),
                                        )
                                        Text(text = "${slide.durationMs / 1000}s", color = ChatColors.Preview, fontSize = 11.5.sp, fontFamily = font)
                                    }
                                } else {
                                    val bitmap = remember(slide.id) {
                                        runCatching {
                                            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                            BitmapFactory.decodeByteArray(slide.bytes, 0, slide.bytes.size, opts)?.asImageBitmap()
                                        }.getOrNull()
                                    }
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x99000000))
                                        .clickable(enabled = !posting) {
                                            slides = slides.filterIndexed { i, _ -> i != index }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = t.delete,
                                        colorFilter = ColorFilter.tint(Color.White),
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xCC0E1226))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                if (slide.caption.isEmpty()) {
                                    Text(text = t.storyCaptionHint, color = ChatColors.Faint, fontSize = 13.sp, fontFamily = font)
                                }
                                BasicTextField(
                                    value = slide.caption,
                                    onValueChange = { next ->
                                        slides = slides.mapIndexed { i, old ->
                                            if (i == index) old.copy(caption = next.take(1000)) else old
                                        }
                                    },
                                    textStyle = TextStyle(color = ChatColors.Text, fontSize = 13.sp, fontFamily = LocalTextStyle.current.fontFamily),
                                    cursorBrush = SolidColor(ChatColors.Accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    if (slides.size < 10) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SmallAction(R.drawable.ic_camera, t.storyPickMedia, Modifier.weight(1f)) { pickPhoto.launch("image/*") }
                            SmallAction(R.drawable.ic_video, t.attachVideo, Modifier.weight(1f)) { pickVideo.launch("video/*") }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xCC11162E))
                        .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    if (sharedCaption.isEmpty()) {
                        Text(text = t.storyCaptionHint, color = ChatColors.Faint, fontSize = 13.sp, fontFamily = font)
                    }
                    BasicTextField(
                        value = sharedCaption,
                        onValueChange = { sharedCaption = it.take(500) },
                        textStyle = TextStyle(color = ChatColors.Text, fontSize = 13.sp, fontFamily = LocalTextStyle.current.fontFamily),
                        cursorBrush = SolidColor(ChatColors.Accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(text = t.storyAudience, color = ChatColors.Preview, fontSize = 12.sp, fontFamily = font)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(label = t.audienceContacts, selected = audience == "contacts", onClick = { audience = "contacts" })
                    ChoiceChip(label = t.audienceClose, selected = audience == "close_friends", onClick = { audience = "close_friends" })
                    ChoiceChip(label = t.audiencePublic, selected = audience == "public", onClick = { audience = "public" })
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xCC11162E))
                        .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(14.dp))
                        .clickable { onToast(t.storyMusicNote) }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_music),
                        contentDescription = t.storyMusic,
                        colorFilter = ColorFilter.tint(ChatColors.Accent),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(text = t.storyMusic, color = ChatColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, fontFamily = font, modifier = Modifier.weight(1f))
                    Text(text = "24h", color = ChatColors.Faint, fontSize = 11.5.sp, fontFamily = font)
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

@Composable
private fun SmallAction(iconRes: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xCC161331))
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = label,
            colorFilter = ColorFilter.tint(ChatColors.Accent),
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(text = label, color = ChatColors.Text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, fontFamily = label.let { LocalTextStyle.current.fontFamily }, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
