package dev.sanastasov.bybon.account

import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.account.domain.AccountSignIn
import dev.sanastasov.bybon.account.domain.AccountSignInHost

class FakeAccountSignIn(
    private val accountAuth: AccountAuth,
    private val signInError: Throwable? = null,
    private val idToken: String = "token",
) : AccountSignIn {

    var cleared = false
        private set

    override val buttonLabel: String = "Sign in with Google"

    override suspend fun signIn(host: AccountSignInHost) {
        signInError?.let { throw it }
        accountAuth.signInWithIdToken(idToken)
    }

    override suspend fun clearCredentialState() {
        cleared = true
    }
}
