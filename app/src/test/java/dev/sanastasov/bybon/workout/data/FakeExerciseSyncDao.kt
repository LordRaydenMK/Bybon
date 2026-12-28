package dev.sanastasov.bybon.workout.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeExerciseSyncDao : ExerciseSyncDao {
    private val ops = MutableStateFlow<List<ExerciseSyncOpEntity>>(emptyList())
    private val state = MutableStateFlow<ExerciseSyncStateEntity?>(null)

    override fun observeOps(): Flow<List<ExerciseSyncOpEntity>> = ops

    override suspend fun upsertOp(op: ExerciseSyncOpEntity) {
        ops.update { current -> current.filterNot { it.exerciseId == op.exerciseId } + op }
    }

    override suspend fun deleteMatching(exerciseId: String, kind: String) {
        ops.update { current ->
            current.filterNot { it.exerciseId == exerciseId && it.kind == kind }
        }
    }

    override fun observeState(): Flow<ExerciseSyncStateEntity?> = state

    override suspend fun upsertState(state: ExerciseSyncStateEntity) {
        this.state.value = state
    }
}
