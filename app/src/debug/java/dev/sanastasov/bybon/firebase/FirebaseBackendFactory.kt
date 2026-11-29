package dev.sanastasov.bybon.firebase

import android.content.Context
import dev.sanastasov.bybon.BuildConfig

fun firebaseBackend(context: Context): FirebaseBackend = if (BuildConfig.USE_FIREBASE_EMULATOR) {
    EmulatorFirebaseBackend()
} else {
    DefaultFirebaseBackend(context)
}
