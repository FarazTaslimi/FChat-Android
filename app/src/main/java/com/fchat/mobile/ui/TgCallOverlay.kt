package com.fchat.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fchat.mobile.R
import com.fchat.mobile.data.CallInfo
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.endCall
import com.fchat.mobile.data.joinCall
import com.fchat.mobile.data.leaveCall
import com.fchat.mobile.data.setCallState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TgCallOverlay(
    token: String,
    initialCall: CallInfo,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val font = LocalTgFont.current
    val scope = rememberCoroutineScope()
    var call by remember(initialCall.id) { mutableStateOf(initialCall) }
    var joined by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(true) }
    var video by remember { mutableStateOf(initialCall.kind == "video") }
    var hand by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }

    LaunchedEffect(initialCall.id) {
        runCatching { call = FcApi.joinCall(token, initialCall.id) }
        joined = true
    }

    LaunchedEffect(joined) {
        while (joined) {
            delay(1000)
            elapsedSec += 1
        }
    }

    DisposableEffect(initialCall.id) {
        onDispose {
            scope.launch { runCatching { FcApi.leaveCall(token, initialCall.id) } }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF1C2D3D), Color(0xFF0E1621), Color(0xFF142230))))
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = call.title ?: "${call.kind.replaceFirstChar { it.uppercase() }} Call",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = font,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (!joined) "Connecting..." else "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60),
                    color = Color(0xFFB5D2EC),
                    fontSize = 15.sp,
                    fontFamily = font,
                )
                Spacer(Modifier.height(36.dp))
                Box(
                    modifier = Modifier.size(144.dp).clip(CircleShape).background(Color(0x223390EC)),
                    contentAlignment = Alignment.Center,
                ) {
                    TgAvatar(call.id, call.title ?: "Call", null, size = 112.dp)
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "${call.participants.count { it.state == "joined" }.coerceAtLeast(1)} in call • E2EE flag active",
                    color = Color(0xFF9FB8D0),
                    fontSize = 13.sp,
                    fontFamily = font,
                )
            }

            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 36.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    CallControlBtn(R.drawable.ic_speaker, "Speaker", speaker) { speaker = !speaker }
                    CallControlBtn(R.drawable.ic_video, "Video", video) {
                        video = !video
                        scope.launch { runCatching { FcApi.setCallState(token, call.id, video = video) } }
                    }
                    CallControlBtn(R.drawable.ic_mic, if (muted) "Muted" else "Mute", muted) {
                        muted = !muted
                        scope.launch { runCatching { FcApi.setCallState(token, call.id, muted = muted) } }
                    }
                    CallControlBtn(R.drawable.ic_star, "Hand", hand) {
                        hand = !hand
                        scope.launch { runCatching { FcApi.setCallState(token, call.id, raisedHand = hand) } }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE53935))
                        .clickable {
                            scope.launch {
                                runCatching { FcApi.endCall(token, call.id) }
                                onDismiss()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painter = painterResource(R.drawable.ic_close), contentDescription = "End call", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}

@Composable
private fun CallControlBtn(icon: Int, label: String, active: Boolean, onClick: () -> Unit) {
    val font = LocalTgFont.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier.size(56.dp).clip(CircleShape).background(if (active) Color.White else Color(0x33FFFFFF)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = label,
                colorFilter = ColorFilter.tint(if (active) Color(0xFF17212B) else Color.White),
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color(0xFFD5E4F3), fontSize = 12.sp, fontFamily = font)
    }
}
