package com.fchat.mobile.ui

import android.app.Activity
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.compose.ui.viewinterop.AndroidView
import com.fchat.mobile.data.MediaDownloader
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.ChatFolder
import com.fchat.mobile.data.ChatItem
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.Prefs
import com.fchat.mobile.data.RealtimeClient
import com.fchat.mobile.data.Story
import com.fchat.mobile.data.StorySlideItem
import com.fchat.mobile.data.createChat
import com.fchat.mobile.data.createFolder
import com.fchat.mobile.data.deleteChat
import com.fchat.mobile.data.deleteFolder
import com.fchat.mobile.data.fetchChats
import com.fchat.mobile.data.fetchFolders
import com.fchat.mobile.data.fetchStories
import com.fchat.mobile.data.leaveChat
import com.fchat.mobile.data.markChatRead
import com.fchat.mobile.data.markChatUnread
import com.fchat.mobile.data.reactStory
import com.fchat.mobile.data.replyStory
import com.fchat.mobile.data.setChatArchived
import com.fchat.mobile.data.setChatMuted
import com.fchat.mobile.data.setChatPinned
import com.fchat.mobile.data.updateFolder
import com.fchat.mobile.data.viewStory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.min

@Composable
internal fun NotificationsPanel(
    entries: List<NotifEntry>,
    t: ChatStrings,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onEntryClick: (NotifEntry) -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0D1024), Color(0xFF0A0E20), Color(0xFF070B19)),
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.9f, 0f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF4A2BB8), Color(0xB8281A6E), Color.Transparent),
                    center = center,
                    radius = w * 0.9f,
                ),
                radius = w * 0.9f,
                center = center,
            )
        }
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x14FFFFFF))
                        .border(1.dp, Color(0x1AFFFFFF), CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_chevron_left),
                        contentDescription = t.close,
                        colorFilter = ColorFilter.tint(Color(0xFFECEBFF)),
                        modifier = Modifier.size(19.dp),
                    )
                }
                Text(
                    text = t.notifications,
                    color = Color(0xFFF8F6FF),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.weight(1f),
                )
                if (entries.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x2E6448DC))
                            .border(1.dp, Color(0x479A7EFF), RoundedCornerShape(999.dp))
                            .clickable(onClick = onMarkAllRead)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = t.markAllRead,
                            color = Color(0xFFC8B8FF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (entries.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(bottom = 80.dp), contentAlignment = Alignment.Center) {
                    Text(text = t.noNotifications, color = ChatColors.Faint, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 34.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    items(entries, key = { it.id }) { entry ->
                        NotifCard(entry = entry, onClick = onEntryClick)
                    }
                }
            }
        }
    }
}

@Composable
internal fun NotifCard(entry: NotifEntry, onClick: (NotifEntry) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(Brush.linearGradient(listOf(Color(0x8C4A3094), Color(0x75221E4C))))
            .border(1.dp, Color(0x4D9674FF), RoundedCornerShape(17.dp))
            .clickable { onClick(entry) }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(entry.gradient)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(entry.iconRes),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                        append(entry.name)
                    }
                    append(" ")
                    append(entry.action)
                },
                color = Color(0xFFE9E7FB),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.sub,
                color = Color(0xFF9C9CBE),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(text = entry.timeText, color = Color(0xFF9D9DBD), fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF9A6BFF)),
            )
        }
    }
}

