package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class ExchangeProvider(
    val labelFa: String,
    val isTestnet: Boolean,
    val requiresSecret: Boolean,
    val baseUrl: String,
    val shortBadge: String
) {
    BINANCE_TESTNET(
        labelFa = "بایننس تست‌نت (بدون پول واقعی)",
        isTestnet = true,
        requiresSecret = true,
        baseUrl = "https://testnet.binance.vision",
        shortBadge = "Binance Testnet"
    ),
    BINANCE_LIVE(
        labelFa = "بایننس اصلی (معامله واقعی)",
        isTestnet = false,
        requiresSecret = true,
        baseUrl = "https://api.binance.com",
        shortBadge = "Binance Live"
    ),
    NOBITEX_LIVE(
        labelFa = "نوبیتکس (معامله واقعی ایران)",
        isTestnet = false,
        requiresSecret = false,
        baseUrl = "https://apiv2.nobitex.ir",
        shortBadge = "Nobitex Live"
    )
}

data class ExchangeCredentials(
    val provider: ExchangeProvider,
    val apiKey: String,
    val apiSecret: String
)

/**
 * Hardware-backed Android Keystore (AES/GCM/NoPadding) local vault for user-supplied
 * exchange API keys. Never synced to cloud or included in Android backups.
 * Never holds withdrawal permissions or hardcoded credentials.
 */
class ExchangeVault(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveCredentials(creds: ExchangeCredentials) {
        val cleanKey = creds.apiKey.trim()
        val cleanSecret = creds.apiSecret.trim()
        require(cleanKey.isNotEmpty()) { "کلید API نمی‌تواند خالی باشد." }
        if (creds.provider.requiresSecret) {
            require(cleanSecret.isNotEmpty()) { "کلید محرمانه (Secret) نمی‌تواند خالی باشد." }
        }
        val payload = "${creds.provider.name}\n$cleanKey\n$cleanSecret"
        val encrypted = encrypt(payload)
        prefs.edit()
            .putString(KEY_ACTIVE_PROVIDER, creds.provider.name)
            .putString(payloadKey(creds.provider), encrypted)
            .apply()
    }

    fun loadCredentials(provider: ExchangeProvider): ExchangeCredentials? {
        val encoded = prefs.getString(payloadKey(provider), null) ?: return null
        return runCatching {
            val decrypted = decrypt(encoded)
            val lines = decrypted.split("\n")
            if (lines.size < 2) return null
            val key = lines[1].trim()
            val secret = lines.getOrNull(2)?.trim().orEmpty()
            if (key.isEmpty()) return null
            if (provider.requiresSecret && secret.isEmpty()) return null
            ExchangeCredentials(provider, key, secret)
        }.getOrNull()
    }

    fun getActiveProvider(): ExchangeProvider {
        val raw = prefs.getString(KEY_ACTIVE_PROVIDER, null)
        return ExchangeProvider.entries.firstOrNull { it.name == raw } ?: ExchangeProvider.NOBITEX_LIVE
    }

    fun setActiveProvider(provider: ExchangeProvider) {
        prefs.edit().putString(KEY_ACTIVE_PROVIDER, provider.name).apply()
    }

    fun clearCredentials(provider: ExchangeProvider) {
        prefs.edit().remove(payloadKey(provider)).apply()
    }

    fun isConnected(provider: ExchangeProvider): Boolean = loadCredentials(provider) != null

    private fun payloadKey(provider: ExchangeProvider) = "enc_creds_${provider.name}"

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    companion object {
        private const val PREFS_NAME = "risco_exchange_vault"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "risco_exchange_vault_aes_key"
        private const val KEY_ACTIVE_PROVIDER = "active_exchange_provider"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
