package com.fchat.mobile.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.fchat.mobile.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val tagName: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val releaseNotes: String,
)

/** Checks GitHub Releases for newer signed APKs, downloads them, and launches Android's installer. */
object AppUpdater {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val repo = BuildConfig.GITHUB_REPO.trim().trim('/')
        if (repo.isBlank()) return@withContext null

        val req = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "FChat-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@withContext null
            val text = res.body?.string().orEmpty()
            if (text.isBlank()) return@withContext null

            val json = JSONObject(text)
            if (json.optBoolean("draft", false)) return@withContext null

            val tagName = json.optString("tag_name", "").trim()
            val body = json.optString("body", "").trim()
            val remoteCode = parseVersionCode(tagName, body) ?: return@withContext null
            if (remoteCode <= BuildConfig.VERSION_CODE) return@withContext null

            val assets = json.optJSONArray("assets") ?: return@withContext null
            var apkUrl = ""
            var sizeBytes = 0L
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val url = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                    apkUrl = url
                    sizeBytes = asset.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isBlank()) return@withContext null

            val cleanName = tagName.removePrefix("v").ifBlank { json.optString("name", "Update") }
            AppUpdateInfo(
                versionCode = remoteCode,
                versionName = cleanName,
                tagName = tagName,
                apkUrl = apkUrl,
                sizeBytes = sizeBytes,
                releaseNotes = body.ifBlank { "Bug fixes and improvements." },
            )
        }
    }

    internal fun parseVersionCode(tagName: String, body: String): Int? {
        Regex("versionCode\\s+(\\d+)").find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
            return it
        }
        val clean = tagName.removePrefix("v").substringBefore("-")
        val parts = clean.split(".").mapNotNull { it.toIntOrNull() }
        return when {
            parts.size >= 3 && parts[0] == 1 && parts[1] == 0 -> 10 + parts[2]
            parts.size >= 3 -> parts[0] * 10000 + parts[1] * 100 + parts[2]
            parts.size == 1 -> parts[0]
            else -> null
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        expectedBytes: Long,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply {
            if (exists()) listFiles()?.forEach { runCatching { it.delete() } }
            mkdirs()
        }
        val target = File(dir, "FChat-update.apk")
        val req = Request.Builder()
            .url(apkUrl)
            .header("User-Agent", "FChat-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Download failed (HTTP ${res.code})")
            val body = res.body ?: error("Empty download response")
            val total = body.contentLength().takeIf { it > 0L } ?: expectedBytes
            var downloaded = 0L
            var lastReported = -1
            val buf = ByteArray(16 * 1024)

            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != lastReported && (pct % 2 == 0 || pct == 100)) {
                                lastReported = pct
                                withContext(Dispatchers.Main) {
                                    onProgress(pct / 100f)
                                }
                            }
                        }
                    }
                }
            }
        }
        target
    }

    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
