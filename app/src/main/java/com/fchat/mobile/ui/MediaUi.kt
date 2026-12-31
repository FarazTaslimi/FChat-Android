package com.fchat.mobile.ui

import android.media.MediaPlayer
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.ChatMessage
import com.fchat.mobile.data.MediaDownloader
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun mediaClock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(total / 60, total % 60)
}

/** Full-screen viewer for a photo, video, voice, audio or document message. */
@Composable
internal fun MediaViewer(
    message: ChatMessage,
    mine: Boolean,
    chatName: String,
    t: ChatStrings,
    font: FontFamily,
    onDismiss: () -> Unit,
    onEditCaption: (String) -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val media = message.media
    val kind = message.kind
    var editingCaption by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val rawUrl = media?.url
    val url = if (rawUrl.isNullOrBlank()) null else MediaDownloader.absolute(rawUrl)
    val caption = message.body
    val fileLabel = media?.fileName?.takeIf { it.isNotBlank() } ?: when (kind) {
        "photo" -> "photo.jpg"
        "video", "video_note" -> "video.mp4"
        "voice" -> "voice.m4a"
        "audio" -> "audio.mp3"
        else -> "file"
    }
    val mime = media?.mimeType ?: when (kind) {
        "photo" -> "image/jpeg"
        "video", "video_note" -> "video/mp4"
        "voice", "audio" -> "audio/mp4"
        else -> "application/octet-stream"
    }

    fun save() {
        if (url == null || saving) return
        saving = true
        Thread {
            val bytes = MediaDownloader.fetch(url)
            val saved = if (bytes != null) MediaDownloader.save(context, bytes, fileLabel, mime) else null
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                saving = false
                onToast(if (saved != null) t.saved else t.saveFailed)
            }
        }.start()
    }

    Box(Modifier.fillMaxSize().background(Color(0xF5050712))) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ConversationIconButton(R.drawable.ic_close, Color.White, 20.dp, onClick = onDismiss)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = message.senderName,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = font,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = chatName,
                        color = ChatColors.Preview,
                        fontSize = 11.5.sp,
                        fontFamily = font,
                        maxLines = 1,
                    )
                }
                if (mine && kind != "poll" && !message.id.startsWith("local-")) {
                    ConversationIconButton(R.drawable.ic_edit, Color.White, 19.dp, onClick = { editingCaption = true })
                }
                ConversationIconButton(R.drawable.ic_download, Color.White, 20.dp, onClick = { save() })
            }

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    url == null || media?.expired == true -> Text(
                        text = t.fileExpired,
                        color = ChatColors.Faint,
                        fontSize = 14.sp,
                        fontFamily = font,
                    )

                    kind == "photo" || kind == "sticker" -> AsyncImage(
                        model = url,
                        contentDescription = caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                    )

                    kind == "video" || kind == "video_note" -> AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoPath(url)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    start()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                    )

                    kind == "voice" || kind == "audio" -> AudioPlayer(
                        url = url,
                        durationHint = media?.durationMs ?: 0L,
                        font = font,
                    )

                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF8F5BFF), Color(0xFF4E54FF)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_document),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(42.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = fileLabel,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = font,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        GlassButton(text = t.save, primary = true, enabled = !saving, busy = saving, onClick = { save() })
                    }
                }
            }

            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (caption.isNotBlank()) {
                    Text(
                        text = caption,
                        color = Color.White,
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                        fontFamily = font,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = SimpleDateFormat("h:mm a", Locale.US).format(Date(message.createdAt)),
                        color = ChatColors.Faint,
                        fontSize = 11.sp,
                        fontFamily = font,
                    )
                    if (message.editedAt != null) {
                        Text(text = t.edited, color = ChatColors.Faint, fontSize = 11.sp, fontFamily = font)
                    }
                    if (mine && kind != "poll" && !message.id.startsWith("local-") && kind != "text") {
                        Text(
                            text = t.editCaption,
                            color = ChatColors.Accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = font,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { editingCaption = true }.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }

    if (editingCaption) {
        EditMessageDialog(
            initial = message.body,
            title = t.editCaption,
            t = t,
            font = font,
            busy = false,
            onDismiss = { editingCaption = false },
            onSave = { value ->
                editingCaption = false
                onEditCaption(value)
            },
        )
    }
}

/** Built-in audio player with play/pause, seek bar and time. */
@Composable
private fun AudioPlayer(url: String, durationHint: Long, font: FontFamily) {
    var player by remember(url) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(url) { mutableStateOf(false) }
    var position by remember(url) { mutableLongStateOf(0L) }
    var duration by remember(url) { mutableLongStateOf(durationHint) }
    var failed by remember(url) { mutableStateOf(false) }

    DisposableEffect(url) {
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setDataSource(url)
            mp.setOnPreparedListener { ready ->
                duration = ready.duration.toLong().coerceAtLeast(1L)
                ready.start()
                playing = true
            }
            mp.setOnCompletionListener { playing = false; position = 0L }
            mp.setOnErrorListener { _, _, _ -> failed = true; playing = false; true }
            mp.prepareAsync()
        } catch (_: Exception) {
            failed = true
        }
        onDispose {
            runCatching { mp.release() }
            player = null
        }
    }

    LaunchedEffect(playing, player) {
        while (playing) {
            val mp = player
            if (mp != null) {
                runCatching { position = mp.currentPosition.toLong() }
            }
            delay(250)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .glassSurface(22.dp, borderAlpha = 0.3f)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF8F5BFF), Color(0xFF4E54FF))))
                .clickable(enabled = !failed) {
                    val mp = player ?: return@clickable
                    if (playing) {
                        runCatching { mp.pause() }
                        playing = false
                    } else {
                        runCatching { mp.start() }
                        playing = true
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(if (playing) R.drawable.ic_refresh else R.drawable.ic_play),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        if (failed) {
            Text(text = "Could not load audio.", color = ChatColors.Faint, fontSize = 13.sp, fontFamily = font)
        } else {
            Slider(
                value = position.toFloat().coerceIn(0f, duration.toFloat().coerceAtLeast(1f)),
                onValueChange = { next ->
                    position = next.toLong()
                    runCatching { player?.seekTo(next.toInt()) }
                },
                valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF9B7BFF),
                    activeTrackColor = Color(0xFF9B7BFF),
                    inactiveTrackColor = Color(0x44FFFFFF),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = mediaClock(position), color = ChatColors.Preview, fontSize = 11.sp, fontFamily = font)
                Text(text = mediaClock(duration), color = ChatColors.Preview, fontSize = 11.sp, fontFamily = font)
            }
        }
    }
}
