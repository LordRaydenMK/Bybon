package dev.sanastasov.bybon.bodyweight.data

import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncScheduler
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart

class WorkManagerWeightSyncScheduler(
    private val workManager: WorkManager,
) : WeightSyncScheduler {

    override fun request(uid: UserId, start: WeightSyncStart) {
        val request = OneTimeWorkRequestBuilder<WeightSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setInputData(
                workDataOf(
                    WEIGHT_SYNC_START to start.name,
                    WEIGHT_SYNC_UID to uid.value,
                ),
            )
            .build()
        workManager.enqueueUniqueWork(
            WEIGHT_SYNC_WORK,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request,
        )
    }

    override fun cancel() {
        workManager.cancelUniqueWork(WEIGHT_SYNC_WORK)
    }
}
