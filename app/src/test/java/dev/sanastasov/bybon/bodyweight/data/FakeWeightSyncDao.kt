package dev.sanastasov.bybon.bodyweight.data

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeWeightSyncDao : WeightSyncDao {
    private val ops = MutableStateFlow<List<WeightSyncOpEntity>>(emptyList())
    private val state = MutableStateFlow<WeightSyncStateEntity?>(null)

    override fun observeOps(): Flow<List<WeightSyncOpEntity>> = ops

    override suspend fun upsertOp(op: WeightSyncOpEntity) {
        ops.update { current -> current.filterNot { it.date == op.date } + op }
    }

    override suspend fun deleteMatching(date: LocalDate, kind: String, weight: Int) {
        ops.update { current ->
            current.filterNot { it.date == date && it.kind == kind && it.weight == weight }
        }
    }

    override suspend fun deleteMatchingWithoutWeight(date: LocalDate, kind: String) {
        ops.update { current ->
            current.filterNot { it.date == date && it.kind == kind && it.weight == null }
        }
    }

    override fun observeState(): Flow<WeightSyncStateEntity?> = state

    override suspend fun upsertState(state: WeightSyncStateEntity) {
        this.state.value = state
    }
}
