package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

enum class VerificationStatus(val labelFa: String) {
    NONE("تأیید نشده"),
    PENDING("در انتظار تأیید مدیر"),
    APPROVED("تأیید شده"),
    REJECTED("رد شده");

    companion object {
        fun fromName(raw: String?): VerificationStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

data class KycRequestData(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val nationalCode: String = "",
    val idCardImageBase64: String = "",
    val selfieImageBase64: String = "",
    val status: VerificationStatus = VerificationStatus.NONE,
    val ownerNote: String = "",
    val submittedAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class BankAccountData(
    val uid: String = "",
    val email: String = "",
    val bankName: String = "",
    val cardHolderName: String = "",
    val cardNumber: String = "",
    val shebaNumber: String = "",
    val status: VerificationStatus = VerificationStatus.NONE,
    val ownerNote: String = "",
    val submittedAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

object AccountValidators {

    fun normalizeDigits(input: String): String = buildString {
        input.forEach { ch ->
            when (ch) {
                in '۰'..'۹' -> append(('0' + (ch - '۰')))
                in '٠'..'٩' -> append(('0' + (ch - '٠')))
                else -> append(ch)
            }
        }
    }

    /** Validates an Iranian 10-digit National Code using official mod-11 checksum. */
    fun isValidIranianNationalCode(raw: String): Boolean {
        val code = normalizeDigits(raw).filter { it.isDigit() }
        if (code.length != 10) return false
        if (code.all { it == code[0] }) return false
        val check = code[9].digitToInt()
        val sum = (0..8).sumOf { idx -> code[idx].digitToInt() * (10 - idx) }
        val remainder = sum % 11
        return if (remainder < 2) check == remainder else check == (11 - remainder)
    }

    /** Validates a 16-digit Iranian bank card number using Luhn checksum. */
    fun isValidIranianCardNumber(raw: String): Boolean {
        val digits = normalizeDigits(raw).filter { it.isDigit() }
        if (digits.length != 16) return false
        if (digits.all { it == '0' }) return false
        var sum = 0
        for (i in digits.indices) {
            var d = digits[i].digitToInt()
            if (i % 2 == 0) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
        }
        return sum % 10 == 0
    }

    /** Validates Iranian IBAN / Sheba format: IR followed by 24 digits (26 chars total). */
    fun isValidIranianSheba(raw: String): Boolean {
        val cleaned = normalizeDigits(raw).uppercase().replace(" ", "").replace("-", "")
        val normalized = if (cleaned.startsWith("IR")) cleaned else "IR$cleaned"
        if (normalized.length != 26) return false
        return normalized.drop(2).all { it.isDigit() }
    }

    fun normalizeSheba(raw: String): String {
        val cleaned = normalizeDigits(raw).uppercase().replace(" ", "").replace("-", "")
        return if (cleaned.startsWith("IR")) cleaned else "IR$cleaned"
    }

    fun formatCardNumber(raw: String): String {
        val digits = normalizeDigits(raw).filter { it.isDigit() }.take(16)
        return digits.chunked(4).joinToString(" ")
    }

    fun maskCardNumber(raw: String): String {
        val digits = normalizeDigits(raw).filter { it.isDigit() }
        if (digits.length < 8) return digits
        return "${digits.take(4)} •••• •••• ${digits.takeLast(4)}"
    }

    /** Decodes and compresses an image URI into a safe compact JPEG Base64 string (<= 110 KB) for Firestore KYC storage. */
    suspend fun encodeKycPhotoBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                } ?: error("دسترسی به تصویر انتخاب‌شده ممکن نشد.")

                val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
                if (maxSide <= 0) error("فرمت تصویر نامعتبر است.")

                var sampleSize = 1
                while (maxSide / sampleSize > 720) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: error("خواندن تصویر ناموفق بود.")

                val ratio = 640f / max(decoded.width, decoded.height).toFloat()
                val scaled = if (ratio < 1f) {
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * ratio).toInt().coerceAtLeast(1),
                        (decoded.height * ratio).toInt().coerceAtLeast(1),
                        true
                    ).also { if (it !== decoded) decoded.recycle() }
                } else {
                    decoded
                }

                val out = ByteArrayOutputStream()
                var quality = 72
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                while (out.size() > 82_000 && quality > 30) {
                    out.reset()
                    quality -= 12
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                }
                scaled.recycle()

                val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (encoded.length > 130_000) error("حجم تصویر پس از فشرده‌سازی همچنان زیاد است؛ عکس ساده‌تری انتخاب کنید.")
                encoded
            }
        }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
