package dev.sanastasov.bybon.bodyweight.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface WeightSyncDao {

    @Query("SELECT * FROM weight_sync_op")
    fun observeOps(): Flow<List<WeightSyncOpEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOp(op: WeightSyncOpEntity)

    @Query("DELETE FROM weight_sync_op WHERE date = :date AND kind = :kind AND weight = :weight")
    suspend fun deleteMatching(date: LocalDate, kind: String, weight: Int)

    @Query("DELETE FROM weight_sync_op WHERE date = :date AND kind = :kind AND weight IS NULL")
    suspend fun deleteMatchingWithoutWeight(date: LocalDate, kind: String)

    @Query("SELECT * FROM weight_sync_state WHERE id = 0")
    fun observeState(): Flow<WeightSyncStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertState(state: WeightSyncStateEntity)
}
