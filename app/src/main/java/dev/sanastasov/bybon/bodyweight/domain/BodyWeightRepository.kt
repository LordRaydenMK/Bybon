package dev.sanastasov.bybon.bodyweight.domain

import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface BodyWeightRepository {

    fun entries(): Flow<List<BodyWeightEntry>>

    suspend fun insert(entry: BodyWeightEntry)

    suspend fun deleteEntry(entry: BodyWeightEntry)

    fun backupStatus(): Flow<WeightBackupStatus>

    /**
     * Pull, then upload when the phone and the backup agree.
     * A conflict applies nothing.
     * A known remote failure returns [WeightSyncResult.Unavailable]. Anything else throws.
     * The latest conflict or failure stays in memory on [backupStatus]. A later success clears it.
     */
    suspend fun sync(command: WeightSyncCommand): WeightSyncResult

    /** Drops the in-memory sync failure or conflict. The database is unchanged. */
    suspend fun clearSyncIssue()

    suspend fun dismissSummary()

    fun phases(): Flow<List<DietPhaseRecord>>

    suspend fun updatePhase(record: DietPhaseRecord)

    fun openPhase(): Flow<DietPhaseRecord?> =
        phases().map { records -> records.firstOrNull { it.endedAt == null } }

    suspend fun endPhase(record: DietPhaseRecord, endedAt: LocalDate) {
        updatePhase(record.copy(endedAt = endedAt))
    }
}
