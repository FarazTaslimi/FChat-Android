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
import com.fchat.mobile.data.FeatureCatalog
import com.fchat.mobile.data.Story

@Composable
fun StoriesTray(vm: FChatViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadPickedStory(uri)
    }
    Column(Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 5.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Stories", color = FChatColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("See all", color = FChatColors.PurpleBright, fontSize = 10.sp, modifier = Modifier.clickable {
                vm.openFeatureModule(FeatureCatalog.modules.first { it.title == "Stories & Highlights" })
            })
        }
        Spacer(Modifier.height(9.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 17.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp).clickable { picker.launch("*/*") }) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF9867EA), Color(0xFF39265F)))).border(1.dp, FChatColors.PurpleBright.copy(alpha = 0.75f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Add, null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.height(5.dp))
                Text("Your story", color = FChatColors.Muted, fontSize = 9.sp)
            }
            vm.stories.forEach { story ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp).clickable { vm.openStory(story) }) {
                    Box(Modifier.size(54.dp).clip(CircleShape).background(Color(0xFF29223F)).border(2.dp, if (story.viewed) Color.White.copy(alpha = 0.18f) else FChatColors.PurpleBright, CircleShape), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(46.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF9366FF), Color(0xFF345D87)))), contentAlignment = Alignment.Center) {
                            Text(story.displayName?.firstOrNull()?.uppercase() ?: "F", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(story.displayName ?: "FChaT", color = FChatColors.Muted, fontSize = 9.sp, maxLines = 1)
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
        containerColor = Color(0xFF171426),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(story.displayName ?: "Story", color = FChatColors.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close", tint = FChatColors.Muted) }
            }
        },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (itemUrl != null) {
                    val isVideo = story.items.firstOrNull()?.kind == "video" || story.kind == "video"
                    if (isVideo) {
                        FChatVideo(itemUrl, modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 360.dp).clip(RoundedCornerShape(18.dp)), loop = true)
                    } else {
                        FChatImage(itemUrl, contentDescription = "Story media", modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).clip(RoundedCornerShape(18.dp)))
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
                        Spacer(Modifier.width(5.dp)); Text("${story.viewsCount} views", color = FChatColors.Muted, fontSize = 10.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("❤️", "🔥", "😂", "😮", "🎉").forEach { emoji -> Text(emoji, modifier = Modifier.clickable { onReact(emoji) }.padding(5.dp), fontSize = 22.sp) }
                }
                OutlinedTextField(
                    value = reply, onValueChange = { reply = it.take(1000) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    placeholder = { Text("Reply to story…", color = FChatColors.Faint, fontSize = 11.sp) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = FChatColors.Text, unfocusedTextColor = FChatColors.Text, focusedBorderColor = FChatColors.PurpleBright, unfocusedBorderColor = FChatColors.Border)
                )
            }
        },
        confirmButton = { TextButton(onClick = { if (reply.isNotBlank()) onReply(reply) }) { Text("Send reply", color = FChatColors.PurpleBright) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = FChatColors.Muted) } }
    )
}
