package com.fchat.mobile.ui

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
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
import com.fchat.mobile.data.StoredAccount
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
internal fun ChatBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0A0E20), Color(0xFF070B19), Color(0xFF05060F))))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2B503EC8), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.58f),
                radius = w * 0.7f,
            ),
            radius = w * 0.7f,
            center = Offset(w * 0.88f, h * 0.58f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x1F783CDC), Color.Transparent),
                center = Offset(w * 0.06f, h * 0.84f),
                radius = w * 0.6f,
            ),
            radius = w * 0.6f,
            center = Offset(w * 0.06f, h * 0.84f),
        )
        val arcCenter = Offset(w * 0.2f, -h * 0.02f)
        val arcRadius = w * 0.62f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF5B2FD3),
                    Color(0xFF4324AB),
                    Color(0xFF231C6D),
                    Color(0xCC0D1230),
                    Color(0x000D1230),
                ),
                center = arcCenter,
                radius = arcRadius,
            ),
            radius = arcRadius,
            center = arcCenter,
            alpha = 0.96f,
        )
        val glowCenter = Offset(w * 0.16f, h * 0.04f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x998444FF), Color(0x385C34DC), Color.Transparent),
                center = glowCenter,
                radius = w * 0.4f,
            ),
            radius = w * 0.4f,
            center = glowCenter,
        )
    }
}

@Composable
internal fun BrandLogo(modifier: Modifier = Modifier, state: ConnState = ConnState.Connected) {
    val transition = rememberInfiniteTransition(label = "brandBlink")
    val blink by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(620, easing = LinearEasing), RepeatMode.Reverse),
        label = "brandBlinkAlpha",
    )
    Canvas(modifier.size(width = 52.dp, height = 34.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * (7f / 64f), h * (31.5f / 40f))
            cubicTo(w * (11.6f / 64f), h * (22.2f / 40f), w * (16f / 64f), h * (11.2f / 40f), w * (21.2f / 64f), h * (11.2f / 40f))
            cubicTo(w * (26.2f / 64f), h * (11.2f / 40f), w * (28f / 64f), h * (22.5f / 40f), w * (33.7f / 64f), h * (29.4f / 40f))
            cubicTo(w * (38.9f / 64f), h * (35.7f / 40f), w * (46.6f / 64f), h * (33.8f / 40f), w * (54.8f / 64f), h * (14.2f / 40f))
        }
        val brush = when (state) {
            ConnState.Offline -> SolidColor(Color(0xFFFF4D5E))
            ConnState.Updating -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFE45C).copy(alpha = blink),
                    Color(0xFF2FE36C).copy(alpha = blink),
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            )
            ConnState.Connected -> Brush.linearGradient(
                colors = listOf(Color(0xFF8B5CF6), Color(0xFF3B82F6)),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            )
        }
        drawPath(
            path = path,
            brush = brush,
            style = Stroke(width = 9.6f / 64f * w, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
internal fun ChatSpinner(color: Color, size: Dp) {
    val transition = rememberInfiniteTransition(label = "chatSpinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
        label = "chatSpinnerAngle",
    )
    Canvas(
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = angle },
    ) {
        val f = this.size.minDimension / 24f
        val cx = 12f * f
        val cy = 12f * f
        val r = 9f * f
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 2.6f * f, cap = StrokeCap.Round),
        )
    }
}

@Composable
internal fun ChatAvatar(chat: ChatItem, size: Dp = 48.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(chatGradient(chat))),
        contentAlignment = Alignment.Center,
    ) {
        if (!chat.avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = chat.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else if (chat.kind == "direct") {
            Text(
                text = initials(chat.name),
                color = Color.White,
                fontSize = (size.value * 0.34f).sp,
                fontWeight = FontWeight.Bold,
            )
        } else {
            Image(
                painter = painterResource(chatKindIcon(chat.kind)),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(size * 0.54f),
            )
        }
    }
}

