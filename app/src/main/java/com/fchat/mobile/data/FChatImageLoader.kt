package com.fchat.mobile.data

import android.content.Context
import coil.ImageLoader
import coil.request.CachePolicy
import com.fchat.mobile.BuildConfig
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Shared Coil ImageLoader that attaches FChat API gate headers ONLY when loading
 * from the FChat backend host (local storage driver) and NEVER sends Authorization
 * or browser headers to S3 presigned URLs or FChat media endpoints.
 */
object FChatImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: build(context.applicationContext).also { instance = it }
        }
    }

    private fun build(appContext: Context): ImageLoader {
        val fchatHost = runCatching { java.net.URI(BuildConfig.FCHAT_API_BASE_URL).host }.getOrNull()
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request()
                val sameHost = fchatHost != null && req.url.host.equals(fchatHost, ignoreCase = true)
                val next = if (sameHost) {
                    req.newBuilder()
                        .header("X-API-Key", BuildConfig.FCHAT_API_KEY)
                        .header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
                        .build()
                } else {
                    req
                }
                chain.proceed(next)
            }
            .build()
        return ImageLoader.Builder(appContext)
            .okHttpClient(okHttp)
            .crossfade(true)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .build()
    }
}
