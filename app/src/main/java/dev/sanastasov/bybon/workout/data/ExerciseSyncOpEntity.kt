package dev.sanastasov.bybon.workout.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "exercise_sync_op")
data class ExerciseSyncOpEntity(
    @PrimaryKey val exerciseId: String,
    val kind: String,
) {
    companion object {
        const val UPSERT = "upsert"
        const val DELETE = "delete"
    }
}
