package com.fchat.mobile.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import coil.ImageLoader
import coil.request.ImageRequest
import okhttp3.OkHttpClient
import androidx.compose.ui.platform.LocalContext
import com.fchat.mobile.BuildConfig

/**
 * Loads short-lived FChaT media URLs with only the API-gate headers when the
 * URL is hosted by FChaT itself. S3 presigned URLs must not receive FChaT
 * credentials or a session bearer token.
 */
@Composable
fun FChatImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (url.isNullOrBlank()) return
    val context = LocalContext.current
    val imageLoader = remember(context.applicationContext) {
        val apiHost = runCatching { Uri.parse(BuildConfig.FCHAT_API_BASE_URL).host }.getOrNull()
        ImageLoader.Builder(context.applicationContext)
            .okHttpClient {
                OkHttpClient.Builder().addInterceptor { chain ->
                    val request = chain.request()
                    val targetHost = request.url.host
                    val builder = request.newBuilder()
                    if (!apiHost.isNullOrBlank() && targetHost.equals(apiHost, ignoreCase = true)) {
                        if (BuildConfig.FCHAT_API_KEY.isNotBlank()) builder.header("X-API-Key", BuildConfig.FCHAT_API_KEY)
                        builder.header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
                    }
                    // S3 and other media hosts never receive FChaT credentials.
                    chain.proceed(builder.build())
                }.build()
            }
            .build()
    }
    val request = remember(url) {
        ImageRequest.Builder(context).data(url).crossfade(true).build()
    }
    AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale
    )
}

@Composable
fun FChatVideo(
    url: String?,
    modifier: Modifier = Modifier,
    loop: Boolean = false
) {
    if (url.isNullOrBlank()) return
    val headers = remember(url) {
        val urlHost = runCatching { Uri.parse(url).host }.getOrNull()
        val apiHost = runCatching { Uri.parse(BuildConfig.FCHAT_API_BASE_URL).host }.getOrNull()
        buildMap {
            if (!urlHost.isNullOrBlank() && urlHost.equals(apiHost, ignoreCase = true)) {
                if (BuildConfig.FCHAT_API_KEY.isNotBlank()) put("X-API-Key", BuildConfig.FCHAT_API_KEY)
                put("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
            }
        }
    }
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { context ->
            android.widget.VideoView(context).apply {
                tag = url
                setVideoURI(Uri.parse(url), headers)
                setOnPreparedListener { player ->
                    player.isLooping = loop
                    start()
                }
            }
        },
        update = { videoView ->
            if (videoView.tag != url) {
                videoView.tag = url
                videoView.setVideoURI(Uri.parse(url), headers)
                videoView.setOnPreparedListener { player ->
                    player.isLooping = loop
                    videoView.start()
                }
            }
        },
        onRelease = { videoView -> runCatching { videoView.stopPlayback() } }
    )
}
