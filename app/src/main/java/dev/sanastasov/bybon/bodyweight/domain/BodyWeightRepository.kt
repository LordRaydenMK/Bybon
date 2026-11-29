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
     *
     * The sync itself runs for as long as the app lives: cancelling the caller only stops
     * waiting for the result, it never leaves the backup half written.
     */
    suspend fun sync(command: WeightSyncCommand): WeightSyncResult

    suspend fun dismissSummary()

    suspend fun dismissConflict()

    fun phases(): Flow<List<DietPhaseRecord>>

    suspend fun updatePhase(record: DietPhaseRecord)

    fun openPhase(): Flow<DietPhaseRecord?> =
        phases().map { records -> records.firstOrNull { it.endedAt == null } }

    suspend fun endPhase(record: DietPhaseRecord, endedAt: LocalDate) {
        updatePhase(record.copy(endedAt = endedAt))
    }
}