@Composable
internal fun AvatarImage(name: String, avatarUrl: String?, fontSize: androidx.compose.ui.unit.TextUnit = 14.sp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF8F5BFF), Color(0xFF5A45FF)))),
        contentAlignment = Alignment.Center,
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else {
            Text(text = initials(name), color = Color.White, fontSize = fontSize, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun StoryRingAvatar(name: String, avatarUrl: String?, size: Dp = 48.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF9E49FF), Color(0xFF6C4DFF), Color(0xFF4F7DFF))))
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Color(0xFF080C1B))
                .padding(2.dp),
        ) {
            AvatarImage(
                name = name,
                avatarUrl = avatarUrl,
                fontSize = (size.value * 0.28f).sp,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun FolderIconTile(icon: String?, size: Dp = 40.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF2A2456), Color(0xFF151734)))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(folderIconRes(icon)),
            contentDescription = null,
            colorFilter = ColorFilter.tint(Color(0xFFC7B8FF)),
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun TopBar(
    modifier: Modifier = Modifier,
    searching: Boolean,
    query: String,
    accountMenuOpen: Boolean,
    hasNotifDot: Boolean,
    connState: ConnState,
    t: ChatStrings,
    onQueryChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onBrandClick: () -> Unit,
    onNotifClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val transition = updateTransition(searching, label = "searchTransition")
    val contentAlpha by transition.animateFloat(
        transitionSpec = { tween(160) },
        label = "searchContentAlpha",
    ) { if (it) 0f else 1f }
    val searchAlpha by transition.animateFloat(
        transitionSpec = { tween(if (searching) 150 else 110) },
        label = "searchAlpha",
    ) { if (it) 1f else 0f }
    val searchScale by transition.animateFloat(
        transitionSpec = { tween(320, easing = CubicBezierEasing(0.2f, 0.85f, 0.3f, 1.04f)) },
        label = "searchScale",
    ) { if (it) 1f else 0.06f }
    val caretAngle by animateFloatAsState(
        targetValue = if (accountMenuOpen) 180f else 0f,
        animationSpec = tween(220),
        label = "caretAngle",
    )
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(searching) {
        if (searching) {
            delay(80)
            runCatching { focusRequester.requestFocus() }
        } else {
            keyboard?.hide()
        }
    }

    Box(modifier = modifier.height(54.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = contentAlpha },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !searching, onClick = onBrandClick)
                    .padding(top = 1.dp, bottom = 1.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(52.dp),
                ) {
                    val statusText = when (connState) {
                        ConnState.Offline -> t.offline
                        ConnState.Updating -> t.updating
                        ConnState.Connected -> t.connected
                    }
                    val statusColor = when (connState) {
                        ConnState.Offline -> Color(0xFFFF5A6E)
                        ConnState.Updating -> Color(0xFFB7E86A)
                        ConnState.Connected -> ChatColors.Accent
                    }
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.height(11.dp).fillMaxWidth(),
                    )
                    BrandLogo(state = connState)
                }
                Text(
                    text = "FChat",
                    color = Color(0xFFF7F5FF),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp,
                    modifier = Modifier.padding(start = 3.dp, bottom = 2.dp),
                )
                Image(
                    painter = painterResource(R.drawable.ic_caret_down),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(if (accountMenuOpen) Color.White else Color(0xFFCFCDEA)),
                    modifier = Modifier
                        .padding(start = 3.dp, top = 3.dp)
                        .size(16.dp)
                        .graphicsLayer { rotationZ = caretAngle },
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TopIconButton(R.drawable.ic_search, t.searchChats, enabled = !searching, onClick = onOpenSearch)
                Box {
                    TopIconButton(R.drawable.ic_bell, t.notifications, enabled = !searching, onClick = onNotifClick)
                    if (hasNotifDot) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 3.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF5D8F)),
                        )
                    }
                }
                TopIconButton(R.drawable.ic_dots, t.more, enabled = !searching, onClick = onMoreClick)
            }
        }
        if (searching || searchAlpha > 0.01f) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(40.dp)
                    .graphicsLayer {
                        alpha = searchAlpha
                        scaleX = searchScale
                        transformOrigin = TransformOrigin(1f, 0.5f)
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xF71A203C), Color(0xF70F1428))))
                    .border(1.dp, Color(0x738C78FF), RoundedCornerShape(20.dp))
                    .padding(start = 13.dp, end = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color(0xFFB5B5D4)),
                    modifier = Modifier.size(17.dp),
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(text = t.searchChats, color = Color(0xFF8E90B2), fontSize = 13.4.sp)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color(0xFFECEBFF),
                            fontSize = 13.4.sp,
                            fontFamily = LocalTextStyle.current.fontFamily,
                        ),
                        cursorBrush = SolidColor(Color(0xFFA98CFF)),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0x298278DC))
                        .clickable(onClick = onCloseSearch),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = t.close,
                        colorFilter = ColorFilter.tint(Color(0xFFD9D6F6)),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun TopIconButton(iconRes: Int, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 28.dp, height = 32.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = label,
            colorFilter = ColorFilter.tint(Color(0xFFD8D6EE)),
            modifier = Modifier.size(23.dp),
        )
    }
}

