package dev.sanastasov.bybon.account.data

import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import dev.sanastasov.bybon.account.domain.AccountSignIn
import kotlinx.coroutines.tasks.await

class EmulatorAccountSignIn(
    private val auth: FirebaseAuth,
) : AccountSignIn {

    override val buttonLabel: String = "Sign in (emulator)"

    override suspend fun signIn(idToken: suspend () -> String) {
        try {
            auth.signInWithEmailAndPassword(EMAIL, PASSWORD).await()
        } catch (e: FirebaseException) {
            throw e.toSignInFailureOrRethrow()
        }
    }

    override suspend fun clearCredentialState() = Unit

    private companion object {
        const val EMAIL = "maestro@bybon.test"
        const val PASSWORD = "maestro-sync"
    }
}
