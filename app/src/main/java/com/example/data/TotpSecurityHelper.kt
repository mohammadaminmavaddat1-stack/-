package com.example.data

import android.content.Context
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Self-contained RFC 6238 TOTP (6-digit, 30s period, HMAC-SHA1) helper
 * for optional 2-Step Verification (2FA) compatible with Google Authenticator.
 */
object TotpSecurityHelper {
    private const val PREFS_NAME = "risco_2fa_prefs"
    private const val KEY_ENABLED = "totp_enabled"
    private const val KEY_SECRET = "totp_secret_base32"
    private const val KEY_LAST_VERIFIED_SESSION = "totp_verified_ts"
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun is2faEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun getSecret(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SECRET, "")
            .orEmpty()

    fun saveEnabledSecret(context: Context, secretBase32: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_SECRET, secretBase32.uppercase(Locale.US).filter { it in BASE32_ALPHABET })
            .putLong(KEY_LAST_VERIFIED_SESSION, System.currentTimeMillis())
            .apply()
    }

    fun disable2fa(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, false)
            .remove(KEY_SECRET)
            .remove(KEY_LAST_VERIFIED_SESSION)
            .apply()
    }

    fun generateSecretBase32(byteLength: Int = 20): String {
        val bytes = ByteArray(byteLength)
        SecureRandom().nextBytes(bytes)
        return encodeBase32(bytes)
    }

    fun buildOtpAuthUri(accountEmail: String, secretBase32: String): String {
        val label = java.net.URLEncoder.encode("Risco:$accountEmail", "UTF-8")
        return "otpauth://totp/$label?secret=$secretBase32&issuer=Risco&algorithm=SHA1&digits=6&period=30"
    }

    fun generateTotpCode(secretBase32: String, timeMs: Long = System.currentTimeMillis()): String {
        val key = decodeBase32(secretBase32)
        if (key.isEmpty()) return ""
        val counter = (timeMs / 1000L) / 30L
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val hash = mac.doFinal(counterBytes)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary =
            ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)
        val otp = binary % 1_000_000
        return String.format(Locale.US, "%06d", otp)
    }

    /** Verifies 6-digit code allowing +/- 1 time window (30s drift tolerance). */
    fun verifyTotpCode(secretBase32: String, enteredCode: String, timeMs: Long = System.currentTimeMillis()): Boolean {
        val clean = AccountValidators.normalizeDigits(enteredCode).filter { it.isDigit() }
        if (clean.length != 6) return false
        for (window in -1..1) {
            val candidate = generateTotpCode(secretBase32, timeMs + window * 30_000L)
            if (candidate == clean) return true
        }
        return false
    }

    private fun encodeBase32(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val result = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = data[0].toInt() and 0xFF
        var next = 1
        var bitsLeft = 8
        while (bitsLeft > 0 || next < data.size) {
            if (bitsLeft < 5) {
                if (next < data.size) {
                    buffer = (buffer shl 8) or (data[next++].toInt() and 0xFF)
                    bitsLeft += 8
                } else {
                    val pad = 5 - bitsLeft
                    buffer = buffer shl pad
                    bitsLeft += pad
                }
            }
            val index = 0x1F and (buffer shr (bitsLeft - 5))
            bitsLeft -= 5
            result.append(BASE32_ALPHABET[index])
        }
        return result.toString()
    }

    private fun decodeBase32(base32: String): ByteArray {
        val clean = base32.uppercase(Locale.US).filter { it in BASE32_ALPHABET }
        if (clean.isEmpty()) return ByteArray(0)
        val out = ArrayList<Byte>(clean.length * 5 / 8)
        var buffer = 0
        var bitsLeft = 0
        for (ch in clean) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }
}
