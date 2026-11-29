package dev.sanastasov.bybon.account

import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.account.domain.AccountSignIn

class FakeAccountSignIn(
    private val accountAuth: AccountAuth,
    private val signInError: Throwable? = null,
) : AccountSignIn {

    var cleared = false
        private set

    override val buttonLabel: String = "Sign in with Google"

    override suspend fun signIn(idToken: suspend () -> String) {
        signInError?.let { throw it }
        accountAuth.signInWithIdToken(idToken())
    }

    override suspend fun clearCredentialState() {
        cleared = true
    }
}
