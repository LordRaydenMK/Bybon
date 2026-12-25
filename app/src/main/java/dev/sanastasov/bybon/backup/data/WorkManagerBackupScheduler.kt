package dev.sanastasov.bybon.backup.data

import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.backup.domain.BackupScheduler
import dev.sanastasov.bybon.backup.domain.BackupScope
import dev.sanastasov.bybon.backup.domain.BackupStart

class WorkManagerBackupScheduler(
    private val workManager: WorkManager,
) : BackupScheduler {

    override fun request(uid: UserId, start: BackupStart, scope: BackupScope) {
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setInputData(
                workDataOf(
                    BACKUP_START to start.name,
                    BACKUP_UID to uid.value,
                    BACKUP_SCOPE to scope.name,
                ),
            )
            .build()
        workManager.enqueueUniqueWork(
            BACKUP_WORK,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request,
        )
    }

    override fun cancel() {
        workManager.cancelUniqueWork(BACKUP_WORK)
    }
}
