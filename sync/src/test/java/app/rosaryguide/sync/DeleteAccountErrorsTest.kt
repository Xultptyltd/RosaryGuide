package app.rosaryguide.sync

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** iOS c4972a2: retry after re-auth only for a stale sign-in, and never show raw SDK text. */
class DeleteAccountErrorsTest {
    @Test
    fun staleSignInIsRecognised() {
        assertTrue(FirebaseAuthBackend.requiresRecentLogin(FirebaseAuthRecentLoginRequiredException("ERROR_REQUIRES_RECENT_LOGIN", "raw")))
        assertTrue(FirebaseAuthBackend.requiresRecentLogin(FirebaseAuthInvalidUserException("ERROR_USER_TOKEN_EXPIRED", "raw")))
        assertFalse(FirebaseAuthBackend.requiresRecentLogin(FirebaseAuthInvalidUserException("ERROR_USER_DISABLED", "raw")))
        assertFalse(FirebaseAuthBackend.requiresRecentLogin(FirebaseNetworkException("offline")))
    }

    @Test
    fun messagesAreFixedWording() {
        val raw = "INTERNAL ERROR: An internal error has occurred. [ 7: ]"
        assertEquals(
            "Your account could not be deleted. Try again.",
            FirebaseAuthBackend.deleteAccountMessage(IllegalStateException(raw)),
        )
        assertFalse(FirebaseAuthBackend.deleteAccountMessage(FirebaseAuthInvalidUserException("ERROR_USER_DISABLED", raw)).contains("INTERNAL"))
        assertTrue(
            FirebaseAuthBackend.deleteAccountMessage(FirebaseAuthRecentLoginRequiredException("ERROR_REQUIRES_RECENT_LOGIN", raw))
                .startsWith("For your security"),
        )
    }
}
