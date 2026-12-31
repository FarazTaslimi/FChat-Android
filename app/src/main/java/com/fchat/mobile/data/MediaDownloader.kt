package com.fchat.mobile.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.fchat.mobile.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/** Downloads media files and saves them to the device Downloads folder. */
object MediaDownloader {
    private val client = OkHttpClient()

    fun absolute(url: String): String {
        if (url.startsWith("http://") || url.startsWith("https://")) return url
        return BuildConfig.FCHAT_API_BASE_URL.trimEnd('/') + "/" + url.removePrefix("/")
    }

    private fun isFcHost(url: String): Boolean = runCatching {
        val host = java.net.URI(url).host
        host == java.net.URI(BuildConfig.FCHAT_API_BASE_URL).host
    }.getOrDefault(false)

    fun fetch(url: String): ByteArray? = runCatching {
        val full = absolute(url)
        val builder = Request.Builder().url(full)
        if (isFcHost(full)) {
            builder.header("X-API-Key", BuildConfig.FCHAT_API_KEY)
            builder.header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
        }
        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.bytes()
        }
    }.getOrNull()

    fun save(context: Context, bytes: ByteArray, name: String, mimeType: String): String? = runCatching {
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "fchat_file" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safe)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/FChat")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return null
            safe
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val file = File(dir, safe)
            file.writeBytes(bytes)
            file.absolutePath
        }
    }.getOrNull()
}
