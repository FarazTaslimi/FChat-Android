package com.fchat.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fchat.mobile.R
import com.fchat.mobile.data.FChatImageLoader
import com.fchat.mobile.data.MediaDownloader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Authentic Telegram Day & Night color palette tokens. */
data class TgPalette(
    val dark: Boolean,
    val headerBg: Color,
    val headerText: Color,
    val headerSub: Color,
    val headerIcon: Color,
    val bg: Color,
    val bgGrouped: Color,
    val surface: Color,
    val surfaceHover: Color,
    val divider: Color,
    val accent: Color,
    val accentSoft: Color,
    val text: Color,
    val textSecondary: Color,
    val textHint: Color,
    val badgeActive: Color,
    val badgeMuted: Color,
    val badgeText: Color,
    val danger: Color,
    val success: Color,
    val onlineDot: Color,
    val chatBgTop: Color,
    val chatBgBottom: Color,
    val chatPattern: Color,
    val bubbleOut: Color,
    val bubbleOutText: Color,
    val bubbleOutMeta: Color,
    val bubbleOutCheck: Color,
    val bubbleOutReplyBar: Color,
    val bubbleIn: Color,
    val bubbleInText: Color,
    val bubbleInMeta: Color,
    val bubbleInReplyBar: Color,
    val datePillBg: Color,
    val drawerHeaderBg: Color,
    val composerBg: Color,
    val fabBg: Color,
    val fabIcon: Color,
    val tabIndicator: Color,
    val selectedRow: Color,
    val chipBg: Color,
)

val TelegramDay = TgPalette(
    dark = false,
    headerBg = Color(0xFF517DA2),
    headerText = Color(0xFFFFFFFF),
    headerSub = Color(0xFFD6E6F4),
    headerIcon = Color(0xFFFFFFFF),
    bg = Color(0xFFFFFFFF),
    bgGrouped = Color(0xFFF0F2F5),
    surface = Color(0xFFFFFFFF),
    surfaceHover = Color(0xFFF2F3F5),
    divider = Color(0xFFE6E8EC),
    accent = Color(0xFF3390EC),
    accentSoft = Color(0x1A3390EC),
    text = Color(0xFF17212B),
    textSecondary = Color(0xFF707579),
    textHint = Color(0xFF9EA4AA),
    badgeActive = Color(0xFF3390EC),
    badgeMuted = Color(0xFFC4C9CC),
    badgeText = Color(0xFFFFFFFF),
    danger = Color(0xFFE53935),
    success = Color(0xFF4FAE4E),
    onlineDot = Color(0xFF4DCD5E),
    chatBgTop = Color(0xFFD9E6F0),
    chatBgBottom = Color(0xFFC4D8E6),
    chatPattern = Color(0x142A5476),
    bubbleOut = Color(0xFFEEFFDE),
    bubbleOutText = Color(0xFF17212B),
    bubbleOutMeta = Color(0xFF5FA45A),
    bubbleOutCheck = Color(0xFF4FAE4E),
    bubbleOutReplyBar = Color(0xFF4FAE4E),
    bubbleIn = Color(0xFFFFFFFF),
    bubbleInText = Color(0xFF17212B),
    bubbleInMeta = Color(0xFF8E969E),
    bubbleInReplyBar = Color(0xFF3390EC),
    datePillBg = Color(0x47000000),
    drawerHeaderBg = Color(0xFF517DA2),
    composerBg = Color(0xFFFFFFFF),
    fabBg = Color(0xFF4EA4F6),
    fabIcon = Color(0xFFFFFFFF),
    tabIndicator = Color(0xFF3390EC),
    selectedRow = Color(0x1A3390EC),
    chipBg = Color(0xFFF0F2F5),
)