@Composable
internal fun StoryStrip(
    ownGroup: StoryGroup?,
    groups: List<StoryGroup>,
    t: ChatStrings,
    onOpen: (StoryGroup) -> Unit,
    onAdd: () -> Unit,
) {
    val itemWidth = (368f / 5f).dp
    LazyRow(
        modifier = Modifier.fillMaxWidth().height(82.dp),
        contentPadding = PaddingValues(horizontal = 11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        item {
            Box(Modifier.width(itemWidth).padding(top = 2.dp), contentAlignment = Alignment.TopCenter) {
                StoryTile(
                    name = t.yourStory,
                    avatarUrl = ownGroup?.avatarUrl,
                    showAdd = true,
                    onClick = { if (ownGroup != null) onOpen(ownGroup) else onAdd() },
                )
            }
        }
        items(groups, key = { it.userId }) { group ->
            Box(Modifier.width(itemWidth).padding(top = 2.dp), contentAlignment = Alignment.TopCenter) {
                StoryTile(
                    name = group.name,
                    avatarUrl = group.avatarUrl,
                    showAdd = false,
                    onClick = { onOpen(group) },
                )
            }
        }
    }
}

@Composable
internal fun StoryTile(name: String, avatarUrl: String?, showAdd: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Box(Modifier.size(48.dp)) {
            StoryRingAvatar(name = name, avatarUrl = avatarUrl, size = 48.dp)
            if (showAdd) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 1.dp, y = 1.dp)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFFA14FFF), Color(0xFF6446FF))))
                        .border(2.dp, Color(0xFF070B19), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_plus),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
        Text(
            text = name,
            color = Color(0xFFCBC9E2),
            fontSize = 11.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp).width(70.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FilterStrip(
    folders: List<ChatFolder>,
    activeFolderId: String?,
    unreadTotal: Int,
    t: ChatStrings,
    onSelect: (String?) -> Unit,
    onFolderLongPress: (ChatFolder) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().height(31.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item {
            FilterPill(
                label = t.all,
                iconRes = R.drawable.ic_filter_grid,
                selected = activeFolderId == null,
                badge = null,
                onClick = { onSelect(null) },
                onLongClick = null,
            )
        }
        items(folders, key = { it.id }) { folder ->
            val isUnreadFolder = folder.includeRule?.unread == true
            FilterPill(
                label = folderDisplayName(folder, t),
                iconRes = folderIconRes(folder.icon),
                selected = activeFolderId == folder.id,
                badge = if (isUnreadFolder && unreadTotal > 0) unreadTotal else null,
                onClick = { onSelect(folder.id) },
                onLongClick = { onFolderLongPress(folder) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FilterPill(
    label: String,
    iconRes: Int,
    selected: Boolean,
    badge: Int?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(16.dp)
    val bgBrush: Brush = if (selected) {
        Brush.linearGradient(listOf(Color(0xFF934BFF), Color(0xFF7444FF), Color(0xFF5B45FF)))
    } else {
        SolidColor(Color(0xAD14192E))
    }
    Row(
        modifier = Modifier
            .height(31.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, if (selected) Color(0x8CA474FF) else Color(0x615E5E94), shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(if (selected) Color.White else Color(0xFFDCDAF0)),
            modifier = Modifier.size(12.dp).alpha(0.9f),
        )
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFDCDAF0),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        if (badge != null) {
            Box(
                modifier = Modifier
                    .height(15.dp)
                    .widthIn(min = 15.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFA653FF), Color(0xFF7B45FF))))
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badge > 99) "99+" else badge.toString(),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 9.sp,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatCard(
    chat: ChatItem,
    selected: Boolean,
    t: ChatStrings,
    onClick: () -> Unit,
    onLongClick: (Offset) -> Unit,
) {
    var cardPos by remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(16.dp)
    val height = if (selected) 64.dp else 62.dp
    val bg = if (selected) {
        Brush.linearGradient(listOf(Color(0x9E613CB0), Color(0x6B42378A), Color(0x8020244E)))
    } else {
        Brush.linearGradient(listOf(Color(0x9E22284A), Color(0x75141932), Color(0x800E1226)))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(bg)
            .border(1.dp, if (selected) Color(0x59A07CFF) else Color(0x12FFFFFF), shape)
            .onGloballyPositioned { cardPos = it.positionInWindow() }
            .pointerInput(chat.id) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { local -> onLongClick(cardPos + local) },
                )
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box {
                ChatAvatar(chat, 48.dp)
                val lastSeen = chat.peer?.lastSeenAt
                val online = lastSeen != null && System.currentTimeMillis() - lastSeen < 120000
                if (online) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 1.dp, bottom = 2.dp)
                            .size(10.5.dp)
                            .clip(CircleShape)
                            .background(ChatColors.Green)
                            .border(2.4.dp, Color(0xFF17152F), CircleShape),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = chat.name,
                        color = ChatColors.Text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (chat.pinned) {
                        Image(
                            painter = painterResource(R.drawable.ic_pin),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color(0xFFA9A4D2)),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (chat.muted) {
                        Image(
                            painter = painterResource(R.drawable.ic_bell_off),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color(0xFF8E8FB2)),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(top = 1.dp),
                ) {
                    if (chat.lastMessageKind == "voice") {
                        Image(
                            painter = painterResource(R.drawable.ic_mic),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color(0xFFB9B4E6)),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = previewFor(chat, t),
                        color = ChatColors.Preview,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(
                modifier = Modifier.height(39.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatChatTime(chat.lastMessageAt, t),
                    color = ChatColors.Time,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
                val unread = chat.unreadCount
                if (unread > 0) {
                    Box(
                        modifier = Modifier
                            .height(20.dp)
                            .widthIn(min = 20.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFA14CFF), Color(0xFF7D44FF), Color(0xFF6444FF))))
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (unread > 99) "99+" else unread.toString(),
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 11.sp,
                        )
                    }
                } else if (
                    chat.kind == "direct" &&
                    chat.peer?.lastReadAt != null &&
                    chat.lastMessageAt != null &&
                    chat.peer.lastReadAt >= chat.lastMessageAt
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_check_double),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Color(0xFF3D9CFF)),
                        modifier = Modifier.size(width = 22.dp, height = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun BottomNav(unreadTotal: Int, t: ChatStrings, onSoon: (String) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1024), Color(0xFF090B1C)))),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x141280BE)))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            NavItem(
                label = t.navChats,
                iconRes = R.drawable.ic_chat_fill,
                active = true,
                badge = unreadTotal,
                modifier = Modifier.weight(1f),
                onClick = {},
            )
            NavItem(
                label = t.navCalls,
                iconRes = R.drawable.ic_call,
                active = false,
                badge = null,
                modifier = Modifier.weight(1f),
                onClick = { onSoon(t.callsLater) },
            )
            Box(Modifier.width(74.dp), contentAlignment = Alignment.TopCenter) {
                Box(
                    modifier = Modifier
                        .offset(y = (-26).dp)
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF090D1F)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFFAD63FF), Color(0xFF8549FF), Color(0xFF5C3DFF))))
                            .clickable { onSoon(t.composerLater) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_plus),
                            contentDescription = t.composerLater,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(27.dp),
                        )
                    }
                }
            }
            NavItem(
                label = t.navDiscover,
                iconRes = R.drawable.ic_compass,
                active = false,
                badge = null,
                modifier = Modifier.weight(1f),
                onClick = { onSoon(t.discoverLater) },
            )
            NavItem(
                label = t.navMedia,
                iconRes = R.drawable.ic_camera,
                active = false,
                badge = null,
                modifier = Modifier.weight(1f),
                onClick = { onSoon(t.mediaLater) },
            )
            NavItem(
                label = t.navSettings,
                iconRes = R.drawable.ic_settings,
                active = false,
                badge = null,
                modifier = Modifier.weight(1f),
                onClick = { onSoon(t.settingsLater) },
            )
        }
    }
}

