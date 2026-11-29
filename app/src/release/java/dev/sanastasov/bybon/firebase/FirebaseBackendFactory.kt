package dev.sanastasov.bybon.firebase

import android.content.Context

fun firebaseBackend(context: Context): FirebaseBackend {
    val backend = DefaultFirebaseBackend()
    backend.bind(context)
    return backend
}
