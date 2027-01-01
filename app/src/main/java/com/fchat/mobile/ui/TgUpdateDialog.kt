package com.fchat.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.BuildConfig
import com.fchat.mobile.R
import com.fchat.mobile.data.AppUpdateInfo
import com.fchat.mobile.data.AppUpdater
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun TgUpdateDialog(
    info: AppUpdateInfo,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var downloading by remember(info.tagName) { mutableStateOf(false) }
    var progress by remember(info.tagName) { mutableFloatStateOf(0f) }
    var downloadedApk by remember(info.tagName) { mutableStateOf<File?>(null) }
    var needsInstallPerm by remember(info.tagName) { mutableStateOf(false) }

    fun triggerDownloadAndInstall() {
        val ready = downloadedApk
        if (ready != null && ready.exists()) {
            if (AppUpdater.canInstallPackages(context)) {
                needsInstallPerm = false
                runCatching { AppUpdater.installApk(context, ready) }
                    .onFailure { onToast(it.message ?: "Could not open installer") }
            } else {
                needsInstallPerm = true
                AppUpdater.openInstallPermissionSettings(context)
            }
            return
        }
        downloading = true
        progress = 0f
        scope.launch {
            runCatching {
                AppUpdater.downloadApk(context, info.apkUrl, info.sizeBytes) { p -> progress = p }
            }.onSuccess { file ->
                downloading = false
                downloadedApk = file
                if (AppUpdater.canInstallPackages(context)) {
                    needsInstallPerm = false
                    runCatching { AppUpdater.installApk(context, file) }
                        .onFailure { onToast(it.message ?: "Could not open installer") }
                } else {
                    needsInstallPerm = true
                }
            }.onFailure {
                downloading = false
                onToast(it.message ?: "Update download failed")
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        containerColor = tg.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(tg.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_download),
                        contentDescription = "App update",
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column {
                    Text("Update Available", color = tg.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = font)
                    Text(
                        text = "v${info.versionName} (build ${info.versionCode})" + if (info.sizeBytes > 0L) " • ${formatTgBytes(info.sizeBytes)}" else "",
                        color = tg.accent,
                        fontSize = 12.5.sp,
                        fontFamily = font,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Installed: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    color = tg.textSecondary,
                    fontSize = 12.5.sp,
                    fontFamily = font,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tg.chipBg)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(info.releaseNotes, color = tg.text, fontSize = 13.5.sp, lineHeight = 19.sp, fontFamily = font)
                }
                if (downloading) {
                    Spacer(Modifier.height(2.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = tg.accent,
                        trackColor = tg.chipBg,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    )
                    Text(
                        text = "Downloading update... ${(progress * 100).toInt()}%",
                        color = tg.textSecondary,
                        fontSize = 12.5.sp,
                        fontFamily = font,
                    )
                } else if (needsInstallPerm) {
                    Text(
                        text = "Enable \"Allow from this source\" in Android Settings, then tap Install Update.",
                        color = tg.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = font,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !downloading,
                onClick = { triggerDownloadAndInstall() },
            ) {
                val label = when {
                    downloading -> "Downloading..."
                    needsInstallPerm && !AppUpdater.canInstallPackages(context) -> "Allow & Install"
                    downloadedApk != null -> "Install Update"
                    else -> "Update Now"
                }
                Text(label, color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font)
            }
        },
        dismissButton = {
            if (!downloading) {
                TextButton(onClick = onDismiss) {
                    Text("Later", color = tg.textSecondary, fontFamily = font)
                }
            }
        },
    )
}
