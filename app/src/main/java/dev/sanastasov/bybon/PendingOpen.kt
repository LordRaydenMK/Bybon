package dev.sanastasov.bybon

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.serialization.saved

class PendingOpen<T>(
    owner: SavedStateRegistryOwner,
    key: String,
    private val none: T,
    private val fromIntent: (Intent, Int) -> T,
) {
    private var nonce: Int by owner.saved(key) { 0 }

    var request: T by mutableStateOf(none)
        private set

    fun restore(intent: Intent) {
        request = fromIntent(intent, nonce)
    }

    fun deliver(intent: Intent) {
        nonce += 1
        request = fromIntent(intent, nonce)
    }
}
