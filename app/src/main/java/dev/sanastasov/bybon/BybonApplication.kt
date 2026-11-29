package dev.sanastasov.bybon

import android.app.Application
import android.content.Context
import android.content.Intent
import dev.sanastasov.bybon.account.AccountModule
import dev.sanastasov.bybon.bodyweight.BodyWeightModule
import dev.sanastasov.bybon.bodyweight.data.FirestoreWeightCloud
import dev.sanastasov.bybon.data.DbModule
import dev.sanastasov.bybon.firebase.FirebaseBackend
import dev.sanastasov.bybon.firebase.firebaseBackend
import dev.sanastasov.bybon.main.AppScope
import dev.sanastasov.bybon.main.MainModule
import dev.sanastasov.bybon.workout.WorkoutModule

class BybonApplication : Application() {

    private val appScope = AppScope()
    private var backend: FirebaseBackend? = null

    fun connectFirebase(context: Context, launchIntent: Intent?) {
        val current = backend
        if (current == null) {
            backend = firebaseBackend(context, launchIntent)
        } else {
            current.bind(context)
        }
    }

    val mainModule: MainModule by lazy(LazyThreadSafetyMode.NONE) {
        val firebase = backend ?: firebaseBackend(this, null).also { backend = it }
        val dbModule = DbModule.create(this)
        val accountModule = AccountModule.create(firebase.auth, firebase.signIn)
        MainModule.create(
            appScope,
            BodyWeightModule.create(
                dbModule,
                FirestoreWeightCloud(firebase.firestore),
                appScope,
            ),
            WorkoutModule.create(dbModule, this),
            accountModule,
        )
    }
}

val Context.mainModule: MainModule
    get() = (applicationContext as BybonApplication).mainModule
