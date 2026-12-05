package dev.sanastasov.bybon

import android.content.Intent

sealed class OpenAccountRequest {
    data object None : OpenAccountRequest()

    data class Open(
        val nonce: Int,
    ) : OpenAccountRequest()

    companion object {
        fun from(intent: Intent, nonce: Int): OpenAccountRequest =
            if (intent.getBooleanExtra(MainActivity.EXTRA_OPEN_ACCOUNT, false)) {
                Open(nonce)
            } else {
                None
            }
    }
}
