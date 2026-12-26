package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

private const val AUTH_TAG = "GoogleAuth"
private const val SESSION_PREFS_NAME = "risco_auth_session"
private const val KEY_VERIFIED_EMAIL = "verified_email"
private const val KEY_VERIFIED_UID = "verified_uid"
private const val KEY_VERIFIED_AT_MS = "verified_at_ms"
private const val KEY_SKIP_AUTO_SIGN_IN_ONCE = "skip_auto_sign_in_once"
private const val AUTO_SIGN_IN_TIMEOUT_MS = 4_500L

// Single-flight guard so silent auto sign-in and manual Google Sign-In never overlap.
private val interactiveSignInActive = AtomicBoolean(false)

object AuthSessionPrefs {
    fun saveVerifiedAccount(context: Context, uid: String, email: String?) {
        if (uid.isBlank()) return
        context.applicationContext
            .getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VERIFIED_UID, uid)
            .putString(KEY_VERIFIED_EMAIL, email.orEmpty())
            .putLong(KEY_VERIFIED_AT_MS, System.currentTimeMillis())
            .putBoolean(KEY_SKIP_AUTO_SIGN_IN_ONCE, false)
            .apply()
    }

    fun getSavedUid(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_VERIFIED_UID, null)
            ?.takeIf { it.isNotBlank() }

    fun getSavedEmail(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_VERIFIED_EMAIL, null)
            ?.takeIf { it.isNotBlank() }

    fun getVerifiedAtMs(context: Context): Long? {
        val ms = context.applicationContext
            .getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_VERIFIED_AT_MS, 0L)
        return ms.takeIf { it > 0L }
    }

    /**
     * Prevents silent auto-sign-in immediately after an explicit user sign-out so the user
     * can switch Google accounts cleanly instead of being signed right back in.
     */
    fun markManualSignOut(context: Context) {
        context.applicationContext
            .getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .putBoolean(KEY_SKIP_AUTO_SIGN_IN_ONCE, true)
            .apply()
    }

    fun consumeSkipAutoSignInOnce(context: Context): Boolean {
        val prefs = context.applicationContext
            .getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
        val skip = prefs.getBoolean(KEY_SKIP_AUTO_SIGN_IN_ONCE, false)
        if (skip) {
            prefs.edit().putBoolean(KEY_SKIP_AUTO_SIGN_IN_ONCE, false).apply()
        }
        return skip
    }

    fun clear(context: Context) {
        context.applicationContext
            .getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveWebClientId(context: Context): String? =
    try {
        context.getString(R.string.default_web_client_id)
            .trim()
            .takeIf { it.isNotEmpty() && !it.contains("placeholder", ignoreCase = true) }
    } catch (_: Exception) {
        null
    }

/**
 * Returns true ONLY when a GetCredentialCancellationException represents a genuine user
 * dismissal rather than a disguised Play Services / OAuth / SHA-1 / network failure.
 */
fun isUserInitiatedCancellation(throwable: Throwable): Boolean {
    val raw = listOfNotNull(throwable.message, throwable.cause?.message)
        .joinToString(" ")
        .trim()
    val lower = raw.lowercase()

    val technicalFailureMarkers = listOf(
        "28444",
        "28436",
        "developer console",
        "developer_error",
        "api_not_connected",
        "sha-1",
        "sha1",
        "10:",
        "[10]",
        "[16]",
        "16:",
        "reauth",
        "cannot find a matching credential",
        "403",
        "forbidden",
        "network",
        "timeout",
        "unable to resolve",
        "failed to connect",
        "play services",
        "provider",
        "invalid_credential",
        "invalid id token",
        "token",
        "internal error",
        "not set up correctly",
        "misconfig"
    )
    if (technicalFailureMarkers.any { it in lower }) {
        return false
    }
    return lower.isEmpty() ||
        "cancelled by the user" in lower ||
        "canceled by the user" in lower ||
        "user cancel" in lower ||
        "user_cancel" in lower ||
        "dismissed" in lower ||
        "cancel" in lower
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): Job? {
    val existingUser = Firebase.auth.currentUser
    if (existingUser != null) {
        AuthSessionPrefs.saveVerifiedAccount(context, existingUser.uid, existingUser.email)
        onAuthSuccess(existingUser)
        return null
    }
    if (AuthSessionPrefs.consumeSkipAutoSignInOnce(context)) {
        Log.i(AUTH_TAG, "Skipping silent auto sign-in after explicit sign-out.")
        onUnauthenticated()
        return null
    }
    if (interactiveSignInActive.get()) {
        onUnauthenticated()
        return null
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = resolveWebClientId(context) ?: run {
        Log.w(AUTH_TAG, "Silent auto sign-in skipped: default_web_client_id missing or blank.")
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return scope.launch {
        try {
            val response = withTimeoutOrNull(AUTO_SIGN_IN_TIMEOUT_MS) {
                credentialManager.getCredential(activity, request)
            }
            if (interactiveSignInActive.get()) return@launch
            val credential = response?.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                if (idToken.isBlank()) {
                    Log.w(AUTH_TAG, "Silent auto sign-in returned blank ID token.")
                    onUnauthenticated()
                    return@launch
                }
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                    .await()
                val signedInUser = authResult.user ?: Firebase.auth.currentUser
                if (signedInUser != null) {
                    AuthSessionPrefs.saveVerifiedAccount(context, signedInUser.uid, signedInUser.email)
                    onAuthSuccess(signedInUser)
                } else {
                    Log.w(AUTH_TAG, "Silent auto sign-in succeeded without Firebase user.")
                    onUnauthenticated()
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            if (!interactiveSignInActive.get()) onUnauthenticated()
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Silent auto sign-in skipped: ${e.javaClass.simpleName}: ${e.message}")
            if (!interactiveSignInActive.get()) onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    autoSignInJob: Job? = null
): Job? {
    // Cancel any in-flight silent check so two Credential Manager requests never collide.
    autoSignInJob?.cancel()

    if (!interactiveSignInActive.compareAndSet(false, true)) {
        Log.w(AUTH_TAG, "Interactive Google Sign-In already in progress; ignoring duplicate click.")
        return null
    }

    val activity = context.findActivity() ?: run {
        interactiveSignInActive.set(false)
        onAuthError("امکان باز کردن پنجره ورود در این وضعیت وجود ندارد.")
        return null
    }
    val clientId = resolveWebClientId(context) ?: run {
        interactiveSignInActive.set(false)
        AppDiagnosticsLogger.recordError(context, "AUTH", "default_web_client_id missing or blank")
        onAuthError("تنظیمات ورود با اکانت گوگل یافت نشد (default_web_client_id).")
        return null
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    return scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                if (idToken.isBlank()) {
                    AppDiagnosticsLogger.recordError(context, "AUTH", "Google ID token was blank")
                    onAuthError("توکن حساب گوگل خالی دریافت شد. لطفاً دوباره تلاش کنید.")
                    return@launch
                }
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                    .await()
                val signedInUser = authResult.user ?: Firebase.auth.currentUser
                if (signedInUser != null) {
                    AuthSessionPrefs.saveVerifiedAccount(context, signedInUser.uid, signedInUser.email)
                    onAuthSuccess(signedInUser)
                } else {
                    AppDiagnosticsLogger.recordError(context, "AUTH", "signInWithCredential returned null user")
                    onAuthError("تأیید حساب گوگل انجام شد اما نشست کاربری ایجاد نشد. لطفاً دوباره تلاش کنید.")
                }
            } else {
                val typeName = credential.type
                AppDiagnosticsLogger.recordError(context, "AUTH", "Unexpected credential type: $typeName")
                onAuthError("نوع حساب انتخاب‌شده معتبر نیست ($typeName).")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            if (isUserInitiatedCancellation(e)) {
                onAuthCancelled()
            } else {
                AppDiagnosticsLogger.recordError(context, "AUTH_CANCEL_ERR", e.message ?: e.javaClass.simpleName)
                onAuthError(formatAuthErrorForUser(e))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(AUTH_TAG, "Failed to parse Google ID token", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_TOKEN", e.message ?: e.javaClass.simpleName)
            onAuthError("اطلاعات دریافتی از گوگل نامعتبر بود. لطفاً Google Play Services را به‌روزرسانی کنید و دوباره تلاش کنید.")
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e(AUTH_TAG, "Credential provider misconfigured", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_PROVIDER", e.message ?: e.javaClass.simpleName)
            onAuthError("سرویس ورود گوگل روی این دستگاه در دسترس یا به‌روز نیست. لطفاً Google Play Services را بررسی و به‌روزرسانی کنید.")
        } catch (e: GetCredentialUnsupportedException) {
            Log.e(AUTH_TAG, "Credential Manager unsupported", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_UNSUPPORTED", e.message ?: e.javaClass.simpleName)
            onAuthError("این نسخه اندروید یا Google Play Services از ورود با گوگل پشتیبانی نمی‌کند. لطفاً آن را به‌روزرسانی کنید.")
        } catch (e: NoCredentialException) {
            Log.e(AUTH_TAG, "No Google credential available", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_NO_CRED", e.message ?: e.javaClass.simpleName)
            onAuthError("حساب گوگلی برای ورود پیدا نشد یا سرویس گوگل قطع است. لطفاً مطمئن شوید اکانت گوگل روی گوشی فعال است و اینترنت/VPN وصل است.")
        } catch (e: GetCredentialCustomException) {
            Log.e(AUTH_TAG, "Custom credential error: ${e.type} - ${e.message}", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_CUSTOM", "${e.type}: ${e.message}")
            onAuthError(formatAuthErrorForUser(e))
        } catch (e: GetCredentialException) {
            Log.e(AUTH_TAG, "Credential Manager error: ${e.type} - ${e.message}", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_CRED", "${e.type}: ${e.message}")
            onAuthError(formatAuthErrorForUser(e))
        } catch (e: FirebaseNetworkException) {
            Log.e(AUTH_TAG, "Firebase network error during sign-in", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_NET", e.message ?: e.javaClass.simpleName)
            onAuthError("اتصال به سرور ورود برقرار نشد. اینترنت یا VPN دستگاه را بررسی کنید و دوباره تلاش کنید.")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            Log.e(AUTH_TAG, "Firebase invalid credentials: ${e.errorCode}", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_INVALID", "${e.errorCode}: ${e.message}")
            onAuthError("اعتبارنامه گوگل توسط سرور پذیرفته نشد (کد: ${e.errorCode}). اینترنت/VPN و ساعت دستگاه را بررسی کنید و دوباره تلاش کنید.")
        } catch (e: FirebaseAuthUserCollisionException) {
            Log.e(AUTH_TAG, "Firebase user collision: ${e.errorCode}", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_COLLISION", "${e.errorCode}: ${e.message}")
            onAuthError("این ایمیل قبلاً با روش دیگری ثبت شده است (کد: ${e.errorCode}).")
        } catch (e: FirebaseAuthException) {
            Log.e(AUTH_TAG, "Firebase auth error: ${e.errorCode}", e)
            AppDiagnosticsLogger.recordError(context, "AUTH_FIREBASE", "${e.errorCode}: ${e.message}")
            onAuthError(formatAuthErrorForUser(e))
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            AppDiagnosticsLogger.recordError(context, "AUTH", e.message ?: e.javaClass.simpleName)
            onAuthError(formatAuthErrorForUser(e))
        } finally {
            interactiveSignInActive.set(false)
        }
    }
}

fun formatAuthErrorForUser(throwable: Throwable): String {
    val authCode = (throwable as? FirebaseAuthException)?.errorCode.orEmpty()
    val credType = (throwable as? GetCredentialException)?.type.orEmpty()
    val raw = listOfNotNull(throwable.message, throwable.cause?.message)
        .joinToString(" ")
        .trim()
    val lower = "$authCode $credType $raw".lowercase()
    return when {
        "403" in lower || "forbidden" in lower || "<!doctype html" in lower || "json conversion failed" in lower ->
            "سرویس ورود گوگل روی این اینترنت مسدود است (خطای ۴۰۳ منطقه‌ای). لطفاً با VPN یا اینترنت دیگری دوباره تلاش کنید.\nتوجه: در این برنامه هیچ محدودیتی برای ورود هم‌زمان یک حساب ایمیل روی چند دستگاه وجود ندارد."
        "28444" in lower || "developer console" in lower || "developer_error" in lower || "not set up correctly" in lower || "sha-1" in lower || "sha1" in lower || "10:" in lower || "[10]" in lower ->
            "خطای تنظیمات کلید امضای APK (کد 28444/SHA-1). این نسخه APK با امضای متفاوتی ساخته شده یا SHA-1 آن در Firebase ثبت نشده است."
        "28436" in lower || "reauth" in lower ->
            "اعتبارسنجی مجدد حساب گوگل انجام نشد (کد 28436). VPN را بررسی کنید، یک‌بار دیگر روی ورود بزنید یا حساب گوگل گوشی را دوباره تأیید کنید."
        "cannot find a matching credential" in lower || "[16]" in lower || "16:" in lower ->
            "حساب گوگلی برای ورود پیدا نشد یا ارتباط با سرویس گوگل قطع شد (کد 16). اینترنت/VPN و Google Play Services را بررسی کنید."
        "network" in lower || "timeout" in lower || "unable to resolve host" in lower || "failed to connect" in lower ->
            "اتصال به سرور ورود برقرار نشد. اینترنت یا VPN دستگاه را بررسی کنید و دوباره تلاش کنید."
        "no credential" in lower || "no_credential" in lower ->
            "حساب گوگلی روی دستگاه انتخاب نشد. لطفاً دوباره روی دکمه ورود بزنید."
        "invalid_credential" in lower || "invalid id token" in lower ->
            "توکن ورود گوگل معتبر نیست. ساعت دستگاه و VPN را بررسی کنید و دوباره تلاش کنید."
        authCode.isNotBlank() ->
            "خطا در ورود Firebase (کد: $authCode). لطفاً اینترنت/VPN را بررسی کنید و دوباره تلاش کنید."
        raw.length > 220 ->
            "ورود با اکانت ایمیل انجام نشد. لطفاً اتصال اینترنت/VPN را بررسی کنید و دوباره تلاش کنید."
        raw.isNotBlank() ->
            "خطا در ورود: $raw"
        else ->
            "ورود با اکانت ایمیل انجام نشد. لطفاً دوباره تلاش کنید."
    }
}

fun signOutGoogle(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            interactiveSignInActive.set(false)
            AuthSessionPrefs.markManualSignOut(context)
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
