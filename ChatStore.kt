package com.lokiva.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Msg(val fromUser: Boolean, val text: String)

/** Chat history, AES-GCM encrypted with a key held in Android Keystore. */
class ChatStore(context: Context) {
    private val file = File(context.filesDir, "chat.bin")

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("chat", null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder("chat", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply { init(spec) }.generateKey()
    }

    fun save(messages: List<Msg>) {
        val json = JSONArray(messages.map { JSONObject().put("u", it.fromUser).put("t", it.text) })
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        file.writeBytes(c.iv + c.doFinal(json.toString().toByteArray()))
    }

    fun load(): List<Msg> = runCatching {
        val b = file.readBytes()
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12))
        val a = JSONArray(String(c.doFinal(b, 12, b.size - 12)))
        List(a.length()) { a.getJSONObject(it).let { o -> Msg(o.getBoolean("u"), o.getString("t")) } }
    }.getOrDefault(emptyList())

    fun delete() { file.delete() }
}