val TelegramNight = TgPalette(
    dark = true,
    headerBg = Color(0xFF212D3B),
    headerText = Color(0xFFFFFFFF),
    headerSub = Color(0xFF8A9AA9),
    headerIcon = Color(0xFFFFFFFF),
    bg = Color(0xFF17212B),
    bgGrouped = Color(0xFF0E1621),
    surface = Color(0xFF232E3C),
    surfaceHover = Color(0xFF202B36),
    divider = Color(0xFF101921),
    accent = Color(0xFF5288C1),
    accentSoft = Color(0x285288C1),
    text = Color(0xFFF5F5F5),
    textSecondary = Color(0xFF7D8B99),
    textHint = Color(0xFF63707E),
    badgeActive = Color(0xFF3F84C5),
    badgeMuted = Color(0xFF3E4C59),
    badgeText = Color(0xFFFFFFFF),
    danger = Color(0xFFEF5350),
    success = Color(0xFF66BB6A),
    onlineDot = Color(0xFF4DCD5E),
    chatBgTop = Color(0xFF0E1621),
    chatBgBottom = Color(0xFF131D29),
    chatPattern = Color(0x183A526B),
    bubbleOut = Color(0xFF2B5278),
    bubbleOutText = Color(0xFFFFFFFF),
    bubbleOutMeta = Color(0xFF8CB4DA),
    bubbleOutCheck = Color(0xFF6BB8F2),
    bubbleOutReplyBar = Color(0xFF6BB8F2),
    bubbleIn = Color(0xFF182533),
    bubbleInText = Color(0xFFF5F5F5),
    bubbleInMeta = Color(0xFF6D7F8F),
    bubbleInReplyBar = Color(0xFF5288C1),
    datePillBg = Color(0x5E0C141D),
    drawerHeaderBg = Color(0xFF233040),
    composerBg = Color(0xFF1E2936),
    fabBg = Color(0xFF5288C1),
    fabIcon = Color(0xFFFFFFFF),
    tabIndicator = Color(0xFF64B5F6),
    selectedRow = Color(0x2A5288C1),
    chipBg = Color(0xFF242F3D),
)

val LocalTg = compositionLocalOf { TelegramNight }
val LocalTgFont = compositionLocalOf<FontFamily> { InterFamily }

/** Iconic 7 Telegram deterministic avatar gradient pairs. */
private val AvatarGradients = listOf(
    Color(0xFFFF845E) to Color(0xFFD45246), // Red
    Color(0xFFFCAE5C) to Color(0xFFED8E36), // Orange
    Color(0xFFB694F9) to Color(0xFF6C61DF), // Violet
    Color(0xFF9AD164) to Color(0xFF46BA43), // Green
    Color(0xFF53EDD6) to Color(0xFF28C9B7), // Cyan
    Color(0xFF72D5FD) to Color(0xFF2A9EF1), // Blue
    Color(0xFFFF8AAC) to Color(0xFFD669ED), // Pink
)

private val SenderNameColors = listOf(
    Color(0xFFE17076),
    Color(0xFFEDA86C),
    Color(0xFFA695E7),
    Color(0xFF7BC862),
    Color(0xFF6EC9CB),
    Color(0xFF65AADD),
    Color(0xFFEE7AAE),
)

fun tgAvatarGradient(seed: String): List<Color> {
    val idx = abs(seed.hashCode()) % AvatarGradients.size
    val pair = AvatarGradients[idx]
    return listOf(pair.first, pair.second)
}

fun tgSenderColor(seed: String): Color = SenderNameColors[abs(seed.hashCode()) % SenderNameColors.size]

fun tgInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(1).uppercase(Locale.getDefault())
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.getDefault())
    }
}

@Composable
fun TgAvatar(
    seed: String,
    name: String,
    avatarUrl: String?,
    size: Dp = 52.dp,
    kind: String? = null,
    online: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val context = LocalContext.current
    val imageLoader = remember { FChatImageLoader.get(context) }

    Box(modifier = modifier.size(size)) {
        val bgBrush = when (kind) {
            "saved" -> Brush.verticalGradient(listOf(Color(0xFF68B6F6), Color(0xFF2F8CE5)))
            "fchat" -> Brush.verticalGradient(listOf(Color(0xFF42A5F5), Color(0xFF1E88E5)))
            else -> Brush.verticalGradient(tgAvatarGradient(seed))
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(bgBrush),
            contentAlignment = Alignment.Center,
        ) {
            when {
                kind == "saved" -> Image(
                    painter = painterResource(R.drawable.ic_bookmark),
                    contentDescription = "Saved Messages",
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.size(size * 0.48f),
                )
                kind == "fchat" -> Image(
                    painter = painterResource(R.drawable.ic_verified),
                    contentDescription = "FChat Official",
                    modifier = Modifier.size(size * 0.56f),
                )
                else -> {
                    Text(
                        text = tgInitials(name),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (size.value * 0.36f).sp,
                        fontFamily = font,
                    )
                    if (!avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = MediaDownloader.absolute(avatarUrl),
                            imageLoader = imageLoader,
                            contentDescription = name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    }
                }
            }
        }
        if (online) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size * 0.28f).coerceAtLeast(12.dp))
                    .clip(CircleShape)
                    .background(tg.bg)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(tg.onlineDot),
            )
        }
    }
}

