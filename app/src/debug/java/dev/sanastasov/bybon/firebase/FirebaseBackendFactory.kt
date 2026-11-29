package dev.sanastasov.bybon.firebase

import android.content.Context
import android.content.Intent

private const val USE_FIREBASE_EMULATOR = "useFirebaseEmulator"

fun firebaseBackend(context: Context, launchIntent: Intent?): FirebaseBackend {
    val backend = if (launchIntent?.getStringExtra(USE_FIREBASE_EMULATOR) == "true") {
        EmulatorFirebaseBackend()
    } else {
        DefaultFirebaseBackend()
    }
    backend.bind(context)
    return backend
}
