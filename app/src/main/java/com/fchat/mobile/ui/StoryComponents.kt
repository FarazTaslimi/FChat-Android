package com.fchat.mobile.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.data.Story

@Composable
fun StoriesTray(vm: FChatViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadPickedStory(uri)
    }
    Column(Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 5.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Stories", color = FChatColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("See all", color = FChatColors.PurpleBright, fontSize = 10.sp, modifier = Modifier.clickable {
                vm.openFeature("Stories & Highlights")
            })
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(60.dp).clickable { picker.launch("*/*") }) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(FChatColors.Purple, Color(0xFF39265F))))
                        .border(1.dp, FChatColors.PurpleBright.copy(alpha = 0.75f), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Outlined.Add, "Add story", tint = Color.White, modifier = Modifier.size(25.dp)) }
                Spacer(Modifier.height(5.dp))
                Text("Your story", color = FChatColors.Muted, fontSize = 9.sp, maxLines = 1)
            }
            vm.stories.forEach { story ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(60.dp).clickable { vm.openStory(story) }) {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape)
                            .background(FChatColors.SurfaceSoft)
                            .border(2.dp, if (story.viewed) Color.White.copy(alpha = 0.18f) else FChatColors.PurpleBright, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Avatar(story.displayName ?: "F", 47.dp, imageUrl = story.avatarUrl)
                        if (story.mine) {
                            Box(Modifier.align(Alignment.BottomEnd).size(17.dp).clip(CircleShape).background(FChatColors.Purple), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Visibility, null, tint = Color.White, modifier = Modifier.size(9.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(story.displayName?.substringBefore(" ") ?: "FChaT", color = FChatColors.Muted, fontSize = 9.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun StoryViewerDialog(story: Story, onDismiss: () -> Unit, onReact: (String) -> Unit, onReply: (String) -> Unit) {
    var reply by remember(story.id) { mutableStateOf("") }
    val itemUrl = story.items.firstOrNull()?.media?.url
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(26.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(story.displayName ?: "Story", 36.dp, imageUrl = story.avatarUrl)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(story.displayName ?: "Story", color = FChatColors.Text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(if (story.createdAt != null) formatChatTime(story.createdAt) else "Story", color = FChatColors.Faint, fontSize = 9.sp)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close", tint = FChatColors.Muted) }
            }
        },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (itemUrl != null) {
                    val isVideo = story.items.firstOrNull()?.kind == "video" || story.kind == "video"
                    if (isVideo) {
                        FChatVideo(itemUrl, modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 380.dp).clip(RoundedCornerShape(18.dp)), loop = true)
                    } else {
                        FChatImage(itemUrl, contentDescription = "Story media", modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).clip(RoundedCornerShape(18.dp)))
                    }
                } else {
                    Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFF56358E), Color(0xFF171D3C)))), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.AutoAwesome, null, tint = FChatColors.Lavender, modifier = Modifier.size(54.dp))
                    }
                }
                if (!story.caption.isNullOrBlank()) Text(story.caption, color = FChatColors.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                if (story.mine) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Outlined.Visibility, null, tint = FChatColors.Muted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("${story.viewsCount} views", color = FChatColors.Muted, fontSize = 10.sp)
                    }
                }
                if (!story.mine) {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf("❤️", "🔥", "😂", "😮", "🎉").forEach { emoji ->
                            Text(emoji, modifier = Modifier.clip(CircleShape).clickable { onReact(emoji) }.padding(7.dp), fontSize = 22.sp)
                        }
                    }
                    OutlinedTextField(
                        value = reply, onValueChange = { reply = it.take(1000) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        placeholder = { Text("Reply to story…", color = FChatColors.Faint, fontSize = 11.sp) },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright, unfocusedBorderColor = FChatColors.Border)
                    )
                }
            }
        },
        confirmButton = {
            if (!story.mine) TextButton(onClick = { if (reply.isNotBlank()) onReply(reply) }) { Text("Send reply", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold) }
            else TextButton(onClick = onDismiss) { Text("Done", color = FChatColors.PurpleBright, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            if (!story.mine) TextButton(onClick = onDismiss) { Text("Close", color = FChatColors.Muted) }
        }
    )
}
