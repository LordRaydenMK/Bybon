package dev.sanastasov.bybon.firebase

import dev.sanastasov.bybon.BuildConfig

fun firebaseBackend(): FirebaseBackend = if (BuildConfig.USE_FIREBASE_EMULATOR) {
    EmulatorFirebaseBackend()
} else {
    DefaultFirebaseBackend()
}
