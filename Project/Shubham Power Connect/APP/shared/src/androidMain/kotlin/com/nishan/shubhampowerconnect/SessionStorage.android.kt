package com.nishan.shubhampowerconnect

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val SESSION_FILE = "session.json"
private const val KEY_ALIAS = "shubham_power_connect_session_key"
private const val KEYSTORE = "AndroidKeyStore"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_BITS = 128

/** Session file is encrypted with a non-exportable key held in Android Keystore. */
private class AndroidSessionStorage(private val file: File) : SessionStorage {

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    override fun read(): String? = runCatching {
        if (!file.exists()) return@runCatching null
        val data = file.readBytes()
        if (data.size < 2) return@runCatching null
        val ivSize = data[0].toInt() and 0xFF
        if (ivSize <= 0 || data.size < 1 + ivSize + GCM_TAG_BITS / 8) {
            return@runCatching null
        }
        val iv = data.copyOfRange(1, 1 + ivSize)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plain = cipher.doFinal(data, 1 + ivSize, data.size - 1 - ivSize)
        String(plain, Charsets.UTF_8)
    }.getOrNull()

    override fun write(value: String) {
        runCatching {
            file.parentFile?.mkdirs()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val payload = byteArrayOf(iv.size.toByte()) + iv + encrypted
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeBytes(payload)
            if (!temp.renameTo(file)) {
                file.writeBytes(payload)
                temp.delete()
            }
        }
    }

    override fun clear() {
        runCatching {
            tempFile().delete()
            if (file.exists()) file.delete()
        }
    }

    private fun tempFile() = File(file.parentFile, "${file.name}.tmp")
}

@Composable
actual fun rememberSessionStorage(): SessionStorage {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        AndroidSessionStorage(File(context.filesDir, SESSION_FILE))
    }
}

/** Saved session for background code such as the push service. */
internal fun savedAndroidSession(context: Context): SavedSession? = runCatching {
    SessionStore.load(AndroidSessionStorage(File(context.filesDir, SESSION_FILE)))
}.getOrNull()

/** Saved user id for background code such as the push service. Null when signed out. */
internal fun savedSessionUid(context: Context): String? {
    val session = savedAndroidSession(context) ?: return null
    AppSession.setToken(session.accessToken)
    return session.uid
}
