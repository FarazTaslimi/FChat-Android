package com.fchat.mobile.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fchat.mobile.R
import com.fchat.mobile.data.CallInfo
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.RealtimeClient
import com.fchat.mobile.data.endCall
import com.fchat.mobile.data.joinCall
import com.fchat.mobile.data.leaveCall
import com.fchat.mobile.data.setCallState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun callClock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(total / 60, total % 60)
}

/** Full-screen voice/video call page with controls. */
@Composable
internal fun CallOverlay(
    token: String,
    initial: CallInfo,
    me: FcUser?,
    realtime: RealtimeClient?,
    t: ChatStrings,
    font: FontFamily,
    chatName: String,
    onEnded: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var call by remember(initial.id) { mutableStateOf(initial) }
    var joined by remember(initial.id) { mutableStateOf(false) }
    var muted by remember(initial.id) { mutableStateOf(false) }
    var speaker by remember(initial.id) { mutableStateOf(true) }
    var videoOn by remember(initial.id) { mutableStateOf(initial.kind == "video") }
    var handRaised by remember(initial.id) { mutableStateOf(false) }
    var screenShare by remember(initial.id) { mutableStateOf(false) }
    var showParticipants by remember(initial.id) { mutableStateOf(false) }
    var seconds by remember(initial.id) { mutableLongStateOf(0L) }

    LaunchedEffect(initial.id) {
        try {
            call = FcApi.joinCall(token, initial.id)
        } catch (_: Exception) {
            call = initial
        }
        joined = true
    }

    LaunchedEffect(initial.id, joined) {
        while (true) {
            delay(1000)
            if (joined) seconds += 1
        }
    }

    DisposableEffect(initial.id) {
        onDispose {
            scope.launch {
                runCatching { FcApi.leaveCall(token, initial.id) }
            }
        }
    }

    fun end() {
        scope.launch {
            runCatching { FcApi.endCall(token, call.id) }
            runCatching { FcApi.leaveCall(token, call.id) }
            onEnded()
        }
    }

    fun toggle(field: String) {
        when (field) {
            "mute" -> {
                muted = !muted
                scope.launch { runCatching { FcApi.setCallState(token, call.id, muted = muted) } }
            }
            "video" -> {
                videoOn = !videoOn
                scope.launch { runCatching { FcApi.setCallState(token, call.id, video = videoOn) } }
            }
            "hand" -> {
                handRaised = !handRaised
                scope.launch { runCatching { FcApi.setCallState(token, call.id, raisedHand = handRaised) } }
            }
            "screen" -> {
                screenShare = !screenShare
                scope.launch { runCatching { FcApi.setCallState(token, call.id, screenShare = screenShare) } }
            }
        }
    }

    val others = call.participants.filter { it.userId != me?.id && it.state == "joined" }
    val title = others.firstOrNull()?.displayName ?: call.title?.takeIf { it.isNotBlank() } ?: chatName

    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF141235), Color(0xFF070B19), Color(0xFF04060E)))),
        ) {
            // Remote video area placeholder (real video renders here when connected).
            Column(
                Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(22.dp))
                Text(
                    text = if (videoOn) t.videoCall else t.voiceCall,
                    color = ChatColors.Preview,
                    fontSize = 12.sp,
                    fontFamily = font,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = font,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (!joined) t.connecting else if (others.isEmpty()) t.calling else callClock(seconds * 1000L),
                    color = ChatColors.Accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = font,
                )
                Spacer(Modifier.height(20.dp))
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF8F5BFF), Color(0xFF4E54FF))))
                        .border(3.dp, Color(0x889B7BFF), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initials(title),
                        color = Color.White,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = font,
                    )
                }
                if (videoOn) {
                    Box(
                        modifier = Modifier
                            .padding(top = 14.dp)
                            .size(width = 96.dp, height = 128.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xCC11162E))
                            .border(1.dp, Color(0x559B7BFF), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_camera),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(ChatColors.Preview),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))

                if (showParticipants) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .glassSurface(20.dp, borderAlpha = 0.3f)
                            .padding(12.dp),
                    ) {
                        Text(text = t.participants, color = ChatColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                        Spacer(Modifier.height(6.dp))
                        call.participants.forEach { participant ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AvatarImage(name = participant.displayName, avatarUrl = null, modifier = Modifier.size(30.dp))
                                Text(
                                    text = participant.displayName + if (participant.userId == me?.id) " (${t.you})" else "",
                                    color = ChatColors.Text,
                                    fontSize = 13.sp,
                                    fontFamily = font,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = participant.state + if (participant.muted) " · ${t.mute}" else "",
                                    color = ChatColors.Faint,
                                    fontSize = 11.sp,
                                    fontFamily = font,
                                )
                            }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CallControl(
                        icon = if (muted) R.drawable.ic_bell_off else R.drawable.ic_mic,
                        label = if (muted) t.unmute else t.mute,
                        active = muted,
                        font = font,
                    ) { toggle("mute") }
                    CallControl(
                        icon = R.drawable.ic_speaker,
                        label = t.speaker,
                        active = speaker,
                        font = font,
                    ) { speaker = !speaker }
                    CallControl(
                        icon = R.drawable.ic_camera,
                        label = t.voiceCall.replace("Voice", "Video"),
                        active = videoOn,
                        font = font,
                    ) { toggle("video") }
                    CallControl(
                        icon = R.drawable.ic_refresh,
                        label = t.flipCamera,
                        active = false,
                        font = font,
                    ) { onToast(t.chatUpdated) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CallControl(
                        icon = R.drawable.ic_screen_share,
                        label = t.screenShare,
                        active = screenShare,
                        font = font,
                    ) { toggle("screen") }
                    CallControl(
                        icon = R.drawable.ic_user,
                        label = t.raiseHand,
                        active = handRaised,
                        font = font,
                    ) { toggle("hand") }
                    CallControl(
                        icon = R.drawable.ic_dots,
                        label = t.participants,
                        active = showParticipants,
                        font = font,
                    ) { showParticipants = !showParticipants }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(64.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFFFF5D7A), Color(0xFFD63F7A))))
                                .clickable { end() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_call),
                                contentDescription = t.endCall,
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(24.dp).graphicsRotate(135f),
                            )
                        }
                        Text(
                            text = t.endCall,
                            color = ChatColors.Danger,
                            fontSize = 10.5.sp,
                            fontFamily = font,
                            modifier = Modifier.padding(top = 5.dp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.graphicsRotate(degrees: Float): Modifier = this.rotate(degrees)

@Composable
private fun CallControl(
    icon: Int,
    label: String,
    active: Boolean,
    font: FontFamily,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(64.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xCC6A45D8) else Color(0xCC1A2040))
                .border(1.dp, if (active) Color(0x889B7BFF) else Color(0x33FFFFFF), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = label,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = label,
            color = ChatColors.Preview,
            fontSize = 10.sp,
            fontFamily = font,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}

/** Small incoming-call card shown over the current chat. */
@Composable
internal fun IncomingCallCard(
    call: CallInfo,
    t: ChatStrings,
    font: FontFamily,
    onDecline: () -> Unit,
    onAccept: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color(0xCC04060E)).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().glassSurface(26.dp, borderAlpha = 0.4f).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AvatarImage(name = call.title ?: "User", avatarUrl = null, modifier = Modifier.size(76.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = call.title?.takeIf { it.isNotBlank() } ?: t.incomingCall,
                color = ChatColors.Text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = font,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (call.kind == "video") t.videoCall else t.voiceCall,
                color = ChatColors.Preview,
                fontSize = 12.5.sp,
                fontFamily = font,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassButton(text = t.decline, primary = false, enabled = true, busy = false, modifier = Modifier.weight(1f), onClick = onDecline)
                GlassButton(text = t.accept, primary = true, enabled = true, busy = false, modifier = Modifier.weight(1f), onClick = onAccept)
            }
        }
    }
}
