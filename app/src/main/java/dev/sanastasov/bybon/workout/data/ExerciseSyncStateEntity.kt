package dev.sanastasov.bybon.workout.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "exercise_sync_state")
data class ExerciseSyncStateEntity(
    @PrimaryKey val id: Int = 0,
    val lastSyncedUid: String?,
    val lastSuccessMillis: Long?,
)
