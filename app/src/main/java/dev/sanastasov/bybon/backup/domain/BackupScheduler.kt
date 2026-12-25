package dev.sanastasov.bybon.backup.domain

import dev.sanastasov.bybon.account.domain.UserId

interface BackupScheduler {
    fun request(uid: UserId, start: BackupStart, scope: BackupScope = BackupScope.Full)

    fun cancel()
}
