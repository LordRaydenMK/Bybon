package dev.sanastasov.bybon.account.domain

interface AccountSignIn {
    val buttonLabel: String

    suspend fun signIn()

    suspend fun clearCredentialState()
}
