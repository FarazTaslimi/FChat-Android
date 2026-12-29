package com.fchat.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.data.QuickReply
import com.fchat.mobile.data.SearchMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Waveform player for voice messages with a seek bar. */
@Composable
fun VoiceWaveform(
    seed: String,
    progress: Float,
    active: Boolean,
    color: Color,
    mutedColor: Color,
    onSeek: (Float) -> Unit
) {
    val bars = 34
    Canvas(
        modifier = Modifier.width(170.dp).height(26.dp).pointerInput(seed) {
            detectTapGestures { offset -> onSeek((offset.x / size.width).coerceIn(0f, 1f)) }
        }
    ) {
        val slot = size.width / bars
        val barWidth = slot * 0.58f
        for (i in 0 until bars) {
            val h = (((seed.hashCode() + i * 37) and 0x7fffffff) % 55 + 35) / 100f
            val height = size.height * h
            val x = i * slot
            val top = (size.height - height) / 2f
            drawRoundRect(
                color = if (active && i.toFloat() / bars <= progress) color else mutedColor,
                topLeft = Offset(x, top),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/** Full-screen media viewer with a save button. */
@Composable
fun MediaViewerOverlay(vm: FChatViewModel) {
    val url = vm.viewerUrl ?: return
    Box(Modifier.fillMaxSize().background(Color(0xF207060E)).clickable { vm.closeViewer() }) {
        FChatImage(
            url = url,
            contentDescription = "Shared media",
            modifier = Modifier.fillMaxSize().padding(top = 64.dp, bottom = 56.dp).align(Alignment.Center),
            contentScale = ContentScale.Fit
        )
        Row(
            Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable { vm.closeViewer() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Close, "Close viewer", tint = Color.White) }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))
                    .clickable { vm.saveMedia(url, "fchat-${System.currentTimeMillis()}.jpg") },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Download, "Save media", tint = Color.White) }
        }
        Text(
            "Tap Save to keep this file in Downloads/FChaT.",
            color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp)
        )
    }
}

/** Shows an AI answer: a translation or a chat summary. */
@Composable
fun AiOutputDialog(vm: FChatViewModel) {
    val title = vm.aiOutputTitle ?: return
    val text = vm.aiOutputText.orEmpty()
    AlertDialog(
        onDismissRequest = { vm.closeAiOutput() },
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, color = FChatColors.Text, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(text, color = FChatColors.Text, fontSize = 13.sp, lineHeight = 19.sp)
            }
        },
        confirmButton = { TextButton(onClick = { vm.closeAiOutput() }) { Text("Close", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold) } }
    )
}

