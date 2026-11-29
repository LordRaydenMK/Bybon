package dev.sanastasov.bybon.account.domain

interface AccountSignIn {
    val buttonLabel: String

    suspend fun signIn(host: AccountSignInHost)

    suspend fun clearCredentialState()
}

/** Screen that can present the system sign-in sheet. */
interface AccountSignInHost