@Composable
internal fun StoryViewer(
    group: StoryGroup,
    likedIds: Set<String>,
    t: ChatStrings,
    onClose: () -> Unit,
    onView: (String) -> Unit,
    onLike: (String) -> Unit,
    onReply: suspend (String, String) -> Boolean,
    onDelete: (String) -> Unit,
    onToast: (String) -> Unit,
) {
    val slides = remember(group) { buildSlides(group) }
    var slideIndex by remember(group) { mutableStateOf(0) }
    var elapsed by remember(group) { mutableStateOf(0L) }
    var paused by remember(group) { mutableStateOf(false) }
    var pressStart by remember { mutableStateOf(0L) }
    var replyText by remember { mutableStateOf("") }
    var replyBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val current = slides.getOrNull(slideIndex)
    val story = current?.story
    val item = current?.item

    fun goNext() {
        if (slideIndex < slides.size - 1) {
            slideIndex += 1
            elapsed = 0L
        } else {
            onClose()
        }
    }

    fun goPrev() {
        if (elapsed > 1500L) {
            elapsed = 0L
        } else if (slideIndex > 0) {
            slideIndex -= 1
            elapsed = 0L
        }
    }

    fun sendReply() {
        val target = story ?: return
        val text = replyText.trim()
        if (text.isEmpty() || replyBusy) return
        replyBusy = true
        scope.launch {
            val ok = onReply(target.id, text)
            replyBusy = false
            if (ok) {
                replyText = ""
                onToast(t.replySent)
            } else {
                onToast(t.genericError)
            }
        }
    }

    LaunchedEffect(slides.size, slideIndex) {
        current?.let { onView(it.story.id) }
    }

    LaunchedEffect(slides.size, slideIndex, paused) {
        if (slides.isEmpty() || paused) return@LaunchedEffect
        while (elapsed < StoryDurationMs) {
            delay(50)
            elapsed += 50
        }
        elapsed = 0L
        if (slideIndex < slides.size - 1) {
            slideIndex += 1
        } else {
            onClose()
        }
    }

    val storyUrl = item?.media?.url
    val isVideo = item?.kind == "video" || item?.media?.kind == "video"
    val caption = item?.caption?.takeIf { it.isNotBlank() } ?: story?.caption.orEmpty()
    val liked = story != null && likedIds.contains(story.id)

    Box(Modifier.fillMaxSize().background(Color(0xFF05060D))) {
        if (!storyUrl.isNullOrBlank() && !isVideo) {
            AsyncImage(
                model = storyUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(32.dp).alpha(0.55f),
            )
            AsyncImage(
                model = storyUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (isVideo) {
            if (!storyUrl.isNullOrBlank()) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoPath(MediaDownloader.absolute(storyUrl))
                            setOnPreparedListener { mp -> mp.isLooping = true; start() }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Color(0xCCFFFFFF)),
                        modifier = Modifier.size(96.dp),
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF1F1245), Color(0xFF0A0D24), Color(0xFF05060D)))),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_chat_bubble),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color(0xD9FFFFFF)),
                    modifier = Modifier.size(128.dp),
                )
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xB804060E),
                        0.26f to Color(0x1F04060E),
                        0.46f to Color.Transparent,
                        0.68f to Color(0x2604060E),
                        1f to Color(0xD104060E),
                    ),
                ),
        )

        // Tap and hold zones
        Row(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(slideIndex) {
                        detectTapGestures(
                            onPress = {
                                pressStart = System.currentTimeMillis()
                                paused = true
                                tryAwaitRelease()
                                paused = false
                            },
                            onTap = {
                                if (System.currentTimeMillis() - pressStart < 280) goPrev()
                            },
                        )
                    },
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(slideIndex) {
                        detectTapGestures(
                            onPress = {
                                pressStart = System.currentTimeMillis()
                                paused = true
                                tryAwaitRelease()
                                paused = false
                            },
                            onTap = {
                                if (System.currentTimeMillis() - pressStart < 280) goNext()
                            },
                        )
                    },
            )
        }

        // Progress bars and author
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (index in slides.indices) {
                    val fraction = when {
                        index < slideIndex -> 1f
                        index == slideIndex -> (elapsed.toFloat() / StoryDurationMs).coerceIn(0f, 1f)
                        else -> 0f
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x47FFFFFF)),
                    ) {
                        if (fraction > 0f) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                AvatarImage(
                    name = group.name,
                    avatarUrl = group.avatarUrl,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .size(34.dp)
                        .border(2.dp, Color(0xD9FFFFFF), CircleShape),
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        text = group.name,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(text = formatStoryAge(story?.createdAt), color = Color(0xADFFFFFF), fontSize = 11.5.sp)
                }
                if (story?.mine == true) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0x590A0C18))
                            .clickable { onDelete(story.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_trash),
                            contentDescription = t.storyDelete,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0x590A0C18))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = t.close,
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }

        if (caption.isNotBlank()) {
            Text(
                text = caption,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 21.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, end = 18.dp, bottom = 96.dp),
            )
        }

        // Reply and story actions
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 14.dp, end = 14.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x4D0A0C18))
                    .border(1.dp, Color(0x57FFFFFF), RoundedCornerShape(999.dp))
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (replyText.isEmpty()) {
                        Text(text = t.sendMessage, color = Color(0xC7FFFFFF), fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = replyText,
                        onValueChange = { replyText = it.take(500) },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 13.sp,
                            fontFamily = LocalTextStyle.current.fontFamily,
                        ),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendReply() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (replyText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF8F5BFF), Color(0xFF5545FF))))
                            .clickable { sendReply() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_send),
                            contentDescription = t.replySent,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
            StoryActButton(
                iconRes = if (liked) R.drawable.ic_heart_fill else R.drawable.ic_heart,
                label = t.likeStory,
                tint = if (liked) Color(0xFFFF5D8F) else Color.White,
                onClick = { if (story != null) onLike(story.id) },
            )
            StoryActButton(
                iconRes = R.drawable.ic_send,
                label = t.shareStory,
                onClick = { onToast(t.storyShareLater) },
            )
        }
    }
}

