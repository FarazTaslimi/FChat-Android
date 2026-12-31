package com.fchat.mobile.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File

/** Saves every successful GET response in app data and serves it when offline. */
object ApiCache {
    private var appContext: Context? = null

    @Volatile
    var usedCache: Boolean = false
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun beginFetch() {
        usedCache = false
    }

    fun markCacheUsed() {
        usedCache = true
    }

    fun isOnline(): Boolean {
        val context = appContext ?: return true
        return try {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = manager.activeNetwork ?: return false
            val caps = manager.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun read(token: String?, path: String): String? {
        return try {
            val file = fileFor(token, path) ?: return null
            if (!file.exists()) null else file.readText().takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun write(token: String?, path: String, text: String) {
        try {
            val file = fileFor(token, path) ?: return
            file.parentFile?.mkdirs()
            file.writeText(text)
        } catch (_: Exception) {
            // A cache write error must not break network calls.
        }
    }

    private fun fileFor(token: String?, path: String): File? {
        val context = appContext ?: return null
        val account = Math.abs((token ?: "guest").hashCode()).toString()
        val name = "r_" + Math.abs(path.hashCode()).toString() + ".json"
        val dir = File(File(context.filesDir, "fchat-cache"), "acc_$account")
        return File(dir, name)
    }
}