/** PIN lock screen shown over the app when App lock is on. */
@Composable
fun LockScreen(vm: FChatViewModel) {
    var pin by remember { mutableStateOf("") }
    LaunchedEffect(pin) {
        if (pin.length == 4) {
            vm.unlock(pin)
            if (vm.isLocked) pin = ""
        }
    }
    Column(
        Modifier.fillMaxSize().background(FChatColors.Background).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BrandMark(size = 64.dp)
        Spacer(Modifier.height(18.dp))
        Text("FChaT is locked", color = FChatColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Enter your 4-digit PIN.", color = FChatColors.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { index ->
                Box(
                    Modifier.size(16.dp).clip(CircleShape)
                        .background(if (index < pin.length) FChatColors.PurpleBright else FChatColors.InputFill)
                        .border(1.dp, FChatColors.Border, CircleShape)
                )
            }
        }
        vm.error?.let { message ->
            Text(message, color = FChatColors.Danger, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp))
        }
        Spacer(Modifier.height(26.dp))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "del")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            keys.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { key ->
                        Box(
                            Modifier.size(68.dp).clip(CircleShape).background(FChatColors.InputFill)
                                .clickable(enabled = key.isNotBlank()) {
                                    if (key == "del") pin = pin.dropLast(1) else if (pin.length < 4) pin += key
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (key == "del") Icon(Icons.Outlined.Backspace, "Delete digit", tint = FChatColors.Muted)
                            else Text(key, color = FChatColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

/** One-tap smart replies above the message field. */
@Composable
fun SmartRepliesRow(vm: FChatViewModel) {
    if (vm.smartReplies.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        vm.smartReplies.take(4).forEach { reply ->
            Box(
                Modifier.clip(RoundedCornerShape(16.dp)).background(FChatColors.InputFill)
                    .border(1.dp, FChatColors.Purple.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .clickable { vm.clearSmartReplies(); vm.sendMessage(reply) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(reply, color = FChatColors.Text, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
            }
        }
    }
}

/** Sticker picker. Sends a sticker message from an installed pack. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerPickerSheet(vm: FChatViewModel, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { vm.loadStickers() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = FChatColors.Faint) }
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            Text("Stickers", color = FChatColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            if (vm.stickers.isEmpty()) {
                Text("No stickers yet. Install a sticker pack in Explore → Media & Stickers.", color = FChatColors.Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 20.dp))
            } else {
                LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vm.stickers.size, key = { vm.stickers[it].id }) { index ->
                        val sticker = vm.stickers[index]
                        Box(
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(FChatColors.InputFill)
                                .clickable { vm.sendSticker(sticker); onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            FChatImage(sticker.media?.url, contentDescription = "Sticker", modifier = Modifier.size(72.dp), contentScale = ContentScale.Fit)
                        }
                    }
                }
            }
        }
    }
}

/** Quick replies: pick one to fill the message field, or manage the list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickRepliesSheet(vm: FChatViewModel, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = FChatColors.Faint) }
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            Text("Quick replies", color = FChatColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallInput(title, { title = it.take(60) }, "Title", Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                SmallInput(body, { body = it.take(2000) }, "Text", Modifier.weight(2f))
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.addQuickReply(title, body); title = ""; body = "" },
                enabled = title.isNotBlank() && body.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FChatColors.Purple)
            ) { Text("Save quick reply", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(10.dp))
            if (vm.quickReplies.isEmpty()) {
                Text("No quick replies yet. Add one above.", color = FChatColors.Faint, fontSize = 11.sp)
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(vm.quickReplies, key = { it.id }) { reply ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(FChatColors.InputFill)
                                .clickable { vm.useQuickReply(reply); onDismiss() }.padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(reply.title, color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(reply.body, color = FChatColors.Muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { vm.deleteQuickReply(reply) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Outlined.DeleteOutline, "Delete quick reply", tint = FChatColors.Danger, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallInput(value: String, onValueChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = true,
        placeholder = { Text(hint, color = FChatColors.Faint, fontSize = 11.sp) },
        shape = RoundedCornerShape(13.dp),
        textStyle = MaterialTheme.typography.bodySmall.copy(color = FChatColors.Text, fontSize = 12.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = FChatColors.Text,
            unfocusedTextColor = FChatColors.Text,
            focusedBorderColor = FChatColors.PurpleBright,
            unfocusedBorderColor = FChatColors.Border,
            focusedContainerColor = FChatColors.InputFill,
            unfocusedContainerColor = FChatColors.InputFillSoft,
            cursorColor = FChatColors.PurpleBright
        )
    )
}

/** Pick a later time for the current draft message. */
@Composable
fun ScheduleMessageDialog(vm: FChatViewModel, text: String, onDismiss: () -> Unit) {
    val presets = listOf(1 to "In 1 minute", 10 to "In 10 minutes", 60 to "In 1 hour", 180 to "In 3 hours", 1440 to "Tomorrow")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Schedule message", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(if (text.isBlank()) "Type a message first, then choose a time." else "The message sends later: \"${text.take(80)}\"", color = FChatColors.Muted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(12.dp))
                presets.forEach { (minutes, label) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp)).background(FChatColors.InputFill)
                            .clickable(enabled = text.isNotBlank()) { vm.scheduleMessage(text, minutes); onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Schedule, null, tint = FChatColors.PurpleBright, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(9.dp))
                        Text(label, color = FChatColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = FChatColors.Muted) } }
    )
}

/** List of pending scheduled messages in the open chat. */
@Composable
fun ScheduledMessagesDialog(vm: FChatViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Scheduled messages", color = FChatColors.Text, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                if (vm.scheduledMessages.isEmpty()) Text("No scheduled messages in this chat.", color = FChatColors.Muted, fontSize = 12.sp)
                vm.scheduledMessages.forEach { item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.body.ifBlank { item.kind }, color = FChatColors.Text, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(item.scheduledFor)), color = FChatColors.Muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { vm.cancelScheduled(item) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, "Cancel scheduled message", tint = FChatColors.Danger, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = FChatColors.PurpleBright) } }
    )
}

/** Search inside the open chat. */
@Composable
fun ChatSearchPanel(vm: FChatViewModel, onClose: () -> Unit) {
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(FChatColors.Surface).border(1.dp, FChatColors.Border, RoundedCornerShape(18.dp)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, null, tint = FChatColors.Faint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            BasicSearchField(query, { query = it; vm.searchInChat(it) }, Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) { Icon(Icons.Outlined.Close, "Close search", tint = FChatColors.Muted, modifier = Modifier.size(18.dp)) }
        }
        if (query.isBlank()) {
            Text("Search messages in this chat.", color = FChatColors.Faint, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
        } else if (vm.chatSearchResults.isEmpty()) {
            Text("No messages found.", color = FChatColors.Faint, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
        } else {
            Column(Modifier.fillMaxWidth().heightIn(max = 200.dp).verticalScroll(rememberScrollState()).padding(top = 4.dp)) {
                vm.chatSearchResults.forEach { result: SearchMessage ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Text("${result.senderName} · ${formatChatTime(result.createdAt)}", color = FChatColors.PurpleBright, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        Text(result.body.ifBlank { result.kind }, color = FChatColors.Text, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun BasicSearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        modifier = modifier,
        textStyle = MaterialTheme.typography.bodySmall.copy(color = FChatColors.Text, fontSize = 13.sp),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(FChatColors.PurpleBright),
        decorationBox = { inner -> Box { if (value.isEmpty()) Text("Search in chat…", color = FChatColors.Faint, fontSize = 12.sp); inner() } }
    )
}
