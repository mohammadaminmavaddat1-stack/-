package com.example

import android.content.Context
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuthSessionPrefs
import com.example.data.formatAuthErrorForUser
import com.example.data.isUserInitiatedCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleAuthHelperTest {

    @Test
    fun `auth session prefs saves clears and sets manual sign-out flag`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AuthSessionPrefs.clear(context)

        assertNull(AuthSessionPrefs.getSavedUid(context))
        assertNull(AuthSessionPrefs.getSavedEmail(context))
        assertFalse(AuthSessionPrefs.consumeSkipAutoSignInOnce(context))

        AuthSessionPrefs.saveVerifiedAccount(context, "uid-123", "trader@example.com")
        assertEquals("uid-123", AuthSessionPrefs.getSavedUid(context))
        assertEquals("trader@example.com", AuthSessionPrefs.getSavedEmail(context))
        assertFalse(AuthSessionPrefs.consumeSkipAutoSignInOnce(context))

        AuthSessionPrefs.markManualSignOut(context)
        assertNull(AuthSessionPrefs.getSavedUid(context))
        assertNull(AuthSessionPrefs.getSavedEmail(context))
        assertTrue(AuthSessionPrefs.consumeSkipAutoSignInOnce(context))
        // Must be single-use so subsequent launches can still auto sign in
        assertFalse(AuthSessionPrefs.consumeSkipAutoSignInOnce(context))
    }

    @Test
    fun `cancellation classifier distinguishes pure cancel from disguised failures`() {
        assertTrue(isUserInitiatedCancellation(GetCredentialCancellationException("activity is cancelled by the user.")))
        assertTrue(isUserInitiatedCancellation(GetCredentialCancellationException("")))
        assertFalse(isUserInitiatedCancellation(GetCredentialCancellationException("[28444] Developer console is not set up correctly.")))
        assertFalse(isUserInitiatedCancellation(GetCredentialCancellationException("[16] Cannot find a matching credential.")))
        assertFalse(isUserInitiatedCancellation(GetCredentialCancellationException("network timeout while verifying token")))
        assertFalse(isUserInitiatedCancellation(GetCredentialCancellationException("403 Forbidden")))
    }

    @Test
    fun `error formatter translates real auth failures to clear Persian messages`() {
        val shaError = formatAuthErrorForUser(RuntimeException("[28444] Developer console is not set up correctly."))
        assertTrue(shaError.contains("28444") || shaError.contains("SHA-1"))

        val regionError = formatAuthErrorForUser(RuntimeException("HTTP 403 Forbidden"))
        assertTrue(regionError.contains("۴۰۳") && regionError.contains("VPN"))

        val reauthError = formatAuthErrorForUser(RuntimeException("[28436] reauth failed"))
        assertTrue(reauthError.contains("28436"))

        val cred16Error = formatAuthErrorForUser(RuntimeException("[16] Cannot find a matching credential."))
        assertTrue(cred16Error.contains("16"))
    }
}
