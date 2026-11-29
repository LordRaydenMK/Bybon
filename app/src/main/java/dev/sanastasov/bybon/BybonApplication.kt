package dev.sanastasov.bybon

import android.app.Application
import android.content.Context
import dev.sanastasov.bybon.account.AccountModule
import dev.sanastasov.bybon.bodyweight.BodyWeightModule
import dev.sanastasov.bybon.bodyweight.data.FirestoreWeightCloud
import dev.sanastasov.bybon.bodyweight.sync.WorkManagerWeightSyncScheduler
import dev.sanastasov.bybon.data.DbModule
import dev.sanastasov.bybon.firebase.FirebaseBackend
import dev.sanastasov.bybon.firebase.firebaseBackend
import dev.sanastasov.bybon.main.AppScope
import dev.sanastasov.bybon.main.MainModule
import dev.sanastasov.bybon.workout.WorkoutModule

class BybonApplication : Application() {

    private val appScope = AppScope()
    private val backend: FirebaseBackend by lazy(LazyThreadSafetyMode.NONE) {
        firebaseBackend(this)
    }

    val mainModule: MainModule by lazy(LazyThreadSafetyMode.NONE) {
        val scheduler = WorkManagerWeightSyncScheduler(this)
        val dbModule = DbModule.create(this)
        val accountModule = AccountModule.create(backend.auth, backend.signIn)
        val module = MainModule.create(
            appScope,
            BodyWeightModule.create(
                dbModule,
                FirestoreWeightCloud(backend.firestore),
                appScope,
            ) { scheduler.enqueueImmediate(signIn = false) },
            WorkoutModule.create(dbModule, this),
            accountModule,
            scheduler,
        )
        scheduler.ensureDaily()
        module
    }

    override fun onCreate() {
        super.onCreate()
        mainModule
    }
}

val Context.mainModule: MainModule
    get() = (applicationContext as BybonApplication).mainModule
