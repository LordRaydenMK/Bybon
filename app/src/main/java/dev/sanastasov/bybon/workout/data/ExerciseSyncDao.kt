package dev.sanastasov.bybon.workout.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseSyncDao {

    @Query("SELECT * FROM exercise_sync_op")
    fun observeOps(): Flow<List<ExerciseSyncOpEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOp(op: ExerciseSyncOpEntity)

    @Query("DELETE FROM exercise_sync_op WHERE exerciseId = :exerciseId AND kind = :kind")
    suspend fun deleteMatching(exerciseId: String, kind: String)

    @Query("SELECT * FROM exercise_sync_state WHERE id = 0")
    fun observeState(): Flow<ExerciseSyncStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertState(state: ExerciseSyncStateEntity)
}
