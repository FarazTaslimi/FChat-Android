package com.fchat.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.webrtc.SurfaceViewRenderer

/** Full-screen voice and video call UI. */
@Composable
fun CallOverlay(vm: FChatViewModel) {
    val call = vm.activeCall ?: return
    val chat = vm.chats.firstOrNull { it.id == call.chatId }
    val name = call.title?.takeIf { it.isNotBlank() }
        ?: chat?.name
        ?: call.participants.firstOrNull { it.userId != vm.user?.id && !it.displayName.isNullOrBlank() }?.displayName
        ?: if (call.kind == "video") "Video call" else "Voice call"
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(call.id) {
        while (true) {
            seconds = ((System.currentTimeMillis() - vm.callStartedAt) / 1000L).toInt().coerceAtLeast(0)
            delay(500L)
        }
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF17132E), Color(0xFF07060E))))) {
        if (vm.callVideo) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context -> SurfaceViewRenderer(context) },
                update = { renderer -> vm.attachCallRenderer(renderer) },
                onRelease = { vm.detachCallRenderer() }
            )
        }
        Column(
            modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(52.dp))
            Avatar(name, 96.dp)
            Spacer(Modifier.height(16.dp))
            Text(name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                if (vm.callConnected) formatCallDuration(seconds) else vm.callStatusText.ifBlank { "Calling…" },
                color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp
            )
            if (call.kind == "video" && vm.callConnected) {
                Text("Video uses the front camera. Tap End to stop.", color = Color.White.copy(alpha = 0.45f), fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                CallControl(
                    icon = if (vm.callMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                    label = if (vm.callMuted) "Unmute" else "Mute",
                    active = vm.callMuted
                ) { vm.toggleCallMute() }
                CallControl(Icons.Outlined.CallEnd, "End", danger = true) { vm.endCall() }
            }
            Spacer(Modifier.height(36.dp))
        }
    }
}

@Composable
private fun CallControl(icon: ImageVector, label: String, active: Boolean = false, danger: Boolean = false, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(62.dp).clip(CircleShape)
                .background(if (danger) Color(0xFFE5484D) else if (active) Color.White else Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = if (danger) Color.White else if (active) Color(0xFF17132E) else Color.White, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(7.dp))
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
    }
}

@Composable
fun IncomingCallDialog(vm: FChatViewModel) {
    val call = vm.incomingCall ?: return
    val chat = vm.chats.firstOrNull { it.id == call.chatId }
    val name = call.title?.takeIf { it.isNotBlank() } ?: chat?.name ?: "FChaT"
    AlertDialog(
        onDismissRequest = { vm.declineIncomingCall() },
        containerColor = FChatColors.Surface,
        shape = RoundedCornerShape(26.dp),
        icon = { Avatar(name, 58.dp) },
        title = { Text("Incoming ${call.kind} call", color = FChatColors.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = { Text(name, color = FChatColors.Muted, fontSize = 13.sp) },
        confirmButton = {
            TextButton(onClick = { vm.acceptIncomingCall() }) {
                Icon(Icons.Outlined.Call, null, tint = FChatColors.Green, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Accept", color = FChatColors.Green, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { vm.declineIncomingCall() }) {
                Icon(Icons.Outlined.CallEnd, null, tint = FChatColors.Danger, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Decline", color = FChatColors.Danger, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun formatCallDuration(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
