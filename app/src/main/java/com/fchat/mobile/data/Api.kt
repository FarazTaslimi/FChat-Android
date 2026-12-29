package com.fchat.mobile.data

import android.content.Context
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import com.fchat.mobile.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface FChatApi {
    @POST("api/auth/start")
    suspend fun startAuth(@Body body: EmailRequest): AuthStartResponse

    @POST("api/auth/resend")
    suspend fun resendCode(@Body body: EmailRequest): AuthStartResponse

    @POST("api/auth/verify")
    suspend fun verifyCode(@Body body: CodeRequest): AuthVerifyResponse

    @GET("api/auth/me")
    suspend fun me(): MeResponse

    @POST("api/auth/display-name")
    suspend fun setDisplayName(@Body body: DisplayNameRequest): UserResponse

    @POST("api/auth/password")
    suspend fun createPassword(@Body body: PasswordRequest): UserResponse

    @POST("api/auth/password/reset/start")
    suspend fun startPasswordReset(@Body body: EmailRequest): AuthStartResponse

    @POST("api/auth/password/reset/verify")
    suspend fun verifyPasswordReset(@Body body: PasswordResetRequest): OkResponse

    @GET("api/chats")
    suspend fun getChats(): ChatsResponse

    @GET("api/chats/{chatId}/messages")
    suspend fun getMessages(
        @Path("chatId") chatId: String,
        @Query("limit") limit: Int = 50,
        @Query("before") before: String? = null,
        @Query("after") after: String? = null
    ): MessagesResponse

    @POST("api/chats/{chatId}/messages")
    suspend fun sendMessage(
        @Path("chatId") chatId: String,
        @Body body: MessageSendRequest
    ): SendMessageResponse

    @POST("api/chats/{chatId}/read")
    suspend fun markRead(@Path("chatId") chatId: String): OkResponse

    @GET("api/contacts")
    suspend fun getContacts(): ContactsResponse

    @POST("api/contacts")
    suspend fun addContact(@Body body: AddContactRequest): AddContactResponse

    @POST("api/chats/direct")
    suspend fun createDirectChat(@Body body: DirectChatRequest): ChatResponse

    @POST("api/auth/logout")
    suspend fun logout(): OkResponse
}

data class SendMessageResponse(val message: Message)

data class PasswordResetRequest(val email: String, val code: String, val password: String)

class ApiGateInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val builder = chain.request().newBuilder()
            .header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
        if (BuildConfig.FCHAT_API_KEY.isNotBlank()) {
            builder.header("X-API-Key", BuildConfig.FCHAT_API_KEY)
        }
        return chain.proceed(builder.build())
    }
}

class SessionHeaderInterceptor(private val tokenStore: SessionTokenStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val builder = chain.request().newBuilder()
        tokenStore.token()?.takeIf { it.isNotBlank() }?.let {
            builder.header("Authorization", "Bearer $it")
        }
        return chain.proceed(builder.build())
    }
}

