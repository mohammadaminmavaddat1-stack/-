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
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "GoogleAuth"
private const val SESSION_PREFS_NAME = "risco_auth_session"
private const val KEY_VERIFIED_EMAIL = "verified_email"
private const val KEY_VERIFIED_UID = "verified_uid"
private const val KEY_VERIFIED_AT_MS = "verified_at_ms"

object AuthSessionPrefs {
    fun saveVerifiedAccount(context: Context, uid: String, email: String?) {
        if (uid.isBlank()) return
        context.applicationContext
            .getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VERIFIED_UID, uid)
            .putString(KEY_VERIFIED_EMAIL, email.orEmpty())
            .putLong(KEY_VERIFIED_AT_MS, System.currentTimeMillis())
            .apply()
    }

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

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val existingUser = Firebase.auth.currentUser
    if (existingUser != null) {
        AuthSessionPrefs.saveVerifiedAccount(context, existingUser.uid, existingUser.email)
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                authResult.user?.let { user ->
                    AuthSessionPrefs.saveVerifiedAccount(context, user.uid, user.email)
                }
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            onUnauthenticated()
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Silent auto sign-in skipped: ${e.message}")
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("امکان باز کردن پنجره ورود در این وضعیت وجود ندارد.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("تنظیمات ورود با اکانت ایمیل یافت نشد (default_web_client_id).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                authResult.user?.let { user ->
                    AuthSessionPrefs.saveVerifiedAccount(context, user.uid, user.email)
                }
                onAuthSuccess()
            } else {
                onAuthError("نوع حساب انتخاب‌شده معتبر نیست.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            AppDiagnosticsLogger.recordError(context, "AUTH", e.message ?: e.javaClass.simpleName)
            onAuthError(formatAuthErrorForUser(e))
        }
    }
}

fun formatAuthErrorForUser(throwable: Throwable): String {
    val raw = listOfNotNull(throwable.message, throwable.cause?.message).joinToString(" ")
    val lower = raw.lowercase()
    return when {
        "403" in lower || "forbidden" in lower || "<!doctype html" in lower || "json conversion failed" in lower ->
            "سرویس ورود گوگل روی این اینترنت مسدود است (خطای ۴۰۳ منطقه‌ای). لطفاً با VPN یا اینترنت دیگری دوباره تلاش کنید.\nتوجه: در این برنامه هیچ محدودیتی برای ورود هم‌زمان یک حساب ایمیل روی چند دستگاه وجود ندارد."
        "network" in lower || "timeout" in lower || "unable to resolve host" in lower || "failed to connect" in lower ->
            "اتصال به سرور ورود برقرار نشد. اینترنت یا VPN دستگاه را بررسی کنید و دوباره تلاش کنید."
        "no credential" in lower || "no_credential" in lower ->
            "حساب گوگلی روی دستگاه انتخاب نشد. لطفاً دوباره روی دکمه ورود بزنید."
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
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                AuthSessionPrefs.clear(context)
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
