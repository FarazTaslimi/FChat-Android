package com.fchat.mobile.data

import android.content.Context

/** Tiny SharedPreferences store for the session, language and theme. */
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

    fun clearSession() {
        sp.edit()
            .remove("token")
            .remove("email")
            .remove("displayName")
            .remove("foldersSeeded")
            .apply()
    }
}
