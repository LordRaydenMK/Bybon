package dev.sanastasov.bybon.bodyweight

import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.bodyweight.data.BodyWeightRepositoryImpl
import dev.sanastasov.bybon.bodyweight.domain.BodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncScheduler
import dev.sanastasov.bybon.bodyweight.sync.WeightCloud
import dev.sanastasov.bybon.data.DbModule

interface BodyWeightModule : DbModule {

    val bodyWeightRepository: BodyWeightRepository

    val weightSyncScheduler: WeightSyncScheduler

    companion object {

        fun create(
            dbModule: DbModule,
            cloud: WeightCloud,
            accountAuth: AccountAuth,
            weightSyncScheduler: WeightSyncScheduler,
        ): BodyWeightModule = object : BodyWeightModule, DbModule by dbModule {
            override val weightSyncScheduler: WeightSyncScheduler = weightSyncScheduler
            override val bodyWeightRepository: BodyWeightRepository = BodyWeightRepositoryImpl(
                dbModule.bybonDb.weightEntryDao(),
                dbModule.bybonDb.dietPhaseDao(),
                dbModule.bybonDb.weightSyncDao(),
                cloud,
                accountAuth,
                weightSyncScheduler,
            )
        }
    }
}
