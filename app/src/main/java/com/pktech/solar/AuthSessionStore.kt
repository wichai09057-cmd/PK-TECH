package com.pktech.solar

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores only the refresh token encrypted with an Android Keystore AES-GCM key.
 * Access tokens are short-lived and are renewed from the refresh token.
 */
class AuthSessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("pktech_secure_session", Context.MODE_PRIVATE)
    private val alias = "pktech_session_aes_v1"

    fun save(session: AuthSession) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(session.refreshToken.toByteArray(Charsets.UTF_8))
        val packed = JSONObject()
            .put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
        check(prefs.edit()
            .putString("refresh_blob", packed.toString())
            .putString("user_id", session.userId)
            .commit()) {
            "ไม่สามารถบันทึกเซสชันอย่างปลอดภัยได้"
        }
    }

    /** Non-secret account identifier used only to prevent local tenant data mixing. */
    fun readUserId(): String? = prefs.getString("user_id", null)
    }

    fun readRefreshToken(): String? {
        val raw = prefs.getString("refresh_blob", null) ?: return null
        return try {
            val packed = JSONObject(raw)
            val iv = Base64.decode(packed.getString("iv"), Base64.NO_WRAP)
            val data = Base64.decode(packed.getString("data"), Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            clear()
            null
        }
    }

    fun clear() {
        prefs.edit().remove("refresh_blob").commit()
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
