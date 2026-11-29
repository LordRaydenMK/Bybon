package dev.sanastasov.bybon

import android.app.Application
import android.content.Context
import dev.sanastasov.bybon.account.AccountModule
import dev.sanastasov.bybon.bodyweight.BodyWeightModule
import dev.sanastasov.bybon.bodyweight.data.FirestoreWeightCloud
import dev.sanastasov.bybon.data.DbModule
import dev.sanastasov.bybon.main.AppScope
import dev.sanastasov.bybon.main.MainModule
import dev.sanastasov.bybon.workout.WorkoutModule

class BybonApplication : Application() {

    private val appScope = AppScope()

    val mainModule: MainModule by lazy(LazyThreadSafetyMode.NONE) {
        val dbModule = DbModule.create(this)
        val accountModule = AccountModule.create()
        MainModule.create(
            appScope,
            BodyWeightModule.create(
                dbModule,
                FirestoreWeightCloud(),
                appScope,
            ),
            WorkoutModule.create(dbModule, this),
            accountModule,
        )
    }
}

val Context.mainModule: MainModule
    get() = (applicationContext as BybonApplication).mainModule
