package com.fchat.mobile.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.bouncycastle.math.ec.rfc7748.X25519
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Device-side end-to-end encryption. X25519 key agreement, HKDF-SHA256 and
 * AES-256-GCM. The server only stores the public key, an encrypted backup and
 * the opaque envelope. The plaintext never leaves the device unencrypted.
 */
object CryptoManager {
    private const val PREFS = "fchat_e2ee"
    private const val KEY_PRIVATE = "private_key"
    private const val KEY_DEVICE = "device_id"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val BACKUP_KEY = "fchat_e2ee_backup"
    private const val ALG = "x25519-aes256-gcm"
    private val random = SecureRandom()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun deviceId(context: Context): String {
        val p = prefs(context)
        p.getString(KEY_DEVICE, null)?.let { return it }
        val id = "android-${UUID.randomUUID().toString().take(8)}"
        p.edit().putString(KEY_DEVICE, id).apply()
        return id
    }

    /** Creates the identity key pair on first use and returns the raw private key. */
    private fun privateKey(context: Context): ByteArray {
        val p = prefs(context)
        p.getString(KEY_PRIVATE, null)?.let { saved ->
            runCatching { return Base64.decode(saved, Base64.NO_WRAP) }
        }
        val priv = ByteArray(32)
        X25519.generatePrivateKey(random, priv)
        p.edit().putString(KEY_PRIVATE, Base64.encodeToString(priv, Base64.NO_WRAP)).apply()
        return priv
    }

    fun publicKey(context: Context): String {
        val pub = ByteArray(32)
        X25519.scalarMultBase(privateKey(context), 0, pub, 0)
        return Base64.encodeToString(pub, Base64.NO_WRAP)
    }

    /** Encrypted private key for the server backup. Bound to this device keystore. */
    fun encryptedPrivateBackup(context: Context): String? = runCatching {
        val key = backupKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val ct = cipher.doFinal(privateKey(context))
        Base64.encodeToString(cipher.iv + ct, Base64.NO_WRAP)
    }.getOrNull()

    fun restoreFromBackup(context: Context, payload: String): Boolean = runCatching {
        val bytes = Base64.decode(payload, Base64.NO_WRAP)
        if (bytes.size < 13) return false
        val iv = bytes.copyOfRange(0, 12)
        val ct = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, backupKey(), GCMParameterSpec(128, iv))
        val priv = cipher.doFinal(ct)
        if (priv.size != 32) return false
        prefs(context).edit().putString(KEY_PRIVATE, Base64.encodeToString(priv, Base64.NO_WRAP)).apply()
        true
    }.getOrDefault(false)

    private fun backupKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(BACKUP_KEY, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                BACKUP_KEY,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    /** Encrypts [plaintext] once for every recipient device: list of (deviceId, publicKeyBase64). */
    fun encrypt(context: Context, plaintext: String, recipients: List<Pair<String, String>>): String? = runCatching {
        val priv = privateKey(context)
        val fromPub = publicKey(context)
        val keys = JsonObject()
        for ((device, pubB64) in recipients) {
            val pub = Base64.decode(pubB64, Base64.NO_WRAP)
            if (pub.size != 32) continue
            val shared = ByteArray(32)
            X25519.scalarMult(priv, 0, pub, 0, shared, 0)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(hkdf(shared), "AES"))
            val ct = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            keys.addProperty(device, Base64.encodeToString(cipher.iv + ct, Base64.NO_WRAP))
        }
        if (keys.size() == 0) return null
        val envelope = JsonObject().apply {
            addProperty("v", 1)
            addProperty("alg", ALG)
            addProperty("from", fromPub)
            add("keys", keys)
        }
        Base64.encodeToString(envelope.toString().toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
    }.getOrNull()

    fun wrapEnvelope(ciphertext: String): JsonObject = JsonObject().apply { addProperty("ciphertext", ciphertext) }

    /** Reads the envelope sent with a message. Returns null when it is not for this device. */
    fun decrypt(context: Context, e2ee: JsonElement?): String? = runCatching {
        val obj = e2ee?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val ciphertext = obj.get("ciphertext")?.takeIf { it.isJsonPrimitive }?.asString ?: return null
        val envelope = JsonParser.parseString(String(Base64.decode(ciphertext, Base64.NO_WRAP), StandardCharsets.UTF_8)).asJsonObject
        val keys = envelope.getAsJsonObject("keys") ?: return null
        val mine = keys.get(deviceId(context))?.takeIf { it.isJsonPrimitive }?.asString ?: return null
        val fromPub = Base64.decode(envelope.get("from").asString, Base64.NO_WRAP)
        if (fromPub.size != 32) return null
        val shared = ByteArray(32)
        X25519.scalarMult(privateKey(context), 0, fromPub, 0, shared, 0)
        val raw = Base64.decode(mine, Base64.NO_WRAP)
        if (raw.size < 13) return null
        val iv = raw.copyOfRange(0, 12)
        val ct = raw.copyOfRange(12, raw.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(hkdf(shared), "AES"), GCMParameterSpec(128, iv))
        String(cipher.doFinal(ct), StandardCharsets.UTF_8)
    }.getOrNull()

    private fun hkdf(shared: ByteArray): ByteArray {
        val extract = Mac.getInstance("HmacSHA256")
        extract.init(SecretKeySpec("fchat-e2ee-v1".toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val prk = extract.doFinal(shared)
        val expand = Mac.getInstance("HmacSHA256")
        expand.init(SecretKeySpec(prk, "HmacSHA256"))
        expand.update("fchat-aes256gcm".toByteArray(StandardCharsets.UTF_8))
        expand.update(1.toByte())
        return expand.doFinal().copyOf(32)
    }
}
