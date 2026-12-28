package com.fchat.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Shared visual pieces used by every FChaT screen. */
@Composable
fun BrandMark(size: Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.31f))
            .background(Brush.linearGradient(listOf(Color(0xFFB18AFF), Color(0xFF7045D6), Color(0xFF38236E))))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(size * 0.31f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Forum, null, tint = Color.White, modifier = Modifier.size(size * 0.52f))
        Box(Modifier.align(Alignment.BottomEnd).padding(end = size * 0.17f, bottom = size * 0.16f).size(size * 0.12f).clip(CircleShape).background(Color(0xFFD8C9FF)))
    }
}

@Composable
fun Avatar(name: String, size: Dp, online: Boolean = false, imageUrl: String? = null) {
    val palette = listOf(
        listOf(Color(0xFF9867EA), Color(0xFF453078)),
        listOf(Color(0xFF4D9AA4), Color(0xFF28545F)),
        listOf(Color(0xFFDB8C7B), Color(0xFF7C435E)),
        listOf(Color(0xFF6489D8), Color(0xFF39477E)),
        listOf(Color(0xFFB98B54), Color(0xFF694C65))
    )
    val colors = palette[abs(name.hashCode()) % palette.size]
    Box(Modifier.size(size)) {
        Box(
            Modifier.fillMaxSize().clip(CircleShape)
                .background(Brush.linearGradient(colors))
                .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (!imageUrl.isNullOrBlank()) {
                FChatImage(imageUrl, contentDescription = "$name avatar", modifier = Modifier.fillMaxSize().clip(CircleShape))
            } else {
                Text(name.trim().take(1).uppercase().ifBlank { "F" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
            }
        }
        if (online) Box(Modifier.align(Alignment.BottomEnd).size(size * 0.23f).clip(CircleShape).background(FChatColors.Green).border(2.dp, FChatColors.Background, CircleShape))
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    radius: Dp = 22.dp,
    innerPadding: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(Color(0xFF29233F).copy(alpha = 0.72f), Color(0xFF171526).copy(alpha = 0.86f))))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(radius))
            .padding(innerPadding),
        content = content
    )
}

@Composable
fun FChatTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        placeholder = { Text(hint, color = FChatColors.Faint, fontSize = 13.sp) },
        leadingIcon = leading,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(17.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = FChatColors.Text,
            unfocusedTextColor = FChatColors.Text,
            focusedBorderColor = FChatColors.PurpleBright.copy(alpha = 0.65f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.11f),
            focusedContainerColor = Color.White.copy(alpha = 0.055f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.045f),
            cursorColor = FChatColors.PurpleBright
        )
    )
}

@Composable
fun PrimaryButton(label: String, loading: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !loading,
        modifier = modifier.height(51.dp),
        shape = RoundedCornerShape(17.dp),
        colors = ButtonDefaults.buttonColors(containerColor = FChatColors.Purple, disabledContainerColor = FChatColors.Purple.copy(alpha = 0.5f)),
        contentPadding = PaddingValues(horizontal = 18.dp)
    ) {
        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        else {
            Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp)); Icon(Icons.Outlined.ArrowForward, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape)
            .background(if (selected) Brush.linearGradient(listOf(Color(0xFF8A61EB), Color(0xFF6344BC))) else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.035f))))
            .border(1.dp, if (selected) Color.White.copy(alpha = 0.19f) else Color.White.copy(alpha = 0.055f), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp)
    ) { Text(label, color = if (selected) Color.White else FChatColors.Muted, fontSize = 10.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), color = FChatColors.Faint, fontSize = 9.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.05f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = FChatColors.PurpleBright.copy(alpha = 0.8f), modifier = Modifier.size(27.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, color = FChatColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text(subtitle, color = FChatColors.Muted, fontSize = 11.sp, lineHeight = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
fun GlassDialog(
    onDismiss: () -> Unit,
    title: String,
    confirmLabel: String = "OK",
    confirmEnabled: Boolean = true,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF211D35),
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, color = FChatColors.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = { Column { content() } },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirmLabel, color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = FChatColors.Muted) } }
    )
}

fun formatTime(timestamp: Long?): String {
    if (timestamp == null || timestamp <= 0L) return ""
    return runCatching { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp)) }.getOrDefault("")
}

fun formatChatTime(timestamp: Long?): String {
    if (timestamp == null || timestamp <= 0L) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestamp }
    return when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) ->
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1 ->
            "Yesterday"
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) ->
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
        else -> SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(Date(timestamp))
    }
}

fun formatDateHeader(timestamp: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestamp }
    return when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) -> "Today"
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1 -> "Yesterday"
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) -> SimpleDateFormat("MMMM d", Locale.getDefault()).format(Date(timestamp))
        else -> SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
    }
}

fun formatLastSeen(timestamp: Long?): String {
    if (timestamp == null || timestamp <= 0L) return "last seen recently"
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 120_000L -> "online"
        diff < 3_600_000L -> "last seen ${diff / 60_000L} min ago"
        diff < 86_400_000L -> "last seen ${diff / 3_600_000L} h ago"
        else -> "last seen ${formatChatTime(timestamp)}"
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

fun kindLabel(kind: String?): String = when (kind) {
    "photo" -> "Photo"
    "voice" -> "Voice message"
    "video" -> "Video"
    "video_note" -> "Video message"
    "audio" -> "Audio"
    "document" -> "Document"
    "poll" -> "Poll"
    "sticker" -> "Sticker"
    else -> "No messages yet"
}
