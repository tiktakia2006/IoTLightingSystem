package ua.kpi.practical_example_11.auth

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class EncryptedTokenStorage(context: Context) : TokenStorage {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(SECURE_FILE, Context.MODE_PRIVATE)
    private val cipher = KeystoreCipher(KEY_ALIAS)
    private var memory: TokenPair? = null

    init {
        if (!prefs.contains(FORMAT_KEY)) {
            prefs.edit().clear().putInt(FORMAT_KEY, FORMAT_VERSION).apply()
        }
    }

    override fun load(): TokenPair? {
        val access = prefs.getString(ACCESS_KEY, null)
        val refresh = prefs.getString(REFRESH_KEY, null)
        if (access == null || refresh == null) return memory
        return try {
            TokenPair(cipher.decrypt(access), cipher.decrypt(refresh))
        } catch (e: Exception) {
            clear()
            null
        }
    }

    override fun save(tokens: TokenPair) {
        try {
            prefs.edit()
                .putString(ACCESS_KEY, cipher.encrypt(tokens.accessToken))
                .putString(REFRESH_KEY, cipher.encrypt(tokens.refreshToken))
                .apply()
            memory = null
        } catch (e: Exception) {
            memory = tokens
        }
    }

    override fun clear() {
        memory = null
        prefs.edit().remove(ACCESS_KEY).remove(REFRESH_KEY).apply()
    }

    private companion object {
        const val SECURE_FILE = "iot_secure_session"
        const val KEY_ALIAS = "iot_session_key"
        const val ACCESS_KEY = "access_token"
        const val REFRESH_KEY = "refresh_token"
        const val FORMAT_KEY = "format"
        const val FORMAT_VERSION = 2
    }
}

internal class KeystoreCipher(private val alias: String) {

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cipher.iv + body)
    }

    fun decrypt(encoded: String): String {
        val data = Base64.getDecoder().decode(encoded)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES))
        return String(cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val TAG_BITS = 128
        const val IV_BYTES = 12
    }
}