@Composable
internal fun NavItem(
    label: String,
    iconRes: Int,
    active: Boolean,
    badge: Int?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(width = 30.dp, height = 29.dp), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = label,
                colorFilter = ColorFilter.tint(if (active) Color(0xFF8D5CFF) else ChatColors.NavText),
                modifier = Modifier.size(27.dp),
            )
            if (badge != null && badge > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-5).dp)
                        .height(18.dp)
                        .widthIn(min = 18.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFA24CFF), Color(0xFF7A43FF))))
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badge > 99) "99+" else badge.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 10.sp,
                    )
                }
            }
        }
        Text(
            text = label,
            color = if (active) Color(0xFF8D5CFF) else ChatColors.NavText,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}

@Composable
internal fun AccountMenuCard(
    me: FcUser?,
    displayName: String?,
    email: String?,
    accounts: List<StoredAccount>,
    t: ChatStrings,
    onCurrent: () -> Unit,
    onAddAccount: () -> Unit,
    onSwitchAccount: (StoredAccount) -> Unit,
) {
    val name = me?.displayName?.takeIf { it.isNotBlank() }
        ?: displayName?.takeIf { it.isNotBlank() }
        ?: "FChat"
    val handle = me?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: (me?.email ?: email).orEmpty()
    Column(Modifier.width(256.dp).glassSurface(20.dp, borderAlpha = 0.3f).padding(8.dp)) {
        Text(
            text = t.accounts.uppercase(Locale.ROOT),
            color = ChatColors.Faint,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            modifier = Modifier.padding(start = 10.dp, top = 4.dp, bottom = 7.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(Brush.linearGradient(listOf(Color(0x578448FF), Color(0x384A3EB2))))
                .border(1.dp, Color(0x3DA080FF), RoundedCornerShape(13.dp))
                .clickable(onClick = onCurrent)
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF8F5BFF), Color(0xFF5A45FF)))),
                contentAlignment = Alignment.Center,
            ) {
                if (!me?.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = me?.avatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                    )
                } else {
                    Text(text = initials(name), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = Color(0xFFF3F1FF),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = handle,
                    color = Color(0xFF9798BA),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Image(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color(0xFFA98CFF)),
                modifier = Modifier.size(18.dp),
            )
        }
        val activeEmail = (me?.email ?: email).orEmpty()
        accounts.filter {
            activeEmail.isEmpty() || !it.email.equals(activeEmail, ignoreCase = true)
        }.forEach { account ->
            val accountName = account.displayName?.takeIf { it.isNotBlank() }
                ?: account.email.ifBlank { "FChat" }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSwitchAccount(account) }
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF8F5BFF), Color(0xFF5A45FF)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = initials(accountName), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = accountName,
                        color = Color(0xFFE9E7FA),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (account.email.isNotBlank() && account.email != accountName) {
                        Text(
                            text = account.email,
                            color = Color(0xFF9798BA),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                .clickable(onClick = onAddAccount)
                .padding(start = 9.dp, end = 9.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color(0x8CAA96FF), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_plus),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color(0xFFB9A4FF)),
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(text = t.addAccount, color = Color(0xFFD9D6F6), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun MoreMenuCard(
    archivedOnly: Boolean,
    archivedCount: Int,
    t: ChatStrings,
    onNewGroup: () -> Unit,
    onNewChannel: () -> Unit,
    onNewFolder: () -> Unit,
    onArchived: () -> Unit,
    onMarkAllRead: () -> Unit,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
) {
    Column(Modifier.width(226.dp).glassSurface(20.dp, borderAlpha = 0.3f).padding(6.dp)) {
        MoreMenuRow(R.drawable.ic_folder_group, t.newGroup, onClick = onNewGroup)
        MoreMenuRow(R.drawable.ic_folder_channel, t.newChannel, onClick = onNewChannel)
        MoreMenuRow(R.drawable.ic_folder_plus, t.newFolder, onClick = onNewFolder)
        Box(Modifier.padding(horizontal = 8.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Color(0x14FFFFFF)))
        MoreMenuRow(
            iconRes = R.drawable.ic_archive,
            label = if (archivedOnly) t.backToChats else t.archivedChats,
            trailing = if (!archivedOnly && archivedCount > 0) archivedCount.toString() else null,
            highlight = archivedOnly,
            onClick = onArchived,
        )
        MoreMenuRow(R.drawable.ic_check_double, t.markAllRead, onClick = onMarkAllRead)
        MoreMenuRow(R.drawable.ic_refresh, t.refresh, onClick = onRefresh)
        Box(Modifier.padding(horizontal = 8.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Color(0x14FFFFFF)))
        MoreMenuRow(R.drawable.ic_logout, t.signOut, danger = true, onClick = onSignOut)
    }
}

@Composable
internal fun MoreMenuRow(
    iconRes: Int,
    label: String,
    trailing: String? = null,
    highlight: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(
                when {
                    danger -> ChatColors.Danger
                    highlight -> Color(0xFFB99BFF)
                    else -> Color(0xFFC9C6EA)
                },
            ),
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            color = when {
                danger -> ChatColors.Danger
                else -> Color(0xFFE6E3FB)
            },
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) {
            Text(text = trailing, color = ChatColors.Faint, fontSize = 11.sp)
        }
    }
}

@Composable
internal fun GlassSheetCard(header: @Composable () -> Unit, actions: List<SheetAction>) {
    Column(Modifier.fillMaxWidth().glassSurface(24.dp, borderAlpha = 0.3f).padding(8.dp)) {
        header()
        Box(Modifier.padding(horizontal = 10.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(Color(0x14FFFFFF)))
        actions.forEach { action ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = action.onClick)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painter = painterResource(action.iconRes),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(if (action.danger) ChatColors.Danger else Color(0xFFCFCBEF)),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = action.title,
                    color = if (action.danger) ChatColors.Danger else Color(0xFFE9E7FB),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