@Composable
internal fun StoryActButton(
    iconRes: Int,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color(0x4D0A0C18))
            .border(1.dp, Color(0x57FFFFFF), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = label,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
internal fun GlassDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } }
                .imePadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(24.dp, borderAlpha = 0.32f)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(18.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xCC161331))
            .border(1.dp, Color(0xFF35315E), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = Color(0xFF8E90B2), fontSize = 14.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = Color(0xFFECEBFF),
                fontSize = 14.sp,
                fontFamily = LocalTextStyle.current.fontFamily,
            ),
            cursorBrush = SolidColor(Color(0xFFA98CFF)),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun GlassButton(
    text: String,
    primary: Boolean,
    enabled: Boolean,
    busy: Boolean,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val brush: Brush = when {
        danger -> Brush.horizontalGradient(listOf(Color(0xFFFF5D7A), Color(0xFFD63F7A)))
        primary -> Brush.horizontalGradient(listOf(Color(0xFF8B5CF6), Color(0xFF3B82F6)))
        else -> Brush.horizontalGradient(listOf(Color(0xCC161331), Color(0xCC161331)))
    }
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(brush)
            .border(1.dp, if (primary || danger) Color(0x26FFFFFF) else Color(0xFF35315E), shape)
            .clickable(enabled = enabled && !busy, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            ChatSpinner(color = Color.White, size = 20.dp)
        } else {
            Text(
                text = text,
                color = if (enabled) Color.White else Color(0x80FFFFFF),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    val brush: Brush = if (selected) {
        Brush.linearGradient(listOf(Color(0xFF934BFF), Color(0xFF5B45FF)))
    } else {
        SolidColor(Color(0xCC14192E))
    }
    Box(
        modifier = Modifier
            .clip(shape)
            .background(brush)
            .border(1.dp, if (selected) Color(0x8CA474FF) else Color(0x615E5E94), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFDCDAF0),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
internal fun NewChatDialog(
    kind: String,
    t: ChatStrings,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("private") }
    GlassDialog(onDismiss = onDismiss) {
        Text(
            text = if (kind == "group") t.newGroup else t.newChannel,
            color = Color(0xFFF5F3FF),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))
        GlassField(
            value = name,
            onValueChange = { name = it.take(60) },
            placeholder = if (kind == "group") t.groupName else t.channelName,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(t.privateLabel, visibility == "private") { visibility = "private" }
            ChoiceChip(t.publicLabel, visibility == "public") { visibility = "public" }
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(text = error, color = ChatColors.Danger, fontSize = 12.sp)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                text = t.cancel,
                primary = false,
                enabled = !busy,
                busy = false,
                modifier = Modifier.weight(1f),
                onClick = onDismiss,
            )
            GlassButton(
                text = t.create,
                primary = true,
                enabled = name.trim().isNotEmpty(),
                busy = busy,
                modifier = Modifier.weight(1f),
                onClick = { onCreate(name.trim(), visibility) },
            )
        }
    }
}

@Composable
internal fun FolderDialog(
    folder: ChatFolder?,
    t: ChatStrings,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var name by remember(folder?.id) { mutableStateOf(folder?.name ?: "") }
    var icon by remember(folder?.id) {
        mutableStateOf(folder?.icon?.takeIf { FolderIconKeys.contains(it) } ?: "folder")
    }
    var rule by remember(folder?.id) { mutableStateOf(folderRuleKey(folder)) }
    GlassDialog(onDismiss = onDismiss) {
        Text(
            text = if (folder == null) t.newFolder else t.renameFolder,
            color = Color(0xFFF5F3FF),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))
        GlassField(
            value = name,
            onValueChange = { name = it.take(30) },
            placeholder = t.folderName,
        )
        Spacer(Modifier.height(12.dp))
        Text(text = t.folderIcon, color = Color(0xFFA9A6C4), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FolderIconKeys.chunked(6).forEach { rowKeys ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowKeys.forEach { key ->
                        val selected = icon == key
                        val tileShape = RoundedCornerShape(12.dp)
                        val tileBrush: Brush = if (selected) {
                            Brush.linearGradient(listOf(Color(0xFF934BFF), Color(0xFF5B45FF)))
                        } else {
                            SolidColor(Color(0xCC14192E))
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(tileShape)
                                .background(tileBrush)
                                .border(1.dp, if (selected) Color(0x8CA474FF) else Color(0x3D5E5E94), tileShape)
                                .clickable { icon = key },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(folderIconRes(key)),
                                contentDescription = key,
                                colorFilter = ColorFilter.tint(if (selected) Color.White else Color(0xFFDCDAF0)),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(text = t.showChats, color = Color(0xFFA9A6C4), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            ChoiceChip(t.ruleDirect, rule == "direct") { rule = "direct" }
            ChoiceChip(t.ruleGroups, rule == "group") { rule = "group" }
            ChoiceChip(t.ruleChannels, rule == "channel") { rule = "channel" }
            ChoiceChip(t.ruleUnread, rule == "unread") { rule = "unread" }
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(text = error, color = ChatColors.Danger, fontSize = 12.sp)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                text = t.cancel,
                primary = false,
                enabled = !busy,
                busy = false,
                modifier = Modifier.weight(1f),
                onClick = onDismiss,
            )
            GlassButton(
                text = t.save,
                primary = true,
                enabled = name.trim().isNotEmpty(),
                busy = busy,
                modifier = Modifier.weight(1f),
                onClick = { onSave(name.trim(), icon, rule) },
            )
        }
    }
}

@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    t: ChatStrings,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    GlassDialog(onDismiss = onDismiss) {
        Text(text = title, color = Color(0xFFF5F3FF), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(text = message, color = Color(0xFFB3B1D2), fontSize = 13.5.sp, lineHeight = 19.sp)
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(text = error, color = ChatColors.Danger, fontSize = 12.sp)
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                text = t.cancel,
                primary = false,
                enabled = !busy,
                busy = false,
                modifier = Modifier.weight(1f),
                onClick = onDismiss,
            )
            GlassButton(
                text = confirmText,
                primary = true,
                enabled = !busy,
                busy = busy,
                modifier = Modifier.weight(1f),
                danger = true,
                onClick = onConfirm,
            )
        }
    }
}
