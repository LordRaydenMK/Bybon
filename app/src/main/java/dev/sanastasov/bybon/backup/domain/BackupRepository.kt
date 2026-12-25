package dev.sanastasov.bybon.backup.domain

interface BackupRepository {
    suspend fun sync(command: BackupCommand): BackupRunResult
}
