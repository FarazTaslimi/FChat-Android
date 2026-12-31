package com.fchat.mobile.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class StoredAccount(
    val token: String,
    val email: String,
    val displayName: String?,
)

/** Tiny SharedPreferences store for the session, accounts, language and theme. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("fchat", Context.MODE_PRIVATE)

    var lang: String
        get() = sp.getString("lang", "en") ?: "en"
        set(value) {
            sp.edit().putString("lang", value).apply()
        }

    var dark: Boolean
        get() = sp.getBoolean("dark", true)
        set(value) {
            sp.edit().putBoolean("dark", value).apply()
        }

    var token: String?
        get() = sp.getString("token", null)
        set(value) {
            sp.edit().putString("token", value).apply()
        }

    var email: String?
        get() = sp.getString("email", null)
        set(value) {
            sp.edit().putString("email", value).apply()
        }

    var displayName: String?
        get() = sp.getString("displayName", null)
        set(value) {
            sp.edit().putString("displayName", value).apply()
        }

    var foldersSeeded: Boolean
        get() = sp.getBoolean("foldersSeeded", false)
        set(value) {
            sp.edit().putBoolean("foldersSeeded", value).apply()
        }


    fun accounts(): List<StoredAccount> {
        val raw = sp.getString("accounts", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<StoredAccount>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val token = item.optString("token", "")
                val email = item.optString("email", "")
                if (token.isBlank() && email.isBlank()) continue
                val name = item.optString("displayName", "").takeIf { it.isNotBlank() }
                list.add(StoredAccount(token, email, name))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAccounts(list: List<StoredAccount>) {
        val arr = JSONArray()
        list.forEach { account ->
            arr.put(
                JSONObject()
                    .put("token", account.token)
                    .put("email", account.email)
                    .put("displayName", account.displayName ?: ""),
            )
        }
        sp.edit().putString("accounts", arr.toString()).apply()
    }

    fun addAccount(token: String, email: String, displayName: String?) {
        val cleanEmail = email.trim()
        val cleanName = displayName?.takeIf { it.isNotBlank() }
        val list = accounts().toMutableList()
        val existing = list.indexOfFirst {
            (cleanEmail.isNotEmpty() && it.email.equals(cleanEmail, ignoreCase = true)) || it.token == token
        }
        val account = StoredAccount(token, cleanEmail, cleanName)
        if (existing >= 0) list[existing] = account else list.add(account)
        saveAccounts(list)
        this.token = token
        this.email = cleanEmail.ifEmpty { null }
        this.displayName = cleanName
    }

    fun switchAccount(account: StoredAccount): Boolean {
        val saved = accounts().firstOrNull {
            it.token == account.token && it.email.equals(account.email, ignoreCase = true)
        } ?: accounts().firstOrNull { it.email.equals(account.email, ignoreCase = true) } ?: return false
        token = saved.token
        email = saved.email.ifEmpty { null }
        displayName = saved.displayName
        return true
    }

    fun clearSession() {
        sp.edit()
            .remove("token")
            .remove("email")
            .remove("displayName")
            .remove("foldersSeeded")
            .apply()
    }
}
