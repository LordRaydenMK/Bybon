package dev.sanastasov.bybon.backup

import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.backup.domain.BackupScheduler
import dev.sanastasov.bybon.backup.domain.BackupScope
import dev.sanastasov.bybon.backup.domain.BackupStart

class RecordingBackupScheduler : BackupScheduler {
    val requests = mutableListOf<Triple<UserId, BackupStart, BackupScope>>()
    var cancelled = false

    override fun request(uid: UserId, start: BackupStart, scope: BackupScope) {
        requests += Triple(uid, start, scope)
    }

    override fun cancel() {
        cancelled = true
    }
}
