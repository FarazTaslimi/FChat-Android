package com.fchat.mobile.data

import com.fchat.mobile.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Error from the FChat API. [code] is the machine code when the server sent one. */
class FcException(
    val code: String?,
    val serverMessage: String,
    val retryAfter: Int? = null,
    val status: Int = 0,
) : Exception(serverMessage)

data class AuthStartResult(
    val deliveredTo: String,
    val expiresIn: Int,
    val devCode: String?,
)

data class FcUser(
    val id: String,
    val email: String?,
    val displayName: String?,
    val hasPassword: Boolean,
    val username: String? = null,
    val avatarUrl: String? = null,
    val bio: String? = null,
    val emojiStatus: String? = null,
    val discoverable: Boolean = true,
    val dmPolicy: String = "everyone",
)

data class VerifyResult(
    val token: String,
    val user: FcUser,
    val created: Boolean,
)

/** Small OkHttp client for the FChat REST API. No Retrofit, no Gson, no reflection. */
object FcApi {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val baseUrl = BuildConfig.FCHAT_API_BASE_URL.trimEnd('/')

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    internal fun execute(
        method: String,
        path: String,
        body: JSONObject? = null,
        token: String? = null,
    ): JSONObject {
        val cacheable = method == "GET"
        if (!ApiCache.isOnline()) {
            if (cacheable) {
                val cached = ApiCache.read(token, path)
                if (cached != null) {
                    try {
                        ApiCache.markCacheUsed()
                        return JSONObject(cached)
                    } catch (_: Exception) {
                        // Ignore a broken cache file and report no connection.
                    }
                }
            }
            throw FcException("network", "Network error")
        }
        val builder = Request.Builder()
            .url(baseUrl + path)
            .header("X-API-Key", BuildConfig.FCHAT_API_KEY)
            .header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
            .header("Accept", "application/json")
        if (token != null) builder.header("Authorization", "Bearer $token")
        when (method) {
            "POST" -> builder.post((body ?: JSONObject()).toString().toRequestBody(jsonType))
            "PATCH" -> builder.patch((body ?: JSONObject()).toString().toRequestBody(jsonType))
            "PUT" -> builder.put((body ?: JSONObject()).toString().toRequestBody(jsonType))
            "DELETE" -> if (body != null) {
                builder.delete(body.toString().toRequestBody(jsonType))
            } else {
                builder.delete()
            }
            else -> builder.get()
        }
        try {
            client.newCall(builder.build()).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val json = if (text.isBlank()) {
                    JSONObject()
                } else {
                    runCatching { JSONObject(text) }.getOrDefault(JSONObject())
                }
                if (!response.isSuccessful) {
                    throw FcException(
                        code = json.optStringOrNull("code"),
                        serverMessage = json.optStringOrNull("error") ?: "HTTP ${response.code}",
                        retryAfter = if (json.has("retryAfter")) json.optInt("retryAfter") else null,
                        status = response.code,
                    )
                }
                if (cacheable && text.isNotBlank()) ApiCache.write(token, path, text)
                return json
            }
        } catch (e: FcException) {
            throw e
        } catch (e: IOException) {
            if (cacheable) {
                val cached = ApiCache.read(token, path)
                if (cached != null) {
                    try {
                        ApiCache.markCacheUsed()
                        return JSONObject(cached)
                    } catch (_: Exception) {
                        // Ignore a broken cache file.
                    }
                }
            }
            throw FcException("network", e.message ?: "Network error")
        }
    }

    /** Uploads raw file bytes to a presigned URL (or the /api/media/upload path). */
    internal fun uploadBytes(url: String, headers: JSONObject?, bytes: ByteArray, mimeType: String) {
        val full = if (url.startsWith("http://") || url.startsWith("https://")) url else baseUrl + url.removePrefix("/")
        var contentType = mimeType.ifBlank { "application/octet-stream" }
        val builder = Request.Builder().url(full)
        headers?.keys()?.forEach { key ->
            val value = headers.optString(key)
            if (key.equals("Content-Type", true)) contentType = value
            builder.header(key, value)
        }
        val sameHost = runCatching { java.net.URI(full).host == java.net.URI(baseUrl).host }.getOrDefault(false)
        if (sameHost) {
            builder.header("X-API-Key", BuildConfig.FCHAT_API_KEY)
            builder.header("X-Client-Source", BuildConfig.FCHAT_API_SOURCE)
        }
        builder.put(bytes.toRequestBody(contentType.toMediaTypeOrNull()))
        try {
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw FcException(null, "Upload failed (HTTP ${response.code})", status = response.code)
                }
            }
        } catch (e: IOException) {
            throw FcException("network", e.message ?: "Network error")
        }
    }

    suspend fun start(email: String, delivery: String? = null, password: String? = null): AuthStartResult =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("email", email)
            if (delivery != null) body.put("delivery", delivery)
            if (!password.isNullOrEmpty()) body.put("password", password)
            parseStart(execute("POST", "/api/auth/start", body))
        }

    suspend fun resend(email: String, delivery: String? = null, password: String? = null): AuthStartResult =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("email", email)
            if (delivery != null) body.put("delivery", delivery)
            if (!password.isNullOrEmpty()) body.put("password", password)
            parseStart(execute("POST", "/api/auth/resend", body))
        }

    private fun parseStart(json: JSONObject) = AuthStartResult(
        deliveredTo = json.optString("deliveredTo", "email"),
        expiresIn = json.optInt("expiresIn", 600),
        devCode = json.optStringOrNull("devCode"),
    )

    suspend fun verify(email: String, code: String): VerifyResult = withContext(Dispatchers.IO) {
        val json = execute(
            "POST",
            "/api/auth/verify",
            JSONObject().put("email", email).put("code", code),
        )
        VerifyResult(
            token = json.optString("token"),
            user = parseUser(json.optJSONObject("user") ?: JSONObject()),
            created = json.optBoolean("created", false),
        )
    }

    suspend fun me(token: String): FcUser = withContext(Dispatchers.IO) {
        parseUser(execute("GET", "/api/auth/me", token = token).optJSONObject("user") ?: JSONObject())
    }

    suspend fun setDisplayName(token: String, displayName: String): FcUser = withContext(Dispatchers.IO) {
        val json = execute(
            "POST", "/api/auth/display-name",
            JSONObject().put("displayName", displayName),
            token,
        )
        parseUser(json.optJSONObject("user") ?: JSONObject())
    }

    suspend fun setPassword(token: String, password: String): FcUser = withContext(Dispatchers.IO) {
        val json = execute(
            "POST", "/api/auth/password",
            JSONObject().put("password", password),
            token,
        )
        parseUser(json.optJSONObject("user") ?: JSONObject())
    }

    suspend fun logout(token: String) {
        withContext(Dispatchers.IO) {
            runCatching { execute("POST", "/api/auth/logout", JSONObject(), token) }
        }
    }

    internal fun parseUser(json: JSONObject) = FcUser(
        id = json.optString("id"),
        email = json.optStringOrNull("email"),
        displayName = json.optStringOrNull("displayName"),
        hasPassword = json.optBoolean("hasPassword", false),
        username = json.optStringOrNull("username"),
        avatarUrl = json.optStringOrNull("avatarUrl"),
        bio = json.optStringOrNull("bio"),
        emojiStatus = json.optStringOrNull("emojiStatus"),
        discoverable = json.optBoolean("discoverable", true),
        dmPolicy = json.optStringOrNull("dmPolicy") ?: "everyone",
    )

    internal fun JSONObject.optStringOrNull(name: String): String? {
        if (!has(name) || isNull(name)) return null
        return optString(name).takeIf { it.isNotBlank() && it != "null" }
    }
}
