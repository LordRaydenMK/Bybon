package dev.sanastasov.bybon.backup.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.backup.domain.BackupCommand
import dev.sanastasov.bybon.backup.domain.BackupNotifier
import dev.sanastasov.bybon.backup.domain.BackupScope
import dev.sanastasov.bybon.backup.domain.BackupStart
import dev.sanastasov.bybon.backup.domain.BackupUseCase
import dev.sanastasov.bybon.mainModule

internal const val BACKUP_WORK = "backup"
internal const val BACKUP_START = "start"
internal const val BACKUP_UID = "uid"
internal const val BACKUP_SCOPE = "scope"

class BackupWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    private val backupUseCase: BackupUseCase =
        applicationContext.mainModule.backupUseCase

    private val backupNotifier: BackupNotifier =
        applicationContext.mainModule.backupNotifier

    override suspend fun doWork(): Result {
        val start = requireNotNull(inputData.getString(BACKUP_START)?.toBackupStart()) {
            "Backup start is missing"
        }
        val scope = requireNotNull(inputData.getString(BACKUP_SCOPE)?.toBackupScope()) {
            "Backup scope is missing"
        }
        val uid = UserId(
            requireNotNull(inputData.getString(BACKUP_UID)) {
                "Signed-in user is missing"
            },
        )
        val result = backupUseCase.sync(BackupCommand(uid, start, scope))
        val bodyWeightIssue = result.bodyWeightIssue
        when {
            result.bodyWeightFailed -> backupNotifier.showFailure()
            bodyWeightIssue != null -> backupNotifier.show(bodyWeightIssue)
            !result.retry -> backupNotifier.cancel()
        }
        return if (result.retry) Result.retry() else Result.success()
    }
}

private fun String.toBackupStart(): BackupStart? =
    BackupStart.entries.firstOrNull { it.name == this }

private fun String.toBackupScope(): BackupScope? =
    BackupScope.entries.firstOrNull { it.name == this }