class FChatNetwork(context: Context, private val tokenStore: SessionTokenStore) {
    private val client = OkHttpClient.Builder()
        .addInterceptor(ApiGateInterceptor())
        .addInterceptor(SessionHeaderInterceptor(tokenStore))
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    val api: FChatApi = Retrofit.Builder()
        .baseUrl(BuildConfig.FCHAT_API_BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(FChatApi::class.java)

    /** Executes any documented REST route. Used by the feature modules so the Android
     * client exposes the complete API catalogue without duplicating transport code. */
    suspend fun requestRaw(method: String, pathAndQuery: String, jsonBody: String? = null): String = withContext(Dispatchers.IO) {
        if (!pathAndQuery.startsWith("/api/")) throw IOException("Only documented /api routes are allowed.")
        val url = (BuildConfig.FCHAT_API_BASE_URL.trimEnd('/') + pathAndQuery).toHttpUrl()
        val verb = method.uppercase()
        val bodyText = jsonBody?.takeIf { it.isNotBlank() }
        val requiresBody = verb in setOf("POST", "PUT", "PATCH")
        val body = (bodyText ?: if (requiresBody) "{}" else null)
            ?.toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(url).method(verb, body).build()
        client.newCall(request).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching {
                    val error = JsonParser.parseString(payload).asJsonObject
                    error.get("error")?.asString ?: error.get("code")?.asString
                }.getOrNull()
                throw IOException(message ?: "FChaT API returned HTTP ${response.code}.")
            }
            payload.ifBlank { "{}" }
        }
    }

    /** Uploads to either the Railway local-storage route or an S3 presigned URL.
     * FChat gate headers are added only when the upload host is the FChat API host. */
    suspend fun uploadPresigned(url: String, bytes: ByteArray, contentType: String, headers: Map<String, String>): Boolean = withContext(Dispatchers.IO) {
        val resolved = if (url.startsWith("http://") || url.startsWith("https://")) url else BuildConfig.FCHAT_API_BASE_URL.trimEnd('/') + "/" + url.trimStart('/')
        val target = resolved.toHttpUrl()
        val apiHost = BuildConfig.FCHAT_API_BASE_URL.toHttpUrl().host
        val builder = Request.Builder().url(target).put(bytes.toRequestBody(contentType.toMediaType()))
        headers.forEach { (key, value) -> builder.header(key, value) }
        if (target.host == apiHost) {
            if (BuildConfig.FCHAT_API_KEY.isNotBlank()) builder.header("X-API-Key", BuildConfig.FCHAT_API_KEY)
            builder.header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
        }
        // Deliberately use a bare client: never leak the session token or FChat gate key to S3.
        val uploadClient = OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS).writeTimeout(2, TimeUnit.MINUTES).readTimeout(2, TimeUnit.MINUTES).build()
        uploadClient.newCall(builder.build()).execute().use { it.isSuccessful }
    }

    /** Downloads media bytes. Gate headers go only to the FChat API host. */
    suspend fun downloadBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        val resolved = if (url.startsWith("http://") || url.startsWith("https://")) url else BuildConfig.FCHAT_API_BASE_URL.trimEnd('/') + "/" + url.trimStart('/')
        val target = resolved.toHttpUrl()
        val apiHost = BuildConfig.FCHAT_API_BASE_URL.toHttpUrl().host
        val builder = Request.Builder().url(target)
        tokenStore.token()?.takeIf { it.isNotBlank() }?.let { builder.header("Authorization", "Bearer $it") }
        if (target.host == apiHost) {
            if (BuildConfig.FCHAT_API_KEY.isNotBlank()) builder.header("X-API-Key", BuildConfig.FCHAT_API_KEY)
            builder.header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
        } else {
            builder.removeHeader("Authorization")
        }
        // Only send credentials to the FChat API host.
        val clean = if (target.host == apiHost) builder.build() else Request.Builder().url(target).build()
        val bare = OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS).readTimeout(2, TimeUnit.MINUTES).build()
        bare.newCall(clean).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Download failed (HTTP ${response.code}).")
            response.body?.bytes() ?: ByteArray(0)
        }
    }

    fun openRealtime(listener: WebSocketListener): WebSocket {
        val wsUrl = BuildConfig.FCHAT_API_BASE_URL
            .replace("https://", "wss://")
            .replace("http://", "ws://") + "api/ws"
        val requestBuilder = Request.Builder().url(wsUrl)
        // WebSocket uses the same API gate, but explicitly adds the session token.
        if (BuildConfig.FCHAT_API_KEY.isNotBlank()) {
            requestBuilder.header("X-API-Key", BuildConfig.FCHAT_API_KEY)
        }
        requestBuilder.header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
        tokenStore.token()?.takeIf { it.isNotBlank() }?.let {
            requestBuilder.header("Authorization", "Bearer $it")
        }
        return client.newWebSocket(requestBuilder.build(), listener)
    }
}
