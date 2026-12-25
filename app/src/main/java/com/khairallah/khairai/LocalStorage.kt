package com.khairallah.khairai

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecretVault(context: Context) {
    private val prefs = context.getSharedPreferences("khair_secure", Context.MODE_PRIVATE)
    private val alias = "khair_ai_api_key_v1"

    fun put(value: String) {
        if (value.isBlank()) { clear(); return }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val packed = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit().putString("api_key",
            Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
    }

    fun get(): String? = runCatching {
        val packed = Base64.decode(prefs.getString("api_key", null), Base64.NO_WRAP)
        val iv = packed.copyOfRange(0, 12)
        val encrypted = packed.copyOfRange(12, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()

    fun clear() { prefs.edit().remove("api_key").apply() }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(android.security.keystore.KeyGenParameterSpec.Builder(
            alias,
            android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                android.security.keystore.KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes("GCM").setEncryptionPaddings("NoPadding")
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
}

class ChatStore(context: Context) {
    private val prefs = context.getSharedPreferences("khair_chat", Context.MODE_PRIVATE)
    fun load(): List<ChatMessage> = runCatching {
        val array = JSONArray(prefs.getString("messages", "[]"))
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            ChatMessage(item.getString("text"), item.getBoolean("user"))
        }
    }.getOrDefault(emptyList())

    fun save(messages: List<ChatMessage>) {
        val array = JSONArray()
        messages.takeLast(100).forEach {
            array.put(JSONObject().put("text", it.text).put("user", it.fromUser))
        }
        prefs.edit().putString("messages", array.toString()).apply()
    }
}
