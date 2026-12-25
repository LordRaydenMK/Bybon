package dev.sanastasov.bybon.main

import dev.sanastasov.bybon.account.AccountModule
import dev.sanastasov.bybon.backup.BackupModule
import dev.sanastasov.bybon.bodyweight.BodyWeightModule
import dev.sanastasov.bybon.data.BybonDatabase
import dev.sanastasov.bybon.workout.WorkoutModule

interface MainModule :
    BodyWeightModule,
    WorkoutModule,
    AccountModule,
    BackupModule {

    val appScope: AppScope

    companion object {

        fun create(
            scope: AppScope,
            bodyWeightModule: BodyWeightModule,
            workoutModule: WorkoutModule,
            accountModule: AccountModule,
            backupModule: BackupModule,
        ): MainModule = object :
            MainModule,
            BodyWeightModule by bodyWeightModule,
            WorkoutModule by workoutModule,
            AccountModule by accountModule,
            BackupModule by backupModule {
            override val appScope: AppScope = scope

            override val bybonDb: BybonDatabase
                get() = bodyWeightModule.bybonDb
        }
    }
}