@Composable
fun TgTopBar(
    title: String,
    subtitle: String? = null,
    navIcon: Int? = R.drawable.ic_chevron_left,
    onNavClick: (() -> Unit)? = null,
    titleContent: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tg.headerBg)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navIcon != null && onNavClick != null) {
            IconButton(onClick = onNavClick) {
                Image(
                    painter = painterResource(navIcon),
                    contentDescription = "Back",
                    colorFilter = ColorFilter.tint(tg.headerIcon),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Box(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
            if (titleContent != null) {
                titleContent()
            } else {
                androidx.compose.foundation.layout.Column {
                    Text(
                        text = title,
                        color = tg.headerText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = font,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = tg.headerSub,
                            fontSize = 13.sp,
                            fontFamily = font,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

@Composable
fun TgUnreadBadge(count: Int, muted: Boolean, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val tg = LocalTg.current
    val font = LocalTgFont.current
    Box(
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (muted) tg.badgeMuted else tg.badgeActive)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 999) "999+" else count.toString(),
            color = tg.badgeText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = font,
        )
    }
}

/** Subtle iconic Telegram doodle wallpaper drawn procedurally with Canvas. */
@Composable
fun TgDoodleWallpaper(modifier: Modifier = Modifier) {
    val tg = LocalTg.current
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(listOf(tg.chatBgTop, tg.chatBgBottom)),
        )
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = tg.chatPattern
        val stepX = 76.dp.toPx()
        val stepY = 76.dp.toPx()
        val cols = (size.width / stepX).toInt() + 2
        val rows = (size.height / stepY).toInt() + 2
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val ox = col * stepX + if (row % 2 == 1) stepX * 0.45f else 0f
                val oy = row * stepY
                when ((row * 3 + col) % 5) {
                    0 -> {
                        // Tiny paper plane
                        val p = Path().apply {
                            moveTo(ox, oy + 10f)
                            lineTo(ox + 26f, oy)
                            lineTo(ox + 18f, oy + 22f)
                            lineTo(ox + 11f, oy + 13f)
                            close()
                        }
                        drawPath(p, color = c, style = stroke)
                    }
                    1 -> {
                        // Tiny chat bubble
                        drawCircle(color = c, radius = 10f, center = Offset(ox + 14f, oy + 14f), style = stroke)
                    }
                    2 -> {
                        // Tiny star spark
                        val cx = ox + 12f
                        val cy = oy + 12f
                        drawLine(c, Offset(cx - 8f, cy), Offset(cx + 8f, cy), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(c, Offset(cx, cy - 8f), Offset(cx, cy + 8f), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    }
                    3 -> {
                        // Tiny crescent arc
                        drawCircle(color = c, radius = 7f, center = Offset(ox + 12f, oy + 12f), style = stroke)
                    }
                    else -> {
                        // Tiny heart/diamond
                        val p = Path().apply {
                            moveTo(ox + 10f, oy + 2f)
                            lineTo(ox + 18f, oy + 10f)
                            lineTo(ox + 10f, oy + 18f)
                            lineTo(ox + 2f, oy + 10f)
                            close()
                        }
                        drawPath(p, color = c, style = stroke)
                    }
                }
            }
        }
    }
}

@Composable
fun TgRowItem(
    icon: Int,
    title: String,
    subtitle: String? = null,
    iconTint: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = title,
            colorFilter = ColorFilter.tint(iconTint ?: tg.textSecondary),
            modifier = Modifier.size(24.dp),
        )
        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (iconTint == tg.danger) tg.danger else tg.text,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = font,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = tg.textSecondary,
                    fontSize = 13.sp,
                    fontFamily = font,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

fun formatTgTime(ms: Long?): String {
    if (ms == null || ms <= 0L) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = ms }
    return when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) ->
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) < 7 ->
            SimpleDateFormat("EEE", Locale.getDefault()).format(Date(ms))
        else -> SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(Date(ms))
    }
}

fun formatTgClock(ms: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

fun formatTgDatePill(ms: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = ms }
    return when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) -> "Today"
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1 -> "Yesterday"
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) ->
            SimpleDateFormat("MMMM d", Locale.getDefault()).format(Date(ms))
        else -> SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date(ms))
    }
}

fun formatTgDuration(ms: Long?): String {
    val total = ((ms ?: 0L) / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(total / 60, total % 60)
}

fun formatTgBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024f * 1024f * 1024f))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024f * 1024f))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024f)
    else -> "$bytes B"
}

fun tgLastSeenLabel(lastSeenAt: Long?, online: Boolean): String {
    if (online) return "online"
    if (lastSeenAt == null || lastSeenAt <= 0L) return "last seen recently"
    val diffMin = ((System.currentTimeMillis() - lastSeenAt) / 60000L).coerceAtLeast(0L)
    return when {
        diffMin < 2 -> "last seen just now"
        diffMin < 60 -> "last seen $diffMin min ago"
        diffMin < 60 * 24 -> "last seen at ${formatTgClock(lastSeenAt)}"
        else -> "last seen ${formatTgTime(lastSeenAt)}"
    }
}
