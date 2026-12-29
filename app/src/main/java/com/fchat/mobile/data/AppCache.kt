package com.fchat.mobile.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** A message that was typed while offline and still waits for the network. */
data class PendingSend(
    val chatId: String,
    val clientId: String,
    val body: String,
    val replyToId: String? = null,
    val createdAt: Long = 0L
)

/**
 * Local store for offline use. The app shows the last known chats, messages,
 * stories and contacts when the network is missing.
 */
class AppCache(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("fchat_cache", Context.MODE_PRIVATE)
    private val gson = Gson()

    /* ---- Appearance (kept after logout) ---- */
    var isDark: Boolean
        get() = prefs.getBoolean("theme_dark", true)
        set(value) { prefs.edit().putBoolean("theme_dark", value).apply() }

    var accent: String
        get() = prefs.getString("theme_accent", "purple") ?: "purple"
        set(value) { prefs.edit().putString("theme_accent", value).apply() }

    var reduceMotion: Boolean
        get() = prefs.getBoolean("reduce_motion", false)
        set(value) { prefs.edit().putBoolean("reduce_motion", value).apply() }

    /* ---- Privacy (kept after logout) ---- */
    var hidePreview: Boolean
        get() = prefs.getBoolean("hide_preview", false)
        set(value) { prefs.edit().putBoolean("hide_preview", value).apply() }

    var lockPinHash: String?
        get() = prefs.getString("lock_pin_hash", null)
        set(value) { prefs.edit().putString("lock_pin_hash", value).apply() }

    val lockEnabled: Boolean
        get() = !lockPinHash.isNullOrBlank()

    /* ---- Encrypted chats (chat ids) ---- */
    var e2eeChats: Set<String>
        get() = prefs.getStringSet("e2ee_chats", emptySet())?.toSet() ?: emptySet()
        set(value) { prefs.edit().putStringSet("e2ee_chats", value).apply() }

    /* ---- Session data ---- */
    fun user(): User? = read("user", object : TypeToken<User>() {}.type)

    fun saveUser(value: User?) {
        if (value == null) prefs.edit().remove("user").apply()
        else prefs.edit().putString("user", gson.toJson(value)).apply()
    }

    fun chats(): List<Chat> = read("chats", object : TypeToken<List<Chat>>() {}.type) ?: emptyList()

    fun saveChats(value: List<Chat>) {
        prefs.edit().putString("chats", gson.toJson(value)).apply()
    }

    fun contacts(): List<Contact> = read("contacts", object : TypeToken<List<Contact>>() {}.type) ?: emptyList()

    fun saveContacts(value: List<Contact>) {
        prefs.edit().putString("contacts", gson.toJson(value)).apply()
    }

    fun stories(): List<Story> = read("stories", object : TypeToken<List<Story>>() {}.type) ?: emptyList()

    fun saveStories(value: List<Story>) {
        prefs.edit().putString("stories", gson.toJson(value)).apply()
    }

    fun messages(chatId: String): List<Message> =
        read("msgs_$chatId", object : TypeToken<List<Message>>() {}.type) ?: emptyList()

    fun saveMessages(chatId: String, value: List<Message>) {
        val trimmed = value.takeLast(120)
        prefs.edit().putString("msgs_$chatId", gson.toJson(trimmed)).apply()
        // Keep the message cache small: remember the last 30 chats we cached.
        val order = (prefs.getString("msg_order", "") ?: "").split(",").filter { it.isNotBlank() }.toMutableList()
        order.remove(chatId)
        order.add(chatId)
        while (order.size > 30) {
            val drop = order.removeAt(0)
            prefs.edit().remove("msgs_$drop").apply()
        }
        prefs.edit().putString("msg_order", order.joinToString(",")).apply()
    }

    /* ---- Drafts kept on the phone so they survive offline and restarts ---- */
    fun draft(chatId: String): String = prefs.getString("draft_$chatId", "") ?: ""

    fun saveDraft(chatId: String, text: String) {
        if (text.isBlank()) prefs.edit().remove("draft_$chatId").apply()
        else prefs.edit().putString("draft_$chatId", text).apply()
    }

    fun pendingSends(): List<PendingSend> = read("pending_sends", object : TypeToken<List<PendingSend>>() {}.type) ?: emptyList()

    fun savePendingSends(value: List<PendingSend>) {
        prefs.edit().putString("pending_sends", gson.toJson(value)).apply()
    }

    /** Removes the account data but keeps the theme settings. */
    fun clearSession() {
        val editor = prefs.edit()
        editor.remove("user")
        editor.remove("chats")
        editor.remove("contacts")
        editor.remove("stories")
        editor.remove("pending_sends")
        val order = (prefs.getString("msg_order", "") ?: "").split(",").filter { it.isNotBlank() }
        order.forEach { editor.remove("msgs_$it") }
        editor.remove("msg_order")
        prefs.all.keys.filter { it.startsWith("draft_") }.forEach { editor.remove(it) }
        editor.apply()
    }

    private fun <T> read(key: String, type: java.lang.reflect.Type): T? {
        val raw = prefs.getString(key, null) ?: return null
        return runCatching { gson.fromJson<T>(raw, type) }.getOrNull()
    }
}
